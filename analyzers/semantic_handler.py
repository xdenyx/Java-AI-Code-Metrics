import numpy as np
from sklearn.metrics.pairwise import cosine_similarity
from sklearn.cluster import AgglomerativeClustering
from sentence_transformers import SentenceTransformer
from analyzers.base import MetricHandler
from analyzers.structural_handler import is_data_class, _is_trivial_accessor

# Layered Architecture rules:
# - controller interacts via service and dto (direct access to repository or JPA model entities is a violation)
# - lower layers (model, repository, dto, util) must not depend on upper layers (service, controller)
# - enum types are classified as shared vocabulary (util) and allowed across all layers
LAYER_RULES = {
    "controller": {"service", "dto", "util", "security"},
    "service":    {"repository", "model", "dto", "util", "service", "security", "event", "component"},
    "repository": {"model", "util"},
    "model":      {"util", "model"},
    "dto":        {"model", "util", "dto"},
    "security":   {"service", "repository", "model", "dto", "util", "security", "config"},
    "config":     {"service", "repository", "model", "dto", "util", "security", "config", "controller",
                   "event", "component"},
    "event":      {"model", "dto", "util", "event"},
    "component":  {"service", "repository", "model", "dto", "util", "component", "event"},
    "util":       {"util"},
}

EXTENDS_LAYERS = {
    "JpaRepository": "repository", "CrudRepository": "repository",
    "PagingAndSortingRepository": "repository",
    "OncePerRequestFilter": "security", "ApplicationEvent": "event",
}

ANNOTATION_PRIORITY = (
    ("RestController", "controller"),
    ("Controller", "controller"),
    ("RestControllerAdvice", "controller"),
    ("ControllerAdvice", "controller"),
    ("EnableWebSecurity", "security"),
    ("Service", "service"),
    ("Repository", "repository"),
    ("Entity", "model"),
    ("Embeddable", "model"),
    ("SpringBootApplication", "config"),
    ("Configuration", "config"),
)

PACKAGE_HINTS = (
    ("controller", "controller"), ("service", "service"), ("repository", "repository"),
    ("dto", "dto"), ("model", "model"), ("entity", "model"), ("domain", "model"),
    ("security", "security"), ("config", "config"),
    ("event", "event"), ("listener", "event"),
    ("util", "util"), ("exception", "util"),
)

NAME_SUFFIXES = (
    ("controller", "controller"), ("repository", "repository"),
    ("serviceimpl", "service"), ("service", "service"),
    ("dto", "dto"), ("request", "dto"), ("response", "dto"),
    ("event", "event"), ("listener", "event"),
    ("filter", "security"), ("provider", "security"),
    ("config", "config"), ("application", "config"),
    ("exception", "util"), ("mapper", "util"),
)


def detect_layer(cls):
    """enum -> superclass -> annotation (deterministic priority) -> package -> name suffix."""
    if getattr(cls, "kind", "class") == "enum":
        return "util"

    for e in sorted(getattr(cls, "extends", set())):
        if e in EXTENDS_LAYERS:
            return EXTENDS_LAYERS[e]

    pkg_parts = cls.package.lower().split(".")
    if "security" in pkg_parts:
        return "security"

    for ann, layer in ANNOTATION_PRIORITY:
        if ann in cls.annotations:
            return layer
    for part in reversed(pkg_parts):
        for hint, layer in PACKAGE_HINTS:
            if part == hint:
                return layer
    if "Component" in cls.annotations:
        return "component"
    name = cls.name.rsplit(".", 1)[-1].lower()
    for suffix, layer in NAME_SUFFIXES:
        if name.endswith(suffix):
            return layer
    return None


# Compute semantic cohesion of methods (via embeddings) and architectural layer compliance
class SemanticMetricHandler(MetricHandler):
    _model = None

    def __init__(self):
        super().__init__()
        if SemanticMetricHandler._model is None:
            SemanticMetricHandler._model = SentenceTransformer("all-MiniLM-L6-v2")
        self.model = SemanticMetricHandler._model

    # Select meaningful methods (excluding constructors and simple getters/setters) and encode into vectors
    def _embed_methods(self, cls):
        texts = [
            m.source for m in cls.methods
            if getattr(m, "has_body", True)
            and not getattr(m, "is_constructor", False)
            and not _is_trivial_accessor(m, cls.fields)
            and len(m.source) > 30
        ]
        if len(texts) < 2:
            return None
        return self.model.encode(texts, show_progress_bar=False)

    # Mean cosine similarity across all method pairs in a class
    @staticmethod
    def _cohesion(emb):
        sim = cosine_similarity(emb)
        return float(np.mean(sim[np.triu_indices(len(emb), k=1)]))

    @staticmethod
    def _responsibility_count(emb, threshold=0.45) -> int:
        """Number of semantic 'responsibilities' = method clusters."""
        if len(emb) < 2:
            return 1
        clustering = AgglomerativeClustering(
            n_clusters=None, metric="cosine", linkage="average",
            distance_threshold=1 - threshold).fit(emb)
        return int(clustering.n_clusters_)

    def process(self, context: dict):
        classes = context["prod_classes"]
        cohesions, purities, multi = [], [], 0

        for c in classes:
            if c.kind != "class" or is_data_class(c):
                continue
            emb = self._embed_methods(c)
            if emb is None:
                continue
            cohesions.append(self._cohesion(emb))
            k = self._responsibility_count(emb)
            purities.append(1.0 / k)
            # More than 2 distinct semantic method clusters -> class has multiple responsibilities
            if k > 2:
                multi += 1

        # Architectural Consistency
        by_name = {(f"{c.package}.{c.name}" if c.package else c.name): c for c in classes}
        edges = context.get("dep_edges", set())
        total = ok = 0
        violations = []
        for src, dst in edges:
            if src not in by_name or dst not in by_name:
                continue
            ls, ld = detect_layer(by_name[src]), detect_layer(by_name[dst])
            if ls is None or ld is None:
                continue
            total += 1
            if ls == ld or ld in LAYER_RULES.get(ls, set()):
                ok += 1
            else:
                violations.append(f"{src}({ls})->{dst}({ld})")

        unclassified = sum(1 for c in classes if detect_layer(c) is None)

        m = context["metrics"]
        m["semantic_cohesion_score"] = round(float(np.mean(cohesions)), 3) if cohesions else None
        m["responsibility_purity"] = round(float(np.mean(purities)), 3) if purities else None
        m["multi_responsibility_classes"] = multi
        m["architectural_consistency"] = round(ok / total, 3) if total else None
        m["layer_violations_count"] = total - ok
        m["layer_violations"] = violations[:20]
        m["layer_coverage_pct"] = round(100 * total / len(edges), 1) if edges else None
        m["unclassified_classes"] = unclassified

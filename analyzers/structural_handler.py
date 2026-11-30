import math
import re
import javalang
from analyzers.base import MetricHandler
from analyzers.loc_handler import count_sloc, strip_java_comments

# Regexes to tokenize Java code into operators and operands for Halstead metrics
_STRING_LIT = re.compile(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'')
_MULTI_OPS = r">>>|<<|>>|\+\+|--|\+=|-=|\*=|/=|%=|::|==|!=|<=|>=|&&|\|\||->"
_SINGLE_OPS = r"[+\-*/%=<>!&|^~?:.,;({\[]"
_CLOSING_DELIMS = {")", "}", "]"}
_TOKEN = re.compile(rf"[A-Za-z_]\w*|\d+\.?\d*|{_MULTI_OPS}|{_SINGLE_OPS}|[)\}}\]]")
_OPERATOR_SYMBOLS = re.compile(rf"(?:{_MULTI_OPS}|{_SINGLE_OPS})")
_JAVA_KEYWORDS_OPS = {
    "if", "else", "for", "while", "do", "switch", "case", "default",
    "break", "continue", "return", "throw", "throws", "try", "catch",
    "finally", "new", "instanceof", "synchronized", "assert",
}


# Cognitive complexity (SonarSource): nested branches and loops incur an extra penalty
def cognitive_complexity(method_node) -> int:
    """SonarSource Cognitive Complexity"""
    score = 0

    def walk(node, nesting, is_else_if=False, prev_bool_op=None):
        nonlocal score
        if isinstance(node, javalang.tree.IfStatement):
            if is_else_if:
                score += 1
            else:
                score += 1 + nesting
            _visit(node.condition, nesting)
            _visit(node.then_statement, nesting + 1)
            if node.else_statement is not None:
                if isinstance(node.else_statement, javalang.tree.IfStatement):
                    walk(node.else_statement, nesting, is_else_if=True)
                else:
                    score += 1  # adds +1 without nesting penalty
                    _visit(node.else_statement, nesting + 1)
            return

        if isinstance(node, (javalang.tree.ForStatement, javalang.tree.WhileStatement,
                             javalang.tree.DoStatement, javalang.tree.SwitchStatement,
                             javalang.tree.CatchClause)):
            score += 1 + nesting
            for ch in node.children:
                _visit(ch, nesting + 1)
            return

        if isinstance(node, javalang.tree.LambdaExpression):
            _visit(node.body, nesting + 1)
            return

        if isinstance(node, javalang.tree.TernaryExpression):
            score += 1 + nesting
            _visit(node.condition, nesting)
            _visit(node.if_true, nesting + 1)
            _visit(node.if_false, nesting + 1)
            return

        if isinstance(node, javalang.tree.BinaryOperation) and node.operator in ("&&", "||"):
            if node.operator != prev_bool_op:
                score += 1
            _visit(node.operandl, nesting, prev_bool_op=node.operator)
            _visit(node.operandr, nesting, prev_bool_op=node.operator)
            return

        for ch in node.children:
            _visit(ch, nesting)

    def _visit(ch, nesting, prev_bool_op=None):
        if isinstance(ch, javalang.ast.Node):
            walk(ch, nesting, prev_bool_op=prev_bool_op)
        elif isinstance(ch, (list, tuple)):
            for x in ch:
                _visit(x, nesting, prev_bool_op=prev_bool_op)

    for ch in method_node.body or []:
        _visit(ch, 0)
    return score


# Halstead volume: complexity estimate based on unique and total operators/operands
def halstead_volume(source: str) -> float:
    cleaned = strip_java_comments(source)
    string_operands = _STRING_LIT.findall(cleaned)
    cleaned = _STRING_LIT.sub(" ", cleaned)
    tokens = [t for t in _TOKEN.findall(cleaned) if t not in _CLOSING_DELIMS]
    if not tokens and not string_operands:
        return 1.0
    operators = [
        t for t in tokens
        if _OPERATOR_SYMBOLS.fullmatch(t) or t in _JAVA_KEYWORDS_OPS
    ]
    operands = [
        t for t in tokens
        if not (_OPERATOR_SYMBOLS.fullmatch(t) or t in _JAVA_KEYWORDS_OPS)
    ] + string_operands
    n = len(set(operators)) + len(set(operands))
    N = len(operators) + len(operands)
    return max(1.0, N * math.log2(n)) if n > 1 else 1.0


# Cyclomatic complexity: number of independent execution paths in a method
def cyclomatic(method_node) -> int:
    cc = 1
    for _, n in method_node:
        if isinstance(n, (javalang.tree.IfStatement, javalang.tree.ForStatement,
                          javalang.tree.WhileStatement, javalang.tree.DoStatement,
                          javalang.tree.CatchClause, javalang.tree.TernaryExpression)):
            cc += 1
        elif isinstance(n, javalang.tree.SwitchStatementCase) and getattr(n, "case", None):
            cc += 1
        elif isinstance(n, javalang.tree.BinaryOperation) and n.operator in ("&&", "||"):
            cc += 1
    return cc


# Filter out constructors, boilerplate Object methods, and simple getters/setters
def _is_trivial_accessor(m, fields: set) -> bool:
    if getattr(m, "is_constructor", False):
        return True
    name = m.name
    if name in ("equals", "hashCode", "toString", "onCreate", "onUpdate"):
        return True
    if (name.startswith("get") or name.startswith("set") or name.startswith("is")) and len(name) > 2:
        body = getattr(m.node, "body", None) or []
        if len(body) <= 1 and (m.used_fields & fields):
            has_call = any(True for _ in m.node.filter(javalang.tree.MethodInvocation))
            if not has_call:
                return True
    return False


def _is_infra_field(field_name: str, field_types: dict) -> bool:
    """Filter out purely technical fields (logger, serializer) so they do not artificially
    merge unrelated business-logic methods into a single LCOM4 component."""
    fn_low = field_name.lower()
    if fn_low in ("log", "logger", "objectmapper"):
        return True
    ft_low = field_types.get(field_name, "").lower()
    return ft_low.endswith(("logger", "objectmapper"))


# LCOM4: number of disconnected method groups in a class (1 = ideal, higher = class lacks cohesion)
def lcom4(cls) -> int:
    methods = [
        m for m in cls.methods
        if m.has_body
        and not getattr(m, "is_constructor", False)
        and not _is_trivial_accessor(m, cls.fields)
    ]
    if len(methods) <= 1:
        return 1
    parent = list(range(len(methods)))

    def find(x):
        while parent[x] != x:
            parent[x] = parent[parent[x]]
            x = parent[x]
        return x

    def union(a, b):
        parent[find(a)] = find(b)

    field_types = getattr(cls, "field_types", {})
    ignored_fields = {f for f in cls.fields if _is_infra_field(f, field_types)}

    for i in range(len(methods)):
        f_i = methods[i].used_fields - ignored_fields
        for j in range(i + 1, len(methods)):
            f_j = methods[j].used_fields - ignored_fields
            share_field = bool(f_i & f_j)
            calls = (methods[j].name in methods[i].called_methods
                     or methods[i].name in methods[j].called_methods)
            if share_field or calls:
                union(i, j)
    return len({find(i) for i in range(len(methods))})


# Maintainability index normalized to 0..100 scale
def maintainability_index(volume, cc, loc) -> float:
    if loc <= 0:
        return 100.0
    raw = 171 - 5.2 * math.log(max(volume, 1)) - 0.23 * cc - 16.2 * math.log(loc)
    return max(0.0, min(100.0, raw * 100 / 171))


DATA_ANNOTATIONS = {"Entity", "Embeddable", "Data", "Getter", "Setter", "Value"}
LOGIC_ANNOTATIONS = {
    "RestController", "Controller", "ControllerAdvice", "RestControllerAdvice",
    "Service", "Repository", "Component", "Configuration", "SpringBootApplication",
}


# Identify data-container classes (Entity, DTO, etc.) to exclude them from business-logic complexity metrics
def is_data_class(cls) -> bool:
    if cls.annotations & LOGIC_ANNOTATIONS:
        return False
    if cls.annotations & DATA_ANNOTATIONS:
        return True
    p = cls.package.lower()
    if (p.endswith(".model") or p.endswith(".dto") or p.endswith(".entity")
            or p.endswith(".domain") or ".dto." in p or ".model." in p or ".entity." in p):
        return True
    name_low = cls.name.lower()
    if name_low.endswith(("dto", "request", "response", "entity")):
        return True
    non_ctors = [m for m in cls.methods if not getattr(m, "is_constructor", False) and m.has_body]
    if non_ctors and all(_is_trivial_accessor(m, cls.fields) for m in non_ctors):
        return True
    return False


class StructuralMetricHandler(MetricHandler):
    def process(self, context: dict):
        classes = context["prod_classes"]
        cog, cyc, lcoms, cbos, method_mis = [], [], [], [], []
        project_types = {c.name for c in classes}

        # Number of other project classes coupled to this class
        # in either direction
        dep_edges = context.get("dep_edges")
        neighbors: dict[str, set[str]] = {}
        if dep_edges is not None:
            for u, v in dep_edges:
                if u != v:
                    neighbors.setdefault(u, set()).add(v)
                    neighbors.setdefault(v, set()).add(u)

        for c in classes:
            fqn = f"{c.package}.{c.name}" if c.package else c.name
            if c.kind == "class" and not is_data_class(c):
                for m in c.methods:
                    if (not m.has_body
                            or getattr(m, "is_constructor", False)
                            or _is_trivial_accessor(m, c.fields)):
                        continue
                    cg = cognitive_complexity(m.node)
                    cc = cyclomatic(m.node)
                    vol = halstead_volume(m.source)
                    loc = max(1, count_sloc(m.source))
                    cog.append(cg); cyc.append(cc)
                    method_mis.append(maintainability_index(vol, cc, loc))
                lcoms.append(lcom4(c))
            if dep_edges is not None:
                cbos.append(len(neighbors.get(fqn, set())))
            else:
                cbos.append(len((c.referenced_types & project_types) - {c.name}))

        def avg(x): return round(sum(x) / len(x), 2) if x else 0.0

        m = context["metrics"]
        m["avg_cognitive_complexity"] = avg(cog)
        m["max_cognitive_complexity"] = max(cog, default=0)
        m["avg_cyclomatic_complexity"] = avg(cyc)
        m["avg_coupling_cbo"] = avg(cbos)
        m["avg_lcom4"] = avg(lcoms)
        m["low_cohesion_classes_pct"] = (
            round(100 * sum(1 for l in lcoms if l > 1) / len(lcoms), 2) if lcoms else 0.0)
        m["maintainability_index"] = avg(method_mis) if method_mis else None
        # Threshold > 15 (SonarQube standard for Java)
        m["god_methods_count"] = sum(1 for c in cog if c > 15)

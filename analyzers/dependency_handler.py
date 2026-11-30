import networkx as nx
from analyzers.base import MetricHandler

_ENTITY_ANNOTATIONS = {"Entity", "Embeddable"}


def _is_jpa_entity(cls) -> bool:
    return bool(getattr(cls, "annotations", set()) & _ENTITY_ANNOTATIONS)


class DependencyMetricHandler(MetricHandler):
    def process(self, context: dict):
        classes = context["prod_classes"]

        def fqn(c):
            return f"{c.package}.{c.name}" if c.package else c.name

        by_fqn = {fqn(c): c for c in classes}

        # Simple name -> list of fully qualified names (for reference resolution)
        by_simple: dict[str, list[str]] = {}
        for c in classes:
            full = fqn(c)
            simple = c.name.rsplit(".", 1)[-1]
            by_simple.setdefault(simple, []).append(full)
            if "." in c.name:
                by_simple.setdefault(c.name, []).append(full)

        # Build 3 graphs: all classes, architectural (excluding JPA entity links), and packages
        g, g_arch, pkg = nx.DiGraph(), nx.DiGraph(), nx.DiGraph()
        ambiguous = 0
        for c in classes:
            src = fqn(c)
            g.add_node(src)
            g_arch.add_node(src)
            pkg.add_node(c.package)
            explicit_imports = getattr(c, "imports", set()) or set()
            imported_by_simple = {
                imp.rsplit(".", 1)[-1]: imp for imp in explicit_imports
            }

            # Resolve type references: explicit import first, otherwise fall back to simple name
            for t in c.referenced_types:
                if t in imported_by_simple:
                    imp_fqn = imported_by_simple[t]
                    if imp_fqn in by_fqn:
                        dst = imp_fqn
                    else:
                        # Explicit import of an external class (JDK / Spring) — not a project class
                        continue
                else:
                    candidates = by_simple.get(t)
                    if not candidates:
                        continue
                    if len(candidates) > 1:
                        same_pkg = [x for x in candidates if by_fqn[x].package == c.package]
                        if len(same_pkg) == 1:
                            dst = same_pkg[0]
                        else:
                            ambiguous += 1
                            continue
                    else:
                        dst = candidates[0]
                if dst == src:
                    continue
                g.add_edge(src, dst)
                # Bidirectional links between @Entity classes are normal in JPA; exclude from architectural graph
                if not (_is_jpa_entity(c) and _is_jpa_entity(by_fqn[dst])):
                    g_arch.add_edge(src, dst)
                tp = by_fqn[dst].package
                if tp != c.package:
                    pkg.add_edge(c.package, tp)

        # A cycle is a strongly connected component with more than one node
        class_cycles = [s for s in nx.strongly_connected_components(g) if len(s) > 1]
        arch_cycles = [s for s in nx.strongly_connected_components(g_arch) if len(s) > 1]
        pkg_cycles = [s for s in nx.strongly_connected_components(pkg) if len(s) > 1]

        context["dep_edges"] = {(u, v) for u, v in g.edges}
        context["dep_nodes"] = set(g.nodes)
        context["pkg_edges"] = {(u, v) for u, v in pkg.edges}
        context["pkg_nodes"] = set(pkg.nodes)

        m = context["metrics"]
        m["class_cycles_count"] = len(class_cycles)
        m["arch_class_cycles_count"] = len(arch_cycles)
        m["package_cycles_count"] = len(pkg_cycles)
        m["classes_in_cycles"] = sum(len(s) for s in class_cycles)
        m["dependency_edges"] = g.number_of_edges()
        m["ambiguous_references"] = ambiguous
        m["cycle_members"] = [sorted(s) for s in class_cycles][:10]

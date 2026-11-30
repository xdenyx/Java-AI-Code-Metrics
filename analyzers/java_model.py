import os
import traceback
from dataclasses import dataclass, field

import javalang

# Top-level and nested Java type declarations extracted from the AST
DECLS = (javalang.tree.ClassDeclaration,
         javalang.tree.InterfaceDeclaration,
         javalang.tree.EnumDeclaration)

EXCLUDED_DIRS = ("target", ".git", ".idea", ".mvn", "node_modules")


@dataclass
class MethodInfo:
    name: str
    signature: str
    source: str
    node: object
    has_body: bool = True
    is_constructor: bool = False
    used_fields: set = field(default_factory=set)
    called_methods: set = field(default_factory=set)


@dataclass
class ClassInfo:
    name: str
    package: str
    file: str
    kind: str = "class"
    fields: set = field(default_factory=set)
    field_types: dict = field(default_factory=dict)
    methods: list = field(default_factory=list)
    referenced_types: set = field(default_factory=set)
    imports: set = field(default_factory=set)
    annotations: set = field(default_factory=set)
    extends: set = field(default_factory=set)
    is_test: bool = False


def _is_test_path(path: str) -> bool:
    p = path.replace("\\", "/")
    return "/src/test/" in p


# Recursively traverse classes, interfaces, and enums (including nested types)
def _iter_type_decls(nodes, prefix: str = ""):
    for node in nodes or []:
        if isinstance(node, DECLS):
            qualified = f"{prefix}.{node.name}" if prefix else node.name
            yield qualified, node
            body = getattr(node, "body", None)
            if isinstance(body, list):
                yield from _iter_type_decls(body, qualified)
            elif hasattr(body, "declarations"):
                yield from _iter_type_decls(body.declarations, qualified)


# Parse all project .java files into a list of ClassInfo; collect parse failures in errors
def parse_project(root_dir: str, errors: list | None = None) -> list[ClassInfo]:
    if not os.path.isdir(root_dir):
        raise FileNotFoundError(f"Каталог ітерації не знайдено: {os.path.abspath(root_dir)}")

    classes = []
    java_files_seen = 0
    for root, dirs, files in os.walk(root_dir):
        dirs[:] = [d for d in dirs if d not in EXCLUDED_DIRS]
        for f in files:
            if not f.endswith(".java"):
                continue
            java_files_seen += 1
            path = os.path.join(root, f)
            try:
                with open(path, "r", encoding="utf-8", errors="ignore") as fo:
                    src = fo.read()
                tree = javalang.parse.parse(src)
            except Exception as e:
                if errors is not None:
                    errors.append((path, f"parse: {e!r}"))
                continue

            lines = src.splitlines()
            package = tree.package.name if tree.package else ""

            file_imports = {
                imp.path for imp in (tree.imports or [])
                if getattr(imp, "path", None) and not getattr(imp, "wildcard", False)
            }

            for qualified_name, decl in _iter_type_decls(getattr(tree, "types", None)):
                try:
                    c_info = _build_class(decl, package, path, lines, name_override=qualified_name)
                    c_info.imports = set(file_imports)
                    classes.append(c_info)
                except Exception:
                    if errors is not None:
                        errors.append((path, traceback.format_exc()))

    if java_files_seen == 0:
        return []
    return classes


def _extract_root_qualifier(qualifier: str | None) -> tuple[str | None, bool]:
    """Return (root_name, is_this_prefixed)."""
    if not qualifier:
        return None, False
    q = qualifier.strip()
    if q == "this":
        return None, True
    if q.startswith("this."):
        q = q[5:]
        root = q.split(".")[0].strip()
        return (root or None), True
    root = q.split(".")[0].strip()
    return (root or None), False


# Collect all required info for a single class: fields, methods, annotations, and type references
def _build_class(cls, package, path, lines, name_override: str | None = None) -> ClassInfo:
    kind = type(cls).__name__.replace("Declaration", "").lower()  # class/interface/enum
    info = ClassInfo(name=name_override or cls.name, package=package, file=path,
                     is_test=_is_test_path(path), kind=kind)

    info.annotations = {a.name for a in (getattr(cls, "annotations", None) or [])}

    ext = getattr(cls, "extends", None)
    if ext:
        for e in (ext if isinstance(ext, list) else [ext]):
            ext_name = getattr(e, "name", str(e))
            info.extends.add(ext_name)
            info.referenced_types.add(ext_name)

    impl = getattr(cls, "implements", None)
    if impl:
        for im in (impl if isinstance(impl, list) else [impl]):
            im_name = getattr(im, "name", str(im))
            info.referenced_types.add(im_name)

    for fld in getattr(cls, "fields", None) or []:
        fld_type = getattr(fld, "type", None)
        t_name = getattr(fld_type, "name", "")
        if isinstance(fld_type, javalang.tree.ReferenceType) and t_name:
            info.referenced_types.add(t_name)
        for d in fld.declarators:
            info.fields.add(d.name)
            info.field_types[d.name] = t_name

    for _, t in cls.filter(javalang.tree.ReferenceType):
        if getattr(t, "name", None):
            info.referenced_types.add(t.name)
        if getattr(t, "arguments", None):
            for arg in t.arguments:
                arg_type = getattr(arg, "type", None)
                if getattr(arg_type, "name", None):
                    info.referenced_types.add(arg_type.name)

    for _, a in cls.filter(javalang.tree.Annotation):
        if getattr(a, "name", None):
            info.referenced_types.add(a.name.split(".")[0])

    methods_list = [(m, False) for m in (getattr(cls, "methods", None) or [])]
    constructors_list = [(c, True) for c in (getattr(cls, "constructors", None) or [])]

    for m, is_ctor in methods_list + constructors_list:
        pos = getattr(m, "position", None)
        start = (pos.line - 1) if pos else 0
        has_body = getattr(m, "body", None) is not None or is_ctor
        end = _find_end(lines, start, expect_body=has_body)
        params = ", ".join(
            getattr(getattr(p, "type", None), "name", "?") for p in (m.parameters or []))
        mi = MethodInfo(
            name=m.name,
            signature=f"{m.name}({params})",
            source="\n".join(lines[start:end]),
            node=m,
            has_body=has_body,
            is_constructor=is_ctor,
        )
        # Collect local variables and parameters so they are not confused with class fields
        local_names = {p.name for p in (m.parameters or []) if getattr(p, "name", None)}
        for _, lv in m.filter(javalang.tree.LocalVariableDeclaration):
            for d in getattr(lv, "declarators", None) or []:
                if getattr(d, "name", None):
                    local_names.add(d.name)

        # Check whether the node is part of a member chain (e.g. a.b.c) to avoid counting external fields as own fields
        def _selector_owner(path_nodes, node):
            if len(path_nodes) >= 2 and isinstance(path_nodes[-1], list):
                parent = path_nodes[-2]
                sels = getattr(parent, "selectors", None)
                if sels and any(s is node for s in sels):
                    return parent, (sels[0] is node)
            return None, False

        for path_nodes, ref in m.filter(javalang.tree.MemberReference):
            owner, is_first = _selector_owner(path_nodes, ref)
            if owner is not None:
                if isinstance(owner, javalang.tree.This) and is_first and ref.member in info.fields:
                    mi.used_fields.add(ref.member)
                continue
            q, is_this = _extract_root_qualifier(getattr(ref, "qualifier", None))
            if not q:
                if ref.member in info.fields and (is_this or ref.member not in local_names):
                    mi.used_fields.add(ref.member)
            else:
                if q in info.fields and (is_this or q not in local_names):
                    mi.used_fields.add(q)
                elif q[0].isupper():
                    info.referenced_types.add(q)

        for path_nodes, inv in m.filter(javalang.tree.MethodInvocation):
            owner, is_first = _selector_owner(path_nodes, inv)
            if owner is not None:
                if isinstance(owner, javalang.tree.This) and is_first:
                    mi.called_methods.add(inv.member)
                continue
            q, is_this = _extract_root_qualifier(getattr(inv, "qualifier", None))
            if not q:
                mi.called_methods.add(inv.member)
            else:
                if q in info.fields and (is_this or q not in local_names):
                    mi.used_fields.add(q)
                elif q[0].isupper():
                    info.referenced_types.add(q)
        info.methods.append(mi)
    return info


# Find the closing line of a method by matching braces while ignoring strings and comments
def _find_end(lines, start, expect_body: bool = True) -> int:
    depth, seen = 0, False
    in_block_comment = False
    paren_depth = 0
    for i in range(start, len(lines)):
        line = lines[i]
        j, n = 0, len(line)
        in_str = None
        while j < n:
            if in_block_comment:
                if line[j:j + 2] == "*/":
                    in_block_comment = False
                    j += 2
                else:
                    j += 1
                continue
            ch = line[j]
            if in_str:
                if ch == "\\":
                    j += 2
                    continue
                if ch == in_str:
                    in_str = None
                j += 1
                continue
            if line[j:j + 2] == "//":
                break
            if line[j:j + 2] == "/*":
                in_block_comment = True
                j += 2
                continue
            if ch in ('"', "'"):
                in_str = ch
                j += 1
                continue
            if ch == "(":
                paren_depth += 1
            elif ch == ")":
                paren_depth = max(0, paren_depth - 1)
            elif ch == ";" and paren_depth == 0 and not seen:
                return i + 1
            elif ch == "{" and paren_depth == 0:
                if not expect_body:
                    return i + 1
                depth += 1
                seen = True
            elif ch == "}" and paren_depth == 0:
                depth -= 1
            j += 1
        if seen and depth <= 0:
            return i + 1
    return min(start + 1, len(lines))

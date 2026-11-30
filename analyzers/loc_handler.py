import os
import re
from analyzers.base import MetricHandler
from analyzers.java_model import EXCLUDED_DIRS, _is_test_path

_COMMENT_OR_STRING = re.compile(
    r'"(?:\\.|[^"\\])*"'
    r"|'(?:\\.|[^'\\])*'"
    r"|/\*.*?\*/"
    r"|//[^\n]*",
    re.DOTALL,
)


def strip_java_comments(code: str) -> str:
    """Strip comments without touching // or /* inside string literals."""
    def _repl(m):
        s = m.group(0)
        if s[0] in ('"', "'"):
            return s
        return "\n" * s.count("\n")

    return _COMMENT_OR_STRING.sub(_repl, code)


# Count only non-empty source lines excluding comments
def count_sloc(code: str) -> int:
    code = strip_java_comments(code)
    return sum(1 for l in code.splitlines() if l.strip())


# Compute SLOC separately for production code and tests
class LinesOfCodeMetricHandler(MetricHandler):
    def process(self, context: dict):
        prod_loc = test_loc = prod_files = test_files = 0
        root_dir = context["current_dir"]
        if os.path.isdir(root_dir):
            for root, dirs, files in os.walk(root_dir):
                dirs[:] = [d for d in dirs if d not in EXCLUDED_DIRS]
                for f in files:
                    if not f.endswith(".java"):
                        continue
                    path = os.path.join(root, f)
                    with open(path, encoding="utf-8", errors="ignore") as fo:
                        n = count_sloc(fo.read())
                    if _is_test_path(path):
                        test_loc += n
                        test_files += 1
                    else:
                        prod_loc += n
                        prod_files += 1

        m = context["metrics"]
        m["total_loc"] = prod_loc
        m["test_loc"] = test_loc
        m["java_files_count"] = prod_files
        m["avg_loc_per_file"] = round(prod_loc / prod_files, 2) if prod_files else 0
        m["test_to_code_ratio"] = round(test_loc / prod_loc, 3) if prod_loc else 0
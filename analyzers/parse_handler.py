from analyzers.base import MetricHandler
from analyzers.java_model import parse_project

# Parse the project once; downstream analyzers reuse context['classes']
class ParseHandler(MetricHandler):
    def process(self, context: dict):
        errors = []
        classes = parse_project(context["current_dir"], errors)
        context["classes"] = classes
        context["prod_classes"] = [c for c in classes if not c.is_test]
        context["parse_errors"] = errors
        m = context["metrics"]
        m["classes_count"] = len(context["prod_classes"])
        m["ast_parse_errors_count"] = len(errors)

import json
import os
import re
from analyzers.base import MetricHandler
from core.docker_runner import DockerTestRunner

DOCKER_MARKER = "--- DOCKER TEST EXECUTION OUTPUT ---"
_ASSERT_RE = re.compile(r"\b(?:assert\w*|verify|fail)\s*\(|\.andExpect\s*\(")
_SUREFIRE_RE = re.compile(
    r"Tests run:\s*(\d+),\s*Failures:\s*(\d+),\s*Errors:\s*(\d+)(?:,\s*Skipped:\s*(\d+))?"
)

def _read(path: str) -> str:
    with open(path, "r", encoding="utf-8", errors="ignore") as f:
        return f.read()

# Read build log from build.log or execution.log; if neither exists, run tests in Docker
def _load_build_output(current_dir: str):
    """Return (exit_code, log). Lookup order: build.log -> execution.log -> Docker."""
    build_log = os.path.join(current_dir, "build.log")
    if os.path.exists(build_log):
        log = _read(build_log)
        return (0 if "BUILD SUCCESS" in log else 1), log

    exec_log = os.path.join(current_dir, "execution.log")
    if os.path.exists(exec_log):
        text = _read(exec_log)
        if DOCKER_MARKER in text:
            log = text.split(DOCKER_MARKER, 1)[1]   # Maven output only, without prompt or model response
            return (0 if "BUILD SUCCESS" in log else 1), log

    exit_code, log = DockerTestRunner.run_tests_in_container(current_dir)
    with open(build_log, "w", encoding="utf-8") as f:
        f.write(log)
    return exit_code, log

class TestRegressionMetricHandler(MetricHandler):
    @staticmethod
    def _fill(m, compiled, success, total, passed, rate, status):
        m["compilation_success"] = compiled
        m["build_success"] = success
        m["total_tests"] = total
        m["tests_passed"] = passed
        m["test_pass_rate_pct"] = rate
        m["build_status"] = status

    # Copy process statistics (tokens, latency, repair attempts) into metrics
    @staticmethod
    def _copy_process_meta(m, meta):
        hist = meta.get("repair_history", [])
        m["mode"] = meta.get("mode")
        m["feedback_mode"] = meta.get("feedback_mode", "none")
        m["prompt_tokens"] = meta.get("prompt_tokens")
        m["completion_tokens"] = meta.get("completion_tokens")
        m["latency_s"] = meta.get("latency_s")
        m["response_truncated"] = meta.get("response_truncated", False)
        m["parse_error"] = bool(meta.get("parse_error"))
        m["llm_retries"] = meta.get("llm_retries", 0)
        m["repair_attempts"] = meta.get("repair_attempts", 0)
        m["repair_exhausted"] = meta.get("repair_exhausted", False)
        m["built_first_try"] = meta.get("built_first_try")

        m["repair_prompt_tokens"] = sum(h.get("prompt_tokens") or 0 for h in hist)
        m["repair_completion_tokens"] = sum(h.get("completion_tokens") or 0 for h in hist)
        m["repair_latency_s"] = round(sum(h.get("latency_s") or 0 for h in hist), 1)

    # Count test methods, disabled tests, and average assertions per test
    @staticmethod
    def _count_test_signals(m, classes):
        tests = disabled = asserts = 0
        for c in classes:
            if not c.is_test:
                continue
            class_anns = getattr(c, "annotations", set()) or set()
            class_disabled = bool(class_anns & {"Disabled", "Ignore"})
            for meth in c.methods:
                anns = {a.name for a in (getattr(meth.node, "annotations", None) or [])}
                if anns & {"Test", "ParameterizedTest", "RepeatedTest"}:
                    tests += 1
                    asserts += len(_ASSERT_RE.findall(meth.source))
                    if class_disabled or (anns & {"Disabled", "Ignore"}):
                        disabled += 1
        m["test_methods_count"] = tests
        m["disabled_tests"] = disabled
        m["assertions_per_test"] = round(asserts / tests, 2) if tests else 0.0

    def process(self, context: dict):
        current_dir = context["current_dir"]
        m = context["metrics"]

        meta = {}
        meta_path = os.path.join(current_dir, "meta.json")
        if os.path.exists(meta_path):
            with open(meta_path, encoding="utf-8") as f:
                meta = json.load(f)
        self._copy_process_meta(m, meta)
        self._count_test_signals(m, context.get("classes", []))

        hint = meta.get("build_status_hint")
        if hint in ("PARSE_ERROR", "TRUNCATED"):
            # Tests were not executed on these iterations ([SKIPPED]), so test_pass_rate_pct = None
            self._fill(m, False, False, 0, 0, None, hint)
            return

        if not os.path.exists(os.path.join(current_dir, "pom.xml")):
            self._fill(m, False, False, 0, 0, 0.0, "MISSING_POM")
            return

        exit_code, log = _load_build_output(current_dir)

        if "[TIMEOUT" in log:
            self._fill(m, False, False, 0, 0, 0.0, "TIMEOUT")
            return
        if "Non-parseable POM" in log or "[FATAL]" in log or "Could not resolve dependencies" in log:
            self._fill(m, False, False, 0, 0, 0.0, "SYNTAX_OR_DEP_ERROR_IN_POM")
            return
        if "COMPILATION ERROR" in log:
            self._fill(m, False, False, 0, 0, 0.0, "COMPILATION_ERROR")
            return

        # Parse the Maven Surefire summary line to extract passed and failed test counts
        results_part = log.split("Results:")[-1] if "Results:" in log else log
        matches = list(_SUREFIRE_RE.finditer(results_part))
        if not matches:
            matches = list(_SUREFIRE_RE.finditer(log))

        if matches:
            last = matches[-1]
            total = int(last.group(1))
            failures = int(last.group(2))
            errors = int(last.group(3))
            skipped = int(last.group(4) or 0)
            passed = max(0, total - failures - errors - skipped)
            rate = round(passed / total * 100, 2) if total else 0.0
            ok = exit_code == 0 and failures == 0 and errors == 0 and passed > 0
            self._fill(m, True, ok, total, passed, rate, "SUCCESS" if ok else "TESTS_FAILED")
        else:
            compiled = exit_code == 0 and "BUILD SUCCESS" in log
            self._fill(m, compiled, False, 0, 0, 0.0,
                       "NO_TESTS_EXECUTED" if compiled else "BUILD_FAILURE")

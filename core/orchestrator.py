import os
import json
import re
import shutil
import time
from datetime import datetime
from core.llm_client import query_llm, DEFAULT_TEMPERATURE, EmptyResponseError
from core.prompt_builder import (
    get_system_prompt, build_initial_prompt, build_evolution_prompt,
    build_repair_prompt, REPAIR_RULES,
)
from core.docker_runner import DockerTestRunner

# Internal metadata/build files and directories that must not be copied to the next iteration
COPY_IGNORE = shutil.ignore_patterns(
    "target", ".git", ".idea", ".mvn",
    "metrics.json", "meta.json", "build.log", "execution*.log",
)

class ParseError(Exception):
    pass

# Ensure the model cannot write files outside the iteration directory
def _safe_join(base: str, rel: str) -> str:
    base_abs = os.path.abspath(base)
    full = os.path.abspath(os.path.join(base_abs, rel))
    if not full.startswith(base_abs + os.sep):
        raise ParseError(f"Небезпечний шлях від моделі: {rel}")
    return full

def _safe_replace(src: str, dst: str, attempts: int = 5, delay: float = 1.0):
    """On Windows os.replace raises PermissionError while antivirus/editor/Docker
    holds a handle to the directory. Retry with increasing backoff."""
    for i in range(attempts):
        try:
            os.replace(src, dst)
            return
        except PermissionError:
            if i == attempts - 1:
                raise
            time.sleep(delay * (i + 1))

class EvolutionOrchestrator:
    def __init__(self, experiment_dir: str):
        self.experiment_dir = experiment_dir
        os.makedirs(experiment_dir, exist_ok=True)

    # ---------- logs ----------
    def _write_execution_log(self, directory, step, model, mode, prompt, raw, suffix=""):
        path = os.path.join(directory, f"execution{suffix}.log")
        with open(path, "w", encoding="utf-8") as f:
            f.write(f"=== EXECUTION LOG: {step}{suffix} ===\n")
            f.write(f"Timestamp: {datetime.now().isoformat()}\nModel: {model}\nMode: {mode}\n\n")
            f.write("--- SENT PROMPT ---\n" + prompt)
            f.write("\n\n--- RAW MODEL RESPONSE ---\n" + raw)

    def _write_build_log(self, directory, output):
        with open(os.path.join(directory, "build.log"), "w", encoding="utf-8") as f:
            f.write(output)

    # ---------- response parsing ----------
    @staticmethod
    def _parse_json(raw: str) -> dict:
        if not raw or not isinstance(raw, str):
            raise ParseError("Порожня або некоректна відповідь моделі")
        cleaned = raw.strip()

        m = re.search(r"```(?:json)?\s*(\{.*\})\s*```", cleaned, re.DOTALL)
        if m:
            cleaned = m.group(1)

        first, last = cleaned.find("{"), cleaned.rfind("}")
        if first == -1 or last == -1:
            raise ParseError("У відповіді немає JSON-об'єкта")
        cleaned = cleaned[first:last + 1]

        try:
            data = json.loads(cleaned, strict=False)
        except json.JSONDecodeError as e:
            raise ParseError(f"Невалідний JSON: {e}")

        if not isinstance(data, dict) or not isinstance(data.get("files"), list):
            raise ParseError("У JSON немає масиву 'files'")
        return data

    # Write files from the response to disk and remove any marked in 'deleted'
    def _apply_response(self, raw: str, target_dir: str, mode: str, initial: bool) -> dict:
        data = self._parse_json(raw)
        files = data["files"]
        if not files and not data.get("deleted"):
            raise ParseError("Модель не повернула жодного файлу")

        written, deleted = [], []
        for item in files:
            if "path" not in item or "content" not in item:
                raise ParseError(f"Некоректний елемент files: {list(item)}")
            p = _safe_join(target_dir, item["path"])
            os.makedirs(os.path.dirname(p), exist_ok=True)
            content = item["content"].replace("\r\n", "\n")
            with open(p, "w", encoding="utf-8") as f:
                f.write(content)
            written.append(item["path"])

        if mode == "patch" and not initial:
            for rel in data.get("deleted", []) or []:
                p = _safe_join(target_dir, rel)
                if os.path.isfile(p):
                    os.remove(p)
                    deleted.append(rel)

        return {"written": written, "deleted": deleted}

    # ---------- repair ----------
    _SUREFIRE_RE = re.compile(
        r"Tests run:\s*(\d+),\s*Failures:\s*(\d+),\s*Errors:\s*(\d+)(?:,\s*Skipped:\s*(\d+))?"
    )

    # A build succeeds only if Maven exits 0 and at least one test passes with zero failures
    @classmethod
    def _build_succeeded(cls, exit_code: int, log: str) -> bool:
        if exit_code != 0 or "BUILD SUCCESS" not in log:
            return False
        results_part = log.split("Results:")[-1] if "Results:" in log else log
        matches = list(cls._SUREFIRE_RE.finditer(results_part))
        if not matches:
            matches = list(cls._SUREFIRE_RE.finditer(log))
        if not matches:
            return False
        last = matches[-1]
        total = int(last.group(1))
        failures = int(last.group(2))
        errors = int(last.group(3))
        skipped = int(last.group(4) or 0)
        passed = max(0, total - failures - errors - skipped)
        return failures == 0 and errors == 0 and passed > 0

    # Auto-repair loop: feed build errors back to the model until tests pass or attempts run out
    def _repair_loop(self, workdir, step, model, temperature, max_repairs,
                     first_exit, first_log):
        exit_code, log = first_exit, first_log
        info = {
            "attempts": 0,
            "exhausted": False,
            "aborted": False,
            "history": [],
            "initial_status_ok": self._build_succeeded(first_exit, first_log),
        }

        while not self._build_succeeded(exit_code, log) and info["attempts"] < max_repairs:
            info["attempts"] += 1
            n = info["attempts"]
            prompt = build_repair_prompt(workdir, log)
            try:
                llm = query_llm(model, REPAIR_RULES, prompt, temperature=temperature)
                self._write_execution_log(workdir, step, model, "repair", prompt,
                                          llm["content"], suffix=f"_repair{n}")
                if llm["truncated"]:
                    info["history"].append({"attempt": n, "error": "TRUNCATED"})
                    continue
                applied = self._apply_response(llm["content"], workdir, "patch", initial=False)
                info["history"].append({
                    "attempt": n,
                    "files_written": applied["written"],
                    "files_deleted": applied["deleted"],
                    "prompt_tokens": llm["prompt_tokens"],
                    "completion_tokens": llm["completion_tokens"],
                    "latency_s": llm["latency_s"],
                })
            except (ParseError, EmptyResponseError) as e:
                info["history"].append({"attempt": n, "error": str(e)})
                continue
            except Exception as e:
                info["history"].append({"attempt": n, "error": f"{type(e).__name__}: {e}"})
                info["aborted"] = True
                break

            exit_code, log = DockerTestRunner.run_tests_in_container(workdir)

        info["exhausted"] = not self._build_succeeded(exit_code, log)
        return exit_code, log, info

    # ---------- steps ----------
    def run_step_0(self, spec_path: str, model: str, mode: str = "full",
                   temperature: float = DEFAULT_TEMPERATURE,
                   feedback_mode: str = "repair", max_repairs: int = 5):
        target = os.path.join(self.experiment_dir, "iteration_00")
        prompt = build_initial_prompt(spec_path)
        self._run(target, "iteration_00", "Initial Generation", model, mode,
                  get_system_prompt(mode, initial=True), prompt, temperature,
                  initial=True, prev_dir=None,
                  feedback_mode=feedback_mode, max_repairs=max_repairs)

    def run_evolution_step(self, prev_step_dir: str, target_step_name: str, feature: str,
                           description: str, model: str, mode: str = "full",
                           temperature: float = DEFAULT_TEMPERATURE,
                           feedback_mode: str = "repair", max_repairs: int = 5):
        target = os.path.join(self.experiment_dir, target_step_name)
        prompt = build_evolution_prompt(prev_step_dir, feature, description, mode)
        self._run(target, target_step_name, feature, model, mode,
                  get_system_prompt(mode), prompt, temperature,
                  initial=False, prev_dir=prev_step_dir,
                  feedback_mode=feedback_mode, max_repairs=max_repairs)

    # Work in a temporary .tmp directory and rename it at the end to avoid leaving broken iterations
    def _run(self, target, step, feature, model, mode, system_prompt, prompt,
             temperature, initial, prev_dir, feedback_mode="repair", max_repairs=5):
        tmp = target + ".tmp"
        shutil.rmtree(tmp, ignore_errors=True)
        shutil.rmtree(target, ignore_errors=True)

        try:
            if mode == "patch" and not initial and prev_dir:
                shutil.copytree(prev_dir, tmp, ignore=COPY_IGNORE)
            else:
                os.makedirs(tmp, exist_ok=True)

            llm = query_llm(model, system_prompt, prompt, temperature=temperature)
            raw = llm["content"]
            self._write_execution_log(tmp, step, model, mode, prompt, raw)

            parse_error, applied = None, {"written": [], "deleted": []}
            if not llm["truncated"]:
                try:
                    applied = self._apply_response(raw, tmp, mode, initial)
                except ParseError as e:
                    parse_error = str(e)

            build_status_hint = None
            repair_info = {"attempts": 0, "exhausted": False, "aborted": False,
                           "history": [], "initial_status_ok": None}

            if parse_error or llm["truncated"]:
                build_status_hint = "TRUNCATED" if llm["truncated"] else "PARSE_ERROR"
                # If truncation or JSON failure occurred in full mode, copy files from the previous iteration
                # and record the build failure in meta.json
                if mode == "full" and not initial and prev_dir and not applied["written"]:
                    shutil.copytree(prev_dir, tmp, ignore=COPY_IGNORE, dirs_exist_ok=True)
                self._write_build_log(
                    tmp, f"[SKIPPED] {build_status_hint}: {parse_error or 'finish_reason=length'}")
            else:
                exit_code, build_out = DockerTestRunner.run_tests_in_container(tmp)
                if feedback_mode == "repair":
                    exit_code, build_out, repair_info = self._repair_loop(
                        tmp, step, model, temperature, max_repairs, exit_code, build_out)
                else:
                    repair_info["initial_status_ok"] = self._build_succeeded(exit_code, build_out)
                self._write_build_log(tmp, build_out)

            self._save_meta(tmp, step, model, feature, mode, llm, applied,
                            parse_error, build_status_hint, feedback_mode, repair_info)

        except BaseException:
            shutil.rmtree(tmp, ignore_errors=True)
            raise

        _safe_replace(tmp, target)

    # Write meta.json last — it serves as the completion marker for the step
    def _save_meta(self, directory, step, model, feature, mode, llm, applied,
                   parse_error, build_status_hint, feedback_mode, repair_info):
        meta = {
            "step": step, "model": model, "feature": feature, "mode": mode,
            "feedback_mode": feedback_mode,
            "temperature": llm["temperature"],
            "prompt_tokens": llm["prompt_tokens"],
            "completion_tokens": llm["completion_tokens"],
            "latency_s": llm["latency_s"],
            "finish_reason": llm["finish_reason"],
            "response_truncated": llm["truncated"],
            "parse_error": parse_error,
            "build_status_hint": build_status_hint,
            "files_written": applied["written"],
            "files_deleted": applied["deleted"],
            "llm_retries": llm.get("retries", 0),
            "repair_attempts": repair_info["attempts"],
            "repair_exhausted": repair_info["exhausted"],
            "repair_aborted": repair_info["aborted"],
            "built_first_try": repair_info["initial_status_ok"],
            "repair_history": repair_info["history"],
            "timestamp": datetime.now().isoformat(),
        }
        with open(os.path.join(directory, "meta.json"), "w", encoding="utf-8") as f:
            json.dump(meta, f, indent=2, ensure_ascii=False)
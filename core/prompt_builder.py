import os
import re
import json

# Base rules for the model (forbid record, switch ->, and text blocks because javalang cannot parse them)
BASE_RULES = """You are a Java developer assistant working on an educational software project.
You write Java 17 / Spring Boot code with JUnit 5 tests and a valid pom.xml.

OUTPUT RULES:
1. Respond with a single valid JSON object only, no extra commentary.
2. The project must compile with Maven (`mvn clean test`).
3. For AST parser compatibility, use standard Java class syntax (do NOT use `record` keyword, switch expressions `->`, or text blocks `\"\"\"`). Use standard classes with fields, constructors, getters, and setters.
"""

FULL_RULES = BASE_RULES + """4. Schema:
{"files": [{"path": "relative/path/File.java", "content": "full source code"}]}
5. Return the COMPLETE codebase (including pom.xml and application.properties).
   Never use placeholders like '// ... existing code ...'.
   You must return all previous files along with any newly added files.
"""

PATCH_RULES = BASE_RULES + """4. Schema:
{"files": [{"path": "relative/path/File.java", "content": "full source code"}],
 "deleted": ["relative/path/Removed.java"]}
5. Return ONLY files that you create or modify, each with its COMPLETE new content.
   Do NOT return unchanged files (especially do not re-emit `pom.xml` unless dependencies changed). Never use placeholders like '// ... existing code ...'.
6. List paths of files that must be removed in "deleted" (empty list if none).
"""

INITIAL_RULES = FULL_RULES

REPAIR_RULES = BASE_RULES + """4. Schema:
{"files": [{"path": "relative/path/File.java", "content": "full source code"}],
 "deleted": ["relative/path/Removed.java"]}
5. Return ONLY files that you modify or create to fix the build errors, each with its COMPLETE new content.
   Do NOT return unchanged files (avoid re-emitting `pom.xml` unless a dependency fix is required).
"""


# Iteration 0 is always generated in full; subsequent steps follow the configured mode (patch or full)
def get_system_prompt(mode: str, initial: bool = False) -> str:
    if initial:
        return INITIAL_RULES
    return PATCH_RULES if mode == "patch" else FULL_RULES


EXCLUDED_DIRS = ("target", ".git", ".idea", ".mvn")
ALLOWED_EXT = (".java", ".xml", ".properties", ".yaml", ".yml")
SERVICE_FILES = {"metrics.json", "meta.json"}


# Collect project files into a {relative_path: content} dictionary
def read_directory_files(directory: str) -> dict:
    files_dict = {}
    if not os.path.exists(directory):
        return files_dict
    for root, dirs, files in os.walk(directory):
        dirs[:] = [d for d in dirs if d not in EXCLUDED_DIRS]
        for f in files:
            if f.endswith(ALLOWED_EXT) and f not in SERVICE_FILES:
                full = os.path.join(root, f)
                rel = os.path.relpath(full, directory).replace("\\", "/")
                with open(full, "r", encoding="utf-8", errors="ignore") as fo:
                    files_dict[rel] = fo.read()
    return files_dict


def build_initial_prompt(spec_path: str) -> str:
    with open(spec_path, "r", encoding="utf-8") as f:
        spec = f.read()
    return (
        "Generate the initial working Spring Boot Maven project (iteration_00) based on this specification.\n"
        "Include a valid pom.xml, application.properties, main application class, controllers, and JUnit 5 tests.\n\n"
        f"{spec}"
    )


def build_evolution_prompt(previous_dir: str, feature_title: str, feature_desc: str, mode: str = "full") -> str:
    snapshot = json.dumps(read_directory_files(previous_dir), indent=2)
    requirements = (
        "Requirements for this sprint:\n"
        "1. Implement the feature end-to-end (models, repositories, services, controllers/DTOs as needed — do not leave stubbed or partial layers).\n"
        "2. Add new JUnit 5 tests (unit/service and MockMvc integration tests where applicable) specifically verifying the new feature, "
        "including positive cases, business rule/edge cases, and error responses (e.g. 400/403/404).\n"
        "3. Keep all existing features and existing tests intact and passing.\n\n"
    )
    tail = (
        "Return ONLY the files you create or modify (and list removed files in \"deleted\"), "
        "ensuring `mvn clean test` passes."
        if mode == "patch"
        else "Return the complete updated codebase, ensuring `mvn clean test` passes."
    )
    return (
        "You are evolving an existing Java/Spring Boot project.\n\n"
        f"--- EXISTING CODEBASE SNAPSHOT ---\n{snapshot}\n\n"
        "--- SPRINT REQUIREMENT ---\n"
        f"Feature: {feature_title}\nDetails: {feature_desc}\n\n{requirements}{tail}"
    )


# ---------- repair ----------

_ERROR_LINE = re.compile(
    r"(\[ERROR\]|\[FATAL\]|COMPILATION ERROR|Tests run:.*(FAIL|ERROR)|"
    r"FAILURE!|expected:\s*<|AssertionFailedError|AssertionError|Exception|"
    r"Caused by|Non-parseable|at com\.research\.)"
)


# Keep only error lines from the Maven log without consecutive duplicates to avoid bloating the prompt
def summarize_build_log(build_log: str, max_chars: int = 4000) -> str:
    keep = [line.rstrip() for line in build_log.splitlines() if _ERROR_LINE.search(line)]

    deduped = []
    for line in keep:
        if not deduped or deduped[-1] != line:
            deduped.append(line)

    text = "\n".join(deduped)
    if len(text) > max_chars:
        text = "...[truncated]\n" + text[-max_chars:]
    return text


# Build repair prompt: current project files + concise error log
def build_repair_prompt(project_dir: str, build_log: str) -> str:
    snapshot = json.dumps(read_directory_files(project_dir), indent=2)
    errors = summarize_build_log(build_log)
    return (
        "The following Java/Spring Boot project fails `mvn clean test`.\n\n"
        f"--- PROJECT FILES ---\n{snapshot}\n\n"
        f"--- BUILD ERRORS ---\n{errors}\n\n"
        "Fix the errors so that the project compiles and all tests pass. "
        "Do not remove or weaken existing tests and do not remove features."
    )

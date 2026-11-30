import subprocess, os

class DockerTestRunner:
    IMAGE_NAME = "java-code-evaluator"
    TIMEOUT_S = 600

    # Build the Docker image locally if it does not exist yet
    @classmethod
    def ensure_image_built(cls):
        check_cmd = ["docker", "images", "-q", cls.IMAGE_NAME]
        res = subprocess.run(check_cmd, capture_output=True, text=True)
        if not res.stdout.strip():
            print("[Docker] Image not found. Building java-code-evaluator...")
            subprocess.run(["docker", "build", "-t", cls.IMAGE_NAME, "-f", "Dockerfile.evaluator", "."], check=True)

    # Run mvn clean test in an isolated container with memory and CPU limits
    @classmethod
    def run_tests_in_container(cls, code_dir: str) -> tuple[int, str]:
        cls.ensure_image_built()
        abs_dir = os.path.abspath(code_dir)
        cmd = [
            "docker", "run", "--rm",
            "--memory", "2g", "--cpus", "2",
            "-v", f"{abs_dir}:/workspace",
            "-v", "m2cache:/root/.m2",  # shared Maven cache to avoid re-downloading dependencies on every run
            cls.IMAGE_NAME, "mvn", "clean", "test", "-B",
        ]
        try:
            proc = subprocess.run(cmd, capture_output=True, text=True, timeout=cls.TIMEOUT_S)
            return proc.returncode, f"STDOUT:\n{proc.stdout}\n\nSTDERR:\n{proc.stderr}"
        except subprocess.TimeoutExpired as e:
            out = (e.stdout or b"").decode(errors="ignore") if isinstance(e.stdout, bytes) else (e.stdout or "")
            # 124 is the standard exit code for timeout
            return 124, f"{out}\n[TIMEOUT after {cls.TIMEOUT_S}s]"
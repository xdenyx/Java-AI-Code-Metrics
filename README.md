# Java AI Code Metrics

Benchmarking and longitudinal quality/degradation analysis of LLM-generated Java (Spring Boot) code across 23 iterative feature-evolution steps (`iteration_00` – `iteration_22`).

## Overview

This project evaluates how different LLMs evolve a Spring Boot REST API (*Task & Project Tracker*) over 23 sequential iterations (initial generation + 22 incremental feature requests) with automated Maven build/test execution in Docker and static/semantic/evolutionary code quality analysis.

### Key Components

- `core/` — Evolution orchestrator, LLM client, prompt builder, and Dockerized Maven evaluator
- `analyzers/` — AST/structural, dependency, semantic cohesion, test regression, evolution stability, and composite degradation index analyzers
- `config/` — Base project specification (`specification.md`) and 22-step evolution plan (`evolution.yaml`)
- `app.py` — Interactive Streamlit dashboard for running experiments and exploring metrics
- `results/` — Exported CSV tables of all metrics across all runs and iterations
- `experiments/` — Per-model experiment outputs (generated Java sources, `pom.xml`, `metrics.json`, `summary_metrics.json`, `run_config.json`)

## Results Summary (23 Iterations)

Full data available in CSV format:
- [`results/runs_summary.csv`](results/runs_summary.csv) — Side-by-side summary of all runs
- [`results/all_iterations_metrics.csv`](results/all_iterations_metrics.csv) — All 115 iterations (5 models × 23 steps, 87 metrics)
- [`results/by_run/`](results/by_run/) — Individual per-model CSV files

| Run | Model | Builds Passed | Final LOC | Test LOC | Classes | Tests | Pass Rate | Maintainability | Final Degradation | Mean Degradation | Repair Attempts |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `run_claude_sonnet_55` | `claude-sonnet-5.5` | 23 / 23 | 10,824 | 8,069 | 194 | 472 | 100.0% | 65.41 | 9.1 | 6.5 | 3 |
| `run_deepseek_v41_flash` | `deepseek-v4.1-flash-1017` | 22 / 23 | 10,344 | 9,411 | 161 | 609 | 100.0% | 64.73 | 9.5 | 8.0 | 5 |
| `run_gemini3.8-flash` | `gemini-3.8-flash` | 21 / 23 | 15,132 | 7,659 | 167 | 376 | 100.0% | 60.41 | 13.3 | 7.9 | 7 |
| `run_gemini_4_hydrogen` | `gemini-4-hydrogen` | 22 / 23 | 20,276 | 9,288 | 215 | 218 | 100.0% | 60.47 | 16.3 | 11.0 | 14 |
| `run_gemini-3.5-flash-lite` | `gemini-3.5-flash-lite` | 18 / 23 | 7,509 | 3,035 | 120 | 104 | 85.58% | 58.67 | 28.5 | 12.4 | 39 |

## Quick Start

```bash
pip install -r requirements.txt
cp .env.example .env
# Fill in API keys in .env
streamlit run app.py
```

To build the Docker evaluator image for running Maven builds/tests:

```bash
docker build -f Dockerfile.evaluator -t java-evaluator .
```

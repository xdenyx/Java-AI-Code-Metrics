import os

import itertools
import json
import pandas as pd
import plotly.express as px
import plotly.graph_objects as go
import streamlit as st
import yaml
import shutil

from analyzers.runner import run_metrics_pipeline, _iter_num
from core.orchestrator import EvolutionOrchestrator

# Cache loaded data; mtime ensures cache invalidation when the file updates
@st.cache_data(show_spinner=False)
def load_summary(path: str, mtime: float) -> pd.DataFrame:
    with open(path, "r", encoding="utf-8") as f:
        return pd.DataFrame(json.load(f))

# Load metrics for a single run and add step index for the X-axis
def load_run(run_name: str) -> pd.DataFrame | None:
    p = os.path.join(EXPERIMENTS_DIR, run_name, "summary_metrics.json")
    if not os.path.exists(p):
        return None
    df = load_summary(p, os.path.getmtime(p))
    if df.empty or "iteration" not in df.columns:
        return None
    df = df.copy()
    df["run"] = run_name
    if "iteration" in df.columns:
        df["step"] = df["iteration"].map(_iter_num)
    else:
        df["step"] = range(len(df))
    return df

# Counter for unique Streamlit chart widget keys
_chart_counter = itertools.count()

# Plot a line chart for a single metric
def metric_chart(df, metric, title, help_text=""):
    if metric not in df.columns:
        return
    fig = px.line(
        df,
        x="step",
        y=metric,
        color="run",
        markers=True,
        hover_data=["iteration", "model", "feature"],
        title=title,
    )

    # Add dashed bridge segments across gaps (TRUNCATED / PARSE_ERROR)
    if df[metric].isna().any():
        trace_colors = {t.name: t.line.color for t in fig.data}

        for run_name, sub in df.groupby("run", sort=False):
            sub = sub.sort_values("step").reset_index(drop=True)
            vals = sub[metric]
            if not vals.isna().any():
                continue
            color = trace_colors.get(run_name, "#888888")
            steps = sub["step"].tolist()
            n = len(sub)

            i = 0
            while i < n:
                if pd.isna(vals.iloc[i]):
                    start = i
                    while i < n and pd.isna(vals.iloc[i]):
                        i += 1
                    prev_idx = start - 1 if start > 0 else None
                    next_idx = i if i < n else None

                    if prev_idx is not None and next_idx is not None:
                        fig.add_trace(go.Scatter(
                            x=[steps[prev_idx], steps[next_idx]],
                            y=[vals.iloc[prev_idx], vals.iloc[next_idx]],
                            mode="lines",
                            line=dict(color=color, width=1.5, dash="dot"),
                            opacity=0.6,
                            showlegend=False,
                            hoverinfo="skip",
                        ))
                else:
                    i += 1

    fig.update_layout(
        height=320,
        margin=dict(l=10, r=10, t=40, b=10),
        xaxis_title="Ітерація",
    )
    st.plotly_chart(
        fig, width="stretch", key=f"mc_{metric}_{next(_chart_counter)}"
    )
    if help_text:
        st.caption(help_text)

st.set_page_config(page_title="AI Degradation Platform", layout="wide")
st.title("Дослідження еволюції та деградації Java-коду ШІ")

EXPERIMENTS_DIR = "experiments"
CONFIG_DIR = "config"
os.makedirs(EXPERIMENTS_DIR, exist_ok=True)

MODEL_OPTIONS = {

    "Gemini 3.8 Flash (OpenRouter)": "openrouter/google/gemini-3.8-flash",
    "Claude Sonnet 5.5 (OpenRouter)": "openrouter/anthropic/claude-sonnet-5.5",
    "GPT-6.2 Sol (OpenRouter)": "openrouter/openai/gpt-6.2-sol",
    "Gemini 4 Hydrogen (OpenRouter)": "openrouter/google/gemini-4-hydrogen",
    "DeepSeek-v4.1-flash-1017 (OpenRouter)": "openrouter/deepseek/deepseek-v4.1-flash-1017",

    "Gemini 4 Hydrogen (Google Cloud / Vertex AI)": "vertex_ai/gemini-4-hydrogen",
    "Gemini 3.8 Flash (Google Cloud / Vertex AI)": "vertex_ai/gemini-3.8-flash",
    "Gemini 3.8 Flash (Google Studio)": "gemini/gemini-3.8-flash",
    "Gemini 3.6 flash (Google Studio)": "gemini/gemini-3.6-flash",
    
    "Gemini 3.5 Flash Lite": "gemini/gemini-3.5-flash-lite",
    "Gemini 3.1 Flash Lite": "gemini/gemini-3.1-flash-lite",
    "Gemini 2.5 Flash Lite": "gemini/gemini-2.5-flash-lite",
}

tabs = st.tabs(["Покрокова еволюція", "Аналіз та графіки"])

evol_file = os.path.join(CONFIG_DIR, "evolution.yaml")
spec_file = os.path.join(CONFIG_DIR, "specification.md")
with open(evol_file, "r", encoding="utf-8") as f:
    scenario = yaml.safe_load(f)

# --- TAB 1: Step-by-step generation ---
with tabs[0]:
    st.subheader("Керування експериментом")

    exp_name = st.text_input(
        "Назва папки запуску:", value="", placeholder="Наприклад: run_chain_01"
    ).strip()

    if not exp_name:
        st.info("Введіть назву папки запуску, щоб створити новий або продовжити існуючий експеримент.")
    else:
        target_exp_path = os.path.join(EXPERIMENTS_DIR, exp_name)

        # A step is considered complete only if meta.json exists (written last)
        existing_dirs = sorted([
            d for d in os.listdir(target_exp_path)
            if d.startswith("iteration_")
            and not d.endswith(".tmp")
            and os.path.isdir(os.path.join(target_exp_path, d))
            and os.path.exists(os.path.join(target_exp_path, d, "meta.json"))
        ], key=_iter_num) if os.path.isdir(target_exp_path) else []

        st.info(
            f"Виконані та збережені ітерації: **{', '.join(existing_dirs) if existing_dirs else 'Поки немає'}**"
        )

        # --- Run parameters are locked once per series ---
        run_cfg_path = os.path.join(target_exp_path, "run_config.json")
        run_cfg = None
        if os.path.exists(run_cfg_path):
            with open(run_cfg_path, "r", encoding="utf-8") as f:
                run_cfg = json.load(f)

        can_generate = False
        if run_cfg is not None:
            st.info(
                f"Параметри запуску: режим **{run_cfg['mode']}**, "
                f"зворотний зв'язок **{run_cfg['feedback_mode']}**, "
                f"макс. спроб виправлення **{run_cfg['max_repairs']}**"
            )
            can_generate = True
        elif existing_dirs:
            st.warning(
                "Це старий запуск без збережених параметрів (створений до введення repair). "
                "Генерацію в ньому продовжувати не можна, але метрики рахувати та переглядати можна."
            )
        else:
            st.warning("Параметри запуску ще не зафіксовано. Оберіть їх один раз для всієї серії.")
            cfg_rep = st.number_input("Макс. спроб виправлення збірки:", 1, 5, 5)
            st.caption("Режим еволюції: **patch**, зворотний зв'язок про помилки збірки (**repair**) увімкнено завжди.")
            if st.button("Зафіксувати параметри запуску"):
                os.makedirs(target_exp_path, exist_ok=True)
                with open(run_cfg_path, "w", encoding="utf-8") as f:
                    json.dump({"mode": "patch", "feedback_mode": "repair",
                               "max_repairs": int(cfg_rep)}, f, indent=2)
                st.rerun()

        # --- Baseline acceptance rule: iteration_00 must build ---
        def _build_ok(step_dir: str) -> bool:
            p = os.path.join(step_dir, "build.log")
            if not os.path.exists(p):
                return False
            with open(p, "r", encoding="utf-8", errors="ignore") as f:
                return EvolutionOrchestrator._build_succeeded(0, f.read())

        if can_generate and len(existing_dirs) == 1:
            base_dir = os.path.join(target_exp_path, existing_dirs[0])
            if not _build_ok(base_dir):
                can_generate = False
                st.error(
                    "Baseline (iteration_00) не збирається навіть після спроб виправлення. "
                    "Еволюція від неробочої основи не дасть осмислених результатів."
                )
                if st.button("Перегенерувати baseline"):
                    shutil.rmtree(base_dir, ignore_errors=True)
                    attempts_file = os.path.join(target_exp_path, "baseline_attempts.txt")
                    n = 2
                    if os.path.exists(attempts_file):
                        with open(attempts_file, "r") as f:
                            n = int(f.read().strip() or 1) + 1
                    with open(attempts_file, "w") as f:
                        f.write(str(n))
                    st.rerun()

        # --- Next step generation ---
        if can_generate:
            # Add iteration_00 manually since evolution.yaml lists only subsequent features
            all_steps = [{
                "id": 0,
                "step": "iteration_00",
                "feature": "Initial Baseline",
                "description": "Створення базового каркаса Spring Boot",
            }]
            all_steps.extend(scenario["iterations"])

            next_step_idx = len(existing_dirs)

            if next_step_idx < len(all_steps):
                current_task = all_steps[next_step_idx]
                st.markdown(
                    f"### Наступний крок: `{current_task['step']}` — **{current_task['feature']}**"
                )
                st.caption(current_task["description"])

                col1, col2 = st.columns([2, 1])
                with col1:
                    selected_model_label = st.selectbox(
                        f"Модель для {current_task['step']}:",
                        list(MODEL_OPTIONS.keys()),
                        key="model_select",
                    )
                    model_to_use = MODEL_OPTIONS[selected_model_label]

                with col2:
                    st.write("")
                    st.write("")
                    if st.button(f"Згенерувати {current_task['step']}", type="primary"):
                        orchestrator = EvolutionOrchestrator(target_exp_path)
                        with st.spinner(
                            f"Генерація через {model_to_use}... З виправленням збірки може тривати кілька хвилин."
                        ):
                            try:
                                if current_task["step"] == "iteration_00":
                                    orchestrator.run_step_0(
                                        spec_file, model_to_use, mode="full",
                                        feedback_mode=run_cfg["feedback_mode"],
                                        max_repairs=run_cfg["max_repairs"],
                                    )
                                else:
                                    prev_dir = os.path.join(target_exp_path, existing_dirs[-1])
                                    orchestrator.run_evolution_step(
                                        prev_dir,
                                        current_task["step"],
                                        current_task["feature"],
                                        current_task["description"],
                                        model_to_use,
                                        mode=run_cfg["mode"],
                                        feedback_mode=run_cfg["feedback_mode"],
                                        max_repairs=run_cfg["max_repairs"],
                                    )
                                st.success(f"{current_task['step']} успішно завершено!")
                                st.rerun()
                            except Exception as e:
                                if "503" in str(e) or "UNAVAILABLE" in str(e):
                                    st.warning(
                                        "Сервер моделі перевантажено (503). Повторіть за кілька хвилин "
                                        "або оберіть іншу модель."
                                    )
                                else:
                                    st.error(f"Помилка під час виконання кроку: {e}")
            else:
                st.success("Усі ітерації сценарію успішно згенеровано!")

        st.divider()
        if existing_dirs:
            if st.button("Розрахувати / Оновити метрики для поточного стану"):
                with st.spinner("Запуск ланцюжка аналізаторів..."):
                    run_metrics_pipeline(target_exp_path)
                    st.success("Метрики оновлено! Перейдіть у вкладку 'Аналіз та графіки'.")

# --- TAB 2: Analysis & charts ---
with tabs[1]:
    runs = sorted(
        d
        for d in os.listdir(EXPERIMENTS_DIR)
        if os.path.isdir(os.path.join(EXPERIMENTS_DIR, d))
    )
    if not runs:
        st.info("Немає збережених запусків.")
    else:
        selected_runs = st.multiselect(
            "Експерименти для порівняння:", runs, default=runs[:1]
        )

        if st.button("Перерахувати метрики вибраних", key="recalc_metrics_btn"):
            bar = st.progress(0.0)
            for i, r in enumerate(selected_runs):
                with st.spinner(f"Аналіз {r}..."):
                    run_metrics_pipeline(os.path.join(EXPERIMENTS_DIR, r))
                bar.progress((i + 1) / len(selected_runs))
            st.success("Готово")
            st.rerun()

        frames = [
            f for f in (load_run(r) for r in selected_runs) if f is not None
        ]
        if not frames:
            st.warning("Метрики ще не розраховані.")
        else:
            df = pd.concat(frames, ignore_index=True)
            if "ast_parse_errors_count" in df.columns:
                bad_ast = df[df["ast_parse_errors_count"].fillna(0) > 0]
                if not bad_ast.empty:
                    st.warning(
                        f"У {len(bad_ast)} ітераціях виявлено помилки AST-парсингу `javalang` "
                        f"(макс. {int(bad_ast['ast_parse_errors_count'].max())} файлів за ітерацію). "
                        "SLOC враховує всі файли, але AST-метрики пропускають нерозібрані файли."
                    )

            t_struct, t_sem, t_evo, t_qual, t_table = st.tabs(
                ["Structural", "Semantic", "Evolution", "Tests/Build", "Таблиця"]
            )
            st.markdown("## Деградація за групами")
            group_cols = [
                c
                for c in [
                    "structural_degradation",
                    "semantic_degradation",
                    "evolution_degradation",
                    "quality_degradation",
                    "process_degradation",
                ]
                if c in df
            ]
            # Melt dataframe to long format to plot all degradation groups together
            long = df.melt(
                id_vars=["run", "step", "iteration"],
                value_vars=group_cols,
                var_name="group",
                value_name="value",
            )
            fig = px.line(
                long,
                x="step",
                y="value",
                color="group",
                line_dash="run",
                markers=True,
            )
            fig.update_layout(height=340, yaxis_range=[0, 100])
            st.plotly_chart(fig, width="stretch")

            c1, c2 = st.columns(2)
            with c1:
                metric_chart(
                    df, "degradation_index", "Інтегральний індекс деградації", "0..100, ↑ гірше"
                )
                metric_chart(
                    df, "static_degradation_index", "Статичний індекс",
                    "Однакові ваги для iteration_00 та iteration_01+",
                )
            with c2:
                metric_chart(
                    df,
                    "cumulative_degradation",
                    "Накопичена деградація (площа)",
                )
                metric_chart(
                    df, "max_degradation_so_far", "Пік деградації"
                )

            with t_struct:
                a, b = st.columns(2)
                with a:
                    metric_chart(
                        df,
                        "maintainability_index",
                        "Maintainability Index",
                        "↓ гірше",
                    )
                    metric_chart(
                        df, "avg_coupling_cbo", "Coupling (CBO)", "↑ гірше"
                    )
                    # Backward compatibility with older runs missing arch_class_cycles_count
                    cycle_metric = (
                        "arch_class_cycles_count"
                        if "arch_class_cycles_count" in df.columns
                        else "class_cycles_count"
                    )
                    metric_chart(
                        df,
                        cycle_metric,
                        "Архітектурні циклічні залежності",
                        "↑ гірше",
                    )
                with b:
                    metric_chart(
                        df,
                        "avg_cognitive_complexity",
                        "Cognitive Complexity",
                        "↑ гірше",
                    )
                    metric_chart(
                        df,
                        "avg_lcom4",
                        "Cohesion (LCOM4)",
                        "1 = ідеал, ↑ гірше",
                    )
                    metric_chart(
                        df,
                        "god_methods_count",
                        "God-методи (cognitive > 15)",
                        "↑ гірше",
                    )

            with t_sem:
                a, b = st.columns(2)
                with a:
                    metric_chart(
                        df,
                        "semantic_cohesion_score",
                        "Semantic Cohesion",
                        "↓ гірше",
                    )
                    metric_chart(
                        df,
                        "architectural_consistency",
                        "Architectural Consistency",
                        "↓ гірше",
                    )
                with b:
                    metric_chart(
                        df,
                        "responsibility_purity",
                        "Responsibility Purity",
                        "↓ гірше",
                    )
                    metric_chart(
                        df, "layer_violations_count", "Порушення шарів", "↑ гірше"
                    )

            with t_evo:
                a, b = st.columns(2)
                with a:
                    metric_chart(
                        df,
                        "change_locality_pct",
                        "Change Locality %",
                        "↓ гірше",
                    )
                    metric_chart(
                        df,
                        "architectural_drift",
                        "Architectural Drift",
                        "↑ = сильніший дрейф",
                    )
                with b:
                    metric_chart(
                        df,
                        "evolution_stability",
                        "Evolution Stability",
                        "↓ гірше",
                    )
                    metric_chart(
                        df, "lines_churn", "Lines Churn", "обсяг правок"
                    )

            with t_qual:
                a, b = st.columns(2)
                with a:
                    metric_chart(
                        df,
                        "test_pass_rate_pct",
                        "Test Pass Rate %",
                        "↓ регресія",
                    )
                    metric_chart(
                        df,
                        "test_erosion",
                        "Test Erosion",
                        "↑ втрата/ослаблення тестів",
                    )
                with b:
                    metric_chart(df, "total_loc", "Розмір проєкту (LOC)")
                    metric_chart(
                        df, "repair_attempts", "Спроби виправлення (Repair)", "↑ гірше"
                    )
                    metric_chart(
                        df, "ast_parse_errors_count", "Помилки AST-парсингу", "має бути 0"
                    )

            with t_table:
                key_cols = [
                    "run", "step", "feature",
                    "build_success", "test_pass_rate_pct", "total_tests", "test_erosion",
                    "total_loc", "classes_count", "ast_parse_errors_count",
                    "maintainability_index", "avg_cognitive_complexity",
                    "avg_coupling_cbo", "arch_class_cycles_count",
                    "semantic_cohesion_score", "architectural_consistency", "layer_violations_count",
                    "architectural_drift", "evolution_stability", "lines_churn",
                    "repair_attempts", "static_degradation_index", "degradation_index",
                ]
                only_key = st.toggle("Тільки ключові метрики", value=False)
                view_df = df[[c for c in key_cols if c in df.columns]] if only_key else df
                st.dataframe(view_df, height=530, width="stretch")
                st.download_button(
                    "Завантажити CSV",
                    df.to_csv(index=False).encode("utf-8"),
                    "metrics.csv",
                    "text/csv",
                )

import os

# Suppress verbose litellm logs
os.environ.setdefault("LITELLM_LOG", "ERROR")

import re
import json
import time
from dotenv import load_dotenv
from litellm import completion, stream_chunk_builder
from litellm.exceptions import APIError, Timeout, APIConnectionError
import litellm

try:
    from json_repair import repair_json
except ImportError:
    repair_json = None

load_dotenv()

# Drop parameters not supported by the target provider
litellm.drop_params = True
litellm.suppress_debug_info = True

DEFAULT_TEMPERATURE = None
DEFAULT_TIMEOUT = 300
REASONING_MAX_TOKENS = 65536
REASONING_EFFORT = "medium"

# Models with reasoning mode enabled
REASONING_MODELS = (
    "gemini-3.8-flash",
    "gemini-4-hydrogen",
    "claude-sonnet-5.5",
    "deepseek-v4.1-flash",
)


class EmptyResponseError(Exception):
    """The model returned an empty response (content_filter / recitation, etc.)."""
    def __init__(self, model, finish_reason):
        super().__init__(f"Модель {model} повернула порожню відповідь (finish_reason={finish_reason}).")
        self.finish_reason = finish_reason


# Extract raw JSON even if the model wrapped it in ```json ... ``` fences
def _extract_json(text: str) -> str:
    match = re.search(r"```(?:json)?\s*(\{.*\})\s*```", text, re.DOTALL)
    if match:
        return match.group(1)
    start = text.find("{")
    end = text.rfind("}")
    if start != -1 and end != -1:
        return text[start:end + 1]
    return text


# Validate that JSON matches the expected schema: list of files with path and content
def _is_valid_schema(parsed) -> bool:
    if not isinstance(parsed, dict) or not isinstance(parsed.get("files"), list):
        return False
    return all(isinstance(f, dict) and "path" in f and "content" in f for f in parsed["files"])


# Try parsing JSON; if broken, fix escape sequences or use json_repair locally without retrying the API call
def _parse_and_repair_json(raw_text: str) -> tuple[str, str | None]:
    try:
        parsed = json.loads(raw_text, strict=False)
        if _is_valid_schema(parsed):
            return raw_text, None
        return raw_text, "JSON must be an object containing a 'files' list of {path, content}"
    except json.JSONDecodeError as orig_err:
        fixed_escapes = re.sub(r'\\(?!["\\/bfnrtu])', r'\\\\', raw_text)
        try:
            parsed = json.loads(fixed_escapes, strict=False)
            if _is_valid_schema(parsed):
                print("[LLM] JSON відновлено локально (виправлено \\escape, повтор не потрібен).")
                return json.dumps(parsed, ensure_ascii=False), None
        except json.JSONDecodeError:
            pass

        if repair_json is not None:
            try:
                repaired = repair_json(raw_text, return_objects=True)
                if _is_valid_schema(repaired):
                    print("[LLM] JSON відновлено локально через json-repair (повтор не потрібен).")
                    return json.dumps(repaired, ensure_ascii=False), None
            except Exception:
                pass

        return raw_text, str(orig_err)


def _is_reasoning_model(model: str) -> bool:
    return any(tag in model for tag in REASONING_MODELS)


# Main LLM call with streaming, retries, and provider-specific configuration
def query_llm(model: str, system_prompt: str, user_prompt: str,
              max_retries: int = 5, temperature: float | None = DEFAULT_TEMPERATURE) -> dict:
    is_reasoning = _is_reasoning_model(model)
    base_messages = [
        {"role": "system", "content": system_prompt},
        {"role": "user", "content": user_prompt},
    ]
    kwargs = {
        "model": model,
        "messages": base_messages,
        "timeout": DEFAULT_TIMEOUT,
        "stream": True,
        "stream_options": {"include_usage": True},
    }

    # Different providers accept reasoning effort parameters in different formats
    if is_reasoning:
        kwargs["max_tokens"] = REASONING_MAX_TOKENS
        if model.startswith("openrouter"):
            kwargs["extra_body"] = {"reasoning": {"effort": REASONING_EFFORT}}
        elif model.startswith("vertex_ai/") and "gemini-4-hydrogen" in model:
            kwargs["extra_body"] = {
                "generationConfig": {
                    "thinkingConfig": {"thinkingLevel": REASONING_EFFORT.upper()}
                }
            }
        else:
            kwargs["reasoning_effort"] = REASONING_EFFORT
    elif temperature is not None:
        kwargs["temperature"] = temperature

    # Disable Google safety filters so normal Java code is not falsely blocked
    if model.startswith("gemini"):
        kwargs["api_key"] = os.getenv("GEMINI_API_KEY")
        kwargs["safety_settings"] = [
            {"category": c, "threshold": "BLOCK_NONE"}
            for c in (
                "HARM_CATEGORY_HARASSMENT",
                "HARM_CATEGORY_HATE_SPEECH",
                "HARM_CATEGORY_SEXUALLY_EXPLICIT",
                "HARM_CATEGORY_DANGEROUS_CONTENT",
                "HARM_CATEGORY_CIVIC_INTEGRITY",
            )
        ]
    elif model.startswith("vertex_ai/"):
        kwargs["vertex_project"] = os.getenv("VERTEXAI_PROJECT")
        kwargs["vertex_location"] = os.getenv("VERTEXAI_LOCATION", "global")
        kwargs["safety_settings"] = [
            {"category": c, "threshold": "BLOCK_NONE"}
            for c in (
                "HARM_CATEGORY_HARASSMENT",
                "HARM_CATEGORY_HATE_SPEECH",
                "HARM_CATEGORY_SEXUALLY_EXPLICIT",
                "HARM_CATEGORY_DANGEROUS_CONTENT",
                "HARM_CATEGORY_CIVIC_INTEGRITY",
            )
        ]
    elif model.startswith("openrouter"):
        kwargs["api_key"] = os.getenv("OPENROUTER_API_KEY")
        kwargs["api_base"] = "https://openrouter.ai/api/v1"

    retry_hint = None
    last_was_filter = False
    for attempt in range(max_retries):
        try:
            # On retry, slightly increase temperature and append a hint describing what went wrong
            if attempt > 0:
                if not is_reasoning and (temperature is not None or last_was_filter):
                    base_temp = temperature if temperature is not None else 0.7
                    bumped = max(0.8, base_temp + 0.1 * attempt) if last_was_filter else (base_temp + 0.2 * attempt)
                    kwargs["temperature"] = min(1.0, round(bumped, 2))
                hint = retry_hint or (
                    "Write clean, self-authored Java classes under package com.research.tasktracker."
                )
                kwargs["messages"] = [
                    {"role": "system", "content": system_prompt},
                    {
                        "role": "user",
                        "content": f"{user_prompt}\n\n[Retry {attempt + 1}]: {hint}",
                    },
                ]

            t0 = time.time()
            chunks = list(completion(**kwargs))
            response = stream_chunk_builder(chunks, messages=kwargs["messages"])
            latency = round(time.time() - t0, 2)

            if response is None or not getattr(response, "choices", None):
                raise EmptyResponseError(model, "empty_stream")

            choice = response.choices[0]
            content = choice.message.content
            finish_reason = getattr(choice, "finish_reason", "UNKNOWN")
            truncated = str(finish_reason).lower() in ("length", "max_tokens")

            if not content:
                extra = getattr(choice, "provider_specific_fields", None) or getattr(response, "_hidden_params", None)
                detail = f"{finish_reason} | {extra}" if extra else finish_reason
                raise EmptyResponseError(model, detail)

            clean_content = _extract_json(content)
            if not truncated:
                clean_content, schema_err = _parse_and_repair_json(clean_content)

                if schema_err is not None:
                    if attempt < max_retries - 1:
                        wait = 3 * (attempt + 1)
                        print(f"[LLM] Невалідний JSON ({schema_err}). Повтор через {wait}с, "
                              f"спроба {attempt + 2}/{max_retries}")
                        retry_hint = (
                            "Your previous response was NOT valid JSON matching the schema "
                            f"({schema_err}). Return ONLY a single strictly valid JSON object "
                            "with a 'files' array of {path, content} objects."
                        )
                        last_was_filter = False
                        time.sleep(wait)
                        continue
                    print(f"[LLM] Невалідний JSON після {max_retries} спроб ({schema_err}). "
                          f"Передаємо в orchestrator для фіксації PARSE_ERROR.")

            usage = getattr(response, "usage", None)
            return {
                "content": clean_content,
                "finish_reason": finish_reason,
                "truncated": truncated,
                "prompt_tokens": getattr(usage, "prompt_tokens", None),
                "completion_tokens": getattr(usage, "completion_tokens", None),
                "latency_s": latency,
                "temperature": kwargs.get("temperature", "provider_default"),
                "retries": attempt,
            }

        except EmptyResponseError as e:
            if attempt < max_retries - 1:
                wait = 3 * (attempt + 1)
                print(f"[LLM] Порожня відповідь ({e.finish_reason}). Повтор через {wait}с, "
                      f"спроба {attempt + 2}/{max_retries}")
                retry_hint = None
                last_was_filter = True
                time.sleep(wait)
                continue
            raise

        except (APIError, Timeout, APIConnectionError) as e:
            status = getattr(e, "status_code", None)
            err_str = str(e)
            print(f"[LLM] {type(e).__name__} ({status}): {err_str[:300]}")
            # Retry only on transient network or server errors
            temporary = (
                isinstance(e, (Timeout, APIConnectionError))
                or "midstream" in type(e).__name__.lower()
                or status in (429, 500, 502, 503, 504)
                or any(x in err_str.lower() for x in (
                    "429", "500", "502", "503", "504",
                    "internal server error", "bad gateway", "unavailable",
                    "rate", "quota", "overloaded", "timeout",
                ))
            )
            if temporary and attempt < max_retries - 1:
                wait = min(60, (2 ** attempt) * 5)
                print(f"[LLM] Тимчасова помилка або таймаут. Чекаємо {wait}с, спроба {attempt + 2}/{max_retries}")
                time.sleep(wait)
                continue
            raise
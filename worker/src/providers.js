// The AI behind chat: the pretend AI or Google's Gemini, with the time limit and the one retry.
// Same behaviour as backend/app/providers/. Never falls back to a different provider.

export class ProviderError extends Error {
  constructor(reason = "", { code = "provider_unavailable", retryable = false, userMessage = "The AI isn't answering. Retry?" } = {}) {
    super(reason);
    this.code = code;
    this.retryable = retryable;
    this.userMessage = userMessage;
  }
}

export const unavailable = (reason) => new ProviderError(reason, { retryable: true });
export const quota = (reason) =>
  new ProviderError(reason, { code: "provider_quota", userMessage: "Free limit reached. Try later. Offline commands still work." });
export const blocked = (reason) =>
  new ProviderError(reason, { code: "provider_blocked", userMessage: "I can't help with that one." });
export const misconfigured = (reason) =>
  new ProviderError(reason, { userMessage: "AI isn't set up correctly. Check the backend." });

const sleep = (ms, signal) =>
  new Promise((resolve, reject) => {
    const timer = setTimeout(resolve, ms);
    signal?.addEventListener("abort", () => {
      clearTimeout(timer);
      reject(unavailable("cancelled"));
    });
  });

// ---- The pretend AI (PA_PROVIDER=fake) ----

let fakeCalls = 0; // per Worker instance, enough for the "flaky" test behaviour

export function makeFakeProvider(behaviour) {
  return {
    name: "fake",
    async generate(messages, tools, context, signal) {
      fakeCalls += 1;
      if (behaviour === "timeout") await sleep(3600 * 1000, signal);
      if (behaviour === "down" || (behaviour === "flaky" && fakeCalls === 1)) throw unavailable("fake down");
      if (behaviour === "quota") throw quota("fake quota");
      if (behaviour === "blocked") throw blocked("fake blocked");
      const newest = [...messages].reverse().find((m) => m.role === "user");
      const last = newest ? newest.text : "";
      const seen = newest && newest.photo ? ` (photo, ${newest.photo.bytes.length} bytes)` : "";
      const toolCalls = behaviour === "action" ? [{ tool: "set_timer", args: { seconds: 300, label: "Fake timer" } }] : [];
      return { text: `Fake reply: ${[...last].slice(0, 200).join("")}${seen}`, toolCalls, provider: "fake" };
    },
  };
}

export function resetFakeProvider() {
  fakeCalls = 0;
}

// ---- Google Gemini (PA_PROVIDER=gemini) ----

const API = "https://generativelanguage.googleapis.com/v1beta/models/";
const MAX_OUTPUT_TOKENS = 4096;
const REFUSALS = new Set(["SAFETY", "BLOCKLIST", "PROHIBITED_CONTENT", "SPII", "RECITATION"]);
const SETUP_STATUSES = new Set([400, 401, 403, 404]);
const object = (v) => (typeof v === "object" && v !== null && !Array.isArray(v) ? v : {});

function toBase64(bytes) {
  let binary = "";
  for (let i = 0; i < bytes.length; i += 0x8000) binary += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
  return btoa(binary);
}

export function geminiRequest(model, messages, tools, instructions) {
  const start = messages.findIndex((m) => m.role === "user");
  const generationConfig = { maxOutputTokens: MAX_OUTPUT_TOKENS };
  if (!model.startsWith("gemini-2")) generationConfig.thinkingConfig = { thinkingLevel: "low" };
  const request = {
    contents: messages.slice(start === -1 ? messages.length : start).map((m) => {
      const parts = [{ text: m.text }];
      if (m.photo) parts.push({ inlineData: { mimeType: m.photo.mimeType, data: toBase64(m.photo.bytes) } });
      return { role: m.role === "assistant" ? "model" : "user", parts };
    }),
    generationConfig,
  };
  if (instructions) request.systemInstruction = { parts: [{ text: instructions }] };
  if (tools.length) {
    request.tools = [
      { functionDeclarations: tools.map((t) => ({ name: t.name, description: t.description, parametersJsonSchema: t.parameters })) },
    ];
  }
  return request;
}

export function geminiResult(body) {
  body = object(body);
  if (object(body.promptFeedback).blockReason) throw blocked("the message was blocked");
  const candidate = Array.isArray(body.candidates) && body.candidates.length ? object(body.candidates[0]) : {};
  if (REFUSALS.has(candidate.finishReason)) throw blocked("the reply was blocked");
  const parts = object(candidate.content).parts;
  const words = [];
  const toolCalls = [];
  for (const part of (Array.isArray(parts) ? parts : []).map(object)) {
    if (part.thought) continue;
    if (typeof part.text === "string") words.push(part.text);
    const call = object(part.functionCall);
    if (typeof call.name === "string") toolCalls.push({ tool: call.name, args: object(call.args) });
  }
  const text = words.join("").trim();
  if (!text && !toolCalls.length) throw unavailable("the answer was empty");
  return { text, toolCalls, provider: "gemini" };
}

export function makeGeminiProvider(apiKey, model, fetchImpl = fetch) {
  return {
    name: "gemini",
    async generate(messages, tools, context, signal) {
      let response;
      try {
        response = await fetchImpl(`${API}${model}:generateContent`, {
          method: "POST",
          headers: { "content-type": "application/json", "x-goog-api-key": apiKey },
          body: JSON.stringify(geminiRequest(model, messages, tools, context.instructions)),
          signal,
        });
      } catch (err) {
        throw unavailable(err && err.name ? err.name : "network error");
      }
      if (response.status === 429) throw quota("the free limit is used up");
      if (SETUP_STATUSES.has(response.status)) throw misconfigured(`Gemini refused the request (HTTP ${response.status})`);
      if (response.status !== 200) throw unavailable(`HTTP ${response.status}`);
      let body;
      try {
        body = await response.json();
      } catch {
        throw unavailable("the answer was not JSON");
      }
      return geminiResult(body);
    },
  };
}

// ---- Choosing one, with the time limit and the retry ----

export function buildProvider(settings, fetchImpl) {
  if (settings.provider === "fake") return makeFakeProvider(settings.fakeBehaviour);
  if (settings.provider === "gemini") {
    if (!settings.geminiApiKey) throw misconfigured("PA_PROVIDER is gemini but PA_GEMINI_API_KEY is empty");
    return makeGeminiProvider(settings.geminiApiKey, settings.geminiModel, fetchImpl);
  }
  throw misconfigured(`Unknown provider: ${settings.provider}`);
}

export async function generateWithRetry(provider, messages, tools, context, { timeoutMs, retries, retryPauseMs }) {
  let attempt = 0;
  for (;;) {
    let error;
    const controller = new AbortController();
    let timer;
    try {
      const timeout = new Promise((_, reject) => {
        timer = setTimeout(() => {
          controller.abort();
          reject(unavailable("timed out"));
        }, timeoutMs);
      });
      return await Promise.race([provider.generate(messages, tools, context, controller.signal), timeout]);
    } catch (err) {
      if (err instanceof ProviderError) error = err;
      else {
        console.error(`provider ${provider.name} crashed: ${err && err.name}`);
        error = unavailable("provider crashed");
      }
    } finally {
      clearTimeout(timer);
    }
    console.warn(`provider ${provider.name} failed: ${error.code} (${error.message}, attempt ${attempt + 1})`);
    if (!error.retryable || attempt >= retries) throw error;
    attempt += 1;
    await sleep(retryPauseMs);
  }
}

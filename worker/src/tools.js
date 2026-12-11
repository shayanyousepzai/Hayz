// Checks what the AI proposes before anything reaches the phone. Same rules as
// backend/app/tools/schemas.py and validator.py (threat model T-06, T-07).
//
// Fail closed: anything unknown, malformed, out of range or in the past is dropped, and only a
// reason code is kept (never the AI's text). The phone checks again and asks the owner.

import { formatForJson, parseAwareTime } from "./times.js";

const whole = (low, high) => ({ kind: "whole", low, high });
const text = (max) => ({ kind: "text", max });
const optionalText = (max) => ({ kind: "text", max, optional: true });
const time = () => ({ kind: "time" });

// Field rules for each allowed tool, in the same order as the laptop server.
export const TOOLS = {
  open_app: { name: text(60) },
  set_alarm: { hour: whole(0, 23), minute: whole(0, 59), label: optionalText(80) },
  set_timer: { seconds: whole(1, 86400), label: optionalText(80) },
  create_reminder: { text: text(200), at: time() },
  create_note: { text: text(2000) },
  open_navigation: { destination: text(200) },
  create_calendar_event: { title: text(200), start: time(), end: time(), location: optionalText(200) },
  call_contact: { name: text(80) },
  send_sms: { name: text(80), body: text(500) },
  whatsapp_message: { name: text(80), body: text(1000) },
};

// Fields that must be in the future, checked against the phone's clock.
const FUTURE_FIELDS = { create_reminder: ["at"], create_calendar_event: ["start"] };

const isPlainObject = (v) => typeof v === "object" && v !== null && !Array.isArray(v);
const own = (o, k) => Object.prototype.hasOwnProperty.call(o, k);

// Python's str.strip() and len(): whitespace trimmed, characters counted (not UTF-16 units).
function cleanText(value, max) {
  if (typeof value !== "string") return undefined;
  const trimmed = value.trim();
  const length = [...trimmed].length;
  return length >= 1 && length <= max ? trimmed : undefined;
}

/** Returns { args, times } with the cleaned values, or null if anything is wrong. */
function parseArgs(rules, args) {
  for (const key of Object.keys(args)) if (!own(rules, key)) return null;
  const out = {};
  const times = {};
  for (const [field, rule] of Object.entries(rules)) {
    const present = own(args, field);
    const value = present ? args[field] : undefined;
    if (rule.optional && (!present || value === null)) continue;
    if (!present) return null;
    if (rule.kind === "whole") {
      if (typeof value !== "number" || !Number.isInteger(value) || value < rule.low || value > rule.high) return null;
      out[field] = value;
    } else if (rule.kind === "text") {
      const cleaned = cleanText(value, rule.max);
      if (cleaned === undefined) return null;
      out[field] = cleaned;
    } else {
      const parsed = parseAwareTime(value);
      if (!parsed) return null;
      times[field] = parsed;
      out[field] = formatForJson(parsed);
    }
  }
  if (times.start && times.end && times.end.instant <= times.start.instant) return null;
  return { args: out, times };
}

/**
 * calls: [{ tool, args }] as the AI sent them. now: the phone's time, parsed by parseAwareTime.
 * Returns { actions: [{id, tool, args}], rejected: [{position, tool, reason}] }.
 */
export function checkActions(calls, now, maxActions = 3) {
  if (!now) throw new Error("now must include a UTC offset");
  const actions = [];
  const rejected = [];
  calls.forEach((call, position) => {
    const name = typeof call.tool === "string" ? call.tool : null;
    const rules = name !== null && own(TOOLS, name) ? TOOLS[name] : null;
    if (!rules) {
      rejected.push({ position, tool: null, reason: "unknown_tool" });
      return;
    }
    if (!isPlainObject(call.args)) {
      rejected.push({ position, tool: name, reason: "invalid_args" });
      return;
    }
    const parsed = parseArgs(rules, call.args);
    if (!parsed) {
      rejected.push({ position, tool: name, reason: "invalid_args" });
      return;
    }
    if ((FUTURE_FIELDS[name] || []).some((f) => parsed.times[f].instant <= now.instant)) {
      rejected.push({ position, tool: name, reason: "past_time" });
      return;
    }
    if (actions.length >= maxActions) {
      rejected.push({ position, tool: name, reason: "too_many" });
      return;
    }
    actions.push({ id: `a${actions.length + 1}`, tool: name, args: parsed.args });
  });
  return { actions, rejected };
}

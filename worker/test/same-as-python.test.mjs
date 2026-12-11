// The action checker must decide exactly like the laptop server's (backend/app/tools/validator.py).
// This runs both on the same cases. It is skipped when the backend's Python packages are not installed.
import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { test } from "node:test";
import { fileURLToPath } from "node:url";

import { parseAwareTime } from "../src/times.js";
import { checkActions } from "../src/tools.js";
import { TOOL_DEFINITIONS } from "../src/tool-definitions.js";

const backend = fileURLToPath(new URL("../../backend/", import.meta.url));
const python = process.env.HAYZ_PYTHON || "python3";

function pythonAvailable() {
  try {
    execFileSync(python, ["-c", "import app.tools.validator"], { cwd: backend, stdio: "ignore" });
    return true;
  } catch {
    return false;
  }
}

const NOW = "2026-11-28T17:00:00+05:30";
const times = [
  "2026-11-28T18:00:00+05:30", "2026-11-28T18:00+05:30", "2026-11-28 18:00:00+05:30", "2026-11-28t18:00:00+05:30",
  "2026-11-28T18:00:00Z", "2026-11-28T18:00:00z", "2026-11-28T18:00:00.5+05:30", "2026-11-28T18:00:00.123456789+05:30",
  "2026-11-28T18:00:00+0530", "2026-11-28T18:00:00+05", "2026-11-28T18:00:00-00:00", "2026-11-28T18:00:00+00:00",
  "2026-11-28T18:00:60+05:30", "2026-11-28T24:00:00+05:30", "2026-02-29T10:00:00+05:30", "2028-02-29T10:00:00+05:30",
  "2026-11-28T18:00:00 +05:30", "20261128T180000+0530", "2026-11-28T18:00:00+14:00", "2026-11-28T18:00:00+24:00",
  "2026-11-28T18:00:00,5+05:30", "2026-11-28T18+05:30", " 2026-11-28T18:00:00+05:30", "2026-11-28T18:00:00.000000+05:30",
  "2026-11-28T17:00:00+05:30", "2026-11-28T16:59:59+05:30", "2026-11-28T11:30:00Z", "2026-11-28T11:30:01Z",
  "2026-11-28T18:00:00", "tomorrow at 6", "2026-13-01T10:00:00+05:30", 1796000000, null, "2026-11-31T10:00:00+05:30",
];
const texts = ["Call home", "  padded  ", "", "   ", 123, ["x"], null, "😺".repeat(60), "😺".repeat(61), "x".repeat(200), "x".repeat(201)];
const numbers = [0, 1, 7, 23, 24, 59, 60, -1, 86400, 86401, "7", 7.5, true, null];

function cases() {
  const out = [];
  for (const at of times) out.push([{ tool: "create_reminder", args: { text: "x", at } }]);
  for (const t of texts) {
    out.push([{ tool: "open_app", args: { name: t } }]);
    out.push([{ tool: "create_reminder", args: { text: t, at: "2026-11-29T10:00:00+05:30" } }]);
    out.push([{ tool: "set_alarm", args: { hour: 6, minute: 0, label: t } }]);
  }
  for (const n of numbers) {
    out.push([{ tool: "set_alarm", args: { hour: n, minute: 0 } }]);
    out.push([{ tool: "set_alarm", args: { hour: 6, minute: n } }]);
    out.push([{ tool: "set_timer", args: { seconds: n } }]);
  }
  for (const [start, end] of [
    ["2026-11-29T10:00:00+05:30", "2026-11-29T11:00:00+05:30"],
    ["2026-11-29T10:00:00+05:30", "2026-11-29T10:00:00+05:30"],
    ["2026-11-29T10:00:00+05:30", "2026-11-29T04:30:00Z"],
    ["2026-11-29T10:00:00+05:30", "2026-11-29T04:31:00Z"],
    ["2026-11-28T10:00:00+05:30", "2026-11-29T11:00:00+05:30"],
  ]) {
    out.push([{ tool: "create_calendar_event", args: { title: "Lunch", start, end } }]);
    out.push([{ tool: "create_calendar_event", args: { title: "Lunch", start, end, location: "Home" } }]);
    out.push([{ tool: "create_calendar_event", args: { title: "Lunch", start, end, location: null } }]);
  }
  for (const name of ["delete_notes", "make_payment", "OPEN_APP", "", "open_app ", 5, null, "__proto__", "toString"]) {
    out.push([{ tool: name, args: { name: "x" } }]);
  }
  for (const args of [null, [], "x", 5, {}, { name: "x", extra: 1 }]) out.push([{ tool: "open_app", args }]);
  out.push([
    { tool: "send_sms", args: { name: "Ammi", body: "On my way" } },
    { tool: "whatsapp_message", args: { name: "Ali", body: "Hi" } },
    { tool: "make_payment", args: {} },
    { tool: "call_contact", args: { name: "Ali" } },
    { tool: "open_navigation", args: { destination: "Railway station" } },
    { tool: "create_note", args: { text: "Milk" } },
  ]);
  return out;
}

test("the action checker decides exactly like the laptop server", { skip: !pythonAvailable() && "backend Python packages not installed" }, () => {
  const all = cases();
  const script = `
import json, sys
from datetime import datetime
from app.providers.base import ToolCall
from app.tools.validator import check_actions
from pydantic import TypeAdapter, AwareDatetime
data = json.load(sys.stdin)
now = TypeAdapter(AwareDatetime).validate_python(data["now"])
out = []
for calls in data["cases"]:
    r = check_actions([ToolCall(c["tool"], c["args"]) for c in calls], now, 3)
    out.append({"actions": [{"id": a.id, "tool": a.tool, "args": a.args} for a in r.actions],
                "reasons": [x.reason for x in r.rejected]})
print(json.dumps(out))
`;
  const fromPython = JSON.parse(
    execFileSync(python, ["-c", script], { cwd: backend, input: JSON.stringify({ now: NOW, cases: all }) }).toString(),
  );
  const now = parseAwareTime(NOW);
  all.forEach((calls, i) => {
    const r = checkActions(calls, now, 3);
    const mine = { actions: r.actions, reasons: r.rejected.map((x) => x.reason) };
    assert.deepEqual(mine, fromPython[i], JSON.stringify(calls));
  });
});

test("the tool list the AI sees is the laptop server's", { skip: !pythonAvailable() && "backend Python packages not installed" }, () => {
  const fromPython = JSON.parse(
    execFileSync(python, ["-c", "import json; from app.tools.schemas import tool_definitions; print(json.dumps(tool_definitions()))"], {
      cwd: backend,
    }).toString(),
  );
  assert.deepEqual(TOOL_DEFINITIONS, fromPython);
});

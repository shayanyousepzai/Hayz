// ISO 8601 times with a UTC offset, read the way the laptop server (pydantic) reads them.
//
// Accepted: 2026-11-28T18:00:00+05:30, 2026-11-28T18:00+05:30, a space or lower-case t in place of T,
// Z or z, +0530, and fractions of a second (more than 6 digits are cut). A time without an offset,
// a number, or a date that does not exist is refused.

const PATTERN =
  /^(\d{4})-(\d{2})-(\d{2})[Tt ](\d{2}):(\d{2})(?::(\d{2})(?:[.,](\d+))?)?(?:([Zz])|([+-])(\d{2}):?(\d{2}))$/;

function daysIn(year, month) {
  return new Date(Date.UTC(year, month, 0)).getUTCDate();
}

/** Returns { local, offsetMinutes, micros, instant } or null. `instant` is microseconds since 1970 (BigInt). */
export function parseAwareTime(value) {
  if (typeof value !== "string") return null;
  const m = PATTERN.exec(value);
  if (!m) return null;
  const [year, month, day, hour, minute] = [1, 2, 3, 4, 5].map((i) => Number(m[i]));
  const second = m[6] === undefined ? 0 : Number(m[6]);
  const micros = m[7] === undefined ? 0 : Number(m[7].slice(0, 6).padEnd(6, "0"));
  if (month < 1 || month > 12 || day < 1 || day > daysIn(year, month)) return null;
  if (hour > 23 || minute > 59 || second > 59) return null;
  let offsetMinutes = 0;
  if (!m[8]) {
    const oh = Number(m[10]);
    const om = Number(m[11]);
    if (oh > 23 || om > 59) return null;
    offsetMinutes = (m[9] === "-" ? -1 : 1) * (oh * 60 + om);
  }
  const localMs = Date.UTC(year, month - 1, day, hour, minute, second);
  const instant = (BigInt(localMs) - BigInt(offsetMinutes) * 60000n) * 1000n + BigInt(micros);
  return { year, month, day, hour, minute, second, micros, offsetMinutes, instant };
}

const two = (n) => String(n).padStart(2, "0");

function body(t) {
  const fraction = t.micros ? "." + String(t.micros).padStart(6, "0") : "";
  return `${String(t.year).padStart(4, "0")}-${two(t.month)}-${two(t.day)}T${two(t.hour)}:${two(t.minute)}:${two(t.second)}${fraction}`;
}

function offsetText(minutes) {
  const sign = minutes < 0 ? "-" : "+";
  const a = Math.abs(minutes);
  return `${sign}${two(Math.floor(a / 60))}:${two(a % 60)}`;
}

/** The form pydantic sends back in JSON: offset 0 is written Z. */
export function formatForJson(t) {
  return body(t) + (t.offsetMinutes === 0 ? "Z" : offsetText(t.offsetMinutes));
}

/** The form Python's isoformat() gives: offset 0 is written +00:00. */
export function formatIso(t) {
  return body(t) + offsetText(t.offsetMinutes);
}

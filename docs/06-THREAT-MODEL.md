# 06 — Security and Threat Model

**Status:** Approved 2026-11-28. This is a design review, not a security test. Nothing here is
verified in code yet.

## 1. What we protect
A1 provider API key · A2 device token · A3 messages · A4 notes, memory, reminders · A5 the ability to
act on your phone · A6 free quota.

## 2. Trust boundaries
You ↔ app · app ↔ other apps · phone ↔ backend · backend ↔ AI provider · laptop ↔ GitHub.
**AI output and pasted text are always untrusted.**

## 3. Threats
| ID | Threat | Protection | Test | Left over |
|----|--------|------------|------|-----------|
| T-01 | API key leaks through Git | `.env` ignored; example file only; secret scan; rotate if leaked | Scan history | Human error |
| T-02 | API key extracted from APK | Key exists only on the backend | Search the APK | — |
| T-03 | Stranger calls the backend | Token required; localhost only | No token → 401 | Software on your laptop |
| T-04 | Pairing code guessed | Random, short-lived, single use, attempt limit | Expired, reused, 6th try | Someone watching your screen |
| T-05 | Token stolen from phone | Keystore encryption; excluded from backup; revoke | Revoked → 401 | Compromised phone |
| T-06 | Prompt injection from pasted text | Allowlisted tools; no read or delete tools; results not fed back; confirmation | Injection test set | Misleading text replies |
| T-07 | Malformed or invented tool call | Strict schemas on backend and phone | Fuzz bad values | New bugs |
| T-08 | Runaway cost or quota | Rate and size limits; 3 actions; no loop; paid providers off | Exceed limits → 429 | Shared quota changes |
| T-09 | Message content in logs | Log IDs, counts and error codes only | Search logs after tests | Debugging added later |
| T-10 | Eavesdropping | USB for development; HTTPS required for any network or hosted use | Release blocks `http` | Debug builds |
| T-11 | Another app triggers actions | Export only the launcher screen; check incoming intents; immutable PendingIntents | Manifest review | Android flaws |
| T-12 | Someone uses your unlocked phone | Screen lock; confirmations; optional app lock later | — | Accepted |
| T-13 | Private data goes to the free tier | D-024, privacy notice, local routing | Inspect outgoing requests | What you type yourself |
| T-14 | Hidden listening | Tap-to-talk; wake phrase only when switched on and spotted on the phone (D-040); visible indicator; off switch | Permission log; switched off means no mic use | Speech provider handling |
| T-15 | Malicious or vulnerable package | Few dependencies, pinned versions, dependency audit | Audit in Block 5 | Unknown flaws |
| T-16 | SQL injection | Parameterised queries only | Hostile strings | — |
| T-17 | Data kept after deletion | Real deletes; database excluded from cloud backup | Check storage | Flash memory remnants |
| T-18 | Internal details in errors | Fixed error format; debug off | Force errors | — |
| T-19 | Wrong action from a misheard command | Show heard text; confirm deletes; Undo | Noisy-room test | Occasional mistakes |
| T-20 | Wrong person called or texted | Read back name, number ending and message; ask when several match | Similar-name contacts | You may say yes too quickly |
| T-21 | A "yes" from someone else, a video or the app's own voice | Listen only after the question ends; short window; app open and unlocked | Playback and background-voice tests | A nearby person can say yes |
| T-22 | AI or pasted text pushes a call or SMS | Same spoken read-back; phone looks up the number; one action per yes | Injection cases | User approval of misleading text |
| T-23 | Repeated SMS or calls cost money | Hourly limit on the phone; one recipient per action | Exceed the limit | Carrier charges |
| T-24 | Contacts leak | Looked up on the phone; never sent to backend or AI | Inspect requests | Names you say in AI chat are sent |
| T-25 | False wake, or the wake phrase from a video or another person (D-040) | Off switch; visible listening panel; calls and messages need an unlocked phone and spoken yes (D-034) | Playback and background-talk tests | Speech heard after a false wake may be treated as a request |

## 4. OWASP MASVS coverage (control groups)
| Group | Where |
|-------|-------|
| STORAGE | T-05, T-09, T-17 |
| CRYPTO | T-05 |
| AUTH | T-04, T-05, T-12 |
| NETWORK | T-10 |
| PLATFORM | T-11, permission matrix |
| CODE | T-07, T-15 |
| RESILIENCE | Not a v1 goal (personal use); revisit before public release |
| PRIVACY | T-13, T-14, privacy controls |

## 5. OWASP API Security Top 10 (2023)
| Risk | Handling |
|------|----------|
| API1 Broken Object Level Authorization | No object IDs exposed in v1; revisit with more devices |
| API2 Broken Authentication | T-03, T-04, T-05 |
| API3 Broken Object Property Level Authorization | Strict request models reject extra fields |
| API4 Unrestricted Resource Consumption | T-08 |
| API5 Broken Function Level Authorization | Pairing codes only from the laptop command |
| API6 Unrestricted Access to Sensitive Business Flows | Pairing and chat limits |
| API7 Server Side Request Forgery | Backend fetches no user-supplied URLs |
| API8 Security Misconfiguration | Localhost binding, debug off, config checked at start |
| API9 Improper Inventory Management | Versioned `/v1`, documented routes; decide whether `/docs` is on only in development |
| API10 Unsafe Consumption of APIs | Provider output validated, timeouts |

## 6. Rules for every task
No secrets in code, logs or Git · validate input · fail closed · add a test for each protection.

## 7. Incident steps
Leaked key: revoke it in the provider console, create a new one, check Git history. Lost phone: revoke
the device on the laptop.

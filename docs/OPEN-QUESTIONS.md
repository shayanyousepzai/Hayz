# Open questions

| ID | Question | Current assumption | Needed before |
|----|----------|--------------------|---------------|
| Q-01 | What would you use it for on a normal day? | **Answered 2026-11-28:** the owner will give it commands such as setting alarms once it works on the phone; no daily routine is needed. [01-PRD.md](01-PRD.md) §4 holds examples only | Closed |
| Q-02 | Which languages will you speak and type? | **Answered 2026-11-28:** English, Urdu, Hindi, Hinglish, Arabic (D-014) | Closed |
| Q-03 | Memory trade-off: phone-only, paid tier, or no memory? | **Answered 2026-11-28:** phone-only (D-013) | Closed |
| Q-04 | Which country are you in, and is it on Google's Gemini region list? | Not recorded. India, Pakistan, Oman, UAE and Bangladesh were listed on 2026-11-28 | Block 3 |
| Q-05 | Where is the backend hosted online, and what may it cost? | **Answered 2026-12-11:** Cloudflare Workers with a D1 database, free plan, no card (D-065) | Closed |
| Q-06 | Final product name? | **Answered 2026-11-29:** Hayz (D-049, D-056) | Closed |
| Q-07 | Logo use and spoken voice sound from `branding/` (decided already: personality D-030, colour D-038, fonts D-042, light mode timing D-043, cat movement D-044) | Proposed, not approved | Voice: Block 3 |
| Q-16 | Which free software and speech model file can spot "Hey Z" (D-057), and is its licence acceptable? | **Partly answered 2026-12-11:** sherpa-onnx v2.0.3 (Apache-2.0) with its `sherpa-onnx-kws-zipformer-zh-en-3M-2025-12-20` model, downloaded at build time and checked by fingerprint. The model file's own licence is not stated on its page and is still to be confirmed before release | Wake phrase test (D-040) |
| Q-08 | Which Gemini model? | A current free-tier Flash model, set in configuration | Block 3 |
| Q-09 | Exact phone model, speech voices, on-device recognition | Android 14+ only | Block 2 |
| Q-10 | Do you want full task detail for Blocks 2–5 now? | **Answered 2026-11-28:** outline now, detail before each block (D-037) | Closed |
| Q-11 | Which Arabic do you speak (country or dialect)? Do you want Urdu and Arabic typed in their own scripts, English letters, or both? | Own scripts and Hinglish in English letters; Arabic variety not set | Block 3 |
| Q-13 | WhatsApp: the owner wants messages sent after a spoken yes, without pressing Send. One tap, or research a restricted automation later? | **Answered 2026-11-28:** one tap on Send (D-018) | Closed |
| Q-14 | Should the assistant also reply in Gen Z style, or only understand it? | Understand only; reply style stays Quiet Cat | Block 3 |
| Q-15 | Which spoken words count as "yes" and "no" in each language (D-034), for example haan, ji, نعم? | Not defined; a short exact list per language, anything else cancels | Block 4, before calls and SMS |
| Q-12 | How deep is support per language? | **Answered 2026-11-28:** English first (D-015) | Closed |

## Contradictions found, and how they are handled

| ID | Conflict | Handling |
|----|----------|----------|
| C-1 | "Finalized black chibi cat" but two cat styles on disk | Resolved: D-003 |
| C-2 | CLAWD PDF versus brief (name, colours, order) | Resolved: D-021 |
| C-3 | Brief builds backend first; PDF builds app first | Resolved: D-002 |
| C-4 | ₹0 budget versus paid Claude API | Resolved: D-020 |
| C-5 | Private memory versus free-tier data use | Resolved: D-013, D-024 |
| C-6 | Two databases could hold two copies of data | Resolved: D-019 |
| C-7 | Voice appears in Block 2 and Block 3 | Roadmap: Block 2 builds controls, Block 3 connects speech |
| C-8 | Backend "coordinates tool execution" but offline commands must work without it | Architecture: the phone is the final checker and the only executor |

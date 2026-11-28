# Original brief (verbatim)

The master planning context and the added instructions, as given on 2026-11-28. **Do not edit.**
Later changes live in [DECISIONS.md](DECISIONS.md). Where they differ, an approved decision wins.

---

PROJECT P.A. — MASTER PLANNING CONTEXT
1. Project identity

* Working project name: Project P.A.
* Prototype name: ProjectX
* Product type: Personal AI assistant for Android.
* Initial development budget: ₹0.
* Developer: Beginner B.Sc. Computer Science student.
* Development machine: Windows laptop.
* Target device: Android phone.
* Coding assistant: Claude Code (existing subscription).
* Product ambition: Build a genuinely useful personal assistant first, with architecture that can eventually support a public product.

The prototype name is not necessarily the final commercial brand name.
2. Product vision
Build a personal AI assistant that goes beyond a conventional chatbot.
It should eventually be able to:

* Understand natural-language instructions.
* Communicate through text and voice.
* Maintain user-controlled memory.
* Understand context and follow multi-step requests.
* Execute permitted actions on the Android device.
* Use interchangeable AI providers.
* Handle basic deterministic commands without an internet connection.
* Ask for confirmation before consequential actions.

Do not assume every future capability belongs in the first release.
3. Confirmed decisions
Mascot and branding

* Existing mascot: finalized black chibi cat.
* Never replace or redesign the mascot.
* Build the broader visual identity around the existing artwork.
* First inspect the project directory for the original image.
* If unavailable, request the original artwork.

Technical direction
Use a hybrid, provider-independent architecture:
Android application
↕
Python FastAPI backend
↕
Provider abstraction layer
↕
AI providers and optional local models
Potential AI integrations:

* Gemini
* Anthropic Claude
* Ollama (optional local model)

The assistant must not depend permanently on one provider.
Suggested technologies

* Android: Kotlin
* UI: Jetpack Compose
* Design: Material 3
* Backend: Python and FastAPI
* Database: SQLite initially; Room on Android
* Version control: Git and GitHub
* Development: Android Studio and Claude Code

These are the current technical choices, subject to validation during architecture planning.
4. Proposed architecture responsibilities
Android application

* User interface
* Conversation interface
* Voice input and output
* Permission management
* Local device functionality
* User-visible action confirmations
* Settings and memory controls

Backend

* Authentication and authorization
* AI provider management
* Conversation orchestration
* Memory management
* Tool validation and execution coordination
* Rate limiting
* Provider error handling

Provider abstraction
Create a common interface so that the application can switch between AI providers without rewriting its core functionality.
Suggested structure:
providers/

* base.py
* gemini.py
* anthropic.py
* ollama.py
* provider_manager.py

Local functionality
The assistant should retain basic offline capabilities, such as deterministic commands, even when the AI backend is unavailable.
AI-powered features will generally require connectivity unless a local model is running.
5. Security principles
Security must be designed from the beginning.

* Never place provider API keys inside the Android APK.
* Never commit secrets to GitHub.
* Use authenticated and authorized backend requests.
* Encrypt communication using HTTPS when deployed.
* Validate every tool request.
* Require user confirmation for consequential actions.
* Keep permissions limited to actual requirements.
* Make memory inspectable, editable and deletable.
* Protect against prompt injection and malicious tool instructions.
* Use bounded agent loops and rate limits.
* Do not implement covert microphone or screen monitoring.
* Do not use unrestricted AccessibilityService functionality in the initial release.
* Any screen understanding must use explicit user authorization and visible controls.

Security should be assessed against relevant OWASP MASVS and API Security guidance.
6. Five development blocks
Block 1 — Foundation

* Requirements and architecture
* Threat model
* Android project setup
* Backend setup
* Authentication
* Provider abstraction
* Data models
* Database
* Git and documentation
* Initial automated tests

Block 2 — Mobile experience

* Design system
* Main dashboard
* Chat interface
* Existing mascot integration
* Conversation history
* Voice controls
* Settings
* Privacy controls
* UI states and animations

Block 3 — AI intelligence and voice

* Provider manager
* Gemini adapter
* Claude adapter
* Optional Ollama adapter
* Context management
* Memory
* Speech-to-text
* Text-to-speech
* Fallback handling
* Provider switching tests

Block 4 — Device integration and agent

* Android tool execution
* App launching
* Notes
* Reminders and alarms
* Calendar integrations where supported
* Navigation
* Multi-step task execution
* Permission handling
* Confirmation workflows

Block 5 — Testing and release

* Security review
* Authentication and authorization tests
* API tests
* Device compatibility
* Performance and crash testing
* Secret scanning
* Dependency review
* APK integrity checks
* Privacy documentation
* Release candidate and known-risk report

7. Decisions still required
Do not assume these have already been finalized.

1. First-release audience: personal use, portfolio demonstration, or public product?
2. Exact first-release feature list.
3. Assistant personality and conversational behaviour.
4. Voice identity and interaction style.
5. Memory scope, retention and user controls.
6. AI provider selection and fallback rules.
7. Offline feature list.
8. Supported Android actions.
9. Which actions need confirmation?
10. Authentication and account model.
11. Backend hosting strategy after local development.
12. Final commercial name and complete brand identity.
13. Detailed development task breakdown.
14. Acceptance criteria for each milestone.

8. Development workflow
Claude Code must work in small, verifiable tasks.
For every task, provide:

* Task ID and name
* Objective
* Why it is needed
* Dependencies
* Files to create or modify
* Implementation instructions
* Security considerations
* Automated tests
* Manual testing instructions
* Acceptance criteria
* Expected output

Workflow:
PLAN → IMPLEMENT → EXPLAIN → TEST → USER VERIFICATION → APPROVAL → NEXT TASK
Never silently skip testing or move to another milestone without approval.
Do not claim that a feature works unless it has been tested and the evidence is clear.
9. Zero-budget constraints

* Prefer free and open-source tools.
* Develop and test locally first.
* Do not assume free cloud hosting is permanent.
* Explain any API usage costs before enabling paid services.
* Remember that a Claude Code subscription does not automatically pay for Anthropic API calls.
* Do not purchase infrastructure before the need is established.

10. Immediate objective
Complete planning before implementation.
The next deliverables should be:

1. Product Requirements Document (PRD).
2. Functional feature specification.
3. AI behaviour and memory specification.
4. Android capability and permission matrix.
5. Technical architecture document.
6. Security and threat model.
7. Detailed five-block development roadmap.
8. Development environment verification checklist.

Only after these documents are reviewed and approved should implementation begin.

---

## Added instructions (same day)

I am continuing the planning of Project P.A. You are my product architect, senior Android engineer, AI systems architect and technical planning partner.

First, thoroughly understand the project context above. Do not start coding.

I want us to finish the planning systematically, one deliverable at a time. Start by identifying contradictions, missing decisions, technical risks and unclear requirements.

Then help me create the Product Requirements Document (PRD). Ask me only the questions necessary to make good decisions. Challenge unrealistic features, prioritize zero-budget feasibility, and explain technical trade-offs in language a beginner computer science student can understand.

Keep a persistent source of truth in Markdown files so our decisions are not lost between sessions. Never silently change a finalized decision.

Our goal is to have a complete, realistic and technically sound blueprint before Claude Code starts implementation.

*Later the same day: finish the documentation as soon as possible.*

# 08 — Development Environment Checklist

**Status:** Approved 2026-11-28. Ticks show what was observed on that date.

## Part A — before Block 1 (backend only)
- [x] Git installed (2.53) and a Git name configured
- [x] Python 3.14 installed; `py -m pip` works
- [x] VS Code installed
- [ ] Windows update status checked (Settings → Update & Security)
- [ ] Virtual environment can be created and packages install (task B1-T01)

```powershell
py --version
```

```powershell
py -m pip --version
```

```powershell
git --version
```

## Part B — before the first push (B1-T09)
- [ ] Signed in to your GitHub account in the browser or Git credential prompt (never share the password or token in chat)
- [ ] Repository set to private

## Part C — before Android setup (B1-T10)
- [ ] At least 20 GB free on C: (my recommendation: Studio alone needs 8 GB, plus SDK and caches). Found: about 10.5 GB
- [ ] You decided what to remove. Candidates seen: Docker data about 5.6 GB; Ollama program and model about 5 GB. Check you do not need them first
- [ ] Docker and Ollama closed while Studio runs
- [ ] Android Studio installed from developer.android.com (includes a Java runtime and SDK manager)
- [ ] No emulator image installed
- [ ] USB data cable; Developer options and USB debugging enabled on the phone
- [ ] Phone appears as `device`

```powershell
Get-PSDrive C
```

After installing Studio (the path is the default SDK location):

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
```

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8000 tcp:8000
```

## Part D — phone facts (before Block 2)
- [ ] Model and exact Android version: ________
- [ ] Speech recognition, online and on-device, for: English ___ Urdu ___ Hindi ___ Arabic ___
- [ ] What Hinglish speech turns into (which language setting, which script): ________
- [ ] Text-to-speech voice installed for: English ___ Urdu ___ Hindi ___ Arabic ___
- [ ] Urdu and Arabic keyboards, if you type in those scripts
- [ ] SIM that can call and send SMS; you know the SMS charges
- [ ] WhatsApp installed
- [ ] A test contact (your own second number or a willing friend) for call and SMS tests
- [ ] A USB-installed app can be granted the SMS and call permissions on this phone
- [ ] Clock, calendar, maps apps present: ________
- [ ] Battery optimisation behaviour noted: ________
- [ ] Developer verification rules checked for your region (R-10)

## Part E — before Block 3
- [ ] You are 18 or older (required by Google's API terms)
- [ ] Your country is on the Gemini available-regions list
- [ ] You read the free-tier data-use terms again
- [ ] API key created by you and placed only in `backend/.env`
- [ ] Free-tier limits checked in AI Studio
- [ ] No billing enabled

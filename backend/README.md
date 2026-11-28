# PROJECTX backend

The Python program that sits between the phone app and the AI provider. See
[`docs/05-ARCHITECTURE.md`](../docs/05-ARCHITECTURE.md) for how it fits in.

Needs **Python 3.14** (tested with 3.14.6). Commands below are for Windows PowerShell, run from this
`backend` folder.

## First-time setup

```powershell
py -3.14 -m venv .venv
```

```powershell
.\.venv\Scripts\Activate.ps1
```

```powershell
py -m pip install -r requirements.txt
```

If PowerShell refuses to run `Activate.ps1`, run this once, then activate again:

```powershell
Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
```

Check what is installed:

```powershell
py -m pip list
```

## Run the tests

```powershell
py -m pytest
```

## Start the server

```powershell
py -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-server-header
```

Then open <http://127.0.0.1:8000/docs> and try `GET /v1/health`. It should reply `{"status":"ok"}`.
The server listens on `127.0.0.1` only, so nothing else on your network can reach it.

## Layout

```
backend/
  app/
    main.py         creates the app and mounts routes under /v1
    api/health.py   GET /v1/health
  tests/            pytest tests (no internet needed)
  requirements.txt  exact package versions
```
More folders (config, auth, providers, tools) arrive in later roadmap tasks.

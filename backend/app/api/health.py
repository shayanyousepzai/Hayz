"""Health check. Returns only {"status": "ok"}: no version or system details."""

from fastapi import APIRouter

router = APIRouter()


@router.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}

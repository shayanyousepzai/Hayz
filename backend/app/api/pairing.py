"""POST /v1/pair and POST /v1/unpair."""

import sqlite3

from fastapi import APIRouter, Depends
from pydantic import BaseModel, ConfigDict, Field

from app.auth.dependencies import require_device
from app.auth.pairing import Device, PairingError, redeem_pairing_code, revoke_device
from app.config import Settings, get_settings
from app.db.database import get_db
from app.errors import unauthorized

router = APIRouter()


class PairRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    code: str = Field(min_length=1, max_length=20, examples=["ABCD-EFGH"])
    device_name: str = Field("Phone", min_length=1, max_length=50)


class PairResponse(BaseModel):
    token: str


class UnpairResponse(BaseModel):
    status: str


@router.post("/pair", response_model=PairResponse)
def pair(
    body: PairRequest,
    conn: sqlite3.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> PairResponse:
    """Swap the one-time code from `py -m app.cli pair` for a device token. The token is shown only once."""
    try:
        token = redeem_pairing_code(conn, settings, body.code, body.device_name.strip() or "Phone")
    except PairingError:
        raise unauthorized("Pairing code is wrong or expired. Make a new one on the laptop.") from None
    return PairResponse(token=token)


@router.post("/unpair", response_model=UnpairResponse)
def unpair(
    device: Device = Depends(require_device),
    conn: sqlite3.Connection = Depends(get_db),
) -> UnpairResponse:
    """Revoke the token used for this request."""
    revoke_device(conn, device.id)
    return UnpairResponse(status="unpaired")

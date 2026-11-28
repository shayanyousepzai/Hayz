"""Random secrets and their hashes. Only hashes are ever stored."""

import hashlib
import hmac
import secrets

# No 0/O, 1/I/L: easy to read off the laptop screen and type on the phone.
CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
CODE_LENGTH = 8


def new_device_token() -> str:
    """256 random bits, URL-safe text (architecture §7)."""
    return secrets.token_urlsafe(32)


def new_pairing_code() -> str:
    return "".join(secrets.choice(CODE_ALPHABET) for _ in range(CODE_LENGTH))


def normalise_code(code: str) -> str:
    """Accept 'abcd-efgh', 'ABCD EFGH' and 'ABCDEFGH' as the same code."""
    return "".join(ch for ch in code.upper() if ch not in "- ")


def format_code(code: str) -> str:
    return f"{code[:4]}-{code[4:]}"


def hash_secret(value: str) -> str:
    return hashlib.sha256(value.encode("utf-8")).hexdigest()


def same_hash(a: str, b: str) -> bool:
    return hmac.compare_digest(a, b)

"""Laptop commands. Run from the backend folder:

    py -m app.cli pair            make a one-time pairing code
    py -m app.cli devices         list paired devices
    py -m app.cli revoke <id>     sign a device out (for example a lost phone)
"""

import argparse
import sys

from app.auth.pairing import create_pairing_code, list_devices, revoke_device
from app.auth.tokens import format_code
from app.config import ConfigError, get_settings
from app.db.database import connect


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(prog="py -m app.cli", description="PROJECTX backend commands")
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("pair", help="make a one-time pairing code")
    sub.add_parser("devices", help="list paired devices")
    revoke = sub.add_parser("revoke", help="sign a device out")
    revoke.add_argument("device_id", type=int)
    args = parser.parse_args(argv)

    try:
        settings = get_settings()
    except ConfigError as exc:
        print(exc, file=sys.stderr)
        return 1

    conn = connect(settings.database_path)
    try:
        if args.command == "pair":
            code, expires = create_pairing_code(conn, settings)
            local_expiry = expires.astimezone().strftime("%H:%M")
            print(f"Pairing code: {format_code(code)}")
            print(f"Valid until {local_expiry} ({settings.pairing_code_minutes} minutes), one use only.")
            print("Pairing a new phone signs out the one paired before.")
        elif args.command == "devices":
            devices = list_devices(conn)
            if not devices:
                print("No devices paired yet.")
            for d in devices:
                state = f"revoked {d.revoked_at}" if d.revoked_at else "active"
                print(f"{d.id}  {d.name}  paired {d.created_at}  {state}")
        elif args.command == "revoke":
            if revoke_device(conn, args.device_id):
                print(f"Device {args.device_id} revoked.")
            else:
                print(f"No active device with id {args.device_id}.", file=sys.stderr)
                return 1
    finally:
        conn.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

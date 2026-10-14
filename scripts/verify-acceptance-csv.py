"""Read the actual HTTP CSV artifacts created by the acceptance tests with an independent CSV parser.

This checks encoding, rows and numeric text. It does not claim native Excel/LibreOffice UI acceptance.
"""
import csv
import io
from pathlib import Path


def read_artifact(name: str) -> list[dict[str, str]]:
    path = Path(__file__).resolve().parent.parent / "backend" / "target" / "acceptance" / name
    raw = path.read_bytes()
    assert raw.startswith(b"\xef\xbb\xbf"), f"{name}: missing UTF-8 BOM"
    text = raw.decode("utf-8-sig")
    assert "\r\n" in text, f"{name}: missing CRLF row endings"
    reader = csv.DictReader(io.StringIO(text, newline=""), strict=True)
    rows = list(reader)
    assert rows and all(None not in row and all(value is not None for value in row.values()) for row in rows), f"{name}: invalid row shape"
    return rows


def main() -> None:
    voucher = read_artifact("voucher-journey.csv")
    assert len(voucher) == 1
    assert voucher[0]["code"] == "JOURNEY20"
    expected = {"paidBookings": 1, "paidSeats": 1, "discountGranted": 20000, "grossRevenue": 70000,
                "refundedAmount": 70000, "netRevenue": 0, "redemptions": 1, "restorations": 1}
    for field, amount in expected.items():
        assert int(voucher[0][field]) == amount, f"voucher-journey.csv: wrong {field}"
    audit = read_artifact("audit-journey.csv")
    assert len(audit) == 2
    assert set(audit[0]) == {"id", "createdAt", "actorId", "action", "entityType", "entityId", "scopeType", "cinemaId", "requestId"}
    assert {row["action"] for row in audit} == {"VOUCHER_REDEEMED", "VOUCHER_QUOTA_RESTORED"}
    assert all(row["scopeType"] == "CINEMA" for row in audit)
    security = read_artifact("report-security.csv")
    assert len(security) == 2
    literal = next(row for row in security if row["label"].startswith("'="))
    assert literal["label"] == "'=Phim Việt, \"vé\"\nDòng hai"
    assert literal["netRevenue"] == "-100000" and int(literal["netRevenue"]) == -100000
    print("CSV acceptance: 3 HTTP artifacts passed BOM/CRLF, strict CSV round-trip, Unicode/quotes/newline, formula text, signed integer and audit allowlist checks.")


if __name__ == "__main__":
    main()

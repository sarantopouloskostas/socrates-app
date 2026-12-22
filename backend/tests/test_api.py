"""End-to-end API tests for Socrates FastAPI backend."""
from __future__ import annotations

from datetime import datetime, timedelta, timezone

import pytest
from fastapi.testclient import TestClient
from sqlmodel import Session, SQLModel, create_engine
from sqlmodel.pool import StaticPool

from app.database import get_session
from app.main import app


@pytest.fixture(name="client")
def client_fixture():
    engine = create_engine(
        "sqlite://",
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )
    SQLModel.metadata.create_all(engine)

    def override_session():
        with Session(engine) as session:
            yield session

    app.dependency_overrides[get_session] = override_session
    with TestClient(app) as client:
        yield client
    app.dependency_overrides.clear()


def _auth_headers(client: TestClient, device_id: str = "android-test-device-1") -> dict[str, str]:
    resp = client.post("/api/v1/auth/device", json={"device_id": device_id})
    assert resp.status_code == 200
    token = resp.json()["access_token"]
    return {"Authorization": f"Bearer {token}"}


def test_health(client: TestClient):
    resp = client.get("/health")
    assert resp.status_code == 200
    assert resp.json()["status"] == "ok"


def test_device_auth_and_profile_roundtrip(client: TestClient):
    headers = _auth_headers(client)

    get_resp = client.get("/api/v1/profile", headers=headers)
    assert get_resp.status_code == 200
    assert get_resp.json()["daily_minutes"] == 60

    put_resp = client.put(
        "/api/v1/profile",
        headers=headers,
        json={
            "onboarded": True,
            "goal": "WORK",
            "difficulty": "MEDIUM",
            "daily_minutes": 90,
            "premium_preview": True,
            "dark_mode": True,
            "distractions": ["Instagram", "TikTok"],
        },
    )
    assert put_resp.status_code == 200
    body = put_resp.json()
    assert body["daily_minutes"] == 90
    assert body["dark_mode"] is True
    assert body["distractions"] == ["Instagram", "TikTok"]


def test_idempotent_sync_and_adaptive_coaching(client: TestClient):
    headers = _auth_headers(client)
    client.put(
        "/api/v1/profile",
        headers=headers,
        json={"onboarded": True, "goal": "STUDY", "difficulty": "MEDIUM", "daily_minutes": 60, "premium_preview": True},
    )

    now = datetime.now(timezone.utc)
    s1_ms = int((now - timedelta(hours=2)).timestamp() * 1000)
    s2_ms = int((now - timedelta(hours=1)).timestamp() * 1000)

    payload = {
        "sessions": [
            {
                "client_session_id": "sess-1",
                "technique": "DEEP",
                "status": "INTERRUPTED",
                "started_at_ms": s1_ms,
                "target_seconds": 3000,
                "elapsed_seconds": 900,
                "reason": "ANXIETY",
            },
            {
                "client_session_id": "sess-2",
                "technique": "DEEP",
                "status": "INTERRUPTED",
                "started_at_ms": s2_ms,
                "target_seconds": 3000,
                "elapsed_seconds": 1200,
                "reason": "ANXIETY",
            },
        ]
    }

    r1 = client.post("/api/v1/sessions/sync", headers=headers, json=payload)
    assert r1.status_code == 200
    assert r1.json() == {"upserted": 2, "total_sessions": 2}

    # Re-sending the same client_session_ids must remain idempotent (no duplicates)
    r2 = client.post("/api/v1/sessions/sync", headers=headers, json=payload)
    assert r2.status_code == 200
    assert r2.json()["total_sessions"] == 2

    # 2x ANXIETY should shorten 50' Deep Work to 40' (2400s) and give breathing advice
    plan = client.get("/api/v1/coaching/plan?technique=DEEP", headers=headers)
    assert plan.status_code == 200
    data = plan.json()
    assert data["recommended_minutes"] == 40
    assert data["dominant_reason"] == "ANXIETY"
    assert data["adapted"] is True
    assert "ανάσες" in data["suggestion"]


def test_weekly_recap_and_retention_cohort(client: TestClient):
    headers = _auth_headers(client, device_id="retention-user-1")
    now = datetime.now(timezone.utc)
    day0 = int((now - timedelta(days=22)).timestamp() * 1000)
    day8 = int((now - timedelta(days=14)).timestamp() * 1000)
    day22 = int(now.timestamp() * 1000)

    resp = client.post(
        "/api/v1/sessions/sync",
        headers=headers,
        json={
            "sessions": [
                {
                    "client_session_id": "d0",
                    "technique": "BASIC",
                    "status": "COMPLETED",
                    "started_at_ms": day0,
                    "target_seconds": 1500,
                    "elapsed_seconds": 1500,
                },
                {
                    "client_session_id": "d8",
                    "technique": "BASIC",
                    "status": "COMPLETED",
                    "started_at_ms": day8,
                    "target_seconds": 1500,
                    "elapsed_seconds": 1500,
                },
                {
                    "client_session_id": "d22",
                    "technique": "BASIC",
                    "status": "COMPLETED",
                    "started_at_ms": day22,
                    "target_seconds": 1500,
                    "elapsed_seconds": 1500,
                },
            ]
        },
    )
    assert resp.status_code == 200

    recap = client.get("/api/v1/recap/weekly", headers=headers)
    assert recap.status_code == 200
    assert recap.json()["total_minutes"] == 25
    assert recap.json()["completed_sessions"] == 1

    retention = client.get("/api/v1/analytics/retention")
    assert retention.status_code == 200
    cohort = retention.json()
    assert cohort["users_with_first_session"] == 1
    assert cohort["day_7_retained"] == 1
    assert cohort["day_21_retained"] == 1
    assert cohort["day_21_rate_pct"] == 100.0
    assert cohort["experiment_breakdown"]["SOCRATIC_PAUSE"]["day_21_rate_pct"] == 100.0
    assert cohort["experiment_breakdown"]["SOCRATIC_PAUSE"]["completion_rate_pct"] == 100.0
    assert cohort["circle_vs_solo"]["SOLO"]["users"] == 1


def test_study_circle_max_four_commitment_and_cheers(client: TestClient):
    h1 = _auth_headers(client, "circle-u1")
    h2 = _auth_headers(client, "circle-u2")
    h3 = _auth_headers(client, "circle-u3")
    h4 = _auth_headers(client, "circle-u4")
    h5 = _auth_headers(client, "circle-u5")

    created = client.post("/api/v1/circle/create", headers=h1, json={"name": "Εξεταστική Squad", "display_name": "Νίκος"})
    assert created.status_code == 200
    code = created.json()["invite_code"]
    assert code.startswith("SOC-")

    for hdr, name in [(h2, "Ελένη"), (h3, "Μαρία"), (h4, "Γιώργος")]:
        joined = client.post("/api/v1/circle/join", headers=hdr, json={"invite_code": code, "display_name": name})
        assert joined.status_code == 200

    # 5th member must be rejected (max 4 per circle)
    overflow = client.post("/api/v1/circle/join", headers=h5, json={"invite_code": code, "display_name": "Κώστας"})
    assert overflow.status_code == 409

    # Set commitment & live FOCUSING status
    st = client.post(
        "/api/v1/circle/status",
        headers=h1,
        json={"status": "FOCUSING", "commitment_text": "Τελειώνω κεφάλαιο 3"},
    )
    assert st.status_code == 200
    me = next(m for m in st.json()["members"] if m["is_me"])
    assert me["status"] == "FOCUSING"
    assert me["commitment_text"] == "Τελειώνω κεφάλαιο 3"

    # Friend sends a nudge; second nudge within 24h is rate-limited (429)
    u1_id = me["user_id"]
    c1 = client.post("/api/v1/circle/cheer", headers=h2, json={"to_user_id": u1_id, "kind": "NUDGE"})
    assert c1.status_code == 200
    c2 = client.post("/api/v1/circle/cheer", headers=h2, json={"to_user_id": u1_id, "kind": "NUDGE"})
    assert c2.status_code == 429

    # Applause has no daily block
    c3 = client.post("/api/v1/circle/cheer", headers=h2, json={"to_user_id": u1_id, "kind": "APPLAUD"})
    assert c3.status_code == 200

    # Personal Adaptive Coach uses ONLY the user's own stats (never mentions peers)
    plan = client.get("/api/v1/coaching/plan?technique=BASIC", headers=h2)
    assert plan.status_code == 200
    assert "Νίκος" not in plan.json()["suggestion"]
    assert plan.json()["completion_rate_pct"] == 0.0


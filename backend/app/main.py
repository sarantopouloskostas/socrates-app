"""Socrates Focus App — FastAPI entrypoint."""
from __future__ import annotations

from contextlib import asynccontextmanager
from datetime import datetime, timedelta, timezone
import secrets

from fastapi import Depends, FastAPI, HTTPException, Query, status
from fastapi.middleware.cors import CORSMiddleware
from sqlmodel import Session, select

from .auth import create_access_token, get_current_user
from .coaching import compute_coaching_plan, compute_retention_cohort, compute_weekly_recap
from .database import get_session, init_db
from .models import (
    AuthResponse,
    CheerKind,
    CircleCheer,
    CircleCheerRequest,
    CircleCheerView,
    CircleMember,
    CircleMemberView,
    CircleStatusRequest,
    CircleSummaryResponse,
    CoachingPlanResponse,
    CreateCircleRequest,
    DeviceAuthRequest,
    Difficulty,
    ExperimentGroup,
    FocusSession,
    Goal,
    JoinCircleRequest,
    LinkAccountRequest,
    MemberStatus,
    ProfilePayload,
    Reason,
    RetentionCohortResponse,
    SessionStatus,
    SessionSyncRequest,
    SessionSyncResponse,
    StudyCircle,
    Technique,
    User,
    UserProfile,
    WeeklyRecapResponse,
    utc_now,
)


@asynccontextmanager
async def lifespan(_app: FastAPI):
    init_db()
    yield


app = FastAPI(
    title="Socrates Focus API",
    description=(
        "Backend API για την εφαρμογή εστίασης Socrates (Offline-first session sync, "
        "Adaptive Coaching Engine, Weekly Recap & Day-7 / Day-21 Retention Analytics)."
    ),
    version="0.1.0",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


def _get_or_create_profile(db: Session, user_id: str) -> UserProfile:
    profile = db.get(UserProfile, user_id)
    if profile is None:
        profile = UserProfile(user_id=user_id)
        db.add(profile)
        db.commit()
        db.refresh(profile)
    return profile


def _profile_to_payload(profile: UserProfile) -> ProfilePayload:
    distractions = [item for item in profile.distractions_csv.split("|") if item] if profile.distractions_csv else []
    return ProfilePayload(
        onboarded=profile.onboarded,
        goal=Goal(profile.goal),
        difficulty=Difficulty(profile.difficulty),
        daily_minutes=profile.daily_minutes,
        premium_preview=profile.premium_preview,
        dark_mode=profile.dark_mode,
        distractions=distractions,
    )


@app.get("/health", tags=["System"])
def health() -> dict[str, str]:
    return {"status": "ok", "service": "socrates-api"}


# ---------------------------------------------------------------------------
# Authentication (Frictionless Device-ID + optional Account Upgrade)
# ---------------------------------------------------------------------------


@app.post("/api/v1/auth/device", response_model=AuthResponse, tags=["Auth"])
def auth_device(body: DeviceAuthRequest, db: Session = Depends(get_session)) -> AuthResponse:
    user = db.exec(select(User).where(User.device_id == body.device_id)).first()
    if user is None:
        assigned = (
            body.experiment_group.value
            if body.experiment_group
            else ExperimentGroup.SOCRATIC_PAUSE.value
        )
        user = User(
            device_id=body.device_id,
            display_name=body.display_name,
            experiment_group=assigned,
        )
        db.add(user)
        db.commit()
        db.refresh(user)
        _get_or_create_profile(db, user.id)
    elif body.experiment_group and user.experiment_group != body.experiment_group.value:
        user.experiment_group = body.experiment_group.value
        db.add(user)
        db.commit()
        db.refresh(user)
    token = create_access_token(user.id)
    return AuthResponse(
        access_token=token,
        user_id=user.id,
        device_id=user.device_id,
        email=user.email,
        experiment_group=ExperimentGroup(user.experiment_group),
    )


@app.post("/api/v1/auth/link", response_model=AuthResponse, tags=["Auth"])
def link_account(
    body: LinkAccountRequest,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> AuthResponse:
    user.email = body.email.strip().lower()
    if body.display_name:
        user.display_name = body.display_name.strip()
    db.add(user)
    db.commit()
    db.refresh(user)
    return AuthResponse(
        access_token=create_access_token(user.id),
        user_id=user.id,
        device_id=user.device_id,
        email=user.email,
    )


# ---------------------------------------------------------------------------
# User Profile
# ---------------------------------------------------------------------------


@app.get("/api/v1/profile", response_model=ProfilePayload, tags=["Profile"])
def read_profile(
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> ProfilePayload:
    return _profile_to_payload(_get_or_create_profile(db, user.id))


@app.put("/api/v1/profile", response_model=ProfilePayload, tags=["Profile"])
def update_profile(
    payload: ProfilePayload,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> ProfilePayload:
    profile = _get_or_create_profile(db, user.id)
    profile.onboarded = payload.onboarded
    profile.goal = payload.goal.value
    profile.difficulty = payload.difficulty.value
    profile.daily_minutes = payload.daily_minutes
    profile.premium_preview = payload.premium_preview
    profile.dark_mode = payload.dark_mode
    cleaned = [d.strip().replace("|", "") for d in payload.distractions if d.strip()][:10]
    profile.distractions_csv = "|".join(cleaned)
    profile.updated_at = utc_now()
    db.add(profile)
    db.commit()
    db.refresh(profile)
    return _profile_to_payload(profile)


# ---------------------------------------------------------------------------
# Offline-First Focus Session Sync
# ---------------------------------------------------------------------------


@app.post("/api/v1/sessions/sync", response_model=SessionSyncResponse, tags=["Sessions"])
def sync_sessions(
    body: SessionSyncRequest,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> SessionSyncResponse:
    upserted = 0
    for item in body.sessions:
        existing = db.exec(
            select(FocusSession).where(
                FocusSession.user_id == user.id,
                FocusSession.client_session_id == item.client_session_id,
            )
        ).first()
        if existing is None:
            record = FocusSession(
                user_id=user.id,
                client_session_id=item.client_session_id,
                technique=item.technique.value,
                status=item.status.value,
                started_at_ms=item.started_at_ms,
                target_seconds=item.target_seconds,
                ended_at_ms=item.ended_at_ms,
                elapsed_seconds=item.elapsed_seconds,
                reason=item.reason.value if item.reason else None,
            )
            db.add(record)
        else:
            existing.technique = item.technique.value
            existing.status = item.status.value
            existing.started_at_ms = item.started_at_ms
            existing.target_seconds = item.target_seconds
            existing.ended_at_ms = item.ended_at_ms
            existing.elapsed_seconds = item.elapsed_seconds
            existing.reason = item.reason.value if item.reason else None
            existing.synced_at = utc_now()
            db.add(existing)
        upserted += 1

    db.commit()
    all_user_sessions = db.exec(select(FocusSession).where(FocusSession.user_id == user.id)).all()
    return SessionSyncResponse(upserted=upserted, total_sessions=len(all_user_sessions))


@app.get("/api/v1/sessions", response_model=list[FocusSession], tags=["Sessions"])
def list_sessions(
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> list[FocusSession]:
    statement = (
        select(FocusSession)
        .where(FocusSession.user_id == user.id)
        .order_by(FocusSession.started_at_ms.desc())
    )
    return list(db.exec(statement).all())


# ---------------------------------------------------------------------------
# Adaptive Coaching & Weekly Recap
# ---------------------------------------------------------------------------


@app.get("/api/v1/coaching/plan", response_model=CoachingPlanResponse, tags=["Coaching"])
def get_coaching_plan(
    technique: Technique = Query(default=Technique.POMODORO),
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> CoachingPlanResponse:
    profile = _get_or_create_profile(db, user.id)
    user_sessions = list(
        db.exec(
            select(FocusSession)
            .where(FocusSession.user_id == user.id)
            .order_by(FocusSession.started_at_ms.desc())
        ).all()
    )
    reasons = [Reason(r.reason) for r in user_sessions if r.reason][:5]

    return compute_coaching_plan(
        technique=technique,
        profile=profile,
        recent_reasons=reasons,
        user_sessions=user_sessions,
    )


@app.get("/api/v1/recap/weekly", response_model=WeeklyRecapResponse, tags=["Coaching"])
def get_weekly_recap(
    weeks_ago: int = Query(default=0, ge=0, le=52),
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> WeeklyRecapResponse:
    sessions = db.exec(select(FocusSession).where(FocusSession.user_id == user.id)).all()
    return compute_weekly_recap(sessions=sessions, weeks_ago=weeks_ago)


# ---------------------------------------------------------------------------
# Focus Community / Study Circle (up to 4 friends, Co-op Quest & Cheers)
# ---------------------------------------------------------------------------

MAX_CIRCLE_MEMBERS = 4


def _generate_invite_code(db: Session) -> str:
    alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    for _ in range(20):
        suffix = "".join(secrets.choice(alphabet) for _ in range(4))
        code = f"SOC-{suffix}"
        if db.exec(select(StudyCircle).where(StudyCircle.invite_code == code)).first() is None:
            return code
    return f"SOC-{secrets.token_hex(2).upper()}"


def _member_weekly_and_streak(sessions: list[FocusSession]) -> tuple[int, int]:
    today = datetime.now(timezone.utc).date()
    monday = today - timedelta(days=today.weekday())
    valid = [
        s for s in sessions
        if s.technique != Technique.BREAK.value
        and s.status in (SessionStatus.COMPLETED.value, SessionStatus.INTERRUPTED.value)
        and s.elapsed_seconds > 0
    ]
    week_secs = 0
    days: set = set()
    for s in valid:
        d = datetime.fromtimestamp(s.started_at_ms / 1000.0, tz=timezone.utc).date()
        days.add(d)
        if d >= monday:
            week_secs += s.elapsed_seconds
    cursor = today if today in days else today - timedelta(days=1)
    streak = 0
    while cursor in days:
        streak += 1
        cursor -= timedelta(days=1)
    return week_secs // 60, streak


def _build_circle_summary(db: Session, circle: StudyCircle, viewer_id: str) -> CircleSummaryResponse:
    members = list(db.exec(select(CircleMember).where(CircleMember.circle_id == circle.id)).all())
    member_views: list[CircleMemberView] = []
    total_week_mins = 0
    for m in members:
        user_sessions = list(db.exec(select(FocusSession).where(FocusSession.user_id == m.user_id)).all())
        w_mins, streak = _member_weekly_and_streak(user_sessions)
        total_week_mins += w_mins
        member_views.append(
            CircleMemberView(
                user_id=m.user_id,
                display_name=m.display_name,
                status=MemberStatus(m.status),
                commitment_text=m.commitment_text,
                weekly_minutes=w_mins,
                streak_days=streak,
                is_me=(m.user_id == viewer_id),
            )
        )
    cheers = list(
        db.exec(
            select(CircleCheer)
            .where(CircleCheer.circle_id == circle.id)
            .order_by(CircleCheer.created_at.desc())
            .limit(8)
        ).all()
    )
    return CircleSummaryResponse(
        circle_id=circle.id,
        name=circle.name,
        invite_code=circle.invite_code,
        max_members=MAX_CIRCLE_MEMBERS,
        weekly_goal_minutes=max(120, len(members) * 120),
        weekly_completed_minutes=total_week_mins,
        members=member_views,
        recent_cheers=[
            CircleCheerView(
                id=c.id or 0,
                from_name=c.from_name,
                to_user_id=c.to_user_id,
                kind=CheerKind(c.kind),
                created_at_iso=c.created_at.isoformat(),
            )
            for c in cheers
        ],
    )


@app.post("/api/v1/circle/create", response_model=CircleSummaryResponse, tags=["Community"])
def create_circle(
    body: CreateCircleRequest,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> CircleSummaryResponse:
    existing_mem = db.exec(select(CircleMember).where(CircleMember.user_id == user.id)).first()
    if existing_mem is not None:
        db.delete(existing_mem)
        db.commit()
    circle = StudyCircle(name=body.name.strip(), invite_code=_generate_invite_code(db))
    db.add(circle)
    db.commit()
    db.refresh(circle)

    member = CircleMember(circle_id=circle.id, user_id=user.id, display_name=body.display_name.strip())
    user.display_name = body.display_name.strip()
    db.add(user)
    db.add(member)
    db.commit()
    return _build_circle_summary(db, circle, user.id)


@app.post("/api/v1/circle/join", response_model=CircleSummaryResponse, tags=["Community"])
def join_circle(
    body: JoinCircleRequest,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> CircleSummaryResponse:
    code = body.invite_code.strip().upper()
    circle = db.exec(select(StudyCircle).where(StudyCircle.invite_code == code)).first()
    if circle is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Δεν βρέθηκε παρέα με αυτόν τον κωδικό.")

    current_members = list(db.exec(select(CircleMember).where(CircleMember.circle_id == circle.id)).all())
    already_in = any(m.user_id == user.id for m in current_members)
    if not already_in and len(current_members) >= MAX_CIRCLE_MEMBERS:
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Η παρέα έχει συμπληρώσει τα 4 άτομα.")

    existing_mem = db.exec(select(CircleMember).where(CircleMember.user_id == user.id)).first()
    if existing_mem is not None and existing_mem.circle_id != circle.id:
        db.delete(existing_mem)
        db.commit()
        existing_mem = None

    if existing_mem is None:
        member = CircleMember(circle_id=circle.id, user_id=user.id, display_name=body.display_name.strip())
        db.add(member)
    else:
        existing_mem.display_name = body.display_name.strip()
        db.add(existing_mem)
    user.display_name = body.display_name.strip()
    db.add(user)
    db.commit()
    return _build_circle_summary(db, circle, user.id)


@app.get("/api/v1/circle", response_model=CircleSummaryResponse, tags=["Community"])
def get_my_circle(
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> CircleSummaryResponse:
    membership = db.exec(select(CircleMember).where(CircleMember.user_id == user.id)).first()
    if membership is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Δεν ανήκεις ακόμη σε κάποια παρέα.")
    circle = db.get(StudyCircle, membership.circle_id)
    if circle is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Η παρέα δεν βρέθηκε.")
    return _build_circle_summary(db, circle, user.id)


@app.post("/api/v1/circle/leave", tags=["Community"])
def leave_circle(
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> dict[str, str]:
    membership = db.exec(select(CircleMember).where(CircleMember.user_id == user.id)).first()
    if membership is not None:
        db.delete(membership)
        db.commit()
    return {"status": "left"}


@app.post("/api/v1/circle/status", response_model=CircleSummaryResponse, tags=["Community"])
def update_circle_status(
    body: CircleStatusRequest,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> CircleSummaryResponse:
    membership = db.exec(select(CircleMember).where(CircleMember.user_id == user.id)).first()
    if membership is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Δεν ανήκεις σε κάποια παρέα.")
    membership.status = body.status.value
    membership.commitment_text = body.commitment_text.strip() if body.commitment_text else None
    membership.session_ends_at_ms = body.session_ends_at_ms
    membership.updated_at = utc_now()
    db.add(membership)
    db.commit()
    circle = db.get(StudyCircle, membership.circle_id)
    assert circle is not None
    return _build_circle_summary(db, circle, user.id)


@app.post("/api/v1/circle/cheer", response_model=CircleCheerView, tags=["Community"])
def send_circle_cheer(
    body: CircleCheerRequest,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_session),
) -> CircleCheerView:
    me = db.exec(select(CircleMember).where(CircleMember.user_id == user.id)).first()
    if me is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Δεν ανήκεις σε κάποια παρέα.")
    target = db.exec(
        select(CircleMember).where(
            CircleMember.circle_id == me.circle_id,
            CircleMember.user_id == body.to_user_id,
        )
    ).first()
    if target is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Ο φίλος δεν βρέθηκε στην παρέα σου.")

    if body.kind == CheerKind.NUDGE:
        cutoff = utc_now() - timedelta(hours=24)
        recent_nudge = db.exec(
            select(CircleCheer).where(
                CircleCheer.circle_id == me.circle_id,
                CircleCheer.from_user_id == user.id,
                CircleCheer.to_user_id == body.to_user_id,
                CircleCheer.kind == CheerKind.NUDGE.value,
                CircleCheer.created_at >= cutoff,
            )
        ).first()
        if recent_nudge is not None:
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Έχεις ήδη στείλει σκούντημα «Ξεκινάμε;» σε αυτόν τον φίλο σήμερα.",
            )

    cheer = CircleCheer(
        circle_id=me.circle_id,
        from_user_id=user.id,
        from_name=me.display_name,
        to_user_id=body.to_user_id,
        kind=body.kind.value,
    )
    db.add(cheer)
    db.commit()
    db.refresh(cheer)
    return CircleCheerView(
        id=cheer.id or 0,
        from_name=cheer.from_name,
        to_user_id=cheer.to_user_id,
        kind=CheerKind(cheer.kind),
        created_at_iso=cheer.created_at.isoformat(),
    )


# ---------------------------------------------------------------------------
# Research & Retention Analytics (Day 1 / Day 7 / Day 21)
# ---------------------------------------------------------------------------


@app.get("/api/v1/analytics/retention", response_model=RetentionCohortResponse, tags=["Analytics"])
def get_retention_analytics(db: Session = Depends(get_session)) -> RetentionCohortResponse:
    users = db.exec(select(User)).all()
    sessions = db.exec(select(FocusSession)).all()
    circle_members = {m.user_id for m in db.exec(select(CircleMember)).all()}
    return compute_retention_cohort(users=users, sessions=sessions, circle_user_ids=circle_members)

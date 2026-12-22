"""SQLModel database tables and API request/response schemas."""
from __future__ import annotations

from datetime import datetime, timezone
from enum import Enum
from typing import Optional
from uuid import uuid4

from pydantic import BaseModel, Field as PydanticField
from sqlmodel import Field, SQLModel, UniqueConstraint


def utc_now() -> datetime:
    return datetime.now(timezone.utc)


class Goal(str, Enum):
    STUDY = "STUDY"
    WORK = "WORK"
    PERSONAL = "PERSONAL"


class Difficulty(str, Enum):
    SHORT = "SHORT"
    MEDIUM = "MEDIUM"
    LONG = "LONG"


class Technique(str, Enum):
    BASIC = "BASIC"
    POMODORO = "POMODORO"
    DEEP = "DEEP"
    FLOWTIME = "FLOWTIME"
    BREAK = "BREAK"


class SessionStatus(str, Enum):
    RUNNING = "RUNNING"
    REFLECTION = "REFLECTION"
    COMPLETED = "COMPLETED"
    INTERRUPTED = "INTERRUPTED"


class Reason(str, Enum):
    BOREDOM = "BOREDOM"
    ANXIETY = "ANXIETY"
    NOTIFICATION = "NOTIFICATION"
    OTHER = "OTHER"


class ExperimentGroup(str, Enum):
    SOCRATIC_PAUSE = "SOCRATIC_PAUSE"
    HARD_BLOCK = "HARD_BLOCK"


class MemberStatus(str, Enum):
    IDLE = "IDLE"
    FOCUSING = "FOCUSING"
    COMPLETED = "COMPLETED"
    STOPPED_EARLY = "STOPPED_EARLY"


class CheerKind(str, Enum):
    NUDGE = "NUDGE"
    APPLAUD = "APPLAUD"
    SUPPORT = "SUPPORT"


# ---------------------------------------------------------------------------
# Database Tables
# ---------------------------------------------------------------------------


class User(SQLModel, table=True):
    __tablename__ = "users"

    id: str = Field(default_factory=lambda: str(uuid4()), primary_key=True)
    device_id: str = Field(index=True, unique=True)
    email: Optional[str] = Field(default=None, index=True)
    display_name: Optional[str] = None
    experiment_group: str = Field(default=ExperimentGroup.SOCRATIC_PAUSE.value)
    created_at: datetime = Field(default_factory=utc_now)


class UserProfile(SQLModel, table=True):
    __tablename__ = "user_profiles"

    user_id: str = Field(primary_key=True, foreign_key="users.id")
    onboarded: bool = False
    goal: str = Goal.STUDY.value
    difficulty: str = Difficulty.MEDIUM.value
    daily_minutes: int = 60
    premium_preview: bool = False
    dark_mode: Optional[bool] = None
    distractions_csv: str = ""
    updated_at: datetime = Field(default_factory=utc_now)


class FocusSession(SQLModel, table=True):
    __tablename__ = "focus_sessions"
    __table_args__ = (UniqueConstraint("user_id", "client_session_id", name="uq_user_client_session"),)

    id: Optional[int] = Field(default=None, primary_key=True)
    user_id: str = Field(foreign_key="users.id", index=True)
    client_session_id: str = Field(index=True)
    technique: str
    status: str
    started_at_ms: int = Field(index=True)
    target_seconds: int
    ended_at_ms: Optional[int] = None
    elapsed_seconds: int = 0
    reason: Optional[str] = None
    synced_at: datetime = Field(default_factory=utc_now)


class StudyCircle(SQLModel, table=True):
    __tablename__ = "study_circles"

    id: str = Field(default_factory=lambda: str(uuid4()), primary_key=True)
    name: str
    invite_code: str = Field(index=True, unique=True)
    weekly_goal_minutes: int = 240
    created_at: datetime = Field(default_factory=utc_now)


class CircleMember(SQLModel, table=True):
    __tablename__ = "circle_members"

    id: Optional[int] = Field(default=None, primary_key=True)
    circle_id: str = Field(foreign_key="study_circles.id", index=True)
    user_id: str = Field(foreign_key="users.id", index=True, unique=True)
    display_name: str = "Μέλος"
    status: str = MemberStatus.IDLE.value
    commitment_text: Optional[str] = None
    session_ends_at_ms: Optional[int] = None
    updated_at: datetime = Field(default_factory=utc_now)


class CircleCheer(SQLModel, table=True):
    __tablename__ = "circle_cheers"

    id: Optional[int] = Field(default=None, primary_key=True)
    circle_id: str = Field(foreign_key="study_circles.id", index=True)
    from_user_id: str = Field(foreign_key="users.id")
    from_name: str
    to_user_id: str = Field(foreign_key="users.id", index=True)
    kind: str
    created_at: datetime = Field(default_factory=utc_now)


# ---------------------------------------------------------------------------
# API Schemas
# ---------------------------------------------------------------------------


class DeviceAuthRequest(BaseModel):
    device_id: str = PydanticField(min_length=4, max_length=128)
    display_name: Optional[str] = PydanticField(default=None, max_length=80)
    experiment_group: Optional[ExperimentGroup] = None


class LinkAccountRequest(BaseModel):
    email: str = PydanticField(min_length=5, max_length=254)
    display_name: Optional[str] = PydanticField(default=None, max_length=80)


class AuthResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user_id: str
    device_id: str
    email: Optional[str] = None
    experiment_group: ExperimentGroup = ExperimentGroup.SOCRATIC_PAUSE


class ProfilePayload(BaseModel):
    onboarded: bool = False
    goal: Goal = Goal.STUDY
    difficulty: Difficulty = Difficulty.MEDIUM
    daily_minutes: int = PydanticField(default=60, ge=5, le=480)
    premium_preview: bool = False
    dark_mode: Optional[bool] = None
    distractions: list[str] = PydanticField(default_factory=list, max_length=10)


class SessionSyncItem(BaseModel):
    client_session_id: str = PydanticField(min_length=1, max_length=128)
    technique: Technique
    status: SessionStatus
    started_at_ms: int = PydanticField(gt=0)
    target_seconds: int = PydanticField(ge=0, le=86400)
    ended_at_ms: Optional[int] = None
    elapsed_seconds: int = PydanticField(default=0, ge=0, le=86400)
    reason: Optional[Reason] = None


class SessionSyncRequest(BaseModel):
    sessions: list[SessionSyncItem] = PydanticField(default_factory=list, max_length=500)


class SessionSyncResponse(BaseModel):
    upserted: int
    total_sessions: int


class CoachingPlanResponse(BaseModel):
    technique: Technique
    recommended_seconds: int
    recommended_minutes: int
    suggestion: str
    dominant_reason: Optional[Reason] = None
    adapted: bool = False
    completion_rate_pct: float = 0.0
    avg_session_minutes: int = 0
    best_time_window: Optional[str] = None


class WeeklyRecapResponse(BaseModel):
    week_start: str
    week_end: str
    total_minutes: int
    completed_sessions: int
    total_sessions: int
    daily_minutes: list[int]
    interruption_reasons: dict[str, int]
    socrates_advice: str


class ExperimentMetrics(BaseModel):
    users: int
    completion_rate_pct: float
    day_7_rate_pct: float
    day_21_rate_pct: float


class RetentionCohortResponse(BaseModel):
    total_users: int
    users_with_first_session: int
    day_1_retained: int
    day_7_retained: int
    day_21_retained: int
    day_7_rate_pct: float
    day_21_rate_pct: float
    top_interruption_reasons: dict[str, int]
    experiment_breakdown: dict[str, ExperimentMetrics] = PydanticField(default_factory=dict)
    circle_vs_solo: dict[str, ExperimentMetrics] = PydanticField(default_factory=dict)


class CreateCircleRequest(BaseModel):
    name: str = PydanticField(min_length=2, max_length=40)
    display_name: str = PydanticField(min_length=1, max_length=32)


class JoinCircleRequest(BaseModel):
    invite_code: str = PydanticField(min_length=4, max_length=16)
    display_name: str = PydanticField(min_length=1, max_length=32)


class CircleStatusRequest(BaseModel):
    status: MemberStatus
    commitment_text: Optional[str] = PydanticField(default=None, max_length=80)
    session_ends_at_ms: Optional[int] = None


class CircleCheerRequest(BaseModel):
    to_user_id: str
    kind: CheerKind


class CircleMemberView(BaseModel):
    user_id: str
    display_name: str
    status: MemberStatus
    commitment_text: Optional[str] = None
    weekly_minutes: int = 0
    streak_days: int = 0
    is_me: bool = False


class CircleCheerView(BaseModel):
    id: int
    from_name: str
    to_user_id: str
    kind: CheerKind
    created_at_iso: str


class CircleSummaryResponse(BaseModel):
    circle_id: str
    name: str
    invite_code: str
    max_members: int = 4
    weekly_goal_minutes: int
    weekly_completed_minutes: int
    members: list[CircleMemberView]
    recent_cheers: list[CircleCheerView]

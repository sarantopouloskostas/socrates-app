"""Python Adaptive Coaching Engine, Weekly Recap & Retention (D1/D7/D21) Analytics."""
from __future__ import annotations

from collections import Counter
from datetime import date, datetime, timedelta, timezone
from typing import Iterable

from .models import (
    CoachingPlanResponse,
    Difficulty,
    ExperimentGroup,
    ExperimentMetrics,
    FocusSession,
    Goal,
    Reason,
    RetentionCohortResponse,
    SessionStatus,
    Technique,
    User,
    UserProfile,
    WeeklyRecapResponse,
)

BASE_MINUTES: dict[Technique, int] = {
    Technique.BASIC: 25,
    Technique.POMODORO: 25,
    Technique.DEEP: 50,
    Technique.FLOWTIME: 25,
    Technique.BREAK: 5,
}

DIFFICULTY_MULTIPLIER: dict[Difficulty, float] = {
    Difficulty.SHORT: 0.6,
    Difficulty.MEDIUM: 1.0,
    Difficulty.LONG: 1.2,
}

REASON_ORDER: list[Reason] = [
    Reason.BOREDOM,
    Reason.ANXIETY,
    Reason.NOTIFICATION,
    Reason.OTHER,
]


def _time_window_label(hour: int) -> str:
    if 6 <= hour < 12:
        return "Πρωί (06:00–12:00)"
    if 12 <= hour < 18:
        return "Απόγευμα (12:00–18:00)"
    if 18 <= hour < 24:
        return "Βράδυ (18:00–00:00)"
    return "Νύχτα (00:00–06:00)"


def compute_coaching_plan(
    technique: Technique,
    profile: UserProfile,
    recent_reasons: list[Reason],
    user_sessions: list[FocusSession] | None = None,
) -> CoachingPlanResponse:
    """Strictly personal adaptive coaching driven solely by the user's own history & statistics."""
    base = BASE_MINUTES[technique]
    history = [
        s for s in (user_sessions or [])
        if s.technique != Technique.BREAK.value
        and s.status in (SessionStatus.COMPLETED.value, SessionStatus.INTERRUPTED.value)
        and s.elapsed_seconds > 0
    ]
    history.sort(key=lambda s: s.started_at_ms, reverse=True)

    completed_count = sum(1 for s in history if s.status == SessionStatus.COMPLETED.value)
    completion_rate = round((completed_count / len(history)) * 100.0, 1) if history else 0.0
    avg_minutes = int(round((sum(s.elapsed_seconds for s in history) / len(history)) / 60.0)) if history else 0

    window_seconds: Counter[str] = Counter()
    for s in history:
        if s.status == SessionStatus.COMPLETED.value:
            hr = datetime.fromtimestamp(s.started_at_ms / 1000.0, tz=timezone.utc).hour
            window_seconds[_time_window_label(hr)] += s.elapsed_seconds
    best_window = window_seconds.most_common(1)[0][0] if window_seconds else None

    if not profile.premium_preview or technique in (Technique.BASIC, Technique.BREAK):
        if best_window:
            suggestion = f"Αποδίδεις καλύτερα το {best_window}. Κράτα ένα συγκεκριμένο βήμα για αυτά τα {base}′."
        else:
            suggestion = "Διάλεξε ένα συγκεκριμένο βήμα πριν πατήσεις έναρξη."
        return CoachingPlanResponse(
            technique=technique,
            recommended_seconds=base * 60,
            recommended_minutes=base,
            suggestion=suggestion,
            dominant_reason=None,
            adapted=False,
            completion_rate_pct=completion_rate,
            avg_session_minutes=avg_minutes,
            best_time_window=best_window,
        )

    difficulty = Difficulty(profile.difficulty)
    goal = Goal(profile.goal)
    starting = int(base * DIFFICULTY_MULTIPLIER[difficulty])

    window = recent_reasons[:5]
    counts = Counter(window)
    dominant: Reason | None = None
    if counts:
        top_reason, top_count = sorted(
            counts.items(),
            key=lambda kv: (-kv[1], REASON_ORDER.index(kv[0])),
        )[0]
        if top_count >= 2:
            dominant = top_reason

    consecutive_completed = 0
    for s in history:
        if s.status == SessionStatus.COMPLETED.value:
            consecutive_completed += 1
        else:
            break

    adapted = False
    if dominant in (Reason.BOREDOM, Reason.ANXIETY):
        minutes = max(5, int(starting * 0.8))
        adapted = True
    elif len(history) >= 3 and completion_rate < 50.0 and avg_minutes >= 5:
        # Tune duration closer to the user's real sustainable endurance
        minutes = max(5, min(starting, avg_minutes + 5))
        adapted = minutes != starting
    elif consecutive_completed >= 3:
        # Progressive overload: gently step up +5 minutes after 3 consecutive completions
        minutes = min(90, starting + 5)
        adapted = True
    else:
        minutes = max(5, starting)

    if dominant == Reason.BOREDOM:
        suggestion = f"Επαναλαμβανόμενη βαρεμάρα — ρυθμίζουμε το session στα {minutes}′ με ένα μικρό, σαφές ορόσημο."
    elif dominant == Reason.ANXIETY:
        suggestion = f"Πάρε τρεις αργές ανάσες και γράψε το πρώτο μικρό βήμα. Μειώσαμε τη διάρκεια στα {minutes}′."
    elif dominant == Reason.NOTIFICATION:
        suggestion = "Οι ειδοποιήσεις διέκοψαν τα τελευταία sessions σου. Απομάκρυνε το κινητό πριν αρχίσεις."
    elif consecutive_completed >= 3:
        suggestion = f"Ολοκλήρωσες {consecutive_completed} συνεχόμενα sessions — ανεβάζουμε τη διάρκεια στα {minutes}′."
    elif len(history) >= 3 and completion_rate < 50.0:
        suggestion = f"Ο μέσος χρόνος σου είναι {avg_minutes}′ — ξεκινάμε με στόχο {minutes}′ για να χτίσεις ρυθμό."
    elif best_window:
        suggestion = f"Τα στατιστικά σου δείχνουν καλύτερη απόδοση το {best_window}. Στόχος: {minutes}′."
    else:
        suggestion = {
            Goal.STUDY: "Διάλεξε μία έννοια που θέλεις να κατανοήσεις.",
            Goal.WORK: "Όρισε ένα παραδοτέο για αυτό το session.",
            Goal.PERSONAL: "Διάλεξε μία μικρή εργασία που έχει σημασία για σένα.",
        }[goal]

    return CoachingPlanResponse(
        technique=technique,
        recommended_seconds=minutes * 60,
        recommended_minutes=minutes,
        suggestion=suggestion,
        dominant_reason=dominant,
        adapted=adapted,
        completion_rate_pct=completion_rate,
        avg_session_minutes=avg_minutes,
        best_time_window=best_window,
    )


def compute_weekly_recap(
    sessions: Iterable[FocusSession],
    weeks_ago: int = 0,
    today: date | None = None,
) -> WeeklyRecapResponse:
    ref_day = today or datetime.now(timezone.utc).date()
    monday = ref_day - timedelta(days=ref_day.weekday()) - timedelta(weeks=max(0, weeks_ago))
    sunday = monday + timedelta(days=6)

    daily_seconds = [0] * 7
    reason_counts: Counter[str] = Counter()
    total_sessions = 0
    completed_sessions = 0

    for item in sessions:
        if item.technique == Technique.BREAK.value:
            continue
        if item.status not in (SessionStatus.COMPLETED.value, SessionStatus.INTERRUPTED.value):
            continue
        session_day = datetime.fromtimestamp(item.started_at_ms / 1000.0, tz=timezone.utc).date()
        if not (monday <= session_day <= sunday):
            continue
        idx = (session_day - monday).days
        daily_seconds[idx] += max(0, item.elapsed_seconds)
        total_sessions += 1
        if item.status == SessionStatus.COMPLETED.value:
            completed_sessions += 1
        if item.reason:
            reason_counts[item.reason] += 1

    total_minutes = sum(daily_seconds) // 60
    dominant = reason_counts.most_common(1)[0][0] if reason_counts else None

    if total_sessions == 0:
        advice = "Ολοκλήρωσε το πρώτο σου session αυτή την εβδομάδα για να δεις προτάσεις."
    elif dominant == Reason.ANXIETY.value:
        advice = "Οι περισσότερες διακοπές οφείλονται σε άγχος. Ξεκίνα με μικρότερα sessions."
    elif dominant == Reason.BOREDOM.value:
        advice = "Η βαρεμάρα ήταν ο κύριος λόγος διακοπής. Όρισε ένα σαφές ορόσημο ανά 20 λεπτά."
    elif dominant == Reason.NOTIFICATION.value:
        advice = "Οι ειδοποιήσεις διέκοψαν τα sessions σου. Απομάκρυνε το κινητό πριν αρχίσεις."
    else:
        advice = "Σταθερός ρυθμός αυτή την εβδομάδα. Κράτα τον ίδιο ημερήσιο στόχο."

    return WeeklyRecapResponse(
        week_start=monday.isoformat(),
        week_end=sunday.isoformat(),
        total_minutes=total_minutes,
        completed_sessions=completed_sessions,
        total_sessions=total_sessions,
        daily_minutes=[sec // 60 for sec in daily_seconds],
        interruption_reasons=dict(reason_counts),
        socrates_advice=advice,
    )


def compute_retention_cohort(
    users: Iterable[User],
    sessions: Iterable[FocusSession],
    circle_user_ids: set[str] | None = None,
) -> RetentionCohortResponse:
    """Measures D1, D7, and D21 retention overall, by A/B experiment_group, and Circle vs Solo."""
    user_list = list(users)
    session_list = list(sessions)
    in_circle = circle_user_ids or set()
    group_by_user = {u.id: u.experiment_group or ExperimentGroup.SOCRATIC_PAUSE.value for u in user_list}

    days_by_user: dict[str, set[date]] = {}
    completed_by_group: Counter[str] = Counter()
    total_by_group: Counter[str] = Counter()
    completed_by_social: Counter[str] = Counter()
    total_by_social: Counter[str] = Counter()
    reason_counts: Counter[str] = Counter()

    for s in session_list:
        if s.technique == Technique.BREAK.value:
            continue
        if s.status not in (SessionStatus.COMPLETED.value, SessionStatus.INTERRUPTED.value):
            continue
        day = datetime.fromtimestamp(s.started_at_ms / 1000.0, tz=timezone.utc).date()
        days_by_user.setdefault(s.user_id, set()).add(day)
        grp = group_by_user.get(s.user_id, ExperimentGroup.SOCRATIC_PAUSE.value)
        social = "CIRCLE" if s.user_id in in_circle else "SOLO"
        total_by_group[grp] += 1
        total_by_social[social] += 1
        if s.status == SessionStatus.COMPLETED.value:
            completed_by_group[grp] += 1
            completed_by_social[social] += 1
        if s.reason:
            reason_counts[s.reason] += 1

    users_with_first = 0
    d1 = 0
    d7 = 0
    d21 = 0
    group_active: Counter[str] = Counter()
    group_d7: Counter[str] = Counter()
    group_d21: Counter[str] = Counter()
    social_active: Counter[str] = Counter()
    social_d7: Counter[str] = Counter()
    social_d21: Counter[str] = Counter()

    for uid, user_days in days_by_user.items():
        if not user_days:
            continue
        users_with_first += 1
        grp = group_by_user.get(uid, ExperimentGroup.SOCRATIC_PAUSE.value)
        social = "CIRCLE" if uid in in_circle else "SOLO"
        group_active[grp] += 1
        social_active[social] += 1
        first_day = min(user_days)
        offsets = {(d - first_day).days for d in user_days}
        if any(delta >= 1 for delta in offsets):
            d1 += 1
        if any(delta >= 7 for delta in offsets):
            d7 += 1
            group_d7[grp] += 1
            social_d7[social] += 1
        if any(delta >= 21 for delta in offsets):
            d21 += 1
            group_d21[grp] += 1
            social_d21[social] += 1

    def _metrics(keys: tuple[str, ...], active_c: Counter[str], d7_c: Counter[str], d21_c: Counter[str], comp_c: Counter[str], tot_c: Counter[str]) -> dict[str, ExperimentMetrics]:
        out: dict[str, ExperimentMetrics] = {}
        for k in keys:
            act = active_c[k]
            tot = tot_c[k]
            out[k] = ExperimentMetrics(
                users=act,
                completion_rate_pct=round((comp_c[k] / tot) * 100.0, 1) if tot else 0.0,
                day_7_rate_pct=round((d7_c[k] / act) * 100.0, 1) if act else 0.0,
                day_21_rate_pct=round((d21_c[k] / act) * 100.0, 1) if act else 0.0,
            )
        return out

    denom = max(1, users_with_first)
    return RetentionCohortResponse(
        total_users=len(user_list),
        users_with_first_session=users_with_first,
        day_1_retained=d1,
        day_7_retained=d7,
        day_21_retained=d21,
        day_7_rate_pct=round((d7 / denom) * 100.0, 1) if users_with_first else 0.0,
        day_21_rate_pct=round((d21 / denom) * 100.0, 1) if users_with_first else 0.0,
        top_interruption_reasons=dict(reason_counts.most_common()),
        experiment_breakdown=_metrics(
            (ExperimentGroup.SOCRATIC_PAUSE.value, ExperimentGroup.HARD_BLOCK.value),
            group_active, group_d7, group_d21, completed_by_group, total_by_group,
        ),
        circle_vs_solo=_metrics(
            ("CIRCLE", "SOLO"),
            social_active, social_d7, social_d21, completed_by_social, total_by_social,
        ),
    )

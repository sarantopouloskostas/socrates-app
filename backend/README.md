# Socrates Backend (Python + FastAPI + PostgreSQL)

Backend API για την εφαρμογή εστίασης **Socrates**:
- Frictionless Authentication με Device ID + JWT (`/api/v1/auth/device`) και προαιρετική σύνδεση email (`/api/v1/auth/link`).
- Offline-first συγχρονισμός προφίλ (`/api/v1/profile`) και συνεδριών (`/api/v1/sessions/sync`).
- Python Adaptive Coaching Engine (`/api/v1/coaching/plan`) και εβδομαδιαία ανασκόπηση (`/api/v1/recap/weekly`).
- Μετρήσεις Retention **Day 1 / Day 7 / Day 21** (`/api/v1/analytics/retention`) για την αξιολόγηση της διατήρησης χρηστών.

## Γρήγορη εκτέλεση σε Windows (χωρίς Docker)

Από τον φάκελο `backend/`:

```powershell
.\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

Άνοιξε το διαδραστικό Swagger UI στο `http://localhost:8000/docs`.

## Εκτέλεση Tests

```powershell
.\.venv\Scripts\python.exe -m pytest -v
```

## Σύνδεση με PostgreSQL (Supabase / Neon / Docker)

Αντέγραψε το `.env.example` σε `.env` και βάλε το `DATABASE_URL` της PostgreSQL βάσης σου (ή τρέξε `docker compose up --build`).

"""Application configuration loaded from environment variables / .env."""
from __future__ import annotations

import os
from dataclasses import dataclass
from pathlib import Path

from dotenv import load_dotenv

_BACKEND_DIR = Path(__file__).resolve().parent.parent
load_dotenv(_BACKEND_DIR / ".env")


@dataclass(frozen=True)
class Settings:
    database_url: str = os.getenv("DATABASE_URL", f"sqlite:///{(_BACKEND_DIR / 'socrates.db').as_posix()}")
    jwt_secret: str = os.getenv("JWT_SECRET", "socrates-dev-secret-change-in-production")
    jwt_algorithm: str = "HS256"
    jwt_expire_days: int = int(os.getenv("JWT_EXPIRE_DAYS", "30"))
    environment: str = os.getenv("ENVIRONMENT", "development")


settings = Settings()

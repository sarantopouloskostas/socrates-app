@echo off
cd /d "%~dp0"
echo Starting Socrates FastAPI server on http://localhost:8000/docs ...
start "" "http://localhost:8000/docs"
.\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
pause

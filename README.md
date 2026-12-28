# AI Career Mentor for Students

A full-stack career guidance application for resume parsing, role targeting, Gemini-assisted analysis, roadmaps, opportunities, interview preparation, and career chat.

## Stack

- React/Vite frontend
- Java 21 + Spring Boot 4 backend
- FastAPI resume parser using pypdf/python-docx
- H2 for development; MySQL for production
- Gemini API (optional, configured in Spring environment)

## Run locally

1. Resume parser:
   `cd resume-parser && venv\Scripts\python.exe -m uvicorn app.main:app --reload --port 8000`
2. Backend:
   `cd backend && C:\Tools\Maven\apache-maven-3.9.11\bin\mvn.cmd spring-boot:run`
3. Frontend:
   `cd frontend && npm run dev`

Open `http://localhost:5173`.

## Configuration

Copy `.env.example` and set `GEMINI_API_KEY`, `GEMINI_MODEL`, database variables, and `JWT_SECRET`. The application runs with an H2 development database and rule-based fallback analysis when Gemini is not configured. For MySQL set `DB_URL=jdbc:mysql://localhost:3306/ai_career_mentor`, credentials, and `DDL_AUTO=update`.

The parser should run before uploading resumes. Scanned/image-only PDFs are rejected with a clear OCR limitation.

## Tests

- Parser: `cd resume-parser && venv\Scripts\python.exe -m pytest -q`
- Backend: `cd backend && C:\Tools\Maven\apache-maven-3.9.11\bin\mvn.cmd test`
- Frontend: `cd frontend && npm run build`

## Limitations

- Real Gemini calls require a valid key and supported model.
- OCR for scanned PDFs is not implemented.
- Job opportunities are admin-managed/general suggestions; the project does not fabricate vacancies.

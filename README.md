# AI Career Mentor for Students

A full-stack, AI-powered career guidance web application for students and administrators featuring PDF/DOCX resume parsing, Google Gemini AI career and skill-gap analysis, personalized learning roadmaps with progress tracking, job and internship opportunities, interview preparation, and a context-aware AI career chatbot.

## Architecture

```
React + Vite (:5173)  --->  Spring Boot 4 / Java 21 (:8080)  --->  MySQL 8.0 (ai_career_mentor)
                                  |                  |
                                  v                  v
                       FastAPI Resume Parser    Google Gemini API
                             (:8000)             (Server-side only)
```

- **Frontend (`frontend/`)**: React 19, React Router, Axios, responsive custom CSS (`http://127.0.0.1:5173`).
- **Backend (`backend/`)**: Java 21, Spring Boot 4, Spring Security (JWT + BCrypt), Spring Data JPA (`http://127.0.0.1:8080`).
- **Resume Parser (`resume-parser/`)**: Python 3.14, FastAPI, Uvicorn, `pypdf`, `python-docx` (`http://127.0.0.1:8000`).
- **Database (`database/`)**: MySQL 8.0 (`ai_career_mentor`, 10 tables) for production/live execution; isolated in-memory H2 for automated Maven integration tests.

## Folder Structure

```
AI-Careee-Mentor/
├── backend/                  # Spring Boot REST API, security, JPA entities, tests
├── database/                 # MySQL schema, seed data, and migration notes
├── documentation/            # Architecture and API reference
├── frontend/                 # React + Vite single-page application
├── resume-parser/            # FastAPI PDF & DOCX text extraction service + pytest suite
├── .env.example              # Required environment variable template (no secrets)
└── README.md
```

## Environment Variables

Configure these environment variables (or copy `.env.example` into your local environment — never commit `.env` or secret values):

| Variable | Purpose |
|---|---|
| `SPRING_PROFILES_ACTIVE` | Set to `mysql` for MySQL 8.0 (defaults to `h2` if unset) |
| `DB_URL` | JDBC MySQL URL (defaults to `jdbc:mysql://localhost:3306/ai_career_mentor?...`) |
| `DB_USERNAME` | MySQL username |
| `DB_PASSWORD` | MySQL password |
| `DDL_AUTO` | Set to `validate` when verifying against existing MySQL schema |
| `JWT_SECRET` | HMAC-SHA256 signing secret (at least 32 characters) |
| `JWT_EXPIRATION_MS` | Token lifetime in milliseconds (default `86400000`) |
| `GEMINI_API_KEY` | Google Gemini API key (server-side only; never exposed to frontend) |
| `GEMINI_MODEL` | Gemini model identifier (e.g., `gemini-2.0-flash` or configured model) |
| `RESUME_PARSER_URL` | FastAPI parser base URL (default `http://127.0.0.1:8000`) |
| `INITIAL_ADMIN_EMAIL` | Initial administrator email provisioned on startup if absent |
| `INITIAL_ADMIN_PASSWORD` | Initial administrator password (BCrypt-hashed on creation) |

## Database Setup (MySQL 8.0)

1. Ensure MySQL 8.0 is running on port `3306`.
2. Run [`database/schema.sql`](database/schema.sql) and [`database/seed.sql`](database/seed.sql) for initial setup on a fresh database (never run destructive DDL on an existing populated database).
3. Run the backend with `SPRING_PROFILES_ACTIVE=mysql` and `DDL_AUTO=validate`.

## Starting All Three Services

1. **Resume Parser (`http://127.0.0.1:8000`)**:
   ```powershell
   cd resume-parser
   .\venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000
   ```
   Health check: `GET http://127.0.0.1:8000/health`

2. **Backend API (`http://127.0.0.1:8080`)**:
   ```powershell
   cd backend
   $env:SPRING_PROFILES_ACTIVE="mysql"
   $env:DDL_AUTO="validate"
   C:\Tools\Maven\apache-maven-3.9.11\bin\mvn.cmd spring-boot:run
   ```
   Health check: `GET http://127.0.0.1:8080/api/health`

3. **Frontend (`http://127.0.0.1:5173`)**:
   ```powershell
   cd frontend
   npm run dev -- --host 127.0.0.1 --port 5173
   ```

## Student & Admin Workflows

### Student Workflow
1. Register or sign in (`/login`) -> lands on Student Dashboard (`/dashboard`).
2. Update academic and personal details on My Profile (`/profile`).
3. Open Resume & Career Analysis (`/resume`), upload a PDF or DOCX resume (<= 5 MB), select a target job role, and submit together for FastAPI text extraction + Gemini AI analysis.
4. Review matched vs. missing skills and coverage score on Skill Gap Analysis (`/skills`).
5. Generate and track milestone progress on Learning Roadmap (`/roadmap`).
6. Search, filter, inspect details, and bookmark openings on Job Opportunities (`/opportunities`) and Saved Opportunities (`/saved`).
7. Generate categorized role- and resume-aware practice questions on Interview Preparation (`/interview`).
8. Chat with the context-aware AI Career Chatbot (`/chat`).

### Admin Workflow
1. Sign in with administrator credentials -> lands on Admin Dashboard (`/admin`).
2. View platform statistics and manage Job Roles, Skills, and Learning Resources.
3. Inspect registered students and activity summaries on Student Overview (`/admin/students`).
4. Create, search, edit (full form modal), toggle active status, and safely delete listings on Opportunity Management (`/admin/opportunities`).

## Testing Instructions

- **Resume Parser (`pytest`)**:
  ```powershell
  cd resume-parser
  .\venv\Scripts\python.exe -m pytest -v
  ```
- **Backend (`mvn test` — runs against isolated in-memory H2)**:
  ```powershell
  cd backend
  $env:SPRING_PROFILES_ACTIVE="test"
  C:\Tools\Maven\apache-maven-3.9.11\bin\mvn.cmd test
  ```
- **Frontend Production Build**:
  ```powershell
  cd frontend
  npm run build
  ```

## Known Limitations

- **Scanned/Image PDFs**: OCR is not implemented; image-only PDFs with insufficient selectable text are rejected with HTTP `422` and a clear explanation.
- **Gemini Dependency**: Career analysis, personalized roadmap generation, interview question generation, and AI chat require a valid `GEMINI_API_KEY` and supported `GEMINI_MODEL`; when unavailable, endpoints explicitly report `503 Service Unavailable` rather than fabricating AI responses.
- **Interview Sessions & Chat History Persistence**: Under the preserved 10-table MySQL schema (`DDL_AUTO=validate`), interview practice progress and chat history are persisted per authenticated user in browser storage; an optional additive SQL script is provided in [`database/migration/V2__proposed_student_profile_and_history.sql`](database/migration/V2__proposed_student_profile_and_history.sql) if server-side persistence across devices is added later.

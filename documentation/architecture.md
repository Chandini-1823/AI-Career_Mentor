# Architecture & API Overview

## System Components

1. **React SPA (`frontend/`)**: Communicates with the Spring Boot backend via Axios with JWT `Authorization: Bearer <token>` headers. Never holds Gemini API keys or database credentials.
2. **Spring Boot REST API (`backend/`)**: Handles authentication (`UserDetailsService`, `AuthenticationManager`, `BCryptPasswordEncoder`, HMAC-SHA256 JWT), role-based authorization (`STUDENT` vs `ADMIN`), validation, multipart forwarding to FastAPI, Gemini API invocation, and MySQL persistence via Spring Data JPA.
3. **FastAPI Resume Parser (`resume-parser/`)**: Isolated microservice validating PDF/DOCX uploads (MIME type, extension, magic bytes, 5 MB limit, >= 40 extracted characters) and extracting text with `pypdf` and `python-docx`.
4. **MySQL 8.0 (`ai_career_mentor`)**: Preserves the 10 application tables: `users`, `job_roles`, `career_roadmaps`, `roadmap_items`, `job_opportunities`, `saved_opportunities`, `resumes`, `resume_analyses`, `learning_resources`, `skills`.

## Main API Endpoints

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| GET | `/api/health` | Public | Backend liveness check |
| POST | `/api/auth/register` | Public | Register a new `STUDENT` account |
| POST | `/api/auth/login` | Public | Authenticate student or admin and return JWT |
| GET | `/api/auth/me` | Authenticated | Return current authenticated user summary |
| GET | `/api/job-roles` | Public | List active target job roles |
| GET | `/api/ai/status` | Authenticated | Report whether Gemini API is configured |
| GET / PUT | `/api/profile` | Student/Auth | View and update personal/academic profile + connected career stats |
| POST | `/api/resumes/upload` | Student/Auth | Parse and store a PDF/DOCX resume |
| GET | `/api/resumes`, `/api/resumes/{id}` | Student (owner) | List or inspect owned resumes |
| POST | `/api/analysis/upload-and-analyze` | Student/Auth | Combined resume upload + FastAPI parse + Gemini role analysis |
| POST | `/api/analysis/{resumeId}?role=...` | Student (owner) | Analyze an existing uploaded resume against a target role |
| GET | `/api/analysis`, `/api/analysis/latest`, `/api/analysis/{id}` | Student (owner) | Retrieve saved career & skill-gap analyses |
| GET / POST / DELETE | `/api/roadmaps`, `/api/roadmaps/generate`, `/api/roadmaps/{id}` | Student (owner) | List, generate, and manage personalized learning roadmaps |
| PATCH | `/api/roadmaps/items/{itemId}/status` | Student (owner) | Toggle completion progress on a roadmap milestone |
| GET | `/api/opportunities`, `/api/opportunities/{id}` | Student/Auth | Search/filter active opportunities and view details |
| POST / DELETE / GET | `/api/opportunities/{id}/save`, `/api/opportunities/saved` | Student/Auth | Save, unsave, and list bookmarked opportunities |
| POST / GET | `/api/interview/generate`, `/api/interview/questions` | Student/Auth | Generate categorized Gemini interview questions with resume context |
| POST | `/api/chat` | Student/Auth | Context-aware AI career mentor chat |
| GET | `/api/admin/dashboard` | `ADMIN` | Platform summary metrics |
| GET | `/api/admin/students` | `ADMIN` | Safe student overview DTOs (no password hashes) |
| GET / POST / PUT / DELETE | `/api/admin/opportunities`, `/api/admin/roles`, `/api/admin/skills`, `/api/admin/resources` | `ADMIN` | Full catalog and opportunity management |

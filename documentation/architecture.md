# Architecture

React → Spring Boot REST API → Python resume parser and/or Gemini API → JPA/MySQL.

The resume parser is isolated in FastAPI. Spring Boot validates uploads, forwards multipart files to FastAPI, stores extracted text, invokes Gemini for analysis, and persists application records. Gemini API calls originate only from Spring.

# Main API

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Student registration |
| POST | `/api/auth/login` | Login and JWT |
| GET/PUT | `/api/profile` | Student profile |
| POST | `/api/resumes/upload` | Upload and parse resume |
| GET | `/api/resumes` | Student resumes |
| GET | `/api/job-roles` | Active roles |
| POST | `/api/analysis/{resumeId}?role=...` | Analyze resume |
| GET | `/api/roadmaps` | Roadmaps |
| PATCH | `/api/roadmaps/items/{itemId}/status` | Update progress |
| GET | `/api/opportunities` | Listings |
| POST | `/api/interview/generate` | Generate interview prompts |
| POST | `/api/chat` | Career chatbot |

# Database

JPA entities include `User`, `JobRole`, `Resume`, `ResumeAnalysis`, and `JobOpportunity`. Run `database/schema.sql` and `database/seed.sql` for MySQL. Hibernate can create/update development tables automatically.

# Database migrations

No destructive or unapproved schema changes were applied to `ai_career_mentor`.

All ten JPA-managed tables (`users`, `job_roles`, `career_roadmaps`, `roadmap_items`, `job_opportunities`, `saved_opportunities`, `resumes`, `resume_analyses`, `learning_resources`, `skills`) are preserved in `ai_career_mentor`, and backend verification runs with `SPRING_PROFILES_ACTIVE=mysql` and `DDL_AUTO=validate`.

`V2__proposed_student_profile_and_history.sql` is provided strictly as a proposed additive migration for optional future enhancements (dedicated `users.target_job_role`, `users.skills_summary`, `users.career_interests`, `interview_sessions`, and `chat_messages`). Do not run it until explicitly approved.

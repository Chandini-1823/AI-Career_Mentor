-- Proposed optional additive migration (NOT applied automatically)
-- Preserves all 10 existing tables and records while adding server-side storage
-- for student skills/interests/target role, interview practice sessions, and chatbot history.

ALTER TABLE users
  ADD COLUMN IF NOT EXISTS target_job_role VARCHAR(150) NULL,
  ADD COLUMN IF NOT EXISTS skills_summary VARCHAR(2000) NULL,
  ADD COLUMN IF NOT EXISTS career_interests VARCHAR(1000) NULL;

CREATE TABLE IF NOT EXISTS interview_sessions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  target_role VARCHAR(150) NOT NULL,
  questions_json MEDIUMTEXT NOT NULL,
  completed_indices VARCHAR(500) NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_interview_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS chat_messages (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  sender VARCHAR(20) NOT NULL,
  message_text MEDIUMTEXT NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_chat_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;

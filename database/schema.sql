CREATE DATABASE IF NOT EXISTS ai_career_mentor CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE ai_career_mentor;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  full_name VARCHAR(150) NOT NULL,
  email VARCHAR(190) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(30) NOT NULL DEFAULT 'STUDENT',
  phone_number VARCHAR(30),
  college_name VARCHAR(150),
  degree VARCHAR(100),
  branch VARCHAR(100),
  graduation_year INT,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS job_roles (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(150) NOT NULL,
  description VARCHAR(2000),
  active BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_job_role_name (name)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS career_roadmaps (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  student_id BIGINT NOT NULL,
  title VARCHAR(255) NOT NULL,
  target_role VARCHAR(255),
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_roadmap_student FOREIGN KEY (student_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS roadmap_items (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  roadmap_id BIGINT NOT NULL,
  phase VARCHAR(255),
  topic VARCHAR(255) NOT NULL,
  description VARCHAR(2000),
  priority VARCHAR(30),
  estimated_duration VARCHAR(100),
  learning_resource VARCHAR(1000),
  practical_task VARCHAR(2000),
  mini_project VARCHAR(2000),
  completed BOOLEAN NOT NULL DEFAULT FALSE,
  CONSTRAINT fk_roadmap_item_roadmap FOREIGN KEY (roadmap_id) REFERENCES career_roadmaps(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS job_opportunities (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  title VARCHAR(255) NOT NULL,
  company VARCHAR(255),
  location VARCHAR(255),
  type_name VARCHAR(50),
  description VARCHAR(2000),
  active BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS saved_opportunities (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  opportunity_id BIGINT NOT NULL,
  saved_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_saved_user_opportunity (user_id, opportunity_id),
  CONSTRAINT fk_saved_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_saved_opportunity FOREIGN KEY (opportunity_id) REFERENCES job_opportunities(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS resumes (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  original_filename VARCHAR(255),
  extracted_text MEDIUMTEXT,
  uploaded_at DATETIME(6),
  CONSTRAINT fk_resume_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS resume_analyses (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  resume_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  target_role VARCHAR(255),
  result_json MEDIUMTEXT,
  CONSTRAINT fk_analysis_resume FOREIGN KEY (resume_id) REFERENCES resumes(id),
  CONSTRAINT fk_analysis_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS learning_resources (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  title VARCHAR(255) NOT NULL,
  provider VARCHAR(255),
  url VARCHAR(255),
  skill VARCHAR(255),
  active BIT(1) NOT NULL DEFAULT b'1'
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS skills (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(255) NOT NULL,
  active BIT(1) NOT NULL DEFAULT b'1',
  UNIQUE KEY uk_skill_name (name)
) ENGINE=InnoDB;

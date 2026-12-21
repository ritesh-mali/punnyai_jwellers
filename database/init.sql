-- PUNNYAI JEWELERS — Local MySQL 8 Database Bootstrap
-- Run as a privileged MySQL user before starting the Spring Boot backend:
--   mysql -u root -p < database/init.sql

CREATE DATABASE IF NOT EXISTS punnyai_jewelers
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

-- Schema tables and versioned migrations are managed automatically by Flyway
-- under backend/src/main/resources/db/migration/

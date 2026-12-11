-- Phase 10 (UC-44 to UC-49): admin note on reports, and the initial system settings.

ALTER TABLE reports
  ADD COLUMN admin_note TEXT NULL;

-- Each value is stored as {"value": ...}, the same shape as audit_logs.details.
INSERT IGNORE INTO system_settings (setting_key, value) VALUES
  ('site_name', JSON_OBJECT('value', 'Recruitment System')),
  ('default_job_publish_days', JSON_OBJECT('value', 30)),
  ('max_job_publish_days', JSON_OBJECT('value', 90)),
  ('max_resume_file_size_mb', JSON_OBJECT('value', 5)),
  ('max_active_resumes', JSON_OBJECT('value', 10));

-- Decision P9-12: when each job alert was last checked, so the scheduler only looks at jobs published after it.
-- NULL means "not checked yet"; the scheduler then uses created_at.
ALTER TABLE job_alerts ADD COLUMN last_checked_at DATETIME(6) NULL;

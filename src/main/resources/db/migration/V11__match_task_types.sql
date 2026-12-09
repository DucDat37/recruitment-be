-- UC-29 to UC-33 (phase 7): task types that recruitment-ai uses to score resumes and jobs against each other.
-- MATCH (from V1) stays unused: pairs are scored per resume and per job (see docs/plan-uc-29-33-matching-goi-y.md, Q2).

-- The CHECK goes first: MySQL does not let the ENUM column change while the CHECK on it still exists.
ALTER TABLE ai_processing_jobs DROP CHECK chk_ai_jobs_targets;

ALTER TABLE ai_processing_jobs
  MODIFY COLUMN task_type ENUM('PARSE_RESUME','EMBED_RESUME','EMBED_JOB','MATCH','MATCH_RESUME','MATCH_JOB') NOT NULL;

ALTER TABLE ai_processing_jobs
  ADD CONSTRAINT chk_ai_jobs_targets CHECK (
       (task_type IN ('PARSE_RESUME','EMBED_RESUME') AND resume_id IS NOT NULL)
    OR (task_type = 'EMBED_JOB' AND job_id IS NOT NULL)
    OR (task_type = 'MATCH' AND resume_id IS NOT NULL AND job_id IS NOT NULL)
    OR (task_type = 'MATCH_RESUME' AND resume_id IS NOT NULL)
    OR (task_type = 'MATCH_JOB' AND job_id IS NOT NULL)
  );

-- Active resumes parsed and embedded before phase 7 are queued for scoring once (same approach as V7).
INSERT INTO ai_processing_jobs (id, resume_id, task_type, status)
SELECT UUID(), r.id, 'MATCH_RESUME', 'QUEUED'
FROM resumes r
WHERE r.deleted_at IS NULL
  AND r.parse_status = 'DONE'
  AND EXISTS (SELECT 1 FROM resume_embeddings e WHERE e.resume_id = r.id)
  AND NOT EXISTS (SELECT 1 FROM ai_processing_jobs j
                  WHERE j.resume_id = r.id AND j.task_type = 'MATCH_RESUME');

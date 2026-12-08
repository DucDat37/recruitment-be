-- UC-19: queue PARSE_RESUME for resumes uploaded before phase 5. New uploads get their job from ResumeService.
-- Only active resumes still PENDING that never had a PARSE_RESUME job (see docs/ai-service-contract.md).
INSERT INTO ai_processing_jobs (id, resume_id, task_type, status)
SELECT UUID(), r.id, 'PARSE_RESUME', 'QUEUED'
FROM resumes r
WHERE r.deleted_at IS NULL
  AND r.parse_status = 'PENDING'
  AND NOT EXISTS (SELECT 1 FROM ai_processing_jobs j
                  WHERE j.resume_id = r.id AND j.task_type = 'PARSE_RESUME');

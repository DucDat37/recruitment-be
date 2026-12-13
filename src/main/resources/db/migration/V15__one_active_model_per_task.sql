-- Contract section 5: at most one ACTIVE model version per task.
-- Keep the newest ACTIVE row of each task and retire the older ones, so the unique index below can be added.
UPDATE model_versions mv
JOIN (
    SELECT task, MAX(id) AS keep_id
    FROM model_versions
    WHERE status = 'ACTIVE'
    GROUP BY task
) newest ON newest.task = mv.task
SET mv.status = 'RETIRED'
WHERE mv.status = 'ACTIVE' AND mv.id <> newest.keep_id;

-- active_task is NULL for every row that is not ACTIVE. A unique index allows many NULLs,
-- so only one ACTIVE row can exist per task.
-- TiDB rejects an index over a generated column created in the same ALTER, so split them.
ALTER TABLE model_versions
    ADD COLUMN active_task VARCHAR(32) GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN task END) VIRTUAL;

ALTER TABLE model_versions
    ADD UNIQUE KEY uq_model_versions_one_active (active_task);

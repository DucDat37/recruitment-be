-- UC-08: an alias text may point to only one skill. The database enforces it so that two concurrent
-- requests cannot attach the same alias to different skills. The per-skill unique key from V1 stays.
ALTER TABLE skill_aliases
  ADD CONSTRAINT uq_skill_aliases_alias UNIQUE (alias);

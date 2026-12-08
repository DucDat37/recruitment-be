-- UC-27: keyword and location search for job postings.
-- recruitment-be writes both columns on every save, in the normalized form of SkillNormalizer (no Vietnamese
-- diacritics, "đ" as "d", lowercase, single spaces), and searches them with LIKE. FULLTEXT is not used: TiDB, the
-- deployment database, cannot use FULLTEXT indexes outside TiDB Cloud Starter, InnoDB FULLTEXT drops the many
-- two-letter Vietnamese words, and TiDB's default collation is accent and case sensitive.
-- The jobs table has no rows before phase 6, so nothing needs to be filled in here.

ALTER TABLE jobs
  ADD COLUMN search_text MEDIUMTEXT NULL AFTER benefits,
  ADD COLUMN location_search VARCHAR(250) NULL AFTER location;

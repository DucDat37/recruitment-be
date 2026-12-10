-- UC-34 to UC-38 (phase 8): a candidate opts in before recruiters can see them among non-applicants.
-- Default FALSE, so no existing profile becomes visible without its owner's consent.
ALTER TABLE candidate_profiles
  ADD COLUMN discoverable BOOLEAN NOT NULL DEFAULT FALSE;

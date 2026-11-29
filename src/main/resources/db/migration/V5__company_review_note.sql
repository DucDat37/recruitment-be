-- UC-10: reason an administrator gives when rejecting or suspending a company.
-- Shown to the recruiter until the company is edited and sent for review again.
ALTER TABLE companies
  ADD COLUMN review_note VARCHAR(500) NULL AFTER status;

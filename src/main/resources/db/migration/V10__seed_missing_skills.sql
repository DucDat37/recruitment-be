-- Phase 7 (matching): skills that the sample job postings of experiment M7.0 use but the dictionary lacked.
-- Without them the Tester and Accounting postings had no known skill at all, so their skill score was always 0.
-- Names and aliases use the normalized form produced by SkillNormalizer. As in V8, rows that already exist are skipped.

INSERT INTO skills (name, normalized_name, category)
SELECT v.name, v.normalized_name, v.category
FROM (
  SELECT 'SQL' AS name, 'sql' AS normalized_name, 'Cơ sở dữ liệu' AS category
  UNION ALL SELECT 'Jira', 'jira', 'Công cụ & DevOps'
  UNION ALL SELECT 'Manual Testing', 'manual testing', 'Kiểm thử'
  UNION ALL SELECT 'Test Case', 'test case', 'Kiểm thử'
  UNION ALL SELECT 'Postman', 'postman', 'Kiểm thử'
  UNION ALL SELECT 'Business Analysis', 'business analysis', 'Kiến trúc & phương pháp'
  UNION ALL SELECT 'UML', 'uml', 'Kiến trúc & phương pháp'
  UNION ALL SELECT 'Microsoft Excel', 'microsoft excel', 'Công cụ & DevOps'
  UNION ALL SELECT 'Kế toán', 'ke toan', 'Nghiệp vụ & kế toán'
  UNION ALL SELECT 'MISA', 'misa', 'Nghiệp vụ & kế toán'
) AS v
WHERE NOT EXISTS (SELECT 1 FROM skills s WHERE s.normalized_name = v.normalized_name);

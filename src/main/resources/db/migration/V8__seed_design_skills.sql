-- UC-08: design and front-end skills, found missing while testing phase 5 (a web designer's resume matched
-- no skill). Names and aliases use the normalized form produced by SkillNormalizer.
-- Some databases already hold these rows, added through the admin API by docs/dev-add-design-skills.ps1,
-- so every insert skips rows that exist. An alias is also skipped when its text is already a skill name
-- or an alias of another skill, as SkillService requires.

INSERT INTO skills (name, normalized_name, category)
SELECT v.name, v.normalized_name, v.category
FROM (
  SELECT 'UI/UX Design' AS name, 'ui/ux design' AS normalized_name, 'Thiết kế' AS category
  UNION ALL SELECT 'Typography', 'typography', 'Thiết kế'
  UNION ALL SELECT 'Color Theory', 'color theory', 'Thiết kế'
  UNION ALL SELECT 'Adobe Photoshop', 'adobe photoshop', 'Thiết kế'
  UNION ALL SELECT 'Adobe Illustrator', 'adobe illustrator', 'Thiết kế'
  UNION ALL SELECT 'Adobe XD', 'adobe xd', 'Thiết kế'
  UNION ALL SELECT 'Web Accessibility', 'web accessibility', 'Thiết kế'
  UNION ALL SELECT 'HTML', 'html', 'Front-end'
  UNION ALL SELECT 'CSS', 'css', 'Front-end'
  UNION ALL SELECT 'Responsive Design', 'responsive design', 'Front-end'
  UNION ALL SELECT 'Front-end Development', 'front-end development', 'Front-end'
  UNION ALL SELECT 'SEO', 'seo', 'Marketing'
) AS v
WHERE NOT EXISTS (SELECT 1 FROM skills s WHERE s.normalized_name = v.normalized_name);

INSERT INTO skill_aliases (skill_id, alias)
SELECT s.id, v.alias
FROM (
  SELECT 'ui/ux design' AS skill, 'ui/ux' AS alias
  UNION ALL SELECT 'ui/ux design', 'ux/ui'
  UNION ALL SELECT 'ui/ux design', 'ui ux'
  UNION ALL SELECT 'ui/ux design', 'ux ui'
  UNION ALL SELECT 'ui/ux design', 'ui design'
  UNION ALL SELECT 'ui/ux design', 'ux design'
  UNION ALL SELECT 'ui/ux design', 'thiet ke ui/ux'
  UNION ALL SELECT 'color theory', 'colour theory'
  UNION ALL SELECT 'color theory', 'ly thuyet mau sac'
  UNION ALL SELECT 'adobe photoshop', 'photoshop'
  UNION ALL SELECT 'adobe illustrator', 'illustrator'
  UNION ALL SELECT 'web accessibility', 'accessibility'
  UNION ALL SELECT 'web accessibility', 'wcag'
  UNION ALL SELECT 'web accessibility', 'a11y'
  UNION ALL SELECT 'html', 'html5'
  UNION ALL SELECT 'css', 'css3'
  UNION ALL SELECT 'responsive design', 'responsive web design'
  UNION ALL SELECT 'responsive design', 'thiet ke responsive'
  UNION ALL SELECT 'front-end development', 'front-end'
  UNION ALL SELECT 'front-end development', 'frontend'
  UNION ALL SELECT 'front-end development', 'front end'
  UNION ALL SELECT 'seo', 'seo fundamentals'
  UNION ALL SELECT 'seo', 'search engine optimization'
  UNION ALL SELECT 'seo', 'toi uu hoa cong cu tim kiem'
) AS v
JOIN skills s ON s.normalized_name = v.skill
WHERE NOT EXISTS (SELECT 1 FROM skill_aliases a WHERE a.alias = v.alias)
  AND NOT EXISTS (SELECT 1 FROM skills n WHERE n.normalized_name = v.alias);

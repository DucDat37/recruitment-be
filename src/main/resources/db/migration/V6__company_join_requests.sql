-- UC-11: requests from recruiters to join an existing company.
CREATE TABLE company_join_requests (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  company_id      BIGINT UNSIGNED NOT NULL,
  user_id         BIGINT UNSIGNED NOT NULL,
  full_name       VARCHAR(150)    NOT NULL,
  job_title       VARCHAR(120)    NULL,
  phone           VARCHAR(30)     NULL,
  message         VARCHAR(500)    NULL,
  status          ENUM('PENDING','APPROVED','REJECTED','CANCELLED') NOT NULL DEFAULT 'PENDING',
  review_note     VARCHAR(500)    NULL,
  reviewed_by     BIGINT UNSIGNED NULL,
  reviewed_at     DATETIME(6)     NULL,
  created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  -- Equals user_id only while the request is PENDING, so the UNIQUE key allows one pending request per user.
  pending_user_id BIGINT UNSIGNED GENERATED ALWAYS AS (IF(status = 'PENDING', user_id, NULL)) STORED,
  PRIMARY KEY (id),
  UNIQUE KEY uq_join_requests_one_pending (pending_user_id),
  KEY idx_join_requests_company_status (company_id, status, created_at),
  KEY idx_join_requests_user (user_id, created_at),
  CONSTRAINT fk_join_requests_company FOREIGN KEY (company_id)
    REFERENCES companies (id) ON DELETE CASCADE,
  -- RESTRICT, not CASCADE: MySQL rejects CASCADE or SET NULL on a base column of a stored generated column.
  CONSTRAINT fk_join_requests_user FOREIGN KEY (user_id)
    REFERENCES users (id) ON DELETE RESTRICT,
  CONSTRAINT fk_join_requests_reviewer FOREIGN KEY (reviewed_by)
    REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB;

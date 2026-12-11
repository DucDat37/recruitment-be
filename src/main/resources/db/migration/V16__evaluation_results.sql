-- Evaluation of the matching model (UC-50, phase 11): Precision@K, Recall@K and NDCG@K per matching model version and K.
-- recruitment-ai writes one row per (model version, K) once a day; recruitment-be only reads it (UC-51, UC-52).
CREATE TABLE evaluation_results (
  id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  model_version_id    BIGINT UNSIGNED NOT NULL,
  k                   INT UNSIGNED    NOT NULL,
  precision_at_k      DECIMAL(6,5)    NOT NULL,
  recall_at_k         DECIMAL(6,5)    NOT NULL,
  ndcg_at_k           DECIMAL(6,5)    NOT NULL,
  sample_size         INT UNSIGNED    NOT NULL,
  excluded_candidates INT UNSIGNED    NOT NULL,
  computed_at         DATETIME(6)     NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_evaluation_results_version_k (model_version_id, k),
  CONSTRAINT chk_evaluation_k CHECK (k IN (5, 10, 20)),
  CONSTRAINT chk_evaluation_precision CHECK (precision_at_k >= 0 AND precision_at_k <= 1),
  CONSTRAINT chk_evaluation_recall CHECK (recall_at_k >= 0 AND recall_at_k <= 1),
  CONSTRAINT chk_evaluation_ndcg CHECK (ndcg_at_k >= 0 AND ndcg_at_k <= 1),
  CONSTRAINT fk_evaluation_model FOREIGN KEY (model_version_id)
    REFERENCES model_versions (id) ON DELETE CASCADE
) ENGINE=InnoDB;

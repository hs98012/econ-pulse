CREATE TABLE term_news_sync_statuses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    economic_term_id BIGINT NOT NULL,
    last_query VARCHAR(100) NOT NULL,
    last_successful_synced_at DATETIME(6) NOT NULL,
    last_result_count INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_term_news_sync_statuses_term UNIQUE (economic_term_id),
    CONSTRAINT fk_term_news_sync_statuses_term FOREIGN KEY (economic_term_id) REFERENCES economic_terms (id),
    CONSTRAINT chk_term_news_sync_statuses_result_count CHECK (last_result_count >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

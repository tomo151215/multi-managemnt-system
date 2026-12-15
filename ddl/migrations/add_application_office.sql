-- 既存DB専用。既存案件の事業所は未指定のままとし、企業との対応を複合外部キーで保証する。
ALTER TABLE company_office
    ADD UNIQUE KEY uq_company_office_owner (company_id, office_id);
ALTER TABLE job_application
    ADD COLUMN office_id BIGINT UNSIGNED NULL COMMENT '応募先事業所ID' AFTER company_id,
    ADD KEY ix_application_office (company_id, office_id),
    ADD CONSTRAINT fk_application_office FOREIGN KEY (company_id, office_id)
        REFERENCES company_office (company_id, office_id);

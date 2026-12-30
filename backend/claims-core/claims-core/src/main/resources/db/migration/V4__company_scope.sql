-- Add company_id to business tables for explicit tenant scoping / easier isolation audits.

ALTER TABLE import_row ADD COLUMN company_id BIGINT;
UPDATE import_row r SET company_id = b.company_id FROM import_batch b WHERE r.batch_id = b.id;
ALTER TABLE import_row ALTER COLUMN company_id SET NOT NULL;
ALTER TABLE import_row ADD CONSTRAINT import_row_company_fk FOREIGN KEY (company_id) REFERENCES company (id);
CREATE INDEX import_row_company_idx ON import_row (company_id, batch_id);

ALTER TABLE claim_event ADD COLUMN company_id BIGINT;
UPDATE claim_event e SET company_id = c.company_id FROM claim c WHERE e.claim_id = c.id;
ALTER TABLE claim_event ALTER COLUMN company_id SET NOT NULL;
ALTER TABLE claim_event ADD CONSTRAINT claim_event_company_fk FOREIGN KEY (company_id) REFERENCES company (id);
CREATE INDEX claim_event_company_idx ON claim_event (company_id, created_at DESC);

ALTER TABLE assessment ADD COLUMN company_id BIGINT;
UPDATE assessment a SET company_id = c.company_id FROM claim c WHERE a.claim_id = c.id;
ALTER TABLE assessment ALTER COLUMN company_id SET NOT NULL;
ALTER TABLE assessment ADD CONSTRAINT assessment_company_fk FOREIGN KEY (company_id) REFERENCES company (id);
CREATE INDEX assessment_company_idx ON assessment (company_id, claim_id);

ALTER TABLE assessment_line ADD COLUMN company_id BIGINT;
UPDATE assessment_line al SET company_id = a.company_id FROM assessment a WHERE al.assessment_id = a.id;
ALTER TABLE assessment_line ALTER COLUMN company_id SET NOT NULL;
ALTER TABLE assessment_line ADD CONSTRAINT assessment_line_company_fk FOREIGN KEY (company_id) REFERENCES company (id);
CREATE INDEX assessment_line_company_idx ON assessment_line (company_id, assessment_id);

ALTER TABLE claim_document ADD COLUMN company_id BIGINT;
UPDATE claim_document d SET company_id = c.company_id FROM claim c WHERE d.claim_id = c.id;
ALTER TABLE claim_document ALTER COLUMN company_id SET NOT NULL;
ALTER TABLE claim_document ADD CONSTRAINT claim_document_company_fk FOREIGN KEY (company_id) REFERENCES company (id);
CREATE INDEX claim_document_company_idx ON claim_document (company_id, claim_id);

-- Helpful indexes for isolation/lookup patterns
CREATE INDEX IF NOT EXISTS claim_number_seq_company_idx ON claim_number_seq (company_id);
CREATE INDEX IF NOT EXISTS policy_company_idx ON policy (company_id);
CREATE INDEX IF NOT EXISTS app_user_company_idx ON app_user (company_id);
CREATE INDEX IF NOT EXISTS branch_company_idx ON branch (company_id);
CREATE INDEX IF NOT EXISTS import_batch_company_sha_idx ON import_batch (company_id, file_sha256);

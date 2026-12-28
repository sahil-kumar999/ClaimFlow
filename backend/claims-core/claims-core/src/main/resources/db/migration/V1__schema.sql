CREATE TABLE company (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(16) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL
);

CREATE TABLE branch (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES company (id),
    code VARCHAR(16) NOT NULL,
    name VARCHAR(120) NOT NULL,
    UNIQUE (company_id, code)
);

CREATE TABLE app_user (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES company (id),
    username VARCHAR(80) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    full_name VARCHAR(160) NOT NULL,
    licence_no VARCHAR(40),
    role VARCHAR(40) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE user_branch (
    user_id BIGINT NOT NULL REFERENCES app_user (id),
    branch_id BIGINT NOT NULL REFERENCES branch (id),
    PRIMARY KEY (user_id, branch_id)
);

CREATE TABLE approval_limit (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES company (id),
    role VARCHAR(40) NOT NULL,
    max_amount NUMERIC(14, 2) NOT NULL,
    UNIQUE (company_id, role)
);

CREATE TABLE policy (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES company (id),
    branch_id BIGINT NOT NULL REFERENCES branch (id),
    policy_number VARCHAR(64) NOT NULL,
    insured_name VARCHAR(200) NOT NULL,
    mobile VARCHAR(15),
    registration_number VARCHAR(20) NOT NULL,
    make_model VARCHAR(200),
    manufacture_year INT NOT NULL,
    idv NUMERIC(14, 2) NOT NULL,
    cover_type VARCHAR(32) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    ncb INT,
    addons VARCHAR(200) NOT NULL DEFAULT '',
    fingerprint VARCHAR(64) NOT NULL,
    loaded_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT policy_dates CHECK (end_date >= start_date),
    UNIQUE (company_id, policy_number)
);

CREATE INDEX policy_reg_idx ON policy (company_id, registration_number);
CREATE INDEX policy_mobile_idx ON policy (company_id, mobile);

CREATE TABLE import_batch (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES company (id),
    file_name VARCHAR(255) NOT NULL,
    file_sha256 VARCHAR(64) NOT NULL,
    storage_path VARCHAR(400) NOT NULL,
    status VARCHAR(20) NOT NULL,
    total_rows INT NOT NULL DEFAULT 0,
    loaded_count INT NOT NULL DEFAULT 0,
    corrected_count INT NOT NULL DEFAULT 0,
    unchanged_count INT NOT NULL DEFAULT 0,
    left_out_count INT NOT NULL DEFAULT 0,
    error_message VARCHAR(500),
    started_by BIGINT NOT NULL REFERENCES app_user (id),
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    finished_at TIMESTAMP(6) WITH TIME ZONE
);

CREATE TABLE import_row (
    id BIGSERIAL PRIMARY KEY,
    batch_id BIGINT NOT NULL REFERENCES import_batch (id),
    row_number INT NOT NULL,
    policy_number VARCHAR(64),
    disposition VARCHAR(24) NOT NULL,
    detail VARCHAR(800) NOT NULL
);

CREATE INDEX import_row_batch_idx ON import_row (batch_id, row_number);

CREATE TABLE claim (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES company (id),
    branch_id BIGINT NOT NULL REFERENCES branch (id),
    policy_id BIGINT NOT NULL REFERENCES policy (id),
    claim_number VARCHAR(40) NOT NULL,
    sequence_number INT NOT NULL,
    financial_year VARCHAR(9) NOT NULL,
    stage VARCHAR(32) NOT NULL,
    date_of_loss DATE NOT NULL,
    reported_on DATE NOT NULL,
    registration_number VARCHAR(20) NOT NULL,
    vehicle_class VARCHAR(20) NOT NULL,
    engine_cc INT,
    voluntary_excess NUMERIC(14, 2) NOT NULL DEFAULT 0,
    manager_note VARCHAR(500),
    incident_note VARCHAR(1000) NOT NULL,
    garage_name VARCHAR(160),
    settlement_mode VARCHAR(20) NOT NULL,
    assigned_surveyor_id BIGINT REFERENCES app_user (id),
    created_by BIGINT NOT NULL REFERENCES app_user (id),
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT claim_reported CHECK (reported_on >= date_of_loss),
    UNIQUE (company_id, claim_number),
    UNIQUE (company_id, branch_id, financial_year, sequence_number)
);

CREATE INDEX claim_company_idx ON claim (company_id, created_at DESC);
CREATE INDEX claim_surveyor_idx ON claim (assigned_surveyor_id);
CREATE INDEX claim_branch_idx ON claim (company_id, branch_id);

CREATE TABLE claim_number_seq (
    company_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    financial_year VARCHAR(9) NOT NULL,
    last_number INT NOT NULL,
    PRIMARY KEY (company_id, branch_id, financial_year)
);

CREATE TABLE claim_event (
    id BIGSERIAL PRIMARY KEY,
    claim_id BIGINT NOT NULL REFERENCES claim (id),
    event_type VARCHAR(24) NOT NULL,
    from_stage VARCHAR(32),
    to_stage VARCHAR(32),
    summary VARCHAR(500) NOT NULL,
    actor_id BIGINT NOT NULL REFERENCES app_user (id),
    branch_id BIGINT NOT NULL REFERENCES branch (id),
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

CREATE INDEX claim_event_claim_idx ON claim_event (claim_id, id);

CREATE TABLE assessment (
    id BIGSERIAL PRIMARY KEY,
    claim_id BIGINT NOT NULL REFERENCES claim (id),
    version_no INT NOT NULL,
    assessor_id BIGINT NOT NULL REFERENCES app_user (id),
    zero_dep_applied BOOLEAN NOT NULL,
    vehicle_age_label VARCHAR(160) NOT NULL,
    compulsory_excess NUMERIC(14, 2) NOT NULL,
    voluntary_excess NUMERIC(14, 2) NOT NULL,
    gross_claimed NUMERIC(14, 2) NOT NULL,
    admissible NUMERIC(16, 6) NOT NULL,
    payable NUMERIC(14, 2) NOT NULL,
    repair_over_75 BOOLEAN NOT NULL,
    payable_over_idv BOOLEAN NOT NULL,
    stopped BOOLEAN NOT NULL,
    explanation TEXT NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    UNIQUE (claim_id, version_no)
);

CREATE TABLE assessment_line (
    id BIGSERIAL PRIMARY KEY,
    assessment_id BIGINT NOT NULL REFERENCES assessment (id),
    line_no INT NOT NULL,
    line_type VARCHAR(16) NOT NULL,
    part_name VARCHAR(160) NOT NULL,
    material VARCHAR(16),
    claimed NUMERIC(14, 2) NOT NULL,
    dep_percent NUMERIC(5, 2) NOT NULL,
    admissible NUMERIC(16, 6) NOT NULL,
    remarks VARCHAR(240),
    explanation VARCHAR(500) NOT NULL
);

CREATE TABLE claim_document (
    id BIGSERIAL PRIMARY KEY,
    claim_id BIGINT NOT NULL REFERENCES claim (id),
    doc_type VARCHAR(40) NOT NULL,
    detected_type VARCHAR(80) NOT NULL,
    byte_size BIGINT NOT NULL,
    storage_key VARCHAR(80) NOT NULL UNIQUE,
    uploaded_by BIGINT NOT NULL REFERENCES app_user (id),
    uploaded_at TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

CREATE INDEX claim_document_claim_idx ON claim_document (claim_id);

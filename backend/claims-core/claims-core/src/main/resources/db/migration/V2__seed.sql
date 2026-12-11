INSERT INTO company (code, name) VALUES
    ('SGI', 'Sahyadri General Insurance Company Limited'),
    ('WCG', 'Western Coast General Insurance');

INSERT INTO branch (company_id, code, name)
SELECT id, 'PNQ', 'Pune' FROM company WHERE code = 'SGI';
INSERT INTO branch (company_id, code, name)
SELECT id, 'KOP', 'Kolhapur' FROM company WHERE code = 'SGI';
INSERT INTO branch (company_id, code, name)
SELECT id, 'PAN', 'Panaji' FROM company WHERE code = 'WCG';

INSERT INTO approval_limit (company_id, role, max_amount)
SELECT id, 'CLAIMS_OFFICER', 50000.00 FROM company;
INSERT INTO approval_limit (company_id, role, max_amount)
SELECT id, 'CLAIMS_MANAGER', 200000.00 FROM company;

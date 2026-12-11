ALTER TABLE expense
    ADD COLUMN related_to_type VARCHAR(20) NOT NULL DEFAULT 'SHOP',
    ADD COLUMN related_party_name VARCHAR(150),
    ADD COLUMN employee_id UUID REFERENCES employee(id) ON DELETE SET NULL,
    ADD COLUMN customer_id UUID REFERENCES customer(id) ON DELETE SET NULL,
    ADD CONSTRAINT chk_expense_related_to_type CHECK (related_to_type IN ('SHOP', 'STAFF', 'CUSTOMER'));

CREATE INDEX idx_expense_related_to_type ON expense(related_to_type, expense_date DESC);

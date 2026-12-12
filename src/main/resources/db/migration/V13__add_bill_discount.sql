ALTER TABLE bill
    ADD COLUMN bill_discount NUMERIC(12, 2) NOT NULL DEFAULT 0.00
    CONSTRAINT chk_bill_discount_nonneg CHECK (bill_discount >= 0);

ALTER TABLE bill_revision
    ADD COLUMN bill_discount NUMERIC(12, 2) NOT NULL DEFAULT 0.00
    CONSTRAINT chk_bill_rev_discount_nonneg CHECK (bill_discount >= 0);

ALTER TABLE bill
    ADD COLUMN extra_discount NUMERIC(12, 2) NOT NULL DEFAULT 0.00
    CONSTRAINT chk_bill_extra_discount_nonneg CHECK (extra_discount >= 0);

ALTER TABLE bill_revision
    ADD COLUMN extra_discount NUMERIC(12, 2) NOT NULL DEFAULT 0.00
    CONSTRAINT chk_bill_rev_extra_discount_nonneg CHECK (extra_discount >= 0);

ALTER TABLE billing_event
    DROP CONSTRAINT chk_billing_event_type;

ALTER TABLE billing_event
    ADD CONSTRAINT chk_billing_event_type
    CHECK (event_type IN ('ISSUE', 'RETURN', 'EXCHANGE', 'EDIT', 'CANCEL', 'EXTRA_DISCOUNT'));

ALTER TABLE sales_adjustment
    DROP CONSTRAINT chk_sales_adjustment_type;

ALTER TABLE sales_adjustment
    ADD CONSTRAINT chk_sales_adjustment_type
    CHECK (adjustment_type IN ('EDIT', 'RETURN', 'EXCHANGE', 'CANCEL', 'EXTRA_DISCOUNT'));

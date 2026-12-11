CREATE TABLE employee (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(30) NOT NULL,
    alternate_phone VARCHAR(30),
    address VARCHAR(500),
    designation VARCHAR(100) NOT NULL,
    joining_date DATE NOT NULL,
    leaving_date DATE,
    monthly_salary NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    id_proof_type VARCHAR(50),
    id_proof_number VARCHAR(100),
    emergency_contact_name VARCHAR(150),
    emergency_contact_phone VARCHAR(30),
    notes VARCHAR(1000),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    user_account_id UUID REFERENCES user_account(id),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID NOT NULL REFERENCES user_account(id),
    CONSTRAINT chk_employee_salary_non_negative CHECK (monthly_salary >= 0),
    CONSTRAINT chk_employee_dates CHECK (leaving_date IS NULL OR leaving_date >= joining_date)
);

CREATE UNIQUE INDEX uk_employee_user_account_id
    ON employee(user_account_id)
    WHERE user_account_id IS NOT NULL;

CREATE INDEX idx_employee_active_name ON employee(active, LOWER(full_name));
CREATE INDEX idx_employee_phone ON employee(phone);

CREATE TABLE employee_leave (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id UUID NOT NULL REFERENCES employee(id) ON DELETE CASCADE,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    leave_days NUMERIC(5, 1) NOT NULL,
    leave_type VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'APPROVED',
    reason VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID NOT NULL REFERENCES user_account(id),
    CONSTRAINT chk_employee_leave_dates CHECK (end_date >= start_date),
    CONSTRAINT chk_employee_leave_days_positive CHECK (leave_days > 0),
    CONSTRAINT chk_employee_leave_type CHECK (leave_type IN ('CASUAL', 'SICK', 'PAID', 'UNPAID', 'HALF_DAY', 'EMERGENCY')),
    CONSTRAINT chk_employee_leave_status CHECK (status IN ('APPROVED', 'PENDING', 'REJECTED'))
);

CREATE INDEX idx_employee_leave_emp_date ON employee_leave(employee_id, start_date DESC, created_at DESC, id DESC);

CREATE TABLE employee_payment (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id UUID NOT NULL REFERENCES employee(id) ON DELETE CASCADE,
    payment_date DATE NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    payment_type VARCHAR(30) NOT NULL,
    payment_mode VARCHAR(30) NOT NULL,
    salary_period VARCHAR(50),
    reference_number VARCHAR(100),
    notes VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID NOT NULL REFERENCES user_account(id),
    CONSTRAINT chk_employee_payment_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_employee_payment_type CHECK (payment_type IN ('SALARY', 'ADVANCE', 'BONUS', 'REIMBURSEMENT', 'OTHER')),
    CONSTRAINT chk_employee_payment_mode CHECK (payment_mode IN ('CASH', 'UPI', 'BANK_TRANSFER'))
);

CREATE INDEX idx_employee_payment_emp_date ON employee_payment(employee_id, payment_date DESC, created_at DESC, id DESC);

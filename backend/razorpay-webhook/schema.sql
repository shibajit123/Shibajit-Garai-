-- Sunsshine Academy PostgreSQL Schema for Razorpay Fee Collection & Digital Receipts

CREATE TABLE IF NOT EXISTS fee_invoices (
  id BIGSERIAL PRIMARY KEY,
  invoice_code VARCHAR(50) UNIQUE NOT NULL,
  student_id VARCHAR(64) NOT NULL,
  student_code VARCHAR(40) NOT NULL,
  student_name VARCHAR(120) NOT NULL,
  course_name VARCHAR(140) NOT NULL,
  fee_type VARCHAR(40) NOT NULL CHECK (fee_type IN ('MONTHLY_TUITION', 'COURSE_REGISTRATION', 'ANNUAL_FEE')),
  month_label VARCHAR(50) NOT NULL,
  amount_paise INTEGER NOT NULL CHECK (amount_paise > 0),
  currency VARCHAR(8) NOT NULL DEFAULT 'INR',
  razorpay_order_id VARCHAR(80) UNIQUE,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED')),
  paid_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS payment_transactions (
  id BIGSERIAL PRIMARY KEY,
  invoice_id BIGINT NOT NULL REFERENCES fee_invoices(id) ON DELETE RESTRICT,
  razorpay_payment_id VARCHAR(80) UNIQUE NOT NULL,
  razorpay_order_id VARCHAR(80) NOT NULL,
  razorpay_event_id VARCHAR(120) UNIQUE,
  amount_paise INTEGER NOT NULL CHECK (amount_paise > 0),
  currency VARCHAR(8) NOT NULL DEFAULT 'INR',
  payment_method VARCHAR(32) NOT NULL,
  vpa_or_masked_source VARCHAR(120),
  status VARCHAR(20) NOT NULL CHECK (status IN ('CAPTURED', 'FAILED', 'REFUNDED')),
  verified_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS digital_receipts (
  id BIGSERIAL PRIMARY KEY,
  receipt_number VARCHAR(64) UNIQUE NOT NULL,
  invoice_id BIGINT NOT NULL REFERENCES fee_invoices(id) ON DELETE RESTRICT,
  transaction_id BIGINT UNIQUE NOT NULL REFERENCES payment_transactions(id) ON DELETE RESTRICT,
  student_code VARCHAR(40) NOT NULL,
  student_name VARCHAR(120) NOT NULL,
  amount_paise INTEGER NOT NULL,
  payment_method VARCHAR(32) NOT NULL,
  verification_hash VARCHAR(64) NOT NULL,
  receipt_payload JSONB NOT NULL,
  issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_fee_invoices_student ON fee_invoices(student_id, status);
CREATE INDEX IF NOT EXISTS idx_payment_tx_order ON payment_transactions(razorpay_order_id);
CREATE INDEX IF NOT EXISTS idx_digital_receipts_student ON digital_receipts(student_code);

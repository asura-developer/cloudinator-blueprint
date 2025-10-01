CREATE TABLE invoices (
                          id BIGSERIAL PRIMARY KEY,
                          invoice_number VARCHAR(255) NOT NULL UNIQUE,
                          subscription_id BIGINT NOT NULL,
                          user_id BIGINT NOT NULL,
                          amount_due DECIMAL(10,2) NOT NULL,
                          amount_paid DECIMAL(10,2) DEFAULT 0,
                          tax_amount DECIMAL(10,2) DEFAULT 0,
                          subtotal DECIMAL(10,2),
                          currency VARCHAR(3) DEFAULT 'USD',
                          status VARCHAR(20) NOT NULL,
                          issued_date TIMESTAMP,
                          due_date TIMESTAMP,
                          paid_date TIMESTAMP,
                          period_start TIMESTAMP,
                          period_end TIMESTAMP,
                          stripe_invoice_id VARCHAR(255),
                          pdf_url VARCHAR(500),
                          created_at TIMESTAMP DEFAULT NOW(),
                          updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_invoices_subscription ON invoices(subscription_id);
CREATE INDEX idx_invoices_user ON invoices(user_id);
CREATE INDEX idx_invoices_status ON invoices(status);
CREATE INDEX idx_invoices_due_date ON invoices(due_date);
CREATE INDEX idx_invoices_number ON invoices(invoice_number);

CREATE TABLE invoice_line_items (
                                    id BIGSERIAL PRIMARY KEY,
                                    invoice_id BIGINT NOT NULL REFERENCES invoices(id) ON DELETE CASCADE,
                                    description TEXT NOT NULL,
                                    quantity DECIMAL(10,2) NOT NULL,
                                    unit_price DECIMAL(10,2) NOT NULL,
                                    amount DECIMAL(10,2) NOT NULL,
                                    tax_rate DECIMAL(5,4) DEFAULT 0,
                                    tax_amount DECIMAL(10,2) DEFAULT 0,
                                    type VARCHAR(20) NOT NULL,
                                    period_start TIMESTAMP,
                                    period_end TIMESTAMP,
                                    created_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_line_items_invoice ON invoice_line_items(invoice_id);

CREATE TABLE payments (
                          id BIGSERIAL PRIMARY KEY,
                          invoice_id BIGINT NOT NULL REFERENCES invoices(id) ON DELETE CASCADE,
                          payment_reference VARCHAR(255) NOT NULL UNIQUE,
                          amount DECIMAL(10,2) NOT NULL,
                          currency VARCHAR(3) DEFAULT 'USD',
                          status VARCHAR(20) NOT NULL,
                          method VARCHAR(20) NOT NULL,
                          stripe_payment_intent_id VARCHAR(255),
                          stripe_charge_id VARCHAR(255),
                          payment_date TIMESTAMP,
                          failure_reason TEXT,
                          customer_email VARCHAR(255),
                          card_last_four VARCHAR(4),
                          card_brand VARCHAR(50),
                          created_at TIMESTAMP DEFAULT NOW(),
                          updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_payments_invoice ON payments(invoice_id);
CREATE INDEX idx_payments_status ON payments(status);
CREATE INDEX idx_payments_reference ON payments(payment_reference);
CREATE INDEX idx_payments_stripe_intent ON payments(stripe_payment_intent_id);

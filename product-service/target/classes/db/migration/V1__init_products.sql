CREATE TABLE IF NOT EXISTS products (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    price NUMERIC(10,2) NOT NULL,
    stock INTEGER NOT NULL DEFAULT 0,
    category VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP
);

CREATE INDEX idx_products_category ON products(category);

INSERT INTO products (id, name, description, price, stock, category) VALUES
  ('prod-001', 'MacBook Pro 14"', 'Apple M3 Pro chip, 18GB RAM', 199999.00, 50, 'Electronics'),
  ('prod-002', 'Sony WH-1000XM5', 'Noise cancelling headphones', 29999.00, 100, 'Electronics'),
  ('prod-003', 'Spring Boot in Action', 'By Craig Walls', 2499.00, 200, 'Books');

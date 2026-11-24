-- ==========================================
-- 1. Основна схема бази даних
-- ==========================================

-- Таблиця клієнтів сервісного центру
CREATE TABLE clients (
	id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
	full_name VARCHAR(120) NOT NULL,
	phone VARCHAR(20) NOT NULL UNIQUE,
	email VARCHAR(150) UNIQUE,
	created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
	deleted_at TIMESTAMPTZ NULL
);

-- Таблиця майстрів-ремонтників
CREATE TABLE technicians (
	id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
	full_name VARCHAR(120) NOT NULL,
	specialization VARCHAR(100) NOT NULL,
	hourly_rate NUMERIC(10, 2) NOT NULL CHECK (hourly_rate > 0),
	is_active BOOLEAN NOT NULL DEFAULT TRUE,
	hired_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Таблиця категорій запчастин
CREATE TABLE part_categories (
	id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
	name VARCHAR(80) NOT NULL UNIQUE,
	description TEXT
);

-- Таблиця запчастин на складі
CREATE TABLE parts (
	id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
	category_id INT NOT NULL REFERENCES part_categories(id) ON DELETE RESTRICT,
	sku VARCHAR(50) NOT NULL UNIQUE,
	name VARCHAR(150) NOT NULL,
	unit_price NUMERIC(10, 2) NOT NULL CHECK (unit_price >= 0),
	stock_quantity INT NOT NULL DEFAULT 0 CHECK (stock_quantity >= 0),
	updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Таблиця замовлень на ремонт
CREATE TABLE repair_orders (
	id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
	client_id INT NOT NULL REFERENCES clients(id) ON DELETE RESTRICT,
	technician_id INT REFERENCES technicians(id) ON DELETE SET NULL,
	device_model VARCHAR(150) NOT NULL,
	issue_description TEXT NOT NULL,
	status VARCHAR(20) NOT NULL DEFAULT 'NEW'
		CHECK (status IN ('NEW', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
	labor_cost NUMERIC(10, 2) NOT NULL DEFAULT 0.00 CHECK (labor_cost >= 0),
	version INT NOT NULL DEFAULT 0, -- для оптимістичного блокування
	created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
	completed_at TIMESTAMPTZ NULL,
	deleted_at TIMESTAMPTZ NULL
);

-- Зв'язуюча таблиця використаних запчастин у замовленні (Many-to-Many з атрибутами)
CREATE TABLE order_parts (
	order_id INT NOT NULL REFERENCES repair_orders(id) ON DELETE CASCADE,
	part_id INT NOT NULL REFERENCES parts(id) ON DELETE RESTRICT,
	quantity INT NOT NULL CHECK (quantity > 0),
	price_at_moment NUMERIC(10, 2) NOT NULL CHECK (price_at_moment >= 0),
	PRIMARY KEY (order_id, part_id)
);

-- ==========================================
-- 2. Індекси для оптимізації запитів
-- ==========================================

-- Прискорює пошук замовлень конкретного клієнта (тільки активних, не видалених)
CREATE INDEX idx_repair_orders_client_active
	ON repair_orders(client_id)
	WHERE deleted_at IS NULL;

-- Прискорює фільтрацію замовлень за статусом і датою створення
CREATE INDEX idx_repair_orders_status_created
	ON repair_orders(status, created_at DESC);

-- Прискорює вибірку запчастин за категорією та наявність на складі
CREATE INDEX idx_parts_category_id
	ON parts(category_id);

-- Прискорює аналітику щодо використаних запчастин
CREATE INDEX idx_order_parts_part_id
	ON order_parts(part_id);
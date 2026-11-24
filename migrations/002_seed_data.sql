-- Довідник категорій
INSERT INTO part_categories (name, description) VALUES
	('Накопичувачі (SSD/HDD)', 'Твердотільні накопичувачі NVMe, SATA та жорсткі диски'),
	('Оперативна пам''ять (RAM)', 'Модулі DDR4 та DDR5 для ноутбуків і ПК'),
	('Система охолодження', 'Кулери, радіатори, термопаста та термопрокладки'),
	('Акумулятори та живлення', 'Батареї для ноутбуків та роз''єми живлення');

-- Склад запчастин
INSERT INTO parts (category_id, sku, name, unit_price, stock_quantity) VALUES
	(1, 'SSD-NVME-512', 'SSD Kingston NV2 512GB M.2 NVMe', 1650.00, 15),
	(1, 'SSD-NVME-1024', 'SSD Samsung 980 1TB M.2 NVMe', 3200.00, 8),
	(2, 'RAM-DDR4-16', 'RAM Crucial 16GB DDR4-3200 SO-DIMM', 1400.00, 12),
	(2, 'RAM-DDR5-16', 'RAM Kingston Fury 16GB DDR5-4800', 2100.00, 6),
	(3, 'COOL-MX4-4G', 'Термопаста Arctic MX-4 (4g)', 320.00, 25),
	(3, 'COOL-FAN-LEN', 'Кулер процесора Lenovo Legion 5', 850.00, 4),
	(4, 'BAT-ASUS-ROG', 'Акумулятор ASUS ROG Strix G15 90Wh', 2750.00, 3);

-- База майстрів
INSERT INTO technicians (full_name, specialization, hourly_rate) VALUES
	('Коваленко Олексій Вікторович', 'Ремонт материнських плат та BGA-пайка', 650.00),
	('Бондаренко Дмитро Сергійович', 'Апгрейд, чистка та заміна модулів ноутбуків', 450.00),
	('Шевченко Ірина Андріївна', 'Діагностика та відновлення даних', 550.00);

-- База клієнтів
INSERT INTO clients (full_name, phone, email) VALUES
	('Мельник Тарас Ігорович', '+380671112233', 'taras.melnyk@example.com'),
	('Савченко Олена Миколаївна', '+380502223344', 'olena.savchenko@example.com'),
	('Кравчук Максим Олегович', '+380933334455', 'maksym.kravchuk@example.com'),
	('Ткаченко Аліна Володимирівна', '+380664445566', NULL);

-- Історичні замовлення на ремонт (для аналітики)
INSERT INTO repair_orders (client_id, technician_id, device_model, issue_description, status, labor_cost, created_at, completed_at) VALUES
	(1, 2, 'Lenovo Legion 5 15ACH6H', 'Чистка системи охолодження, заміна термопасти та апгрейд SSD', 'COMPLETED', 900.00, NOW() - INTERVAL '25 days', NOW() - INTERVAL '24 days'),
	(2, 1, 'ASUS ROG Strix G15', 'Не заряджається, заміна акумулятора та діагностика ланцюга живлення', 'COMPLETED', 1300.00, NOW() - INTERVAL '18 days', NOW() - INTERVAL '16 days'),
	(3, 2, 'Acer Nitro 5 AN515', 'Додавання оперативної пам''яті 16GB та встановлення NVMe накопичувача', 'COMPLETED', 600.00, NOW() - INTERVAL '10 days', NOW() - INTERVAL '9 days'),
	(1, 3, 'Dell XPS 13 9310', 'Гальмує система, заміна SSD на 1TB з переносом даних', 'COMPLETED', 1100.00, NOW() - INTERVAL '4 days', NOW() - INTERVAL '3 days'),
	(4, 2, 'HP Pavilion Gaming 15', 'Сильний шум кулера та перегрів під навантаженням', 'IN_PROGRESS', 750.00, NOW() - INTERVAL '1 day', NULL);

-- Запчастини, використані у виконаних замовленнях
INSERT INTO order_parts (order_id, part_id, quantity, price_at_moment) VALUES
	(1, 1, 1, 1650.00),
	(1, 5, 1, 320.00),
	(2, 7, 1, 2750.00),
	(3, 3, 1, 1400.00),
	(3, 1, 1, 1650.00),
	(4, 2, 1, 3200.00),
	(5, 5, 1, 320.00);
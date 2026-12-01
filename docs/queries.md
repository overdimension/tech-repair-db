# Документація складних аналітичних запитів (TechRepair DB)

## Запит 1: Ефективність та загальна дохідність майстрів

### Бізнес-питання
Який загальний дохід (вартість робіт + вартість використаних запчастин) приносить кожен майстер за виконаними замовленнями, і хто з них перевищує встановлений план виручки?

### SQL-запит
```sql
WITH order_parts_totals AS (
    SELECT
        op.order_id,
        SUM(op.quantity * op.price_at_moment) AS parts_sum
    FROM order_parts op
    GROUP BY op.order_id
)
SELECT
    t.id AS technician_id,
    t.full_name AS technician_name,
    t.specialization,
    COUNT(ro.id) AS completed_orders,
    COALESCE(SUM(ro.labor_cost), 0) AS total_labor_revenue,
    COALESCE(SUM(opt.parts_sum), 0) AS total_parts_revenue,
    COALESCE(SUM(ro.labor_cost + COALESCE(opt.parts_sum, 0)), 0) AS total_revenue
FROM technicians t
JOIN repair_orders ro ON t.id = ro.technician_id
LEFT JOIN order_parts_totals opt ON ro.id = opt.order_id
WHERE ro.status = 'COMPLETED'
GROUP BY t.id, t.full_name, t.specialization
HAVING COALESCE(SUM(ro.labor_cost + COALESCE(opt.parts_sum, 0)), 0) >= :minRevenue
ORDER BY total_revenue DESC;
```

### Пояснення
- **CTE (`order_parts_totals`):** попередньо агрегує вартість усіх деталей у межах кожного замовлення, щоб уникнути дублювання суми `ro.labor_cost` при з'єднанні з кількома позиціями `order_parts`.
- **JOIN 4 таблиць:** поєднує довідник майстрів (`technicians`), замовлення (`repair_orders`) та агреговані позиції деталей (`order_parts`).
- **Фільтрація та групування:** враховує лише завершені замовлення (`status = 'COMPLETED'`), групує дані за майстром та відсіює тих, чий дохід нижчий за поріг `:minRevenue` за допомогою `HAVING`.

### Приклад виводу
| technician_id | technician_name | specialization | completed_orders | total_labor_revenue | total_parts_revenue | total_revenue |
|---|---|---|---|---|---|---|
| 2 | Бондаренко Дмитро Сергійович | Апгрейд, чистка та заміна модулів ноутбуків | 2 | 1500.00 | 5020.00 | 6520.00 |
| 3 | Шевченко Ірина Андріївна | Діагностика та відновлення даних | 1 | 1100.00 | 3200.00 | 4300.00 |
| 1 | Коваленко Олексій Вікторович | Ремонт материнських плат та BGA-пайка | 1 | 1300.00 | 2750.00 | 4050.00 |

---

## Запит 2: Топ-N найприбутковіших запчастин у кожній категорії

### Бізнес-питання
Які конкретні запчастини приносять найбільшу виручку всередині кожної категорії комплектуючих (для планування закупівель на склад)?

### SQL-запит
```sql
WITH part_sales_stats AS (
    SELECT
        pc.name AS category_name,
        p.sku AS part_sku,
        p.name AS part_name,
        SUM(op.quantity) AS total_units_sold,
        SUM(op.quantity * op.price_at_moment) AS total_revenue,
        ROW_NUMBER() OVER (
            PARTITION BY pc.id
            ORDER BY SUM(op.quantity * op.price_at_moment) DESC, SUM(op.quantity) DESC
        ) AS rank_in_category
    FROM part_categories pc
    JOIN parts p ON pc.id = p.category_id
    JOIN order_parts op ON p.id = op.part_id
    JOIN repair_orders ro ON op.order_id = ro.id
    WHERE ro.status = 'COMPLETED'
    GROUP BY pc.id, pc.name, p.sku, p.name
)
SELECT
    category_name,
    part_sku,
    part_name,
    total_units_sold,
    total_revenue,
    rank_in_category
FROM part_sales_stats
WHERE rank_in_category <= :topN
ORDER BY category_name ASC, rank_in_category ASC;
```

### Пояснення
- **JOIN 4 таблиць:** `part_categories`, `parts`, `order_parts`, `repair_orders`.
- **Віконна функція (`ROW_NUMBER() OVER (PARTITION BY pc.id ...)`):** нумерує запчастини окремо всередині кожної категорії за спаданням виручки від продажу.
- **Зовнішній запит із CTE:** відбирає перші `:topN` позицій у кожній категорії.

### Приклад виводу (для `:topN = 1`)
| category_name | part_sku | part_name | total_units_sold | total_revenue | rank_in_category |
|---|---|---|---|---|---|
| Акумулятори та живлення | BAT-ASUS-ROG | Акумулятор ASUS ROG Strix G15 90Wh | 1 | 2750.00 | 1 |
| Накопичувачі (SSD/HDD) | SSD-NVME-512 | SSD Kingston NV2 512GB M.2 NVMe | 2 | 3300.00 | 1 |
| Оперативна пам'ять (RAM) | RAM-DDR4-16 | RAM Crucial 16GB DDR4-3200 SO-DIMM | 1 | 1400.00 | 1 |
| Система охолодження | COOL-MX4-4G | Термопаста Arctic MX-4 (4g) | 1 | 320.00 | 1 |
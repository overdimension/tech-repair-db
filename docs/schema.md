# Документація схеми бази даних (TechRepair DB)

## 1. ER-діаграма (Entity-Relationship Diagram)

```mermaid
erDiagram
    clients ||--o{ repair_orders : "створює"
    technicians ||--o{ repair_orders : "виконує"
    part_categories ||--|{ parts : "містить"
    repair_orders ||--o{ order_parts : "включає"
    parts ||--o{ order_parts : "використовується в"

    clients {
        int id PK
        varchar full_name
        varchar phone UK
        varchar email UK
        timestamptz created_at
        timestamptz deleted_at
    }

    technicians {
        int id PK
        varchar full_name
        varchar specialization
        numeric hourly_rate
        boolean is_active
        timestamptz hired_at
    }

    part_categories {
        int id PK
        varchar name UK
        text description
    }

    parts {
        int id PK
        int category_id FK
        varchar sku UK
        varchar name
        numeric unit_price
        int stock_quantity
        timestamptz updated_at
    }

    repair_orders {
        int id PK
        int client_id FK
        int technician_id FK
        varchar device_model
        text issue_description
        varchar status
        numeric labor_cost
        int version
        timestamptz created_at
        timestamptz completed_at
        timestamptz deleted_at
    }

    order_parts {
        int order_id PK, FK
        int part_id PK, FK
        int quantity
        numeric price_at_moment
    }
```

---

## 2. Опис таблиць

### Таблиця: `clients`
**Призначення:** Зберігає контактну інформацію клієнтів сервісного центру.

| Стовпець | Тип | Обмеження | Опис |
|----------|-----|-----------|------|
| `id` | `INT` | `PRIMARY KEY, GENERATED ALWAYS AS IDENTITY` | Унікальний ідентифікатор клієнта |
| `full_name` | `VARCHAR(120)` | `NOT NULL` | ПІБ клієнта |
| `phone` | `VARCHAR(20)` | `UNIQUE, NOT NULL` | Контактний номер телефону |
| `email` | `VARCHAR(150)` | `UNIQUE, NULL` | Електронна пошта (опціонально) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT NOW()` | Дата реєстрації клієнта |
| `deleted_at` | `TIMESTAMPTZ` | `NULL` | Мітка часу м'якого видалення (soft delete) |

**Зв'язки:** Один-до-багатьох (`1:N`) з таблицею `repair_orders`.

---

### Таблиця: `technicians`
**Призначення:** Зберігає інформацію про майстрів сервісного центру.

| Стовпець | Тип | Обмеження | Опис |
|----------|-----|-----------|------|
| `id` | `INT` | `PRIMARY KEY, GENERATED ALWAYS AS IDENTITY` | Унікальний ідентифікатор майстра |
| `full_name` | `VARCHAR(120)` | `NOT NULL` | ПІБ майстра |
| `specialization` | `VARCHAR(100)` | `NOT NULL` | Напрямок ремонту |
| `hourly_rate` | `NUMERIC(10,2)` | `NOT NULL, CHECK (hourly_rate > 0)` | Погодинна ставка майстра |
| `is_active` | `BOOLEAN` | `NOT NULL, DEFAULT TRUE` | Чи працює майстер наразі |
| `hired_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT NOW()` | Дата найму |

**Зв'язки:** Один-до-багатьох (`1:N`) з таблицею `repair_orders`.

---

### Таблиця: `part_categories`
**Призначення:** Довідник категорій запчастин (винесено в окрему таблицю для дотримання 3НФ).

| Стовпець | Тип | Обмеження | Опис |
|----------|-----|-----------|------|
| `id` | `INT` | `PRIMARY KEY, GENERATED ALWAYS AS IDENTITY` | Унікальний ідентифікатор категорії |
| `name` | `VARCHAR(80)` | `UNIQUE, NOT NULL` | Назва категорії |
| `description` | `TEXT` | `NULL` | Короткий опис категорії |

**Зв'язки:** Один-до-багатьох (`1:N`) з таблицею `parts`.

---

### Таблиця: `parts`
**Призначення:** Облік запчастин на складі, їхньої актуальної ціни та залишків.

| Стовпець | Тип | Обмеження | Опис |
|----------|-----|-----------|------|
| `id` | `INT` | `PRIMARY KEY, GENERATED ALWAYS AS IDENTITY` | Унікальний ідентифікатор деталі |
| `category_id` | `INT` | `NOT NULL, FK -> part_categories(id)` | Посилання на категорію |
| `sku` | `VARCHAR(50)` | `UNIQUE, NOT NULL` | Артикул товару |
| `name` | `VARCHAR(150)` | `NOT NULL` | Найменування запчастини |
| `unit_price` | `NUMERIC(10,2)` | `NOT NULL, CHECK (unit_price >= 0)` | Поточна ціна за одиницю |
| `stock_quantity` | `INT` | `NOT NULL, DEFAULT 0, CHECK (>= 0)` | Доступна кількість на складі |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT NOW()` | Час останнього оновлення залишку/ціни |

**Індекси:** `idx_parts_category_id` на стовпці `category_id`.

---

### Таблиця: `repair_orders`
**Призначення:** Замовлення на ремонт техніки з відстеженням статусу, вартості робіт та версії для контролю конкурентного доступу.

| Стовпець | Тип | Обмеження | Опис |
|----------|-----|-----------|------|
| `id` | `INT` | `PRIMARY KEY, GENERATED ALWAYS AS IDENTITY` | Номер замовлення |
| `client_id` | `INT` | `NOT NULL, FK -> clients(id)` | Замовник ремонту |
| `technician_id` | `INT` | `NULL, FK -> technicians(id)` | Призначений майстер |
| `device_model` | `VARCHAR(150)` | `NOT NULL` | Модель пристрою |
| `issue_description` | `TEXT` | `NOT NULL` | Опис несправності |
| `status` | `VARCHAR(20)` | `NOT NULL, CHECK (IN ...)` | Статус (`NEW`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`) |
| `labor_cost` | `NUMERIC(10,2)` | `NOT NULL, DEFAULT 0, CHECK (>= 0)` | Вартість роботи майстра |
| `version` | `INT` | `NOT NULL, DEFAULT 0` | Версія запису для Optimistic Locking |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT NOW()` | Дата створення замовлення |
| `completed_at` | `TIMESTAMPTZ` | `NULL` | Дата завершення ремонту |
| `deleted_at` | `TIMESTAMPTZ` | `NULL` | Мітка м'якого видалення |

**Індекси:**
- `idx_repair_orders_client_active` — частковий індекс на `client_id WHERE deleted_at IS NULL`.
- `idx_repair_orders_status_created` — складений індекс на `(status, created_at DESC)`.

---

### Таблиця: `order_parts`
**Призначення:** Асоціативна таблиця («багато-до-багатьох») між замовленнями та запчастинами. Фіксує кількість витрачених деталей та їх ціну на момент створення замовлення.

| Стовпець | Тип | Обмеження | Опис |
|----------|-----|-----------|------|
| `order_id` | `INT` | `PK, FK -> repair_orders(id) ON DELETE CASCADE` | Ідентифікатор замовлення |
| `part_id` | `INT` | `PK, FK -> parts(id) ON DELETE RESTRICT` | Ідентифікатор запчастини |
| `quantity` | `INT` | `NOT NULL, CHECK (quantity > 0)` | Кількість використаних деталей |
| `price_at_moment` | `NUMERIC(10,2)` | `NOT NULL, CHECK (price_at_moment >= 0)` | Ціна деталі на момент додавання в замовлення |

**Індекси:** `idx_order_parts_part_id` на `part_id`.

---

## 3. Рішення щодо проєктування

1. **Нормалізація (3НФ):**
   - Категорії запчастин винесено в окрему таблицю `part_categories`, щоб уникнути дублювання тексту категорій та аномалій оновлення.
   - Усі неключові атрибути в кожній таблиці залежать виключно від первинного ключа, транзитивні залежності відсутні.
2. **Фіксація історичної ціни (`price_at_moment`):**
   - Поле `price_at_moment` у `order_parts` не є порушенням 3НФ, оскільки воно відображає ціну на момент транзакції, тоді як `parts.unit_price` - актуальна ринкова ціна на складі. При зміні ціни в каталозі старі чеки не перераховуються.
3. **Стратегія індексування:**
   - Частковий індекс `idx_repair_orders_client_active` зменшує розмір індексу, оскільки більшість запитів шукають лише не видалені (`deleted_at IS NULL`) замовлення клієнта.
   - Складений індекс `(status, created_at DESC)` прискорює вибірку активних або нових замовлень з сортуванням за новизною.
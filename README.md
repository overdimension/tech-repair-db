# TechRepair DB - Система обліку ремонтів та складу запчастин

Курсова робота з дисципліни **«Бази даних»**.  
Backend-додаток для управління замовленнями на ремонт техніки, обліку майстрів, клієнтів та списання запчастин зі складу.

## Технологічний стек
- **База даних:** PostgreSQL 16
- **Мова програмування:** Java 21
- **ORM:** Hibernate 6.6
- **Тестування:** JUnit 5
- **Контейнеризація:** Docker & Docker Compose

## Структура проєкту
```text
tech-repair-db/
├── docker-compose.yml          # Конфігурація контейнерів PostgreSQL та додатку
├── Dockerfile                  # Збірка Java-додатку
├── pom.xml                     # Залежності Maven (Hibernate, PostgreSQL, JUnit 5)
├── migrations/                 # SQL-скрипти ініціалізації схеми (3НФ) та демо-даних
├── docs/
│   ├── schema.md               # ER-діаграма та опис таблиць бази даних
│   └── architecture.md         # Архітектура, транзакції та оптимістичне блокування
└── src/
    ├── main/java/ua/kpi/db/
    │   ├── config/             # Налаштування Hibernate SessionFactory
    │   ├── dto/                # Об'єкти передачі даних
    │   ├── exception/          # Бізнес-винятки
    │   ├── model/              # Hibernate Entities
    │   ├── repository/         # Шар доступу до даних
    │   └── service/            # Бізнес-логіка та транзакції
    └── test/java/ua/kpi/db/    # Інтеграційні та модульні тести
```

## Швидкий старт (PostgreSQL)
Запустити базу даних PostgreSQL у Docker:
```bash
docker-compose up -d db
```

Запустити тести (автоматично використовують окрему базу tech_repair_test):
```bash
mvn test
```

Запустити конкретний тестовий клас:
```bash
mvn test -Dtest=RepairOrderServiceTest
```

**Примітка:** Якщо команда mvn не розпізнається в терміналі (Maven не додано в PATH), ви можете запустити тести через графічний інтерфейс Maven на правій бічній панелі IntelliJ IDEA: Lifecycle → test.

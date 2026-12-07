# ПР-3. C4 Container Diagram

Вариант 1. Классификатор тональности отзывов интернет-магазина.

## 1. Основные контейнеры и бизнес-взаимодействия

```mermaid
C4Container
    title Основной путь обработки отзывов
    Person(operator, "Клиент / маркетолог", "Работает с отзывами")
    System_Ext(shop, "Интернет-магазин", "Передаёт отзывы")
    System_Ext(quality, "Служба качества", "Получает критические жалобы")
    System_Boundary(system, "Сервис обработки отзывов") {
        Container(api, "API Service", "Java / REST", "Приём и Review Use Case")
        ContainerDb(db, "Review DB", "PostgreSQL", "Результаты и очередь")
        Container(worker, "Delivery Worker", "Java / scheduler", "Доставка и повторы")
        Container(model, "Model Adapter Service", "Java / REST", "Нормализация и тональность")
    }
    Rel(operator, shop, "Отзывы", "HTTPS")
    Rel(shop, api, "1. POST / GET", "HTTPS/JSON")
    Rel(api, db, "2, 4. Данные", "JDBC/SQL")
    Rel(api, model, "3. Тональность", "HTTPS/JSON")
    Rel(worker, db, "5. Очередь", "JDBC/SQL")
    Rel(worker, quality, "6. Жалоба", "HTTPS/JSON")
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
    UpdateRelStyle(operator, shop, $textColor="#8494A6", $lineColor="#8494A6")
    UpdateRelStyle(shop, api, $textColor="#8494A6", $lineColor="#8494A6")
    UpdateRelStyle(api, db, $textColor="#A8B5C5", $lineColor="#8494A6", $offsetX="-45", $offsetY="-30")
    UpdateRelStyle(api, model, $textColor="#8494A6", $lineColor="#8494A6")
    UpdateRelStyle(worker, db, $textColor="#A8B5C5", $lineColor="#8494A6", $offsetX="-45", $offsetY="-30")
    UpdateRelStyle(worker, quality, $textColor="#8494A6", $lineColor="#8494A6")
```

| Связь | Назначение |
|---|---|
| Клиент / маркетолог → Интернет-магазин | Передаёт и просматривает отзывы |
| 1. Интернет-магазин → API Service | POST отзыв / GET результат |
| 2, 4. API Service → Review DB | Сначала резервирует ID и задачу доставки при критичности, затем сохраняет тональность и читает статус |
| 3. API Service → Model Adapter Service | Запрашивает классификацию текста |
| 5. Delivery Worker → Review DB | Получает задачу, обновляет статус, время доставки и просрочку |
| 6. Delivery Worker → Служба качества | Передаёт жалобу по ID и получает подтверждение |

Доставка выполняется независимо от классификации и может начаться до шага 4. Номера обозначают связи, а не строгий порядок асинхронных действий.

## 2. Мониторинг и журналирование

Вторая диаграмма показывает дополнительные связи тех же контейнеров, чтобы они не перекрывали основной поток.

```mermaid
C4Container
    title Технические взаимодействия
    System_Ext(mon, "Мониторинг", "Метрики и сигналы о просрочке")
    System_Boundary(system, "Сервис обработки отзывов") {
        Container(api, "API Service", "Java / REST", "Приём отзывов")
        Container(worker, "Delivery Worker", "Java / scheduler", "Доставка")
        Container(model, "Model Adapter Service", "Java / REST", "Тональность")
        ContainerDb(logs, "Log Storage", "JSON Lines / том", "Технические события")
    }
    System_Ext(archive, "Внешнее хранилище логов", "Агент и централизованный архив")
    Rel(mon, api, "M1", "HTTP /metrics")
    Rel(mon, worker, "M2", "HTTP /metrics")
    Rel(mon, model, "M3", "HTTP /metrics")
    Rel(api, logs, "L1", "JSON Lines")
    Rel(worker, logs, "L2", "JSON Lines")
    Rel(model, logs, "L3", "JSON Lines")
    Rel(archive, logs, "L4", "read-only")
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
    UpdateRelStyle(mon, api, $textColor="#A8B5C5", $lineColor="#8494A6", $offsetY="-35")
    UpdateRelStyle(mon, worker, $textColor="#A8B5C5", $lineColor="#8494A6", $offsetY="-45")
    UpdateRelStyle(mon, model, $textColor="#A8B5C5", $lineColor="#8494A6", $offsetY="-55")
    UpdateRelStyle(api, logs, $textColor="#8494A6", $lineColor="#8494A6")
    UpdateRelStyle(worker, logs, $textColor="#8494A6", $lineColor="#8494A6")
    UpdateRelStyle(model, logs, $textColor="#8494A6", $lineColor="#8494A6")
    UpdateRelStyle(archive, logs, $textColor="#8494A6", $lineColor="#8494A6")
```

| Связи | Назначение |
|---|---|
| M1-M3 | Мониторинг запрашивает метрики обработки, доставки и классификации по HTTP в закрытой сети |
| L1-L3 | API, Worker и модель пишут технические события без текста отзыва в отдельные файлы на постоянном томе |
| L4 | Агент внешнего архива считывает журналы с тома в режиме только чтения |

Review Use Case и HttpModelAdapter являются компонентами API Service. Delivery Worker и Model Adapter Service - отдельные приложения.

Review DB хранит результаты и очередь доставки. Log Storage содержит технические журналы без текста отзывов. Доступ к внутренним ресурсам ограничен.

Диаграммы описывают целевую архитектуру. Контракты внешних систем требуют согласования.

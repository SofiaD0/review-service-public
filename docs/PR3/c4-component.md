# ПР-3. C4 Component Diagram

## 1. Основные компоненты API Service

```mermaid
C4Component
    ContainerDb(db, "Review DB", "PostgreSQL", "Результаты и очередь")
    System_Ext(shop, "Интернет-магазин", "Отправляет отзывы, читает результат")
    Container(model, "Model Adapter Service", "Java / REST", "Нормализация и тональность")

    Container_Boundary(api, "API Service") {
        Component(repo, "PostgresReviewRepository", "Java / JDBC", "ReviewRepository")
        Component(ctrl, "REST Controller", "Java / REST", "JSON, DTO, HTTP-коды")
        Component(adapter, "HttpModelAdapter", "Java HTTP client", "ModelPort")
        Component(validator, "Review Validator", "Java", "Валидация полей")
        Component(uc, "Review Use Case", "Java", "Оркестрация")
        Component(rule, "Criticality Rule", "Java", "Критичность: 1-2 звезды")
    }
    ContainerDb(db, "Review DB", "PostgreSQL", "Результаты и очередь")
    Container(model, "Model Adapter Service", "Java / REST", "Нормализация и тональность")
    Rel(shop, ctrl, "1, 9. POST / GET", "HTTPS/JSON")
    Rel(ctrl, validator, "2", "validate")
    Rel(ctrl, uc, "3", "process / getResult")
    Rel(uc, rule, "4", "isCritical")
    Rel(uc, repo, "5, 7", "ReviewRepository")
    Rel(uc, adapter, "6", "ModelPort")
    Rel(repo, db, "SQL", "JDBC")
    Rel(adapter, model, "Прогноз", "HTTPS/JSON")
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
    UpdateRelStyle(shop, ctrl, $textColor="#A8B5C5", $lineColor="#8494A6", $offsetY="-40")
    UpdateRelStyle(ctrl, validator, $textColor="#A8B5C5", $lineColor="#8494A6", $offsetX="-65", $offsetY="25")
    UpdateRelStyle(ctrl, uc, $textColor="#A8B5C5", $lineColor="#8494A6")
    UpdateRelStyle(uc, rule, $textColor="#A8B5C5", $lineColor="#8494A6")
    UpdateRelStyle(uc, repo, $textColor="#A8B5C5", $lineColor="#8494A6", $offsetX="-45", $offsetY="-35")
    UpdateRelStyle(uc, adapter, $textColor="#A8B5C5", $lineColor="#8494A6")
    UpdateRelStyle(repo, db, $textColor="#A8B5C5", $lineColor="#8494A6", $offsetY="-35")
    UpdateRelStyle(adapter, model, $textColor="#A8B5C5", $lineColor="#8494A6", $offsetY="-35")
```

| Шаг | Взаимодействие |
|---|---|
| 1 | Магазин отправляет POST или GET контроллеру |
| 2 | Controller вызывает Review Validator: validate |
| 3 | Controller передаёт корректный DTO / ID в Review Use Case: process / getResult |
| 4 | Use Case вызывает Criticality Rule: isCritical |
| 5 | Use Case вызывает ReviewRepository.reserve: проверка ID и атомарное сохранение записи и задачи доставки |
| 6 | Use Case вызывает ModelPort.predict, HttpModelAdapter обращается к сервису модели |
| 7 | Use Case вызывает ReviewRepository.complete / find: сохраняет тональность и читает статус |
| 8 | Логи и метрики - см. вторую диаграмму |
| 9 | Controller возвращает HTTP-ответ на исходный запрос магазина |

## 2. Логирование и метрики API Service

Те же Controller и Use Case показаны повторно для читаемости. Это не новые компоненты.

```mermaid
C4Component
    title Логи и метрики
        Container_Boundary(api, "API Service") {
        Component(logger, "JsonLogger", "Java", "LoggerPort")
        Component(metrics, "MetricsAdapter", "Java", "MetricsPort")
        Component(ctrl, "REST Controller", "Java / REST", "Обработка HTTP-ошибок")
        Component(uc, "Review Use Case", "Java", "Обработка отзывов")
    }
    ContainerDb(logs, "Log Storage", "JSON Lines", "Технические события")
    System_Ext(mon, "Мониторинг", "Собирает метрики")
    Rel(ctrl, logger, "Код ошибки", "LoggerPort.event")
    Rel(uc, logger, "8a. Событие", "LoggerPort.event")
    Rel(uc, metrics, "8b. Метрики", "MetricsPort.record")
    Rel(logger, logs, "Без текста", "JSON Lines")
    Rel(mon, metrics, "Сбор", "HTTP /metrics")
    UpdateLayoutConfig($c4ShapeInRow="2", $c4BoundaryInRow="1")
    UpdateRelStyle(ctrl, logger, $textColor="#8494A6", $lineColor="#8494A6")
    UpdateRelStyle(uc, logger, $textColor="#8494A6", $lineColor="#8494A6")
    UpdateRelStyle(uc, metrics, $textColor="#8494A6", $lineColor="#8494A6")
    UpdateRelStyle(logger, logs, $textColor="#8494A6", $lineColor="#8494A6")
    UpdateRelStyle(mon, metrics, $textColor="#8494A6", $lineColor="#8494A6")
```

JsonLogger принимает только разрешённые технические поля, MetricsAdapter фиксирует счётчики и задержки. Use Case зависит от портов, а не от классов адаптеров; стрелки показывают вызовы во время выполнения.

Шаги классификации и постановки в очередь относятся к POST-запросу. GET-запрос только читает сохранённое состояние.

## Порядок обработки

1. Controller разбирает запрос и проверяет его через Review Validator. При ошибке возвращает 400; Use Case не вызывается.
2. Review Use Case для корректного POST вычисляет критичность по рейтингу. Через ReviewRepository атомарно резервирует уникальный ID: новый критический отзыв получает запись в очереди; некритический - только запись результата. Сравнение HMAC отпечатков обязательных полей различает повтор и конфликт. При конфликте возвращается 409 без изменений.
3. Если тональность ещё не сохранена, Use Case вызывает ModelPort. HttpModelAdapter передаёт текст в Model Adapter Service, где выполняются нормализация и классификация. Тональность сохраняется независимо от критичности. При сбое модели возвращается 500; уже записанная критическая задача остаётся в очереди, клиент повторяет POST с теми же данными. Конкурентные повторы не создают новую задачу и не перезаписывают сохранённый результат.
4. Независимый Delivery Worker извлекает ожидающую задачу из Review DB через ReviewRepository. Через QualityPort.send отправляет ID, оценку и время, получает подтверждение. Через ReviewRepository обновляет статус, время и признак просрочки; при ошибке оставляет задачу для повтора. Через LoggerPort и MetricsPort фиксирует технические события. Доставка может начаться до завершения классификации текста.
5. API возвращает результат после сохранения тональности (200); статус критического отзыва может быть pending, пока подтверждение не пришло. GET читает сохранённое состояние без повторной классификации и отправки: 200 для готовой тональности, 202 если её ещё нет, 404 если ID неизвестен. Ошибка хранилища или непредвиденный сбой - 500 без исходного текста.

Внешний контракт доставки пока проектный: отправка одного ID с ключом идемпотентности; подтверждение должно относиться к тому же ID. Получатель должен атомарно учитывать ID один раз и подтверждать его при повторе. Без поддержки получателем это свойство нельзя гарантировать. На учебном этапе используется Stub из D-06.

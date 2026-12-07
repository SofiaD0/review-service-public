# ПР-3. Схема слоёв

Вариант 1. Классификатор тональности отзывов интернет-магазина.

## 1. Слои и направление вызовов

```mermaid
%%{init: {"flowchart": {"curve": "linear", "nodeSpacing": 18, "rankSpacing": 36}}}%%
flowchart LR
    client["Интернет-магазин"]
        subgraph entry["1. Слой входа"]
        direction TB
        ctrl["REST Controller<br/>JSON, DTO, HTTP-коды<br/>R-04"]
        validator["Review Validator<br/>Проверка входных данных<br/>R-08"]
        ctrl --> validator
    end
    subgraph logic["2. Бизнес-логика"]
        direction TB
        uc["Review Use Case<br/>Приём, ID, результат<br/>R-03, R-04, R-07"]
        rule["Criticality Rule<br/>1-2 звезды = критический<br/>R-04"]
        worker["Delivery Use Case<br/>Повторы, подтверждение, срок<br/>R-07"]
        uc --> rule
        rule ~~~ worker
    end
    subgraph ports["3. Слой портов"]
        direction TB
        mp["P1. ModelPort"]
        rp["P2. ReviewRepository"]
        qp["P3. QualityPort"]
        lp["P4. LoggerPort"]
        met["P5. MetricsPort"]
        mp ~~~ rp ~~~ qp ~~~ lp ~~~ met
    end
    subgraph adapters["4. Слой адаптеров"]
        direction TB
        ma["P1. HttpModelAdapter<br/>Отдельный сервис модели<br/>R-01, R-05, R-06"]
        db["P2. PostgresReviewRepository<br/>ID, статусы, очередь<br/>R-07"]
        qa["P3. HttpQualityAdapter / Stub<br/>Подтверждение по ID<br/>R-04, R-07"]
        la["P4. JsonLogger<br/>Только технические поля<br/>R-02, R-03"]
        mt["P5. MetricsAdapter<br/>Задержки и ошибки"]
        conf["Конфигурация извне<br/>R-01, R-06"]
        ma ~~~ db ~~~ qa ~~~ la ~~~ mt ~~~ conf
    end
    client -->|HTTPS / JSON| entry
    entry --> logic
    logic -->|Вызовы через порты| ports
    ports -->|Внедрённые реализации| adapters
```

Стрелки показывают направление вызовов. Бизнес-логика обращается к адаптерам через порты. Delivery Use Case выполняется независимо от Review Use Case. Конфигурация задаётся извне при запуске.

## 2. Связь портов, адаптеров и ресурсов

```mermaid
%%{init: {"flowchart": {"curve": "linear", "nodeSpacing": 24, "rankSpacing": 48}}}%%
flowchart LR
    mp["P1. ModelPort"] --> ma["HttpModelAdapter"] -->|HTTPS / JSON| model["Model Adapter Service<br/>Нормализация, веса, версия"]
    rp["P2. ReviewRepository"] --> db["PostgresReviewRepository"] -->|JDBC / SQL| store[("Review DB")]
    qp["P3. QualityPort"] --> qa["HttpQualityAdapter"] -->|HTTPS / JSON| quality["Служба качества"]
    qp -.-> stub["Quality Stub"]
    lp["P4. LoggerPort"] --> la["JsonLogger"] -->|JSON Lines| logs[("Log Storage")]
    met["P5. MetricsPort"] --> mt["MetricsAdapter"] ---|HTTP /metrics| monitoring["Мониторинг"]
```

Каждый порт имеет свою реализацию. Quality Stub используется для тестирования без обращения к реальной службе качества. Мониторинг самостоятельно запрашивает метрики по HTTP.

## 3. Вызовы компонентов

| Кто вызывает | Что вызывает | Назначение |
|---|---|---|
| REST Controller | Review Validator, Review Use Case, LoggerPort | Проверяет запрос, передаёт корректные данные, фиксирует ошибки |
| Review Use Case | Criticality Rule, ModelPort, ReviewRepository, LoggerPort, MetricsPort | Правило звёзд, тональность, ID, сохранение результата, логи и метрики |
| Delivery Use Case | ReviewRepository, QualityPort, LoggerPort, MetricsPort | Очередь, доставка, повторы, подтверждение и контроль срока |
| Конфигурация при запуске | HttpModelAdapter, JsonLogger, PostgresReviewRepository, HttpQualityAdapter, MetricsAdapter, Delivery Use Case, Model Adapter Service | Адреса, пути, версия модели и параметры повторных попыток |


## Связь с проблемами прототипа

| № | Проблема | Решение | Связь с ПР-1 |
|---|---|---|---|
| 1 | Абсолютные пути и небезопасная загрузка модели | Конфигурация, доверенный артефакт, проверка версии при старте | R-01, R-06 |
| 2 | Полный текст в журнале; необработанное IOException; смешение обязанностей | JsonLogger, LoggerPort, обработчик ошибок, разделение логики и ввода-вывода | R-02, R-03 |
| 3 | Нет контракта, звёзд, валидации, передачи и повторов; нет нормализации и тестов | Controller, Criticality Rule, ModelPort, Delivery Use Case, хранилище и тестовые адаптеры | R-04, R-05, R-07, R-08 |

Нумерация №1-3 - группировка выявленных в ПР-1 рисков для данной работы, а не новые номера исходного задания.

# Чистая архитектура: слои, компоненты и план реструктуризации

> Объект: проект лабораторной №2 (CLI-приложение проверки доступа к ресурсам).
> Цель: описать слои, отнести к ним существующие классы и составить план реструктуризации.

---

## 1. Общая схема слоёв

```text
+----------------------------------------------+
|  Presentation (CLI)                          |
|  CliApplication, ExitCodeMapper, HelpPrinter |
+----------------------------------------------+
|  Application (Use Cases, Ports)              |
|  CheckAccessUseCase, AccessRequest,          |
|  AccessOutcome, PasswordVerifier,            |
|  PasswordHasher                              |
+----------------------------------------------+
|  Domain (Entities, Domain Services)          |
|  Action, Permission, User, ResourceDef,      |
|  PermissionResolver, ResourcePathValidator,  |
|  UserRepository, ResourceRepository          |
+----------------------------------------------+
|  Infrastructure (Adapters)                   |
|  InMemoryUserRepository,                     |
|  InMemoryResourceRepository,                 |
|  Sha256PasswordHasher, HexCodec              |
+----------------------------------------------+

Composition Root (Bootstrap)
AppContainer -- единственное место связывания конкретных реализаций.
```

**Правило зависимостей:** зависимости направлены **внутрь**. Domain не знает ни о Application, ни об Infrastructure, ни о Presentation. Application знает о Domain, но не об Infrastructure. Infrastructure реализует порты, объявленные во внутренних слоях.

---

## 2. Слои и компоненты

### 2.1 Domain (Entities и бизнес-правила)

**Назначение:** предметные модели и правила, не зависящие от способа доставки (CLI или HTTP) и хранения (in-memory или БД).

| Компонент | Тип | Ответственность |
|-----------|-----|-----------------|
| `Action` | enum | Множество допустимых действий (`READ`, `WRITE`, `EXECUTE`); парсинг строки |
| `Permission` | data class | Права на ресурс; методы `allows(action)` и `mergeWith(child)` |
| `User` | data class | Учётная запись: `login`, `saltHex`, `passwordHashHex` |
| `ResourceDef` | class | Описание ресурса: `maxVolume` и права пользователей; доступ через `permissionFor(login)` |
| `PermissionResolver` | interface | Разрешение эффективных прав с наследованием по пути |
| `ResourcePathValidator` | class | Валидация формата пути (сегменты через точку, `A.B.C`) |
| `UserRepository` | interface | Порт доступа к пользователям: `findByLogin(login)` |
| `ResourceRepository` | interface | Порт доступа к ресурсам: `findDefinition(path)` |

**Что вынести в `domain`:**

- `Action`, `Permission`, `User`, `ResourceDef`.
- Интерфейсы репозиториев (`UserRepository`, `ResourceRepository`) — это **порты**, объявленные в домене, чтобы доменные сервисы могли от них зависеть.
- `PermissionResolver` (интерфейс) и его реализация `DefaultPermissionResolver`, работающая только с `ResourceRepository`.
- `ResourcePathValidator`.

**Что НЕ должно попадать в `domain`:**

- `Data` как синглтон с фикстурами.
- `Security` с SHA-256 и hex-кодеком.
- CLI-парсинг и коды выхода.

---

### 2.2 Application (Use Cases и порты)

**Назначение:** оркестрация бизнес-правил для конкретного сценария использования.

| Компонент | Тип | Ответственность |
|-----------|-----|-----------------|
| `CheckAccessUseCase` | class | Сценарий проверки доступа: валидация, аутентификация, авторизация, лимит объёма |
| `AccessRequest` | data class | Входные данные сценария: логин, пароль, действие, путь, объём |
| `AccessOutcome` | enum | Доменный результат: `SUCCESS`, `BAD_FORMAT`, `UNKNOWN_ACTION`, `BAD_LOGIN`, `BAD_PASSWORD`, `NO_RESOURCE`, `NO_ACCESS`, `VOLUME_EXCEEDED` |
| `PasswordVerifier` | interface | Порт проверки пароля |
| `PasswordHasher` | interface | Порт хэширования пароля (для инициализации фикстур) |

**Что вынести в `application`:**

- `CheckAccessUseCase` — основной сценарий.
- `AccessRequest`, `AccessOutcome` — DTO и доменный результат, не привязанные к CLI-кодам.
- Порты `PasswordVerifier`, `PasswordHasher` — объявляются здесь, потому что они нужны use-case, но их реализация относится к инфраструктуре.

**Что НЕ должно попадать в `application`:**

- `Data`, `Security` — конкретные реализации.
- `ExitCodes`, `ExitCodeMapper` — это presentation.
- `kotlinx.cli` — это presentation.

---

### 2.3 Infrastructure (Adapters)

**Назначение:** реализации портов, работа с внешними технологиями (криптография, хранилища, файлы).

| Компонент | Реализует | Ответственность |
|-----------|-----------|-----------------|
| `InMemoryUserRepository` | `UserRepository` | Поиск пользователя по логину в списке |
| `InMemoryResourceRepository` | `ResourceRepository` | Поиск `ResourceDef` по пути в map |
| `Sha256PasswordHasher` | `PasswordHasher`, `PasswordVerifier` | SHA-256 с солью, верификация |
| `HexCodec` | — | Hex-кодирование и декодирование байтов |

**Что вынести в `infrastructure`:**

- Все конкретные реализации репозиториев.
- `Sha256PasswordHasher` и `HexCodec`.
- При необходимости — файловые или БД-реализации репозиториев.

---

### 2.4 Presentation (CLI)

**Назначение:** адаптер ввода-вывода: разбор аргументов, вывод справки, преобразование результата в код выхода.

| Компонент | Ответственность |
|-----------|-----------------|
| `CliApplication` | Разбор аргументов, вызов `CheckAccessUseCase`, маппинг результата |
| `ExitCodes` | Константы кодов выхода CLI |
| `ExitCodeMapper` | Преобразование `AccessOutcome` в код выхода |
| `HelpPrinter` | Вывод справки |

**Что вынести в `presentation`:**

- `CliApplication`.
- `ExitCodes`, `ExitCodeMapper`, `HelpPrinter`.
- Всё, что связано с `kotlinx.cli`.

---

### 2.5 Composition Root (Bootstrap)

**Назначение:** единственное место, где известны конкретные реализации и где они связываются.

| Компонент | Ответственность |
|-----------|-----------------|
| `AppContainer` | Создаёт `InMemoryUserRepository`, `InMemoryResourceRepository`, `Sha256PasswordHasher`, `DefaultPermissionResolver`, `ResourcePathValidator`, `CheckAccessUseCase` |
| Фикстуры | Пользователи и ресурсы (ранее в `Data`) |

**Что вынести в `bootstrap`:**

- `AppContainer`.
- Тестовые данные (пользователи, иерархия ресурсов).

---

## 3. Существующие классы: куда они попадают

| Исходный класс или объект | Слой | Комментарий |
|---------------------------|------|-------------|
| `Action` (`Model.kt`) | domain | Без изменений |
| `Permission` (`Model.kt`) | domain | Без изменений |
| `User` (`Data.kt`) | domain | Перенести в `domain/model` |
| `ResourceDef` (`Data.kt`) | domain | Перенести; инкапсулировать `permissions` |
| `Data` (`Data.kt`) | bootstrap и infrastructure | Разделить: фикстуры в `bootstrap`, поиск в репозитории |
| `Security` (`Security.kt`) | infrastructure | Разделить на `Sha256PasswordHasher` и `HexCodec` |
| `run` (`Main.kt`) | presentation и application | Разделить на `CliApplication` и `CheckAccessUseCase` |
| `isValidResourcePath` (`Main.kt`) | domain | Перенести в `ResourcePathValidator` |
| `ExitCodes` (`Main.kt`) | presentation | Без изменений |
| `printHelp` (`Main.kt`) | presentation | Перенести в `HelpPrinter` |

---

## 4. План реструктуризации

### Шаг 1. Создать пакеты

Структура каталогов исходников:

```text
src/main/kotlin/
  domain/
    model/           # Action, Permission, User, ResourceDef
    repository/      # UserRepository, ResourceRepository (интерфейсы)
    service/         # PermissionResolver, ResourcePathValidator
  application/
    port/            # PasswordVerifier, PasswordHasher
    usecase/         # CheckAccessUseCase, AccessRequest, AccessOutcome
  infrastructure/
    repository/      # InMemoryUserRepository, InMemoryResourceRepository
    security/        # Sha256PasswordHasher, HexCodec
  presentation/
    cli/             # CliApplication, ExitCodes, ExitCodeMapper, HelpPrinter
  bootstrap/         # AppContainer
  Main.kt            # Точка входа
```

### Шаг 2. Вынести доменные модели

- `Action`, `Permission` из `Model.kt` перенести в `domain/model`.
- `User` из `Data.kt` перенести в `domain/model`.
- `ResourceDef` из `Data.kt` перенести в `domain/model`, скрыв `permissions` за `permissionFor(login)`.

### Шаг 3. Ввести порты

Объявить интерфейсы:

- `domain/repository/UserRepository` — метод `findByLogin(login)` возвращает `User?`.
- `domain/repository/ResourceRepository` — метод `findDefinition(path)` возвращает `ResourceDef?`.
- `application/port/PasswordVerifier` — метод `verify(password, user)` возвращает `Boolean`.
- `application/port/PasswordHasher` — метод `hash(password)` возвращает пару (saltHex, hashHex).

### Шаг 4. Вынести доменные сервисы

- `DefaultPermissionResolver` реализует `PermissionResolver` и зависит только от `ResourceRepository`.
- `ResourcePathValidator` выделяется из `isValidResourcePath` в `Main.kt`.

### Шаг 5. Реализовать инфраструктуру

- `InMemoryUserRepository` и `InMemoryResourceRepository` — перенести логику поиска из `Data`.
- `Sha256PasswordHasher` — вынести хэширование из `Security`.
- `HexCodec` — выделить `toHex` и `fromHex`.

### Шаг 6. Создать use-case

`CheckAccessUseCase` принимает через конструктор:

- `UserRepository`
- `ResourceRepository`
- `PermissionResolver`
- `PasswordVerifier`
- `ResourcePathValidator`

Метод `execute(request: AccessRequest)` возвращает `AccessOutcome` и выполняет проверки в исходном порядке:

1. `BAD_FORMAT` — валидация пути и объёма.
2. `UNKNOWN_ACTION` — парсинг действия.
3. `BAD_LOGIN` — поиск пользователя.
4. `BAD_PASSWORD` — верификация пароля.
5. `NO_RESOURCE` — существование ресурса.
6. `NO_ACCESS` — проверка прав.
7. `VOLUME_EXCEEDED` — проверка лимита.

### Шаг 7. Создать CLI-адаптер

- `CliApplication` разбирает аргументы через `kotlinx.cli`.
- Вызывает `CheckAccessUseCase`.
- `ExitCodeMapper` преобразует `AccessOutcome` в код выхода.
- `HelpPrinter` выводит справку.

### Шаг 8. Создать composition root

`AppContainer`:

- Создаёт репозитории с фикстурами (пользователи `alice`, `bob`, `carol`; ресурсы `A`, `A.B`, `A.B.C`, `D`, `D.E`).
- Создаёт `Sha256PasswordHasher`, `DefaultPermissionResolver`, `ResourcePathValidator`.
- Собирает `CheckAccessUseCase` и передаёт его в `CliApplication`.

### Шаг 9. Точка входа

`Main.kt` сводится к:

```kotlin
fun main(args: Array<String>) {
    val app = CliApplication(AppContainer.createCheckAccessUseCase())
    exitProcess(app.run(args))
}
```

---

## 5. Что даёт такая структура

- **Тестируемость:** use-case можно тестировать с моками портов без CLI и без реальной криптографии.
- **Заменяемость:** in-memory-хранилище заменяется на файловое или БД без изменения use-case.
- **Направление зависимостей:** бизнес-логика не знает о CLI, `kotlinx.cli`, SHA-256 и hex-кодировании.
- **Локализация изменений:** добавление нового действия или ресурса затрагивает домен и фикстуры, а не CLI-адаптер.

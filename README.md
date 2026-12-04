# rsz

Навчальний інтернет-магазин (книгарня) на **Spring Boot 3.4 · Java 21 · Maven · PostgreSQL 16**.
API: `/api/books`, приклади запитів у [requests.md](requests.md).

## Як знайти ПЗ в історії git

Кожне заняття — окрема гілка з комітами, яка потім зливається в `main` merge-комітом
(`git merge --no-ff`). Тому на `main` один merge = одне заняття.

| Заняття | Гілка | Merge-коміт у `main` | Префікс комітів |
|---|---|---|---|
| 1.1 | `pz1-1` | `Merge pz1-1: 1.1 books API` | `1.1:` |
| 1.2 і 1.3 | `pz1-2` | `Merge pz1-2: 1.2 books CRUD` | `1.2:` |
| 1.4 | `pz1-4` | `Merge pz1-4: 1.4 tests and error handling` | `1.4:` |
| 1.5 | `pz1-5` | `Merge pz1-5: 1.5 test coverage report` | `1.5:` |
| 2.1 | `pz2-1` | `Merge pz2-1: 2.1 PostgreSQL and JPA` | `2.1:` |
| 2.3 | `pz2-3` | `Merge pz2-3: 2.3 Liquibase, pagination, view and function` | `2.3:` |
| 2.5 | `pz2-5` | `Merge pz2-5: 2.5 full-text search and repository tests` | `2.5:` |

1.3 окремої гілки не має: вона вимагає той самий CRUD своєї сутності, що й 1.2.

Лише заняття (по одному рядку на кожне):

```bash
git log --oneline --first-parent main
```

Коміти одного заняття:

```bash
git log --oneline main --grep="^2.3:"
```

Що змінило заняття (файли):

```bash
git diff --stat pz2-1 pz2-3
```

Подивитись код на момент заняття: `git switch pz1-4` (назад — `git switch main`).



Застосунку потрібен PostgreSQL. Найпростіше підняти лише БД у Docker, а застосунок запускати з IDE:

```bash
docker compose up -d postgres
./mvnw spring-boot:run
```

Тестам Postgres не потрібен: інтеграційні тести самі піднімають його через Testcontainers
(потрібен лише запущений Docker).

```bash
./mvnw test
```

## Docker

Усе описано в [docker-compose.yml](docker-compose.yml).

| Команда | Що робить | Порти |
|---|---|---|
| `docker compose up --build` | PostgreSQL + dev: код з хоста, devtools-перезапуск, дебаг | 5432, 8080, 5005 |
| `docker compose --profile prod up --build app-prod` | зібраний jar у JRE-образі | 8081 |
| `docker compose down` | зупинити; дані лишаються в томі `pgdata` | |
| `docker compose down -v` | зупинити й **видалити** дані | |

Подивитись таблицю напряму:

```bash
docker compose exec postgres psql -U bookstore -d bookstore -c "SELECT * FROM books;"
```

Перевірка: `curl localhost:8080/actuator/health` → `{"status":"UP"}`.

### Дебаг (IntelliJ IDEA)

`Run → Edit Configurations → + → Remote JVM Debug`, host `localhost`, port `5005` → Debug.

### Гарячий перезапуск

Після `Build → Build Project` (Ctrl+F9) IDE оновлює `target/classes`, devtools у контейнері
перезапускає застосунок автоматично. Якщо змінився `pom.xml` — `docker compose up --build`.

## Тести

```bash
./mvnw test
```

### Що покрито

**`BookServiceImplTest`** — модульний тест сервісу. Репозиторій підмінено `mock()`, Spring не стартує.

| Метод | Сценарії |
|---|---|
| `findAll` | без жанру → усі книги; порожній жанр → усі; з жанром → викликається `findByGenre` |
| `findById` | існуюча → DTO деталей; неіснуюча → `BookNotFoundException` |
| `create` | у репозиторій іде книга без id, повертається призначений id |
| `update` | існуюча → той самий id і нові поля; неіснуюча → виняток, `save` не викликається |
| `delete` | існуюча → видаляється; неіснуюча → виняток |

**`BookControllerTest`** — `@WebMvcTest` + `MockMvc` + `jsonPath`. Сервіс підмінено `@MockBean`.

| Запит | Сценарії |
|---|---|
| `GET /api/books` | `200` зі списком; параметр `genre` передається в сервіс |
| `GET /api/books/{id}` | `200` з деталями; `404` з тілом `ErrorResponse`; `/abc` → `400` |
| `POST /api/books` | валідний → `201`; невалідний → `400` з переліком полів у `details`; зламаний JSON → `400` |
| `PUT /api/books/{id}` | `200`; неіснуючий → `404` |
| `DELETE /api/books/{id}` | `204` з порожнім тілом; неіснуючий → `404` |

**`BookMapperTest`** — `toCard`, `toDetail` копіюють потрібні поля; `toDomain` створює книгу без id.

**`InMemoryBookRepositoryTest`** — id видаються по черзі, `findAll` сортує за id, `save` з існуючим id
замінює книгу, `findByGenre` ігнорує регістр, `deleteById` повертає `true` лише для існуючої книги.

### Матриця покриття (заняття 1.5)

| Сценарій | Тип тесту | Очікується | Покрито |
|---|---|---|---|
| `findAll` → список | unit + integration | `200`, масив | ✅ |
| `findById` існуючий | unit + integration | `200`, деталі | ✅ |
| `findById` неіснуючий | unit + integration | `404` + тіло помилки | ✅ |
| `create` | unit + integration | `201` | ✅ |
| `create` невалідний | integration | `400` + перелік проблем | ✅ |
| `update` / `delete` | unit + integration | `200` / `204`, `404` для неіснуючого | ✅ |
| Фільтр за жанром | unit + integration | лише книги жанру | ✅ |
| Зламаний JSON, `/api/books/abc` | integration | `400` + тіло помилки | ✅ |

**`BookApiIntegrationTest`** (заняття 2.1) — `@SpringBootTest` + Testcontainers: HTTP → контролер →
сервіс → JPA → справжній PostgreSQL `postgres:16-alpine`. Кожен тест очищає таблицю й сам створює
потрібні книги: запис реально з'являється в таблиці (перевірка через SQL), список і фільтр за
жанром, повний цикл create → read → update → delete, `404` для GET/PUT/DELETE, невалідний POST →
`400` і нічого не збережено.

### Що не покрито і чому

- **Міграції схеми**. Таблицю створює Hibernate (`ddl-auto: update`); міграції будуть на занятті 2.2.
- **`BookSeeder`**. Він лише кладе стартові дані; перевіряти константи не має сенсу.
- **Валідація `PUT`** окремо не перевіряється: там ті самі `@Valid` і `BookRequest`, що й у `POST`.
- **Одночасні запити** до in-memory сховища. `ConcurrentHashMap` і `AtomicLong` потокобезпечні,
  а сховище все одно буде замінене на БД.
- **Помилки 500** (непередбачені винятки). Окремого обробника немає, тож Spring віддає свій
  стандартний формат.

### Формат помилок

Усі помилки проходять через `GlobalExceptionHandler` і мають один формат:

```json
{"status":400,"error":"Bad Request","message":"Помилка валідації вхідних даних",
 "details":["price: ціна має бути додатною","title: назва обов'язкова"]}
```

## Заняття 2.1 — PostgreSQL і JPA

### Що змінилось

| Було | Стало |
|---|---|
| `InMemoryBookRepository` (`Map` у пам'яті) | `JpaBookRepositoryAdapter` → `BookJpaRepository` (Spring Data) → PostgreSQL |
| `Book` — звичайний клас | `Book` — `@Entity`, таблиця `books` |
| дані зникають після перезапуску | дані в томі `pgdata` переживають перезапуск |

**Сервіс і контролер не змінились** (DIP): вони залежать від інтерфейсу `BookRepository`,
а не від його реалізації. Змінилась лише реалізація репозиторію. In-memory варіант лишився
під профілем `inmemory`, а `@Primary` на адаптері гарантує, що за замовчуванням Spring
обере JPA.

Єдина правка в сервісі — анотації `@Transactional`, без зміни логіки:
- клас позначено `@Transactional(readOnly = true)`, тож читання йде в транзакції лише для читання;
- `create`, `update`, `delete` мають `@Transactional`, тому «перевірити, що книга є → записати»
  виконується як одне ціле.

`LazyInitializationException` тут не виникає, бо в `Book` немає лінивих колекцій
(`@ElementCollection`, `@OneToMany`): усі поля прості й читаються одним `SELECT`. OSIV вимкнено
(`spring.jpa.open-in-view: false`).

Сидер тепер заповнює таблицю лише тоді, коли вона порожня, інакше кожен перезапуск додавав би
книги повторно.

### Доказ персистентності

Перевірено так: `docker compose up --build` → `POST /api/books` («Інтернат») →
`docker compose restart app` → книга на місці; далі `docker compose down` (без `-v`) і знову
`up` → книга теж на місці. Рядок у PostgreSQL:

```
$ docker compose exec postgres psql -U bookstore -d bookstore -c "SELECT id, title, author, price, published_year, genre FROM books ORDER BY id;"
 id |        title         |        author         | price  | published_year |    genre
----+----------------------+-----------------------+--------+----------------+--------------
  1 | Кобзар               | Тарас Шевченко        | 420.00 |           1840 | Поезія
  2 | Тіні забутих предків | Михайло Коцюбинський  | 235.50 |           1911 | Повість
  3 | Лісова пісня         | Леся Українка         | 199.00 |           1911 | Драма-феєрія
  4 | Місто                | Валер'ян Підмогильний | 310.00 |           1928 | Роман
  5 | Ворошиловград        | Сергій Жадан          | 385.00 |           2010 | Роман
  6 | Інтернат             | Сергій Жадан          | 360.00 |           2017 | Роман
(6 rows)
```

## Заняття 2.3 — Liquibase, пагінація, VIEW і функція

### Liquibase замість `ddl-auto: update`

Схему й стартові дані тепер створюють міграції, а Hibernate лише перевіряє схему
(`ddl-auto: validate`): якщо таблиця не збігається з `@Entity`, застосунок не стартує.

```
src/main/resources/db/changelog/
├── db.changelog-master.yaml        ← єдина точка входу, підключає файли по черзі
└── changes/
    ├── 001-create-books.yaml        ← createTable books
    ├── 002-seed-books.yaml          ← 22 книги + зсув лічильника id на 23
    └── 003-view-and-function.yaml   ← VIEW books_cheap і функція count_books_by_author
```

Застосовані changeSet-и Liquibase записує в таблицю `databasechangelog`, тому кожен виконується
лише раз. **Вже застосований changeSet не редагують** — Liquibase зберігає його контрольну суму
і при зміні не дасть застосунку стартувати. Нові зміни додають новим файлом.

`BookSeeder` видалено: стартові книги тепер дає міграція `002`.

> ⚠️ **Один раз після переходу з 2.1:** у томі `pgdata` лишилась таблиця, яку створив Hibernate,
> і Liquibase не зможе створити її вдруге. Видали старі дані:
> ```bash
> docker compose down -v
> ```
> Далі `docker compose up --build` створить усе з нуля з міграцій.

### Пагінація і сортування

`GET /api/books/page?page=0&size=10&sort=price,desc&genre=роман&author=жадан`

- Spring сам збирає `Pageable` з параметрів `page`, `size`, `sort`; без параметрів —
  `@PageableDefault(size = 10, sort = "id")`, максимум `size` — 50.
- Репозиторій повертає `Page<Book>`: Spring виконує запит із `LIMIT/OFFSET` і окремий
  `COUNT`, тому відомі `totalElements` і `totalPages`.
- Назовні йде власний `PageDto` (`content`, `page`, `size`, `totalElements`, `totalPages`),
  а не Spring-тип `Page`.
- Фільтр — JPQL `@Query` з опційними параметрами `(:genre IS NULL OR ...)`. Нижній регістр і
  `%...%` будує адаптер: `LOWER()` над `null`-параметром ламається на PostgreSQL.
- Сортувати можна лише за дозволеними полями (білий список у сервісі). Інакше — `400`, а не
  помилка БД: з власним `@Query` Spring сам поле сортування не перевіряє.

Ланцюжок той самий: `BookController` → `BookService` → `BookRepository` (інтерфейс) →
`JpaBookRepositoryAdapter` → `BookJpaRepository`.

### VIEW і збережена функція

- **VIEW `books_cheap`** — збережений запит «книги до 250 грн». Читається нативним SQL
  (`nativeQuery = true`), бо JPQL знає лише сутності. Для сторінок нативному запиту потрібен
  окремий `countQuery`. Ендпоінт: `GET /api/books/cheap`.
- **Функція `count_books_by_author(text)`** — рахує книги за частиною імені автора.
  Викликається `SELECT count_books_by_author(:authorPart)`. Ендпоінт: `GET /api/books/count?author=`.

Подивитись напряму:

```bash
docker compose exec postgres psql -U bookstore -d bookstore -c "SELECT title, price FROM books_cheap;"
```
```bash
docker compose exec postgres psql -U bookstore -d bookstore -c "SELECT count_books_by_author('жадан');"
```

### Тести 2.3

`BookApiIntegrationTest` (Testcontainers, реальний Postgres, кожен тест чистить таблицю і створює
свої книги):
- 25 книг, `size=10` → 10 у вмісті, `totalElements=25`, `totalPages=3`; остання сторінка — 5 книг;
- `sort=price,desc` → найдорожча перша;
- фільтр `genre` + частина `author` без урахування регістру;
- невідоме поле сортування → `400`;
- VIEW: лише книги до 250 грн, найдешевші спочатку; сторінки поверх view з `countQuery`;
- функція: кількість книг автора за частиною імені.

Плюс модульні тести сервісу (маппінг `Page` → `PageDto`, білий список сортування) і тести
контролера (`Pageable` з параметрів, значення за замовчуванням, `400` на `size=500` і без `author`).

## Заняття 2.5 — повнотекстовий пошук і тести репозиторію

### Повнотекстовий пошук (FTS)

`GET /api/books/search?q=...` — пошук за **словами** в назві, авторі й описі.

Міграція `004-fts-search-vector.yaml` (новий changeSet, старі не чіпаємо):
1. колонка `search_vector` типу `tsvector` — слова книги у вигляді, зручному для пошуку;
2. заповнення для наявних книг;
3. **GIN-індекс** — пошук `@@` не перебирає всі рядки;
4. **тригер** `BEFORE INSERT OR UPDATE` — перераховує вектор з полів рядка, тож він завжди
   відповідає поточному тексту, і Java-код про нього взагалі не знає.

Конфігурація `'simple'`: ділить текст на слова й переводить у нижній регістр без стемінгу
(вбудованої української конфігурації в PostgreSQL немає). Ваги: назва `A`, автор `B`,
опис `C` — тому `ts_rank` ставить книгу зі словом у назві вище.

Колонку `search_vector` **не замаплено** в `Book`: це суто колонка БД, а `ddl-auto: validate`
перевіряє лише поля сутності.

Запит — нативний SQL, бо в JPQL немає операторів повнотекстового пошуку:

```sql
SELECT * FROM books
WHERE search_vector @@ plainto_tsquery('simple', :q)       -- усі слова запиту (І)
ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
```

Чим відрізняється від `LIKE '%…%'`: шукає цілі слова («Ворошилов» не знайде «Ворошиловград»),
кілька слів звужують результат, є ранжування за релевантністю, і завдяки GIN-індексу не
потрібен перебір усієї таблиці.

### Фільтр і пагінація

Залишились з 2.3: `GET /api/books/page?page=&size=&sort=поле,asc|desc&genre=&author=`.

### Тести репозиторію: `BookJpaRepositoryDataJpaTest`

`@DataJpaTest` піднімає лише JPA, репозиторії й Liquibase — без веб-шару й сервісу, тому
перевіряє саме **запити**. Особливості:
- `@AutoConfigureTestDatabase(replace = NONE)` — інакше `@DataJpaTest` підставив би вбудовану
  БД у пам'яті; так лишається реальний PostgreSQL з Testcontainers;
- Liquibase створює ту саму схему, view, функцію й тригер, що й у проді;
- кожен тест іде в транзакції, яка **відкочується** наприкінці; тест спершу видаляє стартові
  книги й зберігає лише свої (через `TestEntityManager`), тому не залежить ні від сіду, ні від
  інших тестів;
- перед нативними запитами `flush()` — щоб рядки дійшли до БД і спрацював тригер.

Що перевірено:

| Тест | Що доводить |
|---|---|
| `page_returnsRequestedSize_andTotals` | 25 книг, `size=10` → 10 у вмісті, `totalElements=25`, 3 сторінки |
| `page_sortsByPriceDesc` | сортування за ціною спадає |
| `page_filtersByGenreAndAuthorPart_ignoringCase` | фільтр жанру й частини автора без регістру |
| `search_findsByWholeWord_notBySubstring` | ціле слово знаходиться, частина слова — ні |
| `search_lookAtTitleAuthorAndDescription` | шукає в авторі й описі теж |
| `search_severalWords_allMustMatch_soResultNarrows` | друге слово звужує результат |
| `search_ranksTitleMatchAboveDescriptionMatch` | **релевантність**: слово в назві вище, ніж в описі |
| `search_triggerUpdatesVector_whenTitleChanges` | після `UPDATE` тригер перебудовує вектор |
| `cheapView_returnsOnlyBooksUnder250_cheapestFirst` | VIEW з 2.3 |
| `countByAuthor_callsFunction_partOfNameIgnoringCase` | збережена функція з 2.3 |

Пошук додатково перевірено наскрізно в `BookApiIntegrationTest` (HTTP → … → Postgres),
у `BookControllerTest` (порожній `q` → `400`) і в `BookServiceImplTest`.

### N+1 (самостійна робота)

Проблема N+1 виникає, коли в сутності є лінивий зв'язок (`@ManyToOne`, `@OneToMany`), і для
кожного рядка списку Hibernate довантажує його окремим запитом. У `Book` зв'язків немає: автор —
звичайний рядок, тому перелік завжди йде **одним** запитом (плюс `COUNT` для сторінки), і N+1
тут не виникає. Якби автор був окремою сутністю `Author`, це лікувалося б
`@EntityGraph(attributePaths = {"author"})` або `JOIN FETCH` у запиті.

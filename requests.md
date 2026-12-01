# Приклади запитів до API книгарні

Запуск: `docker compose up --build` (або `docker compose up -d postgres` і `./mvnw spring-boot:run`). База: `http://localhost:8080`.

| Операція | Метод і шлях | Успіх | Помилка |
|---|---|---|---|
| Перелік (фільтр за жанром) | `GET /api/books?genre=...` | `200` | — |
| Сторінка з сортуванням і фільтром | `GET /api/books/page?page=&size=&sort=&genre=&author=` | `200` | `400` (невідоме поле сортування) |
| Дешеві книги (SQL VIEW) | `GET /api/books/cheap?page=&size=` | `200` | `400` (`size` > 50) |
| Повнотекстовий пошук | `GET /api/books/search?q=...` | `200` | `400` (порожній `q`) |
| Кількість книг автора (функція БД) | `GET /api/books/count?author=...` | `200` | `400` (без `author`) |
| Одна книга | `GET /api/books/{id}` | `200` | `404` |
| Створити | `POST /api/books` | `201` | — |
| Оновити | `PUT /api/books/{id}` | `200` | `404` |
| Видалити | `DELETE /api/books/{id}` | `204` | `404` |

## 1. Перелік книг

```bash
curl -s http://localhost:8080/api/books
```

Відповідь `200` — масив карток:

```json
[
  {"id":1,"title":"Кобзар","author":"Тарас Шевченко","price":420.00,"coverUrl":"/images/covers/kobzar.svg"},
  {"id":2,"title":"Тіні забутих предків","author":"Михайло Коцюбинський","price":235.50,"coverUrl":"/images/covers/tini.svg"}
]
```

## 2. Фільтр за жанром

Регістр не важливий. Кирилицю в URL треба кодувати, тому `-G --data-urlencode`:

```bash
curl -s -G --data-urlencode "genre=роман" http://localhost:8080/api/books
```

Відповідь `200`: лише «Місто» і «Ворошиловград».

## 2a. Пагінація і сортування (заняття 2.3)

Стартові дані — 22 книги з міграції Liquibase. Параметри: `page` (з 0), `size` (за замовчуванням 10,
максимум 50), `sort=поле,asc|desc`. Сортувати можна за `id`, `title`, `author`, `price`,
`publishedYear`, `genre`, `pages`.

Перша сторінка:

```bash
curl -s "http://localhost:8080/api/books/page?page=0&size=10"
```

```json
{"content":[{"id":1,"title":"Кобзар",...}, ... {"id":10,"title":"Захар Беркут",...}],
 "page":0,"size":10,"totalElements":22,"totalPages":3}
```

Друга сторінка — інші 10 книг (id 11–20):

```bash
curl -s "http://localhost:8080/api/books/page?page=1&size=10"
```

```json
{"content":[{"id":11,"title":"Енеїда",...}, ... {"id":20,"title":"Чорна рада",...}],
 "page":1,"size":10,"totalElements":22,"totalPages":3}
```

Найдорожчі спочатку:

```bash
curl -s "http://localhost:8080/api/books/page?size=3&sort=price,desc"
```

Відповідь: «Музей покинутих секретів» (520), «Кобзар» (420), «Сад Гетсиманський» (410).

Фільтр: жанр (точно, без регістру) і частина імені автора:

```bash
curl -s -G --data-urlencode "genre=роман" --data-urlencode "author=багряний" \
  http://localhost:8080/api/books/page
```

Відповідь: «Тигролови», «Сад Гетсиманський».

Невідоме поле сортування:

```bash
curl -s "http://localhost:8080/api/books/page?sort=color"
```

```json
{"status":400,"error":"Bad Request","message":"Невідоме поле для сортування: 'color'","details":[]}
```

## 2b. SQL VIEW і збережена функція (заняття 2.3)

Книги дешевші за 250 грн, з view `books_cheap`, найдешевші спочатку:

```bash
curl -s "http://localhost:8080/api/books/cheap?page=0&size=5"
```

Відповідь: `totalElements` 9, спершу «Intermezzo» (115), «Камінний хрест» (120), «Кайдашева сім'я» (180)…

Кількість книг автора, функція `count_books_by_author`:

```bash
curl -s -G --data-urlencode "author=костенко" http://localhost:8080/api/books/count
```

```json
{"author":"костенко","count":2}
```

## 2c. Повнотекстовий пошук (заняття 2.5)

Шукає **цілі слова** в назві, авторі й описі, без урахування регістру. Найрелевантніші — першими:
слово в назві важить більше, ніж в авторі чи описі.

```bash
curl -s -G --data-urlencode "q=місто" http://localhost:8080/api/books/search
```

Відповідь: «Місто» (слово в назві), потім «Інтернат» (слово лише в описі).

Кілька слів — мають бути всі, тож результат звужується:

```bash
curl -s -G --data-urlencode "q=багряний" http://localhost:8080/api/books/search
```

Відповідь: «Тигролови», «Сад Гетсиманський».

```bash
curl -s -G --data-urlencode "q=багряний тайзі" http://localhost:8080/api/books/search
```

Відповідь: лише «Тигролови».

Частина слова **не** знаходиться — це пошук за словом, а не `LIKE`:

```bash
curl -s -G --data-urlencode "q=Ворошилов" http://localhost:8080/api/books/search
```

Відповідь: `[]`.

Порожній запит:

```bash
curl -s "http://localhost:8080/api/books/search?q=%20"
```

```json
{"status":400,"error":"Bad Request","message":"Некоректні параметри запиту",
 "details":["q: запит пошуку не може бути порожнім"]}
```

## 3. Одна книга з деталями

```bash
curl -s http://localhost:8080/api/books/2
```

Відповідь `200`:

```json
{"id":2,"title":"Тіні забутих предків","author":"Михайло Коцюбинський","price":235.50,
 "publishedYear":1911,"genre":"Повість","pages":128,"coverUrl":"/images/covers/tini.svg",
 "description":"Історія кохання Івана та Марічки на тлі гуцульських Карпат, їхніх звичаїв і вірувань."}
```

Неіснуюча книга:

```bash
curl -i http://localhost:8080/api/books/999
```

Відповідь: `HTTP/1.1 404`.

## 4. Створити книгу

```bash
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{"title":"Інтернат","author":"Сергій Жадан","price":360.00,"publishedYear":2017,
       "genre":"Роман","pages":336,"coverUrl":null,
       "description":"Вчитель Паша їде через охоплене війною місто по племінника."}'
```

Відповідь `201` — створена книга з новим `id` (на чистій базі — `23`, бо 22 книги вже є з міграції).

## 5. Оновити книгу

```bash
curl -i -X PUT http://localhost:8080/api/books/23 \
  -H "Content-Type: application/json" \
  -d '{"title":"Інтернат","author":"Сергій Жадан","price":299.00,"publishedYear":2017,
       "genre":"Роман","pages":336}'
```

Відповідь `200` — оновлена книга. Для неіснуючого id (`/api/books/999`) — `404`.

## 6. Видалити книгу

```bash
curl -i -X DELETE http://localhost:8080/api/books/23
```

Відповідь `204` без тіла. Повторне видалення або неіснуючий id — `404`.

## Обкладинка

```bash
curl -I http://localhost:8080/images/covers/kobzar.svg
```

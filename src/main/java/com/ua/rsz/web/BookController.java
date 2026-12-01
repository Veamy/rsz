package com.ua.rsz.web;

import com.ua.rsz.service.BookService;
import com.ua.rsz.web.dto.AuthorCountDto;
import com.ua.rsz.web.dto.BookCardDto;
import com.ua.rsz.web.dto.BookDetailDto;
import com.ua.rsz.web.dto.BookRequest;
import com.ua.rsz.web.dto.PageDto;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * REST API for books. It only handles HTTP: take the request, return a DTO.
 *   GET    /api/books?genre=..  → list of book cards (genre is optional)
 *   GET    /api/books/page      → one page of cards: ?page=0&size=10&sort=price,desc&genre=..&author=..
 *   GET    /api/books/search?q= → full-text search by words, most relevant first
 *   GET    /api/books/cheap     → books under 250 UAH, from the SQL view books_cheap
 *   GET    /api/books/count?author=..  → number of books by author, from a stored function
 *   GET    /api/books/{id}      → one book with details
 *   POST   /api/books           → create, 201
 *   PUT    /api/books/{id}      → update, 200
 *   DELETE /api/books/{id}      → delete, 204
 * A missing id gives 404, invalid input gives 400.
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping
    public List<BookCardDto> list(@RequestParam(required = false) String genre) {
        return bookService.findAll(genre);
    }

    /**
     * Paged and sorted list. Spring builds the Pageable from the query:
     * page (from 0), size, sort=field,asc|desc (repeat sort for several fields).
     * Without parameters: first page, 10 books, sorted by id.
     */
    @GetMapping("/page")
    public PageDto<BookCardDto> page(@RequestParam(required = false) String genre,
                                     @RequestParam(required = false) String author,
                                     @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return bookService.findPage(genre, author, pageable);
    }

    /**
     * Full-text search by words in title, author and description.
     * Declared before /{id}: a fixed path segment should come before a variable one.
     */
    @GetMapping("/search")
    public List<BookCardDto> search(@RequestParam @NotBlank(message = "q: запит пошуку не може бути порожнім") String q) {
        return bookService.search(q);
    }

    /** Books under 250 UAH, cheapest first. Read from the SQL view books_cheap. */
    @GetMapping("/cheap")
    public PageDto<BookCardDto> cheap(@RequestParam(defaultValue = "0") @Min(value = 0, message = "page: номер сторінки не може бути від'ємним") int page,
                                      @RequestParam(defaultValue = "10") @Min(value = 1, message = "size: щонайменше 1") @Max(value = 50, message = "size: щонайбільше 50") int size) {
        return bookService.findCheap(page, size);
    }

    /** How many books have this text in the author name. Calls the stored function. */
    @GetMapping("/count")
    public AuthorCountDto countByAuthor(@RequestParam @NotBlank(message = "author: автор не може бути порожнім") String author) {
        return bookService.countByAuthor(author);
    }

    @GetMapping("/{id}")
    public BookDetailDto getOne(@PathVariable Long id) {
        return bookService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookDetailDto create(@Valid @RequestBody BookRequest request) {
        return bookService.create(request);
    }

    @PutMapping("/{id}")
    public BookDetailDto update(@PathVariable Long id, @Valid @RequestBody BookRequest request) {
        return bookService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        bookService.delete(id);
    }
}

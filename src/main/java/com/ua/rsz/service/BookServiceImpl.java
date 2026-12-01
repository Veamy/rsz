package com.ua.rsz.service;

import com.ua.rsz.domain.Book;
import com.ua.rsz.exception.BookNotFoundException;
import com.ua.rsz.exception.InvalidSortException;
import com.ua.rsz.repository.BookRepository;
import com.ua.rsz.service.mapper.BookMapper;
import com.ua.rsz.web.dto.AuthorCountDto;
import com.ua.rsz.web.dto.BookCardDto;
import com.ua.rsz.web.dto.BookDetailDto;
import com.ua.rsz.web.dto.BookRequest;
import com.ua.rsz.web.dto.PageDto;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Implements {@link BookService}. Spring passes the dependencies into the constructor.
 *
 * Transactions: by default every method is read-only (no dirty checking, cheaper).
 * Methods that change data have their own @Transactional, so "check then write"
 * in update and delete runs as one unit: all or nothing.
 */
@Service
@Transactional(readOnly = true)
public class BookServiceImpl implements BookService {

    /** Fields the client may sort by. Anything else gives 400, not a database error. */
    private static final Set<String> SORTABLE = Set.of(
            "id", "title", "author", "price", "publishedYear", "genre", "pages");

    private final BookRepository repository;
    private final BookMapper mapper;

    public BookServiceImpl(BookRepository repository, BookMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public List<BookCardDto> findAll(String genre) {
        List<Book> books = (genre == null || genre.isBlank())
                ? repository.findAll()
                : repository.findByGenre(genre);
        return books.stream()
                .map(mapper::toCard)
                .toList();
    }

    @Override
    public PageDto<BookCardDto> findPage(String genre, String author, Pageable pageable) {
        checkSort(pageable.getSort());
        return mapper.toCardPage(repository.findPage(genre, author, pageable));
    }

    @Override
    public List<BookCardDto> search(String query) {
        return repository.search(query.trim()).stream()
                .map(mapper::toCard)
                .toList();
    }

    @Override
    public PageDto<BookCardDto> findCheap(int page, int size) {
        // no sort here: the view query already orders by price
        return mapper.toCardPage(repository.findCheap(PageRequest.of(page, size)));
    }

    @Override
    public AuthorCountDto countByAuthor(String author) {
        return new AuthorCountDto(author, repository.countByAuthor(author));
    }

    private static void checkSort(Sort sort) {
        for (Sort.Order order : sort) {
            if (!SORTABLE.contains(order.getProperty())) {
                throw new InvalidSortException(order.getProperty());
            }
        }
    }

    @Override
    public BookDetailDto findById(Long id) {
        return mapper.toDetail(getExisting(id));
    }

    @Override
    @Transactional
    public BookDetailDto create(BookRequest request) {
        Book book = mapper.toDomain(request);   // id is null, the repository will set it
        return mapper.toDetail(repository.save(book));
    }

    @Override
    @Transactional
    public BookDetailDto update(Long id, BookRequest request) {
        getExisting(id);                        // 404 if the book does not exist
        Book book = mapper.toDomain(request);
        book.setId(id);                         // keep the same id
        return mapper.toDetail(repository.save(book));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.deleteById(id)) {
            throw new BookNotFoundException(id);
        }
    }

    private Book getExisting(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
    }
}

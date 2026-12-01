package com.ua.rsz.repository;

import com.ua.rsz.domain.Book;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Keeps books in memory, without a database.
 * Used only with the "inmemory" profile: --spring.profiles.active=inmemory.
 * Normally the app uses JpaBookRepositoryAdapter (PostgreSQL).
 */
@Repository
@Profile("inmemory")
public class InMemoryBookRepository implements BookRepository {

    private final Map<Long, Book> storage = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public List<Book> findAll() {
        return storage.values().stream()
                .sorted(Comparator.comparing(Book::getId))
                .toList();
    }

    @Override
    public List<Book> findByGenre(String genre) {
        return findAll().stream()
                .filter(book -> book.getGenre() != null && book.getGenre().equalsIgnoreCase(genre))
                .toList();
    }

    @Override
    public Page<Book> findPage(String genre, String author, Pageable pageable) {
        List<Book> matching = findAll().stream()
                .filter(book -> genre == null || genre.isBlank() || book.getGenre().equalsIgnoreCase(genre))
                .filter(book -> author == null || author.isBlank()
                        || book.getAuthor().toLowerCase().contains(author.toLowerCase()))
                .sorted(comparatorFor(pageable.getSort()))
                .toList();
        int from = (int) Math.min(pageable.getOffset(), matching.size());
        int to = Math.min(from + pageable.getPageSize(), matching.size());
        return new PageImpl<>(matching.subList(from, to), pageable, matching.size());
    }

    /** Simple stand-in for full-text search: every word of the query must be a whole word of the book. */
    @Override
    public List<Book> search(String query) {
        List<String> words = words(query);
        return findAll().stream()
                .filter(book -> words(book.getTitle() + " " + book.getAuthor() + " " + book.getDescription())
                        .containsAll(words))
                .toList();
    }

    private static List<String> words(String text) {
        return Arrays.stream(text.toLowerCase().split("[^\\p{L}\\p{N}']+"))
                .filter(word -> !word.isBlank())
                .toList();
    }

    @Override
    public Page<Book> findCheap(Pageable pageable) {
        List<Book> cheap = findAll().stream()
                .filter(book -> book.getPrice().compareTo(new BigDecimal("250")) < 0)
                .sorted(Comparator.comparing(Book::getPrice).thenComparing(Book::getId))
                .toList();
        int from = (int) Math.min(pageable.getOffset(), cheap.size());
        int to = Math.min(from + pageable.getPageSize(), cheap.size());
        return new PageImpl<>(cheap.subList(from, to), pageable, cheap.size());
    }

    @Override
    public long countByAuthor(String authorPart) {
        return findAll().stream()
                .filter(book -> book.getAuthor().toLowerCase().contains(authorPart.toLowerCase()))
                .count();
    }

    /** Builds a comparator from Sort, reading each property by name (e.g. "price"); ties go by id. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Comparator<Book> comparatorFor(Sort sort) {
        Comparator<Book> result = (a, b) -> 0;
        for (Sort.Order order : sort) {
            Comparator<Book> byProperty = Comparator.comparing(
                    book -> (Comparable) new BeanWrapperImpl(book).getPropertyValue(order.getProperty()),
                    Comparator.nullsLast(Comparator.naturalOrder()));
            result = result.thenComparing(order.isAscending() ? byProperty : byProperty.reversed());
        }
        return result.thenComparing(Book::getId);
    }

    @Override
    public Optional<Book> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public Book save(Book book) {
        if (book.getId() == null) {
            book.setId(sequence.incrementAndGet());
        }
        storage.put(book.getId(), book);
        return book;
    }

    @Override
    public boolean deleteById(Long id) {
        return storage.remove(id) != null;
    }
}

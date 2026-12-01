package com.ua.rsz.repository;

import com.ua.rsz.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

/**
 * Where books are stored.
 * Layer: repository. The service uses this interface, not a concrete class.
 */
public interface BookRepository {

    List<Book> findAll();

    /** Books of one genre, case does not matter. */
    List<Book> findByGenre(String genre);

    /**
     * One page of books, sorted as the pageable says.
     * @param genre  exact genre, case does not matter; null means any
     * @param author part of the author name, case does not matter; null means any
     */
    Page<Book> findPage(String genre, String author, Pageable pageable);

    /**
     * Full-text search by words in the title, author and description.
     * Finds whole words (not parts of words); several words must all be present.
     * The most relevant books come first.
     */
    List<Book> search(String query);

    /** One page of books under 250 UAH, cheapest first (read from the books_cheap view). */
    Page<Book> findCheap(Pageable pageable);

    /** How many books have this text in the author name (the count_books_by_author function). */
    long countByAuthor(String authorPart);

    Optional<Book> findById(Long id);

    /** Creates a new book (when id is null) or replaces an existing one. */
    Book save(Book book);

    /** @return true if the book existed and was removed */
    boolean deleteById(Long id);
}

package com.ua.rsz.repository.jpa;

import com.ua.rsz.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Spring Data repository. Spring writes the code for us at startup:
 * save, findById, findAll, deleteById come from JpaRepository,
 * and findByGenreIgnoreCaseOrderById is built from the method name.
 */
public interface BookJpaRepository extends JpaRepository<Book, Long> {

    List<Book> findByGenreIgnoreCaseOrderById(String genre);

    /**
     * Page of books with two optional filters. A null parameter switches its filter off.
     * The values come already in lower case (and with % for the author) from the adapter:
     * calling LOWER() on a null parameter breaks on PostgreSQL, so we only lower the column.
     * Spring adds ORDER BY, LIMIT and OFFSET from the Pageable and runs a second COUNT query
     * for totalElements.
     */
    @Query("""
            SELECT b FROM Book b
            WHERE (:genre IS NULL OR LOWER(b.genre) = CAST(:genre AS string))
              AND (:authorPattern IS NULL OR LOWER(b.author) LIKE CAST(:authorPattern AS string))
            """)
    Page<Book> findPage(@Param("genre") String genre,
                        @Param("authorPattern") String authorPattern,
                        Pageable pageable);

    /**
     * Reads the books_cheap VIEW with native SQL (JPQL knows only entities, not views).
     * For a native query with paging Spring needs a separate countQuery for totalElements.
     * The order is fixed in SQL, so the pageable passed here must have no sort.
     */
    @Query(value = "SELECT * FROM books_cheap ORDER BY price, id",
           countQuery = "SELECT count(*) FROM books_cheap",
           nativeQuery = true)
    Page<Book> findCheap(Pageable pageable);

    /**
     * Full-text search with native SQL: JPQL has no full-text operators.
     * plainto_tsquery turns the user's text into a query where all words must match (AND).
     * @@ is true when the book's search_vector matches the query.
     * ts_rank gives a relevance score: title words weigh more than author or description words.
     */
    @Query(value = """
            SELECT * FROM books
            WHERE search_vector @@ plainto_tsquery('simple', :q)
            ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
            """, nativeQuery = true)
    List<Book> searchFullText(@Param("q") String q);

    /** Calls the stored function count_books_by_author. */
    @Query(value = "SELECT count_books_by_author(:authorPart)", nativeQuery = true)
    long countByAuthor(@Param("authorPart") String authorPart);
}

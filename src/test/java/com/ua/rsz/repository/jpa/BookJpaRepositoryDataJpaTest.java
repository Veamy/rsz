package com.ua.rsz.repository.jpa;

import com.ua.rsz.TestcontainersConfig;
import com.ua.rsz.domain.Book;
import com.ua.rsz.repository.BookRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Repository slice test: only JPA, repositories and Liquibase start, no web layer and no service.
 * It checks our queries (paging, filter, full-text search, view, function) on a REAL PostgreSQL:
 *  - @DataJpaTest would use an in-memory database by default;
 *    @AutoConfigureTestDatabase(replace = NONE) keeps our PostgreSQL from Testcontainers;
 *  - Liquibase creates the schema, the view, the function and the FTS trigger, as in production;
 *  - every test runs in a transaction that is rolled back at the end, so tests do not affect
 *    each other. Each test first removes the seeded books and saves only the books it needs.
 *
 * We test the adapter through our BookRepository interface, and it calls BookJpaRepository.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfig.class, JpaBookRepositoryAdapter.class})
class BookJpaRepositoryDataJpaTest {

    @Autowired
    private BookRepository repository;          // our interface → JpaBookRepositoryAdapter

    @Autowired
    private BookJpaRepository jpa;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void startWithEmptyTable() {
        jpa.deleteAllInBatch();                 // remove the 22 seeded books (rolled back after the test)
    }

    private Book book(String title, String author, String price, String genre, String description) {
        Book book = new Book(null, title, author, new BigDecimal(price), 2000, genre, 100, null, description);
        em.persist(book);
        return book;
    }

    private Book book(String title, String price) {
        return book(title, "Автор", price, "Роман", "Опис");
    }

    /** Sends pending inserts to the database, so the trigger runs and native queries see the rows. */
    private void flush() {
        em.flush();
        em.clear();
    }

    // ---------- paging and sorting ----------

    @Test
    void page_returnsRequestedSize_andTotals() {
        for (int i = 1; i <= 25; i++) {
            book("Книга " + i, "100.00");
        }
        flush();

        Page<Book> page = repository.findPage(null, null, PageRequest.of(0, 10, Sort.by("id")));

        assertThat(page.getContent()).hasSize(10);
        assertThat(page.getTotalElements()).isEqualTo(25);
        assertThat(page.getTotalPages()).isEqualTo(3);
    }

    @Test
    void page_sortsByPriceDesc() {
        book("Дешева", "50.00");
        book("Дорога", "900.00");
        book("Середня", "300.00");
        flush();

        Page<Book> page = repository.findPage(null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));

        assertThat(page.getContent()).extracting(Book::getTitle).containsExactly("Дорога", "Середня", "Дешева");
    }

    @Test
    void page_filtersByGenreAndAuthorPart_ignoringCase() {
        book("Ворошиловград", "Сергій Жадан", "385.00", "Роман", "Опис");
        book("Месопотамія", "Сергій Жадан", "300.00", "Новела", "Опис");
        book("Місто", "Валер'ян Підмогильний", "310.00", "Роман", "Опис");
        flush();

        Page<Book> page = repository.findPage("РОМАН", "жад", PageRequest.of(0, 10, Sort.by("id")));

        assertThat(page.getContent()).extracting(Book::getTitle).containsExactly("Ворошиловград");
    }

    // ---------- full-text search ----------

    @Test
    void search_findsByWholeWord_notBySubstring() {
        book("Ворошиловград", "Сергій Жадан", "385.00", "Роман", "Герман повертається на Схід");
        flush();

        assertThat(repository.search("ворошиловград")).hasSize(1);   // whole word, any case
        assertThat(repository.search("Ворошилов")).isEmpty();        // part of a word: not found
    }

    @Test
    void search_lookAtTitleAuthorAndDescription() {
        book("Ворошиловград", "Сергій Жадан", "385.00", "Роман", "Герман повертається на Схід");
        flush();

        assertThat(repository.search("жадан")).hasSize(1);          // author
        assertThat(repository.search("повертається")).hasSize(1);   // description
    }

    @Test
    void search_severalWords_allMustMatch_soResultNarrows() {
        book("Тигролови", "Іван Багряний", "290.00", "Роман", "Життя серед мисливців у тайзі");
        book("Сад Гетсиманський", "Іван Багряний", "410.00", "Роман", "Роман про в'язня радянської тюрми");
        flush();

        assertThat(repository.search("багряний")).hasSize(2);
        assertThat(repository.search("багряний тайзі")).extracting(Book::getTitle).containsExactly("Тигролови");
    }

    @Test
    void search_ranksTitleMatchAboveDescriptionMatch() {
        // "місто" only in the description: weight C
        book("Ворошиловград", "Сергій Жадан", "385.00", "Роман", "Герман повертається в рідне місто");
        // "місто" in the title: weight A, so it must be first even though it was saved later
        book("Місто", "Валер'ян Підмогильний", "310.00", "Роман", "Степан приїздить до Києва");
        flush();

        List<Book> found = repository.search("місто");

        assertThat(found).extracting(Book::getTitle).containsExactly("Місто", "Ворошиловград");
    }

    @Test
    void search_triggerUpdatesVector_whenTitleChanges() {
        Book saved = book("Стара назва", "100.00");
        flush();
        Book loaded = em.find(Book.class, saved.getId());
        loaded.setTitle("Нова назва");
        flush();                                // UPDATE → trigger rebuilds search_vector

        assertThat(repository.search("нова")).hasSize(1);
        assertThat(repository.search("стара")).isEmpty();
    }

    // ---------- view and stored function ----------

    @Test
    void cheapView_returnsOnlyBooksUnder250_cheapestFirst() {
        book("Дорога", "400.00");
        book("Дешева", "90.00");
        book("Рівно 250", "250.00");
        flush();

        Page<Book> cheap = repository.findCheap(PageRequest.of(0, 10));

        assertThat(cheap.getContent()).extracting(Book::getTitle).containsExactly("Дешева");
        assertThat(cheap.getTotalElements()).isEqualTo(1);
    }

    @Test
    void countByAuthor_callsFunction_partOfNameIgnoringCase() {
        book("Ворошиловград", "Сергій Жадан", "385.00", "Роман", "Опис");
        book("Інтернат", "Сергій Жадан", "360.00", "Роман", "Опис");
        book("Місто", "Валер'ян Підмогильний", "310.00", "Роман", "Опис");
        flush();

        assertThat(repository.countByAuthor("жадан")).isEqualTo(2);
        assertThat(repository.countByAuthor("Гончар")).isZero();
    }
}

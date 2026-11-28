package com.ua.rsz.service;

import com.ua.rsz.web.dto.BookCardDto;
import com.ua.rsz.web.dto.BookDetailDto;
import com.ua.rsz.web.dto.BookRequest;
import com.ua.rsz.web.dto.PageDto;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Business logic for books. The controller uses this interface, not the class.
 * Methods that take an id throw {@link com.ua.rsz.exception.BookNotFoundException}
 * if there is no book with that id.
 */
public interface BookService {

    /** @param genre optional filter; null or blank means all books */
    List<BookCardDto> findAll(String genre);

    /**
     * One page of book cards with optional filters.
     * @param genre  exact genre, case does not matter; null or blank means any
     * @param author part of the author name; null or blank means any
     */
    PageDto<BookCardDto> findPage(String genre, String author, Pageable pageable);

    BookDetailDto findById(Long id);

    BookDetailDto create(BookRequest request);

    BookDetailDto update(Long id, BookRequest request);

    void delete(Long id);
}

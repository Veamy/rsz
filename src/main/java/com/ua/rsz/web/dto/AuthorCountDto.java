package com.ua.rsz.web.dto;

/** Answer of /api/books/count: how many books match the author text. */
public record AuthorCountDto(String author, long count) {
}

package com.ua.rsz.web.dto;

import java.util.List;

/**
 * One page of results, as we send it to the client.
 * We do not return Spring's Page directly: it has many internal fields,
 * and the API should not depend on Spring types.
 *
 * @param content       items on this page
 * @param page          page number, starts at 0
 * @param size          page size that was asked for
 * @param totalElements how many items there are on all pages
 * @param totalPages    how many pages there are
 */
public record PageDto<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}

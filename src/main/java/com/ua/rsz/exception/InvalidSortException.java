package com.ua.rsz.exception;

/** The client asked to sort by a field we do not allow. GlobalExceptionHandler turns it into HTTP 400. */
public class InvalidSortException extends RuntimeException {

    public InvalidSortException(String property) {
        super("Невідоме поле для сортування: '" + property + "'");
    }
}

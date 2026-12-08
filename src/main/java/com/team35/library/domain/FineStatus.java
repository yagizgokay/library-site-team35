package com.team35.library.domain;

/** State of a simulated fine: UNPAID until a librarian clears it after payment at the desk (LIB-63). */
public enum FineStatus {
    UNPAID,
    CLEARED
}

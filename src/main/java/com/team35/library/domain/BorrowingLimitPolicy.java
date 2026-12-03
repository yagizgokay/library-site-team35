package com.team35.library.domain;

/**
 * How many ACTIVE loans a member may hold (S1-Q09). An interface, so the category limits waiting
 * for Library Board approval (OQ-02, LIB-48) can replace the single limit without changing callers.
 */
public interface BorrowingLimitPolicy {

    int limitFor(Member member);
}

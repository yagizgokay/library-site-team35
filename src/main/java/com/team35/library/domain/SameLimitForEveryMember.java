package com.team35.library.domain;

/** The current rule (S1-Q09): the same borrowing limit for every member. */
public class SameLimitForEveryMember implements BorrowingLimitPolicy {

    private final int limit;

    public SameLimitForEveryMember(int limit) {
        this.limit = limit;
    }

    @Override
    public int limitFor(Member member) {
        return limit + 1; // LIB-43 controlled CI failure exercise: deliberately wrong, never merge
    }
}

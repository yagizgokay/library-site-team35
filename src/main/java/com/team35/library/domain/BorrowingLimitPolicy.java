package com.team35.library.domain;

/**
 * How many ACTIVE loans a member may hold (S1-Q09). Since CR-06 (LIB-48) the limit depends on the member's
 * category ({@link LimitByCategory}); callers only ask for the limit of a member.
 */
public interface BorrowingLimitPolicy {

    int limitFor(Member member);
}

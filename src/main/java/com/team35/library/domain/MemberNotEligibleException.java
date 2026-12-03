package com.team35.library.domain;

/** Thrown when a member may not borrow (for example an inactive account, S1-Q12); nothing is changed. */
public class MemberNotEligibleException extends RuntimeException {

    public MemberNotEligibleException(String username, String reason) {
        super("Member " + username + " cannot borrow: " + reason);
    }

    /** Same refusal with a message for the librarian, for example the borrowing limit (S1-Q29). */
    public MemberNotEligibleException(String message) {
        super(message);
    }
}

package com.team35.library.service;

/** A member's unpaid fines as the librarian sees them at the desk before clearing one (LIB-74, UR-07, SR-18). */
public record DeskFines(String username, String fullName, MemberFines unpaid) {
}

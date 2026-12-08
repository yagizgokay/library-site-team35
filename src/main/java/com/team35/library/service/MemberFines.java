package com.team35.library.service;

import java.math.BigDecimal;
import java.util.List;

/** A member's unpaid fines, oldest first, and the total they owe (LIB-62, UR-07). */
public record MemberFines(List<MemberFine> fines, BigDecimal total) {
}

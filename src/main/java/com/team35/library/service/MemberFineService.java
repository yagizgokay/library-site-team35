package com.team35.library.service;

import com.team35.library.domain.Fine;
import com.team35.library.domain.FineStatus;
import com.team35.library.domain.Loan;
import com.team35.library.repo.FineRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A member's own unpaid fines (LIB-62, UR-07, SR-18). Payment happens at the desk, never in the system. */
@Service
public class MemberFineService {

    private final FineRepository fines;
    private final Clock clock;

    public MemberFineService(FineRepository fines, Clock clock) {
        this.fines = fines;
        this.clock = clock;
    }

    /** The unpaid fines of the member with this username, oldest first, with their total. */
    @Transactional(readOnly = true)
    public MemberFines unpaidFinesOf(String username) {
        List<MemberFine> unpaid = fines
                .findByMemberUsernameAndStatusOrderByCreatedAtAscIdAsc(username, FineStatus.UNPAID).stream()
                .map(this::toMemberFine)
                .toList();
        BigDecimal total = unpaid.stream().map(MemberFine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new MemberFines(unpaid, total);
    }

    private MemberFine toMemberFine(Fine fine) {
        Loan loan = fine.getLoan();
        return new MemberFine(fine.getId(), loan.getCopy().getItem().getTitle(), loan.getCopy().getBarcode(),
                daysLate(fine), fine.getAmount());
    }

    /** Days late are counted as in {@code FinePolicy}: calendar days in library time from the due day to the return day. */
    long daysLate(Fine fine) {
        Loan loan = fine.getLoan();
        return ChronoUnit.DAYS.between(
                LocalDate.ofInstant(loan.getDueAt(), clock.getZone()),
                LocalDate.ofInstant(loan.getReturnedAt(), clock.getZone()));
    }
}

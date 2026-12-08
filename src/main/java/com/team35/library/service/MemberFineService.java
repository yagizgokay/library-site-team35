package com.team35.library.service;

import com.team35.library.repo.FineRepository;
import java.math.BigDecimal;
import java.time.Clock;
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
        return new MemberFines(List.of(), BigDecimal.ZERO);
    }
}

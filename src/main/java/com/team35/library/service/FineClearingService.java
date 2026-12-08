package com.team35.library.service;

import com.team35.library.repo.FineRepository;
import com.team35.library.repo.MemberRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A librarian clears a fine after the member has paid at the desk (LIB-63, UR-07, SR-18). */
@Service
public class FineClearingService {

    private final FineRepository fines;
    private final MemberRepository members;
    private final Clock clock;

    public FineClearingService(FineRepository fines, MemberRepository members, Clock clock) {
        this.fines = fines;
        this.members = members;
        this.clock = clock;
    }

    /** Clears the fine with this id on behalf of the signed-in user with this username. */
    @Transactional
    public void clear(long fineId, String clearedByUsername) {
        // LIB-63 RED: not implemented yet.
    }
}

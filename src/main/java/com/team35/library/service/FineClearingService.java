package com.team35.library.service;

import com.team35.library.domain.Fine;
import com.team35.library.domain.Member;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.MemberRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A librarian clears a fine after the member has paid at the desk (LIB-63, UR-07, SR-18). Payment itself never goes
 * through the system. Time is read only from the Clock.
 */
@Service
public class FineClearingService {

    private final FineRepository fines;
    private final MemberRepository members;
    private final Clock clock;

    @PersistenceContext
    private EntityManager entityManager;

    public FineClearingService(FineRepository fines, MemberRepository members, Clock clock) {
        this.fines = fines;
        this.members = members;
        this.clock = clock;
    }

    /**
     * Clears the fine with this id on behalf of the user with this username. Refused, with nothing changed, if the
     * user is not a librarian or the fine is already cleared. Clearing the member's last unpaid fine lifts the block
     * of BR-05.
     */
    @Transactional
    public void clear(long fineId, String clearedByUsername) {
        Fine fine = fines.findById(fineId)
                .orElseThrow(() -> new UnknownRecordException("No fine with id " + fineId + "."));
        Member by = members.findByUsername(clearedByUsername)
                .orElseThrow(() -> new UnknownRecordException("No member with username " + clearedByUsername + "."));
        // Lock the fine row and read it again (as in ADR-001), so two desks clearing the same fine at the same moment
        // cannot both succeed: the second waits, then sees CLEARED and is refused.
        entityManager.refresh(fine, LockModeType.PESSIMISTIC_WRITE);
        fine.clear(by, clock.instant());
    }
}

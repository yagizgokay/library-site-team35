package com.team35.library.service;

import com.team35.library.domain.Fine;
import com.team35.library.domain.FineClearingNotAllowedException;
import com.team35.library.domain.FineStatus;
import com.team35.library.domain.Loan;
import com.team35.library.domain.Member;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.MemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What the circulation desk shows before a librarian clears a fine (LIB-74, UR-07, SR-18). Clearing itself is
 * {@link FineClearingService}; the refusal wording is the team's working assumption (OQ-14).
 */
@Service
public class DeskFineService {

    private final MemberRepository members;
    private final FineRepository fines;
    private final MemberFineService memberFines;

    public DeskFineService(MemberRepository members, FineRepository fines, MemberFineService memberFines) {
        this.members = members;
        this.fines = fines;
        this.memberFines = memberFines;
    }

    /** The unpaid fines of the member with this username, for the desk. An unknown username is refused. */
    @Transactional(readOnly = true)
    public DeskFines finesAtDesk(String username) {
        Member member = members.findByUsername(username)
                .orElseThrow(() -> new UnknownRecordException("No member with username " + username + "."));
        return new DeskFines(member.getUsername(), member.getFullName(), memberFines.unpaidFinesOf(username));
    }

    /**
     * The unpaid fine with this id, shown before the librarian confirms clearing it. An unknown fine or one that is
     * already cleared is refused here, before confirmation, with the same words as {@link FineClearingService}.
     */
    @Transactional(readOnly = true)
    public FineToClear fineToClear(long fineId) {
        Fine fine = fines.findById(fineId)
                .orElseThrow(() -> new UnknownRecordException("No fine with id " + fineId + "."));
        if (fine.getStatus() == FineStatus.CLEARED) {
            throw new FineClearingNotAllowedException("This fine is already cleared.");
        }
        Loan loan = fine.getLoan();
        Member member = fine.getMember();
        return new FineToClear(fine.getId(), member.getUsername(), member.getFullName(),
                loan.getCopy().getItem().getTitle(), loan.getCopy().getBarcode(), memberFines.daysLate(fine),
                fine.getAmount());
    }
}

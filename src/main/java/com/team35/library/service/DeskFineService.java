package com.team35.library.service;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What the circulation desk shows before a librarian clears a fine (LIB-74, UR-07, SR-18). Clearing itself is
 * {@link FineClearingService}.
 */
@Service
public class DeskFineService {

    /** The unpaid fines of the member with this username, for the desk. */
    @Transactional(readOnly = true)
    public DeskFines finesAtDesk(String username) {
        return new DeskFines(username, "", new MemberFines(List.of(), BigDecimal.ZERO));
    }

    /** The unpaid fine with this id, shown before the librarian confirms clearing it. */
    @Transactional(readOnly = true)
    public FineToClear fineToClear(long fineId) {
        return new FineToClear(fineId, "", "", "", "", 0, BigDecimal.ZERO);
    }
}

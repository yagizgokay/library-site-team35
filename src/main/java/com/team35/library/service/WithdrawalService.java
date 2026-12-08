package com.team35.library.service;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.WithdrawalReason;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.ReservationRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Withdraws copies from circulation at the desk (LIB-40, UR-06, BR-17, BR-18, SR-16). Time is read only from the Clock. */
@Service
public class WithdrawalService {

    private final CopyRepository copies;
    private final ReservationRepository reservations;
    private final Clock clock;

    @PersistenceContext
    private EntityManager entityManager;

    public WithdrawalService(CopyRepository copies, ReservationRepository reservations, Clock clock) {
        this.copies = copies;
        this.reservations = reservations;
        this.clock = clock;
    }

    /**
     * Withdraws the copy with this barcode for the given reason (BR-17). If it was the title's last copy in
     * circulation, the title's waiting reservations can never be served and are cancelled with the reason
     * "title withdrawn" (BR-18). Any refusal changes nothing.
     */
    @Transactional
    public WithdrawalReceipt withdraw(String barcode, WithdrawalReason reason) {
        Copy copy = copies.findWithItemByBarcode(barcode)
                .orElseThrow(() -> new UnknownRecordException("No copy with barcode " + barcode + "."));
        // Lock the copy row and read it again (ADR-001), so a desk lending the same copy at the same moment either
        // finishes first, and the withdrawal is refused, or waits and is then refused itself.
        entityManager.refresh(copy, LockModeType.PESSIMISTIC_WRITE);
        copy.withdraw(reason, clock.instant());

        int cancelled = 0;
        if (!copies.existsByItemAndStateNot(copy.getItem(), CopyState.WITHDRAWN)) {
            List<Reservation> waiting = reservations.findByItemAndStatusOrderByReservedAtAscIdAsc(
                    copy.getItem(), ReservationStatus.WAITING);
            waiting.forEach(Reservation::cancelBecauseTitleWithdrawn);
            cancelled = waiting.size();
        }
        return new WithdrawalReceipt(copy.getItem().getTitle(), copy.getBarcode(), reason, cancelled);
    }
}

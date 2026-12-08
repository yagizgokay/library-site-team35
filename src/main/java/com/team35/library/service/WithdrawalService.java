package com.team35.library.service;

import com.team35.library.domain.WithdrawalReason;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Withdraws copies from circulation at the desk (LIB-40, UR-06, BR-17, BR-18, SR-16). */
@Service
public class WithdrawalService {

    /** Withdraws the copy with this barcode for the given reason. */
    @Transactional
    public WithdrawalReceipt withdraw(String barcode, WithdrawalReason reason) {
        return new WithdrawalReceipt(null, barcode, reason, 0); // LIB-40 RED stub: changes nothing yet.
    }
}

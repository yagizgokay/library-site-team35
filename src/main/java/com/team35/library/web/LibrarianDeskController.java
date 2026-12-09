package com.team35.library.web;

import com.team35.library.domain.CopyNotAvailableException;
import com.team35.library.domain.CopyNotOnLoanException;
import com.team35.library.domain.FineClearingNotAllowedException;
import com.team35.library.domain.Loan;
import com.team35.library.domain.MemberNotEligibleException;
import com.team35.library.domain.WithdrawalNotAllowedException;
import com.team35.library.domain.WithdrawalReason;
import com.team35.library.service.DeskFineService;
import com.team35.library.service.FineClearingService;
import com.team35.library.service.FineToClear;
import com.team35.library.service.LoanService;
import com.team35.library.service.ReturnReceipt;
import com.team35.library.service.UnknownRecordException;
import com.team35.library.service.WithdrawalReceipt;
import com.team35.library.service.WithdrawalService;
import java.math.RoundingMode;
import java.security.Principal;
import java.time.Clock;
import java.util.Arrays;
import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Circulation desk for librarians (LIB-39, FS-01, FS-02): lend in three steps (enter, preview, confirm with Enter)
 * record returns, withdraw copies with a reason (LIB-40) and clear a paid fine after a preview (LIB-74). Every refusal is
 * shown in plain language and changes nothing.
 */
@Controller
public class LibrarianDeskController {

    private static final String DESK = "librarian/desk";

    /**
     * After a successful lend or return the browser is sent to the desk with a GET (Post/Redirect/Get, LIB-68), so a
     * reload never sends the change again; the message travels as a flash attribute and is shown once.
     */
    private static final String BACK_TO_DESK = "redirect:/librarian/desk";

    private final LoanService loans;
    private final WithdrawalService withdrawals;
    private final DeskFineService deskFines;
    private final FineClearingService fineClearing;
    private final Clock clock;

    public LibrarianDeskController(LoanService loans, WithdrawalService withdrawals, DeskFineService deskFines,
            FineClearingService fineClearing, Clock clock) {
        this.loans = loans;
        this.withdrawals = withdrawals;
        this.deskFines = deskFines;
        this.fineClearing = fineClearing;
        this.clock = clock;
    }

    @GetMapping("/librarian/desk")
    public String desk() {
        return DESK;
    }

    @PostMapping("/librarian/desk/lend/preview")
    public String preview(@RequestParam String barcode, @RequestParam String username, Model model) {
        keepInput(model, barcode.strip(), username.strip());
        try {
            model.addAttribute("preview", loans.preview(barcode.strip(), username.strip()));
        } catch (UnknownRecordException refused) {
            model.addAttribute("lendError", refused.getMessage());
        }
        return DESK;
    }

    @PostMapping("/librarian/desk/lend")
    public String lend(@RequestParam String barcode, @RequestParam String username, Model model,
            RedirectAttributes next) {
        try {
            Loan loan = loans.lend(barcode.strip(), username.strip());
            next.addFlashAttribute("lent", "Lent " + loan.getCopy().getItem().getTitle() + " ("
                    + loan.getCopy().getBarcode() + ") to " + loan.getMember().getFullName() + ".");
            next.addFlashAttribute("dueDate", LocalDate.ofInstant(loan.getDueAt(), clock.getZone()));
            return BACK_TO_DESK;
        } catch (CopyNotAvailableException | MemberNotEligibleException | UnknownRecordException refused) {
            keepInput(model, barcode.strip(), username.strip());
            model.addAttribute("lendError", refused.getMessage());
            return DESK;
        }
    }

    @PostMapping("/librarian/desk/return")
    public String giveBack(@RequestParam String barcode, Model model, RedirectAttributes next) {
        try {
            ReturnReceipt receipt = loans.recordReturn(barcode.strip());
            next.addFlashAttribute("receipt", receipt);
            return BACK_TO_DESK;
        } catch (CopyNotOnLoanException | UnknownRecordException refused) {
            model.addAttribute("returnBarcode", barcode.strip());
            model.addAttribute("returnError", refused.getMessage());
            return DESK;
        }
    }

    /** LIB-40 (BR-17, BR-18): the reason is required; a missing or unknown one is refused by the rule itself. */
    @PostMapping("/librarian/desk/withdraw")
    public String withdraw(@RequestParam String barcode, @RequestParam(required = false) String reason, Model model) {
        try {
            WithdrawalReceipt receipt = withdrawals.withdraw(barcode.strip(), parseReason(reason));
            model.addAttribute("withdrawn", "Withdrew " + receipt.title() + " (" + receipt.barcode() + "): "
                    + receipt.reason().name().toLowerCase() + ".");
            if (receipt.cancelledReservations() > 0) {
                model.addAttribute("withdrawnCancelled", "This was the last copy: " + receipt.cancelledReservations()
                        + " waiting reservation(s) cancelled (title withdrawn).");
            }
        } catch (WithdrawalNotAllowedException | UnknownRecordException refused) {
            model.addAttribute("withdrawBarcode", barcode.strip());
            model.addAttribute("withdrawError", refused.getMessage());
        }
        return DESK;
    }

    /** LIB-74 (UR-07, SR-18): the member's unpaid fines, each with a button that previews clearing it. */
    @PostMapping("/librarian/desk/fines")
    public String fines(@RequestParam String username, Model model) {
        showFines(model, username.strip());
        return DESK;
    }

    /** LIB-74: the fine is shown before the librarian confirms that it was paid; nothing changes yet. */
    @PostMapping("/librarian/desk/fines/preview")
    public String previewFine(@RequestParam long fineId, Model model) {
        try {
            model.addAttribute("fineToClear", deskFines.fineToClear(fineId));
        } catch (UnknownRecordException | FineClearingNotAllowedException refused) {
            model.addAttribute("fineError", refused.getMessage());
        }
        return DESK;
    }

    /**
     * LIB-74: clears the fine on behalf of the signed-in librarian (SR-14), then lists the member's remaining fines.
     * The service locks the fine and refuses it if another desk cleared it first (OQ-14 wording).
     */
    @PostMapping("/librarian/desk/fines/clear")
    public String clearFine(@RequestParam long fineId, Principal principal, Model model) {
        FineToClear fine;
        try {
            fine = deskFines.fineToClear(fineId);
            fineClearing.clear(fineId, principal.getName());
        } catch (UnknownRecordException | FineClearingNotAllowedException refused) {
            model.addAttribute("fineError", refused.getMessage());
            return DESK;
        }
        model.addAttribute("fineCleared", "Cleared the " + fine.amount().setScale(2, RoundingMode.HALF_UP).toPlainString()
                + " TL fine for " + fine.title() + " (" + fine.barcode() + ").");
        showFines(model, fine.username());
        return DESK;
    }

    private void showFines(Model model, String username) {
        model.addAttribute("finesUsername", username);
        try {
            model.addAttribute("deskFines", deskFines.finesAtDesk(username));
        } catch (UnknownRecordException refused) {
            model.addAttribute("fineError", refused.getMessage());
        }
    }

    private static WithdrawalReason parseReason(String reason) {
        return Arrays.stream(WithdrawalReason.values())
                .filter(known -> known.name().equals(reason))
                .findFirst()
                .orElse(null);
    }

    private static void keepInput(Model model, String barcode, String username) {
        model.addAttribute("barcode", barcode);
        model.addAttribute("username", username);
    }
}

package com.team35.library.web;

import com.team35.library.domain.CopyNotAvailableException;
import com.team35.library.domain.CopyNotOnLoanException;
import com.team35.library.domain.Loan;
import com.team35.library.domain.MemberNotEligibleException;
import com.team35.library.service.LoanService;
import com.team35.library.service.ReturnReceipt;
import com.team35.library.service.UnknownRecordException;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Circulation desk for librarians (LIB-39, FS-01, FS-02): lend in three steps (enter, preview, confirm with Enter)
 * and record returns. Every refusal is shown in plain language and changes nothing. Withdrawals come with LIB-40.
 */
@Controller
public class LibrarianDeskController {

    private static final String DESK = "librarian/desk";

    private final LoanService loans;
    private final Clock clock;

    public LibrarianDeskController(LoanService loans, Clock clock) {
        this.loans = loans;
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
    public String lend(@RequestParam String barcode, @RequestParam String username, Model model) {
        try {
            Loan loan = loans.lend(barcode.strip(), username.strip());
            model.addAttribute("lent", "Lent " + loan.getCopy().getItem().getTitle() + " (" + loan.getCopy().getBarcode()
                    + ") to " + loan.getMember().getFullName() + ".");
            model.addAttribute("dueDate", LocalDate.ofInstant(loan.getDueAt(), clock.getZone()));
        } catch (CopyNotAvailableException | MemberNotEligibleException | UnknownRecordException refused) {
            keepInput(model, barcode.strip(), username.strip());
            model.addAttribute("lendError", refused.getMessage());
        }
        return DESK;
    }

    @PostMapping("/librarian/desk/return")
    public String giveBack(@RequestParam String barcode, Model model) {
        try {
            ReturnReceipt receipt = loans.recordReturn(barcode.strip());
            model.addAttribute("receipt", receipt);
        } catch (CopyNotOnLoanException | UnknownRecordException refused) {
            model.addAttribute("returnBarcode", barcode.strip());
            model.addAttribute("returnError", refused.getMessage());
        }
        return DESK;
    }

    private static void keepInput(Model model, String barcode, String username) {
        model.addAttribute("barcode", barcode);
        model.addAttribute("username", username);
    }
}

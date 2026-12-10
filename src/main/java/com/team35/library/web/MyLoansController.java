package com.team35.library.web;

import com.team35.library.service.MemberFineService;
import com.team35.library.service.MemberLoanService;
import com.team35.library.service.MemberReservationService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The signed-in member's own current loans (LIB-32, UR-05, SR-13), open reservations (LIB-72, UR-05) and unpaid fines
 * (LIB-62, UR-07, SR-18).
 *
 * <p>The member is always taken from the session, never from the request, so nobody can list another member's loans,
 * reservations or fines. Fines are only shown here; they are paid at the circulation desk.
 */
@Controller
public class MyLoansController {

    private final MemberLoanService memberLoans;
    private final MemberReservationService memberReservations;
    private final MemberFineService memberFines;

    public MyLoansController(MemberLoanService memberLoans, MemberReservationService memberReservations,
            MemberFineService memberFines) {
        this.memberLoans = memberLoans;
        this.memberReservations = memberReservations;
        this.memberFines = memberFines;
    }

    @GetMapping("/my/loans")
    public String myLoans(Principal principal, Model model) {
        model.addAttribute("loans", memberLoans.currentLoansOf(principal.getName()));
        model.addAttribute("reservations", memberReservations.openReservationsOf(principal.getName()));
        model.addAttribute("fines", memberFines.unpaidFinesOf(principal.getName()));
        return "my/loans";
    }
}

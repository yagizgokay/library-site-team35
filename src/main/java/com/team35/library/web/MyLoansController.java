package com.team35.library.web;

import com.team35.library.service.MemberLoanService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The signed-in member's own current loans (LIB-32, UR-05, SR-13).
 *
 * <p>The member is always taken from the session, never from the request, so nobody can list another member's loans.
 */
@Controller
public class MyLoansController {

    private final MemberLoanService memberLoans;

    public MyLoansController(MemberLoanService memberLoans) {
        this.memberLoans = memberLoans;
    }

    @GetMapping("/my/loans")
    public String myLoans(Principal principal, Model model) {
        model.addAttribute("loans", memberLoans.currentLoansOf(principal.getName()));
        return "my/loans";
    }
}

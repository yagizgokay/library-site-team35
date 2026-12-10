package com.team35.library.web;

import com.team35.library.service.ActiveLoansService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** The active loans list (LIB-78, SR-19). Under {@code /librarian/}, so only librarians can open it (UR-08, SR-14). */
@Controller
public class ActiveLoansController {

    private final ActiveLoansService activeLoans;

    public ActiveLoansController(ActiveLoansService activeLoans) {
        this.activeLoans = activeLoans;
    }

    @GetMapping("/librarian/loans")
    public String activeLoans(@RequestParam(name = "page", defaultValue = "1") int page, Model model) {
        model.addAttribute("result", activeLoans.page(page));
        return "librarian/loans";
    }
}

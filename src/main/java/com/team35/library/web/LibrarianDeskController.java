package com.team35.library.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Circulation desk for librarians; lending, returns and withdrawals are added by LIB-39 and LIB-40. */
@Controller
public class LibrarianDeskController {

    @GetMapping("/librarian/desk")
    public String desk() {
        return "librarian/desk";
    }
}

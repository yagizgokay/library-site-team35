package com.team35.library.web;

import com.team35.library.service.HoldShelfService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** The hold shelf list (LIB-41). Under {@code /librarian/}, so only librarians can open it (UR-08, SR-14). */
@Controller
public class HoldShelfController {

    private final HoldShelfService holdShelf;

    public HoldShelfController(HoldShelfService holdShelf) {
        this.holdShelf = holdShelf;
    }

    @GetMapping("/librarian/hold-shelf")
    public String holdShelf(Model model) {
        model.addAttribute("holds", holdShelf.copiesOnTheShelf());
        return "librarian/hold-shelf";
    }
}

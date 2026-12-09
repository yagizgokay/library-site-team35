package com.team35.library.web;

import com.team35.library.service.CatalogueSearch;
import com.team35.library.service.CatalogueService;
import com.team35.library.service.TitleAvailability;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Catalogue search page for signed-in members and librarians (LIB-70, UR-03).
 *
 * <p>Each row carries only title data and copy counts, never who holds a copy (UR-08, BR-19).
 */
@Controller
public class CatalogueController {

    /** One result row; the earliest due date is a day in library time, only when no copy is on the shelf. */
    public record CatalogueRow(String isbn, String title, String author, long available, long total,
            LocalDate earliestDueDate) {
    }

    private final CatalogueService catalogue;
    private final Clock clock;

    public CatalogueController(CatalogueService catalogue, Clock clock) {
        this.catalogue = catalogue;
        this.clock = clock;
    }

    @GetMapping("/catalogue")
    public String catalogue(@RequestParam(name = "q", required = false) String query, Model model) {
        CatalogueSearch result = catalogue.search(query);
        List<CatalogueRow> rows = result.titles().stream().map(this::toRow).toList();
        model.addAttribute("query", query == null ? "" : query.strip());
        model.addAttribute("rows", rows);
        model.addAttribute("message", result.message());
        return "catalogue";
    }

    private CatalogueRow toRow(TitleAvailability title) {
        LocalDate earliestDue = title.earliestDueAt() == null ? null
                : LocalDate.ofInstant(title.earliestDueAt(), clock.getZone());
        return new CatalogueRow(title.isbn(), title.title(), title.author(), title.available(), title.total(),
                earliestDue);
    }
}

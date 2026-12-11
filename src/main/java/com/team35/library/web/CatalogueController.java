package com.team35.library.web;

import com.team35.library.domain.MemberNotEligibleException;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationNotAllowedException;
import com.team35.library.service.CatalogueSearch;
import com.team35.library.service.CatalogueService;
import com.team35.library.service.ReservationService;
import com.team35.library.service.TitleAvailability;
import com.team35.library.service.TitleDetails;
import com.team35.library.service.UnknownRecordException;
import java.security.Principal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Catalogue search page for signed-in members and librarians (LIB-70, UR-03). Without a search it lists every
 * title, 20 per page (LIB-77, CR-02).
 *
 * <p>Each row carries only title data and copy counts, never who holds a copy (UR-08, BR-19).
 */
@Controller
public class CatalogueController {

    /** One result row; the earliest due date is a day in library time, only when no copy is on the shelf. */
    public record CatalogueRow(String isbn, String title, String author, long available, long total,
            LocalDate earliestDueDate, boolean reservable) {
    }

    /** One copy on the title page; the due day is in library time, only for a copy on loan (LIB-79). */
    public record CopyRow(String barcode, String label, String labelClass, LocalDate dueBack) {
    }

    private final CatalogueService catalogue;
    private final ReservationService reservations;
    private final Clock clock;

    public CatalogueController(CatalogueService catalogue, ReservationService reservations, Clock clock) {
        this.catalogue = catalogue;
        this.reservations = reservations;
        this.clock = clock;
    }

    @GetMapping("/catalogue")
    public String catalogue(@RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "page", defaultValue = "1") int page, Model model) {
        CatalogueSearch result = catalogue.search(query, page);
        List<CatalogueRow> rows = result.titles().stream().map(this::toRow).toList();
        model.addAttribute("query", query == null ? "" : query.strip());
        model.addAttribute("rows", rows);
        model.addAttribute("message", result.message());
        model.addAttribute("result", result);
        return "catalogue";
    }

    /** LIB-79 (CR-04, SR-20): one title with its copies; an unknown ISBN shows the 404 page. */
    @GetMapping("/catalogue/{isbn}")
    public String title(@PathVariable String isbn, Model model) {
        TitleDetails details = catalogue.title(isbn.strip())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("row", toRow(details.availability()));
        model.addAttribute("copies", details.copies().stream().map(this::toCopyRow).toList());
        return "title";
    }

    private CopyRow toCopyRow(TitleDetails.CopyLine copy) {
        LocalDate dueBack = copy.dueAt() == null ? null : LocalDate.ofInstant(copy.dueAt(), clock.getZone());
        return switch (copy.state()) {
            case AVAILABLE -> new CopyRow(copy.barcode(), "Available", "state-available", null);
            // LIB-59 (CR-05): a copy past the end of its due day is overdue, as on My loans (SR-04).
            case LOANED -> clock.instant().isAfter(copy.dueAt())
                    ? new CopyRow(copy.barcode(), "Overdue", "state-overdue", dueBack)
                    : new CopyRow(copy.barcode(), "On loan", "state-loaned", dueBack);
            case RESERVED -> new CopyRow(copy.barcode(), "On the hold shelf", "state-reserved", null);
            case WITHDRAWN -> new CopyRow(copy.barcode(), "Withdrawn", "state-withdrawn", null);
        };
    }

    private CatalogueRow toRow(TitleAvailability title) {
        LocalDate earliestDue = title.earliestDueAt() == null ? null
                : LocalDate.ofInstant(title.earliestDueAt(), clock.getZone());
        return new CatalogueRow(title.isbn(), title.title(), title.author(), title.available(), title.total(),
                earliestDue, title.reservable());
    }

    /**
     * LIB-71 (UR-04, SR-10): the signed-in member reserves a title for themselves and is sent back to the same search
     * (Post/Redirect/Get, so a reload never reserves again). The queue position is read after the reservation is
     * saved; the member never sees who is ahead (S1-Q05). Every refusal is shown in plain words and changes nothing.
     * The member returns to the same page of the list (LIB-77), or to the title page when the form was sent from there
     * ({@code from=title}, LIB-79).
     */
    @PostMapping("/catalogue/reserve")
    public String reserve(@RequestParam String isbn, @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "from", required = false) String from, Principal principal, RedirectAttributes next) {
        try {
            Reservation reservation = reservations.reserve(isbn.strip(), principal.getName());
            int position = reservations.queuePosition(reservation.getId());
            next.addFlashAttribute("reserved", "You are number " + position + " in the queue for "
                    + reservation.getItem().getTitle() + ".");
        } catch (UnknownRecordException | MemberNotEligibleException | ReservationNotAllowedException refused) {
            next.addFlashAttribute("reserveError", refused.getMessage());
        }
        if ("title".equals(from)) {
            return "redirect:" + UriComponentsBuilder.fromPath("/catalogue/{isbn}")
                    .buildAndExpand(isbn.strip()).encode().toUriString();
        }
        next.addAttribute("q", query == null ? "" : query.strip());
        if (page > 1) {
            next.addAttribute("page", page);
        }
        return "redirect:/catalogue";
    }
}

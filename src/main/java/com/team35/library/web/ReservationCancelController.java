package com.team35.library.web;

import com.team35.library.domain.ReservationNotAllowedException;
import com.team35.library.service.CancelledReservation;
import com.team35.library.service.ReservationService;
import com.team35.library.service.UnknownRecordException;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * Cancelling a reservation (LIB-36, UR-04, BR-16, SR-11). A member cancels only their own: the member is taken from
 * the session, and another member's reservation is answered as if it did not exist. Librarians cancel any reservation
 * and are told where the released copy goes. Every refusal is shown in plain language and changes nothing.
 */
@Controller
public class ReservationCancelController {

    private static final String PAGE = "reservation-cancel";

    private final ReservationService reservations;

    private static final DateTimeFormatter MINUTES = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public ReservationCancelController(ReservationService reservations) {
        this.reservations = reservations;
    }

    @PostMapping("/my/reservations/{id}/cancel")
    public String cancelOwn(@PathVariable Long id, Principal principal, Model model, HttpServletResponse response) {
        // LIB-59: members cancel from My loans (LIB-72), so the receipt leads back there.
        model.addAttribute("back", "/my/loans");
        try {
            CancelledReservation cancelled = reservations.cancelOwn(id, principal.getName());
            model.addAttribute("done", "Your reservation of " + cancelled.title() + " is cancelled.");
        } catch (UnknownRecordException | ReservationNotAllowedException refused) {
            refuse(refused, model, response);
        }
        return PAGE;
    }

    @PostMapping("/librarian/reservations/{id}/cancel")
    public String cancelAny(@PathVariable Long id, Model model, HttpServletResponse response) {
        // LIB-80: librarians cancel from the hold shelf, so the receipt leads back there.
        model.addAttribute("back", "/librarian/hold-shelf");
        try {
            CancelledReservation cancelled = reservations.cancelAny(id);
            model.addAttribute("done",
                    "Cancelled the reservation of " + cancelled.title() + " for " + cancelled.memberName() + ".");
            if (cancelled.nextHolder() != null) {
                model.addAttribute("copyNext", "Keep copy " + cancelled.barcode() + " on the hold shelf for "
                        + cancelled.nextHolder() + " until " + cancelled.nextHoldUntil().format(MINUTES) + ".");
            } else if (cancelled.barcode() != null) {
                model.addAttribute("copyNext", "Put copy " + cancelled.barcode() + " back on the open shelf.");
            }
        } catch (UnknownRecordException | ReservationNotAllowedException refused) {
            refuse(refused, model, response);
        }
        return PAGE;
    }

    private static void refuse(RuntimeException refused, Model model, HttpServletResponse response) {
        response.setStatus(refused instanceof UnknownRecordException
                ? HttpServletResponse.SC_NOT_FOUND
                : HttpServletResponse.SC_CONFLICT);
        model.addAttribute("error", refused.getMessage());
    }
}

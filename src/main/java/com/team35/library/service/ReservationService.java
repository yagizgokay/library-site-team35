package com.team35.library.service;

import com.team35.library.domain.Reservation;
import org.springframework.stereotype.Service;

/** Reserves titles for members when no copy is on the shelf (LIB-35). Time is read only from the injected Clock. */
@Service
public class ReservationService {

    /** Reserves the title with this ISBN for the member with this username. */
    public Reservation reserve(String isbn, String username) {
        return null; // RED stub (LIB-35 cycle 1)
    }
}

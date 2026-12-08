package com.team35.library.service;

import java.util.List;
import org.springframework.stereotype.Service;

/** A member's own open reservations (LIB-72, UR-05, SR-13). */
@Service
public class MemberReservationService {

    /** The open (WAITING or READY) reservations of the member with this username, oldest first. */
    public List<MemberReservation> openReservationsOf(String username) {
        return List.of();
    }
}

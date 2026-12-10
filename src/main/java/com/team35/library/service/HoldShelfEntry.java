package com.team35.library.service;

import java.time.LocalDateTime;

/** One copy on the hold shelf (LIB-41): which copy, for which member and until when it is kept for them. */
public record HoldShelfEntry(String barcode, String title, String memberName, String username, LocalDateTime holdUntil) {
}

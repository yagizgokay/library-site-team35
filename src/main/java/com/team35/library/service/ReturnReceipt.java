package com.team35.library.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * What the librarian is told after a return (FS-02 outputs): the fine, if any, and where the copy goes next.
 * {@code heldFor} and {@code heldUntil} are null when the copy goes back to the open shelf.
 */
public record ReturnReceipt(String title, String barcode, BigDecimal fine, String heldFor, LocalDateTime heldUntil) {
}

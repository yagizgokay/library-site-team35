package com.team35.library.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CopyTest {

    private final Item item = new Item("9780000000001", "Synthetic Title", "Test Author");

    @Test
    void newCopyStartsAvailable() {
        Copy copy = new Copy(item, "BC-0001");

        assertThat(copy.getState()).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void newCopyKeepsItsItemAndBarcode() {
        Copy copy = new Copy(item, "BC-0001");

        assertThat(copy.getItem()).isSameAs(item);
        assertThat(copy.getBarcode()).isEqualTo("BC-0001");
    }
}

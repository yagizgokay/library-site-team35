package com.team35.library.repo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Runs against the Flyway V1 schema (ddl-auto=validate), not a Hibernate-generated one. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CopyRepositoryIT {

    @Autowired
    private ItemRepository items;

    @Autowired
    private CopyRepository copies;

    @AfterEach
    void cleanUp() {
        copies.deleteAll();
        items.deleteAll();
    }

    @Test
    void copyIsReadBackWithItsItem() {
        Item item = items.save(new Item("9780000000001", "Synthetic Title", "Test Author"));
        Copy saved = copies.save(new Copy(item, "BC-0001"));

        Copy found = copies.findWithItemByBarcode("BC-0001").orElseThrow();

        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getState()).isEqualTo(CopyState.AVAILABLE);
        assertThat(found.getItem().getIsbn()).isEqualTo("9780000000001");
        assertThat(found.getItem().getTitle()).isEqualTo("Synthetic Title");
    }

    @Test
    void duplicateBarcodeIsRejectedAndNoRowIsAdded() {
        Item item = items.save(new Item("9780000000001", "Synthetic Title", "Test Author"));
        copies.saveAndFlush(new Copy(item, "BC-0001"));

        assertThatThrownBy(() -> copies.saveAndFlush(new Copy(item, "BC-0001")))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(copies.count()).isEqualTo(1);
    }

    @Test
    void duplicateIsbnIsRejected() {
        items.saveAndFlush(new Item("9780000000001", "Synthetic Title", "Test Author"));

        assertThatThrownBy(() -> items.saveAndFlush(new Item("9780000000001", "Other Title", "Other Author")))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(items.count()).isEqualTo(1);
    }
}

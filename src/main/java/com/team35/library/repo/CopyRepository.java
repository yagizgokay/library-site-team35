package com.team35.library.repo;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CopyRepository extends JpaRepository<Copy, Long> {

    /** Loads the copy together with its item, so the item can be read outside a transaction. */
    @EntityGraph(attributePaths = "item")
    Optional<Copy> findWithItemByBarcode(String barcode);

    /** True if the item has at least one copy in this state, for example AVAILABLE on the shelf (S1-Q14). */
    boolean existsByItemAndState(Item item, CopyState state);

    /** True if the item has at least one copy that is not in this state, for example not WITHDRAWN (S1-Q14). */
    boolean existsByItemAndStateNot(Item item, CopyState state);

    /** How many copies of the item are in this state, for example AVAILABLE for the search result (S1-Q08). */
    long countByItemAndState(Item item, CopyState state);

    /** How many copies of the item are not in this state, for example not WITHDRAWN for the total (S1-Q08). */
    long countByItemAndStateNot(Item item, CopyState state);

    /** The copies of a title that are not in the given state, by barcode (LIB-79: the title page, not WITHDRAWN). */
    List<Copy> findByItemAndStateNotOrderByBarcodeAsc(Item item, CopyState state);
}

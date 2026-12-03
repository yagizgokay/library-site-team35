package com.team35.library.repo;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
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
}

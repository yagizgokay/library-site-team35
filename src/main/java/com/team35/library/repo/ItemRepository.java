package com.team35.library.repo;

import com.team35.library.domain.Item;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {

    Optional<Item> findByIsbn(String isbn);

    /** Titles whose title contains the text, ignoring case. */
    List<Item> findByTitleContainingIgnoreCaseOrderByTitleAsc(String text);
}

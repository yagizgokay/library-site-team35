package com.team35.library.repo;

import com.team35.library.domain.Item;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ItemRepository extends JpaRepository<Item, Long> {

    Optional<Item> findByIsbn(String isbn);

    /** Titles whose title, author or ISBN contains the text; pass the text already in lower case (S1-Q08). */
    @Query("""
            SELECT i FROM Item i
            WHERE LOWER(i.title) LIKE CONCAT('%', :text, '%')
               OR LOWER(i.author) LIKE CONCAT('%', :text, '%')
               OR LOWER(i.isbn) LIKE CONCAT('%', :text, '%')
            ORDER BY i.title, i.isbn
            """)
    List<Item> search(@Param("text") String text);
}

package com.team35.library.repo;

import com.team35.library.domain.Item;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    /** One page of the titles that {@link #search(String)} finds, in the same order (LIB-77). */
    @Query(value = """
            SELECT i FROM Item i
            WHERE LOWER(i.title) LIKE CONCAT('%', :text, '%')
               OR LOWER(i.author) LIKE CONCAT('%', :text, '%')
               OR LOWER(i.isbn) LIKE CONCAT('%', :text, '%')
            ORDER BY i.title, i.isbn
            """, countQuery = """
            SELECT COUNT(i) FROM Item i
            WHERE LOWER(i.title) LIKE CONCAT('%', :text, '%')
               OR LOWER(i.author) LIKE CONCAT('%', :text, '%')
               OR LOWER(i.isbn) LIKE CONCAT('%', :text, '%')
            """)
    Page<Item> search(@Param("text") String text, Pageable page);

    /** One page of every title, by title (LIB-77, CR-02). */
    @Query(value = "SELECT i FROM Item i ORDER BY i.title, i.isbn", countQuery = "SELECT COUNT(i) FROM Item i")
    Page<Item> listAll(Pageable page);
}

package com.team35.library.repo;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Loads the loan together with its copy and member, so they can be read outside a transaction. */
    @EntityGraph(attributePaths = {"copy", "member"})
    Optional<Loan> findWithCopyAndMemberById(Long id);

    /** The loan of this copy in the given status, for example its current ACTIVE loan. */
    Optional<Loan> findByCopyAndStatus(Copy copy, LoanStatus status);

    /** True if the member has a loan in this status that was due before the given moment (S1-Q11). */
    boolean existsByMemberAndStatusAndDueAtBefore(Member member, LoanStatus status, Instant moment);

    /** How many loans in this status the member has that were due before the given moment, for the refusal message (S1-Q29). */
    long countByMemberAndStatusAndDueAtBefore(Member member, LoanStatus status, Instant moment);

    /** How many loans in this status the member has, for example ACTIVE loans for the borrowing limit. */
    long countByMemberAndStatus(Member member, LoanStatus status);

    /** True if the member has a loan in this status of any copy of the item (S1-Q14). */
    boolean existsByMemberAndCopyItemAndStatus(Member member, Item item, LoanStatus status);

    /** The member's loans in this status with their copies and titles, soonest due date first (LIB-32, UR-05). */
    @EntityGraph(attributePaths = {"copy", "copy.item"})
    List<Loan> findByMemberUsernameAndStatusOrderByDueAtAsc(String username, LoanStatus status);

    /** The loan in this status of any copy of the item that is due first, for the search result (S1-Q08). */
    Optional<Loan> findFirstByCopyItemAndStatusOrderByDueAtAsc(Item item, LoanStatus status);

    /**
     * One page of the loans in this status with copy, title and member, soonest due date first, so overdue loans come
     * first (LIB-78, SR-19).
     */
    @Query(value = """
            SELECT l FROM Loan l JOIN FETCH l.copy c JOIN FETCH c.item JOIN FETCH l.member
            WHERE l.status = :status
            ORDER BY l.dueAt, c.barcode
            """, countQuery = "SELECT COUNT(l) FROM Loan l WHERE l.status = :status")
    Page<Loan> findPageByStatus(@Param("status") LoanStatus status, Pageable page);

    /** The loans in this status of the copies of one title (LIB-79: when each copy on loan is due back). */
    List<Loan> findByCopyItemAndStatus(Item item, LoanStatus status);
}

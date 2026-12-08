package com.team35.library.repo;

import com.team35.library.domain.Fine;
import com.team35.library.domain.FineStatus;
import com.team35.library.domain.Loan;
import com.team35.library.domain.Member;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FineRepository extends JpaRepository<Fine, Long> {

    /** The fine recorded for this loan, if it was returned late. */
    Optional<Fine> findByLoan(Loan loan);

    /** The member's fines in this status with their loans, copies and titles, oldest first (LIB-62, UR-07). */
    @EntityGraph(attributePaths = {"loan", "loan.copy", "loan.copy.item"})
    List<Fine> findByMemberUsernameAndStatusOrderByCreatedAtAscIdAsc(String username, FineStatus status);

    /** The total of the member's fines in this status, for example the unpaid balance shown at the desk (FS-01). */
    @Query("select coalesce(sum(f.amount), 0) from Fine f where f.member = :member and f.status = :status")
    BigDecimal totalAmount(Member member, FineStatus status);
}

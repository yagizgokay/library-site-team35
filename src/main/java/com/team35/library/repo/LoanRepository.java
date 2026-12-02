package com.team35.library.repo;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Loads the loan together with its copy and member, so they can be read outside a transaction. */
    @EntityGraph(attributePaths = {"copy", "member"})
    Optional<Loan> findWithCopyAndMemberById(Long id);

    /** The loan of this copy in the given status, for example its current ACTIVE loan. */
    Optional<Loan> findByCopyAndStatus(Copy copy, LoanStatus status);
}

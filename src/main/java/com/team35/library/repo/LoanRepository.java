package com.team35.library.repo;

import com.team35.library.domain.Loan;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Loads the loan together with its copy and member, so they can be read outside a transaction. */
    @EntityGraph(attributePaths = {"copy", "member"})
    Optional<Loan> findWithCopyAndMemberById(Long id);
}

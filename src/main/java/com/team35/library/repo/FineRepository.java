package com.team35.library.repo;

import com.team35.library.domain.Fine;
import com.team35.library.domain.Loan;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FineRepository extends JpaRepository<Fine, Long> {

    /** The fine recorded for this loan, if it was returned late. */
    Optional<Fine> findByLoan(Loan loan);
}

package com.team35.library.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.BorrowingLimitPolicy;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import java.util.Locale;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * LIB-48 (CR-06, SR-17): the shipped application.yml carries the borrowing limits the Library Board ratified (OQ-02):
 * undergraduate 3, graduate 4, academic 5, administrative 3.
 */
@SpringBootTest
class BorrowingLimitPolicyConfigIT {

    @Autowired
    private BorrowingLimitPolicy limits;

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"UNDERGRADUATE, 3", "GRADUATE, 4", "ACADEMIC, 5", "ADMINISTRATIVE, 3"})
    void shippedLimitPerCategory(MemberCategory category, int limit) {
        Member member = new Member("cfg." + category.name().toLowerCase(Locale.ROOT), "Config Member", category, Role.MEMBER);

        assertThat(limits.limitFor(member)).isEqualTo(limit);
    }
}

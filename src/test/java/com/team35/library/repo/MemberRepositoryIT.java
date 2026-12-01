package com.team35.library.repo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MemberRepositoryIT {

    @Autowired
    private MemberRepository members;

    @AfterEach
    void cleanUp() {
        members.deleteAll();
    }

    @Test
    void memberIsReadBackWithCategoryRoleAndActiveFlag() {
        members.save(new Member("ug.student1", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));

        Member found = members.findByUsername("ug.student1").orElseThrow();

        assertThat(found.getFullName()).isEqualTo("Synthetic Student");
        assertThat(found.getCategory()).isEqualTo(MemberCategory.UNDERGRADUATE);
        assertThat(found.getRole()).isEqualTo(Role.MEMBER);
        assertThat(found.isActive()).isTrue();
    }

    @Test
    void duplicateUsernameIsRejectedAndNoRowIsAdded() {
        members.saveAndFlush(new Member("librarian1", "Synthetic Librarian", MemberCategory.ADMINISTRATIVE, Role.LIBRARIAN));

        assertThatThrownBy(() -> members.saveAndFlush(
                        new Member("librarian1", "Someone Else", MemberCategory.ACADEMIC, Role.MEMBER)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(members.count()).isEqualTo(1);
    }
}

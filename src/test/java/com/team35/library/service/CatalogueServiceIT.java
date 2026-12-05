package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import java.time.Clock;
import java.time.Instant;
import java.lang.reflect.RecordComponent;
import java.time.ZoneId;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/** LIB-27: searching the catalogue and seeing availability per title, with the real schema and a fixed clock. */
@SpringBootTest
class CatalogueServiceIT {

    // Monday 2026-12-07, 10:30 in Istanbul.
    private static final Instant NOW = Instant.parse("2026-12-07T07:30:00Z");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneId.of("Europe/Istanbul"));
        }
    }

    @Autowired
    private CatalogueService service;

    @Autowired
    private LoanService loanService;

    @Autowired
    private ItemRepository items;

    @Autowired
    private CopyRepository copies;

    @Autowired
    private MemberRepository members;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void seed() {
        members.save(new Member("ug.borrower", "Synthetic Borrower", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    @Test
    void aTitleWithTwoAvailableCopiesAndOneLoanedShowsTwoAvailableOutOfThree() {
        Item item = items.save(new Item("9780000000001", "Synthetic Title", "Test Author"));
        copies.save(new Copy(item, "BC-0001"));
        copies.save(new Copy(item, "BC-0002"));
        copies.save(new Copy(item, "BC-0003"));
        loanService.lend("BC-0003", "ug.borrower");

        CatalogueSearch result = service.search("Synthetic Title");

        assertThat(result.titles()).as("one matching title").hasSize(1);
        TitleAvailability title = result.titles().get(0);
        assertThat(title.isbn()).isEqualTo("9780000000001");
        assertThat(title.available()).as("available copies").isEqualTo(2);
        assertThat(title.total()).as("total copies").isEqualTo(3);
        assertThat(title.reservable()).as("a copy is on the shelf, so no reservation").isFalse();
    }

    @Test
    void aTitleWhoseCopiesAreLoanedOrWithdrawnShowsNoneAvailableAndOffersReservation() {
        Item item = items.save(new Item("9780000000002", "Synthetic Busy Title", "Test Author"));
        copies.save(new Copy(item, "BC-0101"));
        copies.save(new Copy(item, "BC-0102"));
        loanService.lend("BC-0101", "ug.borrower");
        jdbc.update("UPDATE copies SET state = 'WITHDRAWN' WHERE barcode = 'BC-0102'");

        TitleAvailability title = service.search("Synthetic Busy Title").titles().get(0);

        assertThat(title.available()).as("available copies").isZero();
        assertThat(title.total()).as("the withdrawn copy is not counted").isEqualTo(1);
        assertThat(title.reservable()).as("a copy is on loan, so the title can be reserved").isTrue();
    }

    @Test
    void aTitleWhoseCopiesAreAllWithdrawnShowsNoneAvailableAndCannotBeReserved() {
        Item item = items.save(new Item("9780000000003", "Synthetic Withdrawn Title", "Test Author"));
        copies.save(new Copy(item, "BC-0201"));
        copies.save(new Copy(item, "BC-0202"));
        jdbc.update("UPDATE copies SET state = 'WITHDRAWN' WHERE barcode IN ('BC-0201', 'BC-0202')");

        TitleAvailability title = service.search("Synthetic Withdrawn Title").titles().get(0);

        assertThat(title.available()).as("withdrawn copies are never available").isZero();
        assertThat(title.total()).as("total copies").isZero();
        assertThat(title.reservable()).as("all copies are withdrawn").isFalse();
    }

    @Test
    void aWithdrawnCopyIsNeverCountedAsAvailable() {
        Item item = items.save(new Item("9780000000004", "Synthetic Shelf Title", "Test Author"));
        copies.save(new Copy(item, "BC-0301"));
        copies.save(new Copy(item, "BC-0302"));
        jdbc.update("UPDATE copies SET state = 'WITHDRAWN' WHERE barcode = 'BC-0302'");

        TitleAvailability title = service.search("Synthetic Shelf Title").titles().get(0);

        assertThat(title.available()).as("only the copy on the shelf is available").isEqualTo(1);
        assertThat(title.total()).as("total copies").isEqualTo(1);
        assertThat(title.reservable()).as("a copy is on the shelf").isFalse();
    }

    @Test
    void aMemberCanSearchByAuthorOrIsbnIgnoringCase() {
        Item item = items.save(new Item("9780000000005", "Synthetic Search Title", "Ada Testwriter"));
        copies.save(new Copy(item, "BC-0401"));

        assertThat(service.search("ada testWRITER").titles()).as("search by author, ignoring case")
                .extracting(TitleAvailability::isbn).containsExactly("9780000000005");
        assertThat(service.search("0000000005").titles()).as("search by part of the ISBN")
                .extracting(TitleAvailability::isbn).containsExactly("9780000000005");
        assertThat(service.search("synthetic search").message()).as("no message when titles are found").isNull();
    }

    @Test
    void anEmptySearchShowsAMessageInsteadOfAnError() {
        Item item = items.save(new Item("9780000000006", "Synthetic Title", "Test Author"));
        copies.save(new Copy(item, "BC-0501"));

        for (String empty : new String[] {null, "", "   "}) {
            CatalogueSearch result = service.search(empty);
            assertThat(result.titles()).as("no titles for an empty search").isEmpty();
            assertThat(result.message()).isEqualTo("Enter a title, author or ISBN to search.");
        }
    }

    @Test
    void aSearchWithNoMatchShowsAMessageInsteadOfAnError() {
        Item item = items.save(new Item("9780000000007", "Synthetic Title", "Test Author"));
        copies.save(new Copy(item, "BC-0601"));

        CatalogueSearch result = service.search("  no such book ");

        assertThat(result.titles()).as("no matching titles").isEmpty();
        assertThat(result.message()).isEqualTo("No titles match \"no such book\".");
    }

    @Test
    void whenNoCopyIsAvailableTheEarliestDueDateIsShown() {
        members.save(new Member("ac.borrower", "Synthetic Academic", MemberCategory.ACADEMIC, Role.MEMBER));
        Item item = items.save(new Item("9780000000008", "Synthetic Due Title", "Test Author"));
        copies.save(new Copy(item, "BC-0701"));
        copies.save(new Copy(item, "BC-0702"));
        Instant academicDue = loanService.lend("BC-0701", "ac.borrower").getDueAt();
        Instant undergraduateDue = loanService.lend("BC-0702", "ug.borrower").getDueAt();

        TitleAvailability title = service.search("Synthetic Due Title").titles().get(0);

        assertThat(undergraduateDue).as("test setup: 14-day loan is due before the 30-day loan").isBefore(academicDue);
        assertThat(title.earliestDueAt()).as("earliest due date of the loaned copies").isEqualTo(undergraduateDue);
    }

    @Test
    void whenACopyIsAvailableNoDueDateIsShown() {
        Item item = items.save(new Item("9780000000009", "Synthetic Half Title", "Test Author"));
        copies.save(new Copy(item, "BC-0801"));
        copies.save(new Copy(item, "BC-0802"));
        loanService.lend("BC-0801", "ug.borrower");

        TitleAvailability title = service.search("Synthetic Half Title").titles().get(0);

        assertThat(title.earliestDueAt()).as("a copy is on the shelf").isNull();
    }

    @Test
    void searchResultsNeverCarryWhoHoldsACopy() {
        // S1-Q05 (BR-19): the result type has no member data, so no page can show the holder by mistake.
        assertThat(Arrays.stream(TitleAvailability.class.getRecordComponents()).map(RecordComponent::getName))
                .containsExactly("isbn", "title", "author", "available", "total", "earliestDueAt", "reservable");
    }
}

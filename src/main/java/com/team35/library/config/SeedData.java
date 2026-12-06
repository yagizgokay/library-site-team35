package com.team35.library.config;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.MemberRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads synthetic members, titles and copies into an empty database on startup (LIB-28). Active only
 * with the {@code seed} profile, which the Docker Compose test environment turns on. All names are
 * invented; no real personal data. The password of the seeded accounts comes from
 * {@code SEED_PASSWORD} and is stored only as a BCrypt hash; without it the accounts cannot sign in.
 */
@Component
@Profile("seed")
public class SeedData implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedData.class);

    /** Username, full name, category, role, active. */
    record SeedMember(String username, String fullName, MemberCategory category, Role role, boolean active) {
    }

    /** ISBN, title, author and the barcodes of its copies. */
    record SeedTitle(String isbn, String title, String author, List<String> barcodes) {
    }

    static final List<SeedMember> MEMBERS = List.of(
            new SeedMember("student1", "Synthetic Student One", MemberCategory.UNDERGRADUATE, Role.MEMBER, true),
            new SeedMember("student2", "Synthetic Student Two", MemberCategory.UNDERGRADUATE, Role.MEMBER, true),
            new SeedMember("graduate1", "Synthetic Graduate One", MemberCategory.GRADUATE, Role.MEMBER, true),
            new SeedMember("academic1", "Synthetic Academic One", MemberCategory.ACADEMIC, Role.MEMBER, true),
            new SeedMember("academic2", "Synthetic Academic Two", MemberCategory.ACADEMIC, Role.MEMBER, true),
            new SeedMember("staff1", "Synthetic Staff One", MemberCategory.ADMINISTRATIVE, Role.MEMBER, true),
            new SeedMember("student.left", "Synthetic Former Student", MemberCategory.UNDERGRADUATE, Role.MEMBER, false),
            new SeedMember("librarian1", "Synthetic Librarian One", MemberCategory.ADMINISTRATIVE, Role.LIBRARIAN, true));

    static final List<SeedTitle> TITLES = List.of(
            new SeedTitle("9780000001001", "Synthetic Software Engineering", "Test Author A",
                    List.of("SEED-0001", "SEED-0002", "SEED-0003")),
            new SeedTitle("9780000001002", "Synthetic Database Systems", "Test Author B",
                    List.of("SEED-0004", "SEED-0005")),
            new SeedTitle("9780000001003", "Synthetic Algorithms", "Test Author C",
                    List.of("SEED-0006", "SEED-0007")),
            new SeedTitle("9780000001004", "Synthetic Computer Networks", "Test Author D",
                    List.of("SEED-0008")),
            new SeedTitle("9780000001005", "Synthetic Operating Systems", "Test Author E",
                    List.of("SEED-0009", "SEED-0010")),
            new SeedTitle("9780000001006", "Synthetic Discrete Mathematics", "Test Author F",
                    List.of("SEED-0011")));

    private final MemberRepository members;
    private final ItemRepository items;
    private final CopyRepository copies;
    private final PasswordEncoder passwordEncoder;
    private final String password;

    public SeedData(MemberRepository members, ItemRepository items, CopyRepository copies,
            PasswordEncoder passwordEncoder, @Value("${library.seed.password:}") String password) {
        this.members = members;
        this.items = items;
        this.copies = copies;
        this.passwordEncoder = passwordEncoder;
        this.password = password;
    }

    /** Seeds only an empty database, so a restart never duplicates or changes data. */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (members.count() > 0 || items.count() > 0) {
            log.info("Seed data skipped: the database already has members or titles");
            return;
        }
        boolean withPassword = password != null && !password.isBlank();
        if (!withPassword) {
            log.warn("SEED_PASSWORD is not set: seeded accounts are created without a password and cannot sign in");
        }
        for (SeedMember seed : MEMBERS) {
            Member member = new Member(seed.username(), seed.fullName(), seed.category(), seed.role());
            if (withPassword) {
                member.setPasswordHash(passwordEncoder.encode(password));
            }
            if (!seed.active()) {
                member.deactivate();
            }
            members.save(member);
        }
        for (SeedTitle seed : TITLES) {
            Item item = items.save(new Item(seed.isbn(), seed.title(), seed.author()));
            seed.barcodes().forEach(barcode -> copies.save(new Copy(item, barcode)));
        }
        log.info("Seed data loaded: {} members, {} titles, {} copies", MEMBERS.size(), TITLES.size(),
                TITLES.stream().mapToInt(title -> title.barcodes().size()).sum());
    }
}

package com.team35.library.service;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanStatus;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Catalogue search for members: titles with their availability (LIB-27, UR-03), 20 per page (LIB-77). */
@Service
public class CatalogueService {

    private final ItemRepository items;
    private final CopyRepository copies;
    private final LoanRepository loans;

    public CatalogueService(ItemRepository items, CopyRepository copies, LoanRepository loans) {
        this.items = items;
        this.copies = copies;
        this.loans = loans;
    }

    /** Titles shown on one page of the list or of the results (LIB-77, CR-02). */
    public static final int PAGE_SIZE = 20;

    /** The first page of {@link #search(String, int)}. */
    @Transactional(readOnly = true)
    public CatalogueSearch search(String query) {
        return search(query, 1);
    }

    /**
     * One page of titles: every title by title when the query is empty (CR-02), otherwise the titles whose title,
     * author or ISBN contains the query. Pages count from 1; a page before the first or past the last shows the
     * first or the last page.
     */
    @Transactional(readOnly = true)
    public CatalogueSearch search(String query, int page) {
        String text = query == null ? "" : query.strip();
        Function<Pageable, Page<Item>> find = text.isEmpty()
                ? items::listAll
                : pageable -> items.search(text.toLowerCase(Locale.ROOT), pageable);

        Page<Item> found = find.apply(PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
        if (found.getTotalPages() > 0 && found.getNumber() >= found.getTotalPages()) {
            found = find.apply(PageRequest.of(found.getTotalPages() - 1, PAGE_SIZE));
        }
        List<TitleAvailability> titles = found.getContent().stream().map(this::availability).toList();

        String message = null;
        if (titles.isEmpty()) {
            message = text.isEmpty() ? "The catalogue has no titles yet." : "No titles match \"" + text + "\".";
        }
        return new CatalogueSearch(titles, message, found.getNumber() + 1, Math.max(found.getTotalPages(), 1),
                found.getTotalElements());
    }

    /**
     * The title page (LIB-79, CR-04, SR-20): the title's availability as in the list, and each copy that is not
     * WITHDRAWN with its state and, when on loan, when it is due back. No member is named (SR-13). Empty for an unknown
     * ISBN.
     */
    @Transactional(readOnly = true)
    public Optional<TitleDetails> title(String isbn) {
        return items.findByIsbn(isbn).map(item -> {
            Map<Long, Instant> dueAtByCopy = loans.findByCopyItemAndStatus(item, LoanStatus.ACTIVE).stream()
                    .collect(Collectors.toMap(loan -> loan.getCopy().getId(), Loan::getDueAt));
            List<TitleDetails.CopyLine> lines = copies
                    .findByItemAndStateNotOrderByBarcodeAsc(item, CopyState.WITHDRAWN).stream()
                    .map((Copy copy) -> new TitleDetails.CopyLine(copy.getBarcode(), copy.getState(),
                            dueAtByCopy.get(copy.getId())))
                    .toList();
            return new TitleDetails(availability(item), lines);
        });
    }

    private TitleAvailability availability(Item item) {
        long available = copies.countByItemAndState(item, CopyState.AVAILABLE);
        long total = copies.countByItemAndStateNot(item, CopyState.WITHDRAWN);
        Instant earliestDueAt = available > 0 ? null
                : loans.findFirstByCopyItemAndStatusOrderByDueAtAsc(item, LoanStatus.ACTIVE)
                        .map(Loan::getDueAt)
                        .orElse(null);
        return new TitleAvailability(item.getIsbn(), item.getTitle(), item.getAuthor(), available, total,
                earliestDueAt, available == 0 && total > 0);
    }
}

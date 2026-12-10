package com.team35.library.service;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Catalogue search for members: titles with their availability (LIB-27, UR-03). */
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

    /** One page of titles (LIB-77); not built yet. */
    @Transactional(readOnly = true)
    public CatalogueSearch search(String query, int page) {
        return search(query);
    }

    /** Finds titles whose title, author or ISBN contains the query. */
    @Transactional(readOnly = true)
    public CatalogueSearch search(String query) {
        String text = query == null ? "" : query.strip();
        if (text.isEmpty()) {
            return new CatalogueSearch(List.of(), "Enter a title, author or ISBN to search.");
        }
        List<TitleAvailability> titles = items.search(text.toLowerCase(Locale.ROOT)).stream()
                .map(this::availability)
                .toList();
        if (titles.isEmpty()) {
            return new CatalogueSearch(titles, "No titles match \"" + text + "\".");
        }
        return new CatalogueSearch(titles, null);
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

package com.team35.library.domain;

import java.util.EnumMap;
import java.util.Map;

/**
 * BR-02 after CR-06 (LIB-48): each member category has its own borrowing limit, as ratified by the Library Board
 * (OQ-02). Every category must have a limit, so a missing value stops the application at start-up.
 */
public class LimitByCategory implements BorrowingLimitPolicy {

    private final Map<MemberCategory, Integer> limits;

    public LimitByCategory(Map<MemberCategory, Integer> limits) {
        if (limits == null) {
            throw new IllegalArgumentException("No borrowing limits configured");
        }
        EnumMap<MemberCategory, Integer> copy = new EnumMap<>(MemberCategory.class);
        for (MemberCategory category : MemberCategory.values()) {
            Integer limit = limits.get(category);
            if (limit == null || limit < 1) {
                throw new IllegalArgumentException("No valid borrowing limit for " + category);
            }
            copy.put(category, limit);
        }
        this.limits = copy;
    }

    @Override
    public int limitFor(Member member) {
        return limits.get(member.getCategory());
    }
}

package com.splitmate.repositories;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ExpenseAllocationCalculator {
    public static final String EQUAL = "EQUAL";
    public static final String CUSTOM = "CUSTOM";

    private ExpenseAllocationCalculator() {}

    public static Map<Long, Long> equalSplit(long totalPaise, List<Long> participantIds) {
        if (totalPaise <= 0) throw new IllegalArgumentException("Expense amount must be positive.");
        if (participantIds == null || participantIds.isEmpty()) {
            throw new IllegalArgumentException("Select at least one participant.");
        }
        List<Long> orderedIds = new ArrayList<>(participantIds);
        Set<Long> uniqueIds = new HashSet<>();
        for (Long id : orderedIds) {
            if (id == null || !uniqueIds.add(id)) {
                throw new IllegalArgumentException("Participants must be unique valid members.");
            }
        }
        Collections.sort(orderedIds);
        long base = totalPaise / orderedIds.size();
        long remainder = totalPaise % orderedIds.size();
        Map<Long, Long> allocations = new LinkedHashMap<>();
        for (int i = 0; i < orderedIds.size(); i++) {
            allocations.put(orderedIds.get(i), base + (i < remainder ? 1 : 0));
        }
        validateAllocations(totalPaise, allocations);
        return allocations;
    }

    public static Map<Long, Long> customSplit(long totalPaise, Map<Long, Long> requestedAllocations) {
        if (requestedAllocations == null || requestedAllocations.isEmpty()) {
            throw new IllegalArgumentException("Select at least one participant.");
        }
        if (requestedAllocations.containsKey(null)) {
            throw new IllegalArgumentException("Participant is invalid.");
        }
        Map<Long, Long> allocations = new LinkedHashMap<>();
        List<Long> memberIds = new ArrayList<>(requestedAllocations.keySet());
        Collections.sort(memberIds);
        for (Long memberId : memberIds) {
            Long amount = requestedAllocations.get(memberId);
            if (amount == null || amount < 0) {
                throw new IllegalArgumentException("Participant shares cannot be negative.");
            }
            allocations.put(memberId, amount);
        }
        validateAllocations(totalPaise, allocations);
        return allocations;
    }

    public static void validateAllocations(long totalPaise, Map<Long, Long> allocations) {
        if (totalPaise <= 0) throw new IllegalArgumentException("Expense amount must be positive.");
        if (allocations == null || allocations.isEmpty()) {
            throw new IllegalArgumentException("Select at least one participant.");
        }
        long sum = 0;
        for (Long amount : allocations.values()) {
            if (amount == null || amount < 0) {
                throw new IllegalArgumentException("Participant shares cannot be negative.");
            }
            sum = GroupMoney.add(sum, amount);
        }
        if (sum != totalPaise) {
            throw new IllegalArgumentException("Participant shares must equal the expense total.");
        }
    }
}

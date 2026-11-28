package com.splitmate.repositories;

public final class SettlementSuggestion {
    public final long fromMemberId;
    public final long toMemberId;
    public final long amountPaise;

    public SettlementSuggestion(long fromMemberId, long toMemberId, long amountPaise) {
        this.fromMemberId = fromMemberId;
        this.toMemberId = toMemberId;
        this.amountPaise = amountPaise;
    }
}

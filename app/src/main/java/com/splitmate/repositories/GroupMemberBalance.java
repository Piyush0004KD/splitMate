package com.splitmate.repositories;

public final class GroupMemberBalance {
    public final long memberId;
    public final long totalPaidPaise;
    public final long totalSharePaise;
    public final long netBalancePaise;

    public GroupMemberBalance(long memberId, long totalPaidPaise, long totalSharePaise,
                              long netBalancePaise) {
        this.memberId = memberId;
        this.totalPaidPaise = totalPaidPaise;
        this.totalSharePaise = totalSharePaise;
        this.netBalancePaise = netBalancePaise;
    }

    public long amountOwedPaise() {
        if (netBalancePaise >= 0) return 0;
        if (netBalancePaise == Long.MIN_VALUE) {
            throw new IllegalStateException("Member balance exceeds the supported range.");
        }
        return -netBalancePaise;
    }

    public long amountReceivablePaise() {
        return Math.max(0, netBalancePaise);
    }
}

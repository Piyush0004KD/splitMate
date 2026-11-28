package com.splitmate.repositories;

import com.splitmate.models.ExpenseGroup;

public final class GroupSummary {
    public final ExpenseGroup group;
    public final int memberCount;

    public GroupSummary(ExpenseGroup group, int memberCount) {
        this.group = group;
        this.memberCount = memberCount;
    }
}

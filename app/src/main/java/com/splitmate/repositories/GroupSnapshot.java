package com.splitmate.repositories;

import com.splitmate.models.ExpenseGroup;
import com.splitmate.models.ExpenseAllocation;
import com.splitmate.models.GroupExpense;
import com.splitmate.models.GroupMember;
import com.splitmate.models.GroupSettlement;
import java.util.List;
import java.util.Map;

public final class GroupSnapshot {
    public final ExpenseGroup group;
    public final List<GroupMember> members;
    public final List<GroupExpense> expenses;
    public final List<ExpenseAllocation> allocations;
    public final List<GroupSettlement> settlements;
    public final Map<Long, GroupMemberBalance> balances;
    public final List<SettlementSuggestion> suggestions;
    public final Map<Long, String> memberNames;

    public GroupSnapshot(ExpenseGroup group, List<GroupMember> members, List<GroupExpense> expenses,
                         List<ExpenseAllocation> allocations, List<GroupSettlement> settlements,
                         Map<Long, GroupMemberBalance> balances, List<SettlementSuggestion> suggestions,
                         Map<Long, String> memberNames) {
        this.group = group;
        this.members = members;
        this.expenses = expenses;
        this.allocations = allocations;
        this.settlements = settlements;
        this.balances = balances;
        this.suggestions = suggestions;
        this.memberNames = memberNames;
    }
}

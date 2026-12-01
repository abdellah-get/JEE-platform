package ma.ensem.jee.platform.finance.dto;

import java.util.List;

/**
 * {@code totalBudgetCents} / {@code totalApprovedExpensesCents} ne concernent que la devise par défaut
 * (MAD) pour ne jamais additionner des devises différentes ; le détail multi-devises est dans
 * {@code totalsByCurrency}.
 */
public record FinanceSummaryResponse(
		List<BudgetResponse> budgets,
		long totalBudgetCents,
		long totalApprovedExpensesCents,
		long pendingClaimsCount,
		List<CurrencyTotals> totalsByCurrency) {

	public record CurrencyTotals(String currency, long budgetCents, long approvedExpensesCents) {
	}
}

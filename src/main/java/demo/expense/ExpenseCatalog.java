package demo.expense;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import demo.expense.ExpenseWorkflow.ExpenseDraft;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class ExpenseCatalog {

    private final Map<String, Integer> expenses;
    private final AtomicInteger lookupCalls = new AtomicInteger();

    public ExpenseCatalog() {
        this(Map.of("EXP-LOW", 25, "EXP-HIGH", 150));
    }

    ExpenseCatalog(Map<String, Integer> expenses) {
        this.expenses = Map.copyOf(expenses);
    }

    Optional<ExpenseDraft> find(String expenseId) {
        return Optional.ofNullable(expenses.get(expenseId))
                .map(amount -> new ExpenseDraft(expenseId, amount));
    }

    @Tool(description = "Look up a local expense and its amount in whole EGP.")
    public ExpenseDraft lookupExpense(@ToolParam(description = "The local expense ID") String expenseId) {
        lookupCalls.incrementAndGet();
        return find(expenseId).orElseThrow(() -> new IllegalArgumentException("Unknown expense ID: " + expenseId));
    }

    int lookupCalls() {
        return lookupCalls.get();
    }
}

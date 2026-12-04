package demo.expense;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.List;
import java.util.Map;
import java.util.Set;

import demo.expense.ExpenseWorkflow.ApprovalDecision;
import demo.expense.ExpenseWorkflow.ExpenseRequest;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.boot.ApplicationArguments;
import org.springframework.stereotype.Component;

@Component
class ExpenseCli {

    private final ExpenseCatalog catalog;

    ExpenseCli(ExpenseCatalog catalog) {
        this.catalog = catalog;
    }

    int run(ApplicationArguments args, BufferedReader input, PrintStream out, PrintStream err) throws IOException {
        ExpenseCatalog runCatalog = catalog;
        String expenseId;
        if (args.getSourceArgs().length == 0) {
            out.println("Enter the expense amount in whole EGP:");
            out.flush();

            String entered = input.readLine();
            if (entered == null) {
                err.println("No expense amount received.");
                return 2;
            }
            int amount = parseAmount(entered);
            if (amount <= 0) {
                err.println("Invalid amount. Enter a positive whole number in EGP.");
                return 2;
            }

            expenseId = "EXP-ENTERED";
            runCatalog = new ExpenseCatalog(Map.of(expenseId, amount));
        }
        else {
            List<String> expenses = args.getOptionValues("expense");
            if (!Set.of("expense", "decision").containsAll(args.getOptionNames()) || !args.getNonOptionArgs().isEmpty()
                    || expenses == null || expenses.size() != 1 || expenses.getFirst().isBlank()) {
                err.println("Run with no arguments to enter an amount, or use "
                        + "--expense=EXP-LOW|EXP-HIGH [--decision=approve|reject].");
                return 2;
            }
            expenseId = expenses.getFirst();
        }

        var fixture = runCatalog.find(expenseId);
        if (fixture.isEmpty()) {
            err.println("Unknown expense ID: " + expenseId);
            return 2;
        }

        var agent = ExpenseWorkflow.create(runCatalog, ExpenseWorkflow.scriptedModel(fixture.get()));
        try {
            out.println(agent.result(new ExpenseRequest(expenseId)).output());
        }
        catch (InteractionRequiredException pause) {
            out.println("APPROVAL_REQUIRED");
            out.println(pause.getPayload());
            out.flush();

            List<String> decisions = args.getOptionValues("decision");
            String answer = decisions == null ? input.readLine() : singleDecision(decisions);
            if (answer == null) {
                err.println("No approval decision received. The expense was left unapproved.");
                return 2;
            }
            ApprovalDecision decision = switch (answer.strip()) {
                case "approve" -> ApprovalDecision.APPROVE;
                case "reject" -> ApprovalDecision.REJECT;
                default -> null;
            };
            if (decision == null) {
                err.println("Invalid decision. Enter approve or reject.");
                return 2;
            }
            out.println(agent.resumeResult(pause.getRunId(), decision).output());
        }
        return 0;
    }

    private static int parseAmount(String text) {
        try {
            return Integer.parseInt(text.strip());
        }
        catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String singleDecision(List<String> decisions) {
        return decisions.size() == 1 ? decisions.getFirst() : "";
    }
}

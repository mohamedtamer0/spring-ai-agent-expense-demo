package demo.expense;

import java.util.Map;

import demo.expense.ExpenseWorkflow.ApprovalDecision;
import demo.expense.ExpenseWorkflow.ExpenseRequest;
import demo.expense.ExpenseWorkflow.ReviewOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.ai.chat.messages.ToolResponseMessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExpenseWorkflowTests {

    @Test
    void approvesSmallExpenseAutomatically() {
        var catalog = new ExpenseCatalog();
        var model = ExpenseWorkflow.scriptedModel(catalog.find("EXP-LOW").orElseThrow());
        var agent = ExpenseWorkflow.create(catalog, model);

        assertThat(agent.result(new ExpenseRequest("EXP-LOW")).output()).isEqualTo(ReviewOutcome.AUTO_APPROVED);
        assertToolRoundCompleted(catalog, model);
    }

    @Test
    void automaticallyApprovesExactlyOneHundredEgp() {
        var catalog = new ExpenseCatalog(Map.of("EXP-BOUNDARY", 100));
        var model = ExpenseWorkflow.scriptedModel(catalog.find("EXP-BOUNDARY").orElseThrow());
        var agent = ExpenseWorkflow.create(catalog, model);

        assertThat(agent.result(new ExpenseRequest("EXP-BOUNDARY")).output()).isEqualTo(ReviewOutcome.AUTO_APPROVED);
        assertToolRoundCompleted(catalog, model);
    }

    @ParameterizedTest
    @CsvSource({"APPROVE, APPROVED", "REJECT, REJECTED"})
    void resumesLargeExpenseWithoutRepeatingModelOrTool(ApprovalDecision decision, ReviewOutcome expected) {
        var catalog = new ExpenseCatalog();
        var model = ExpenseWorkflow.scriptedModel(catalog.find("EXP-HIGH").orElseThrow());
        var agent = ExpenseWorkflow.create(catalog, model);

        var pause = assertThrows(InteractionRequiredException.class,
                () -> agent.result(new ExpenseRequest("EXP-HIGH")).output());

        assertThat(pause.getPayload()).isEqualTo("Approve expense EXP-HIGH for 150 EGP? (approve/reject)");
        assertThat(pause.getRunId()).isNotNull();
        assertToolRoundCompleted(catalog, model);

        assertThat(agent.resumeResult(pause.getRunId(), decision).output()).isEqualTo(expected);
        assertToolRoundCompleted(catalog, model);
    }

    @ParameterizedTest
    @CsvSource({"EXP-LOW, 1", "EXP-HIGH, 150"})
    void rejectsDraftThatDisagreesWithTheRequestedExpense(String draftId, int draftAmount) {
        var catalog = new ExpenseCatalog();
        var model = new ScriptedChatModel()
                .replyWithToolCall("lookupExpense", """
                        {"expenseId":"EXP-LOW"}
                        """)
                .reply("""
                        {"expenseId":"%s","amountEgp":%d}
                        """.formatted(draftId, draftAmount));
        var agent = ExpenseWorkflow.create(catalog, model);

        assertThatThrownBy(() -> agent.result(new ExpenseRequest("EXP-LOW")).output())
                .hasRootCauseMessage("Draft does not match expense EXP-LOW");
        assertToolRoundCompleted(catalog, model);
    }

    private void assertToolRoundCompleted(ExpenseCatalog catalog, ScriptedChatModel model) {
        assertThat(catalog.lookupCalls()).isEqualTo(1);
        assertThat(model.getPrompts()).hasSize(2);
        assertThat(model.lastPrompt().getInstructions()).anyMatch(ToolResponseMessage.class::isInstance);
    }
}

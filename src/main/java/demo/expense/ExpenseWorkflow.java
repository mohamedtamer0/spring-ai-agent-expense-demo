package demo.expense;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.checkpoint.CheckpointFeature;
import org.springframework.ai.agent.checkpoint.InMemoryCheckpointStore;
import org.springframework.ai.agent.graph.ModelGraphAgent;
import org.springframework.ai.agent.graph.builtins.AgentNodes;
import org.springframework.ai.agent.graph.builtins.ToolCallLoop;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.graph.Graph;
import org.springframework.ai.graph.Node;
import tools.jackson.databind.json.JsonMapper;

final class ExpenseWorkflow {

    private static final int AUTO_APPROVAL_LIMIT_EGP = 100;

    private ExpenseWorkflow() {
    }

    static Agent<ExpenseRequest, ReviewOutcome> create(ExpenseCatalog catalog, ChatModel model) {
        Node<ExpenseRequest, ExpenseDraft> draft = AgentNodes.subgraph("lookupAndDraft", ToolCallLoop.builder()
                .inputType(ExpenseRequest.class)
                .outputType(ExpenseDraft.class)
                .build());

        Node<ExpenseDraft, ExpenseReview> review = AgentNodes.builder("review")
                .inputType(ExpenseDraft.class)
                .outputType(ExpenseReview.class)
                .action((candidate, context) -> {
                    var request = (ExpenseRequest) context.getInputValue();
                    var expected = catalog.find(request.expenseId()).orElseThrow();
                    if (!expected.equals(candidate)) {
                        throw new IllegalArgumentException("Draft does not match expense " + request.expenseId());
                    }
                    return new ExpenseReview(candidate);
                })
                .build();

        Node<ExpenseReview, ApprovalDecision> approval = AgentNodes.interrupt("approval",
                ExpenseReview.class, ApprovalDecision.class,
                reviewed -> "Approve expense %s for %d EGP? (approve/reject)"
                        .formatted(reviewed.draft().expenseId(), reviewed.draft().amountEgp()));

        var graph = Graph.builder()
                .inputType(ExpenseRequest.class)
                .outputType(ReviewOutcome.class)
                .build(g -> g.edge(g.start, draft)
                        .edge(draft, review)
                        .edge(review, g.end, ExpenseReview::withinLimit, reviewed -> ReviewOutcome.AUTO_APPROVED)
                        .conditionalEdge(review, approval, reviewed -> !reviewed.withinLimit())
                        .transformingEdge(approval, g.end, ApprovalDecision::outcome));

        return ModelGraphAgent.builder(graph, model)
                .instructions("Use lookupExpense for the requested expense ID before returning an expense draft. "
                        + "Copy the ID and amount from the tool response.")
                .tools(catalog)
                .enable(new CheckpointFeature(new InMemoryCheckpointStore()))
                .build();
    }

    static ScriptedChatModel scriptedModel(ExpenseDraft fixture) {
        var json = JsonMapper.shared();
        return new ScriptedChatModel()
                .replyWithToolCall("lookupExpense", json.writeValueAsString(new ExpenseRequest(fixture.expenseId())))
                .reply(json.writeValueAsString(fixture));
    }

    public record ExpenseRequest(String expenseId) {
    }

    public record ExpenseDraft(String expenseId, int amountEgp) {
    }

    record ExpenseReview(ExpenseDraft draft) {
        boolean withinLimit() {
            return draft.amountEgp() <= AUTO_APPROVAL_LIMIT_EGP;
        }
    }

    enum ReviewOutcome {
        AUTO_APPROVED, APPROVED, REJECTED
    }

    enum ApprovalDecision {
        APPROVE, REJECT;

        ReviewOutcome outcome() {
            return switch (this) {
                case APPROVE -> ReviewOutcome.APPROVED;
                case REJECT -> ReviewOutcome.REJECTED;
            };
        }
    }
}

# Spring AI Agent Expense Demo

Enter an expense amount and watch a typed Spring AI Agent workflow review it. Expenses of **100 EGP or less** are approved automatically. Larger expenses pause for your approval or rejection, then resume from the same point.

## Quick start

Use **JDK 21**. The included Maven Wrapper downloads Maven 3.9.16 and the build dependencies on first use. Model responses are scripted, so you can run the demo without an API key or model server.

Clone the repository and open the project folder in your terminal. If you already have the source, start in the folder containing `pom.xml`.

```sh
git clone https://github.com/mohamedtamer0/spring-ai-agent-expense-demo.git
cd spring-ai-agent-expense-demo
```

Build the JAR and run the tests on macOS or Linux.

```sh
./mvnw clean verify
```

In Windows PowerShell, use the Windows wrapper.

```powershell
.\mvnw.cmd clean verify
```

Run the JAR with no arguments to enter your own amount.

```sh
java -jar target/spring-ai-agent-expense-demo.jar
```

Enter a positive whole amount in Egyptian pounds (EGP). In the first run below, you type `80` and press Enter.

```text
Enter the expense amount in whole EGP:
80
AUTO_APPROVED
```

Run the same command again, enter `250`, then type `approve` when asked. You can type `reject` instead to finish with `REJECTED`.

```text
Enter the expense amount in whole EGP:
250
APPROVAL_REQUIRED
Approve expense EXP-ENTERED for 250 EGP? (approve/reject)
approve
APPROVED
```

The CLI creates a temporary catalog entry named `EXP-ENTERED` for the amount you enter. The preset examples use two separate catalog entries with fixed amounts.

## Run in IntelliJ IDEA

1. Choose **File → Open** and select the project folder that contains `pom.xml`. Open it as a Maven project if prompted, then wait for Maven import to finish.
2. Set **File → Project Structure → Project → SDK** to **JDK 21**.
3. Select **Expense Demo - Enter Amount** in the run configuration selector and click **Run**.
4. Click in the **Run** console and enter an amount. If the run pauses, type `approve` or `reject` in the same console.

If the shared configuration is missing, open **Run → Edit Configurations → + → Application**. Set **Main class** to `demo.expense.ExpenseDemoApplication`, **Use classpath of module** to `spring-ai-agent-expense-demo`, and **JRE** to the project's JDK 21. Use `$PROJECT_DIR$` as the working directory and leave **Program arguments** empty. [IntelliJ Application configuration reference](https://www.jetbrains.com/help/idea/run-debug-configuration-java-application.html)

To debug a review, set a breakpoint on `if (!expected.equals(candidate))` inside the `review` node, then launch **Expense Demo - Enter Amount** with **Debug**. Enter `250` and inspect `request.expenseId()`, `candidate.amountEgp()`, and `expected.amountEgp()` before resuming. [Review node](src/main/java/demo/expense/ExpenseWorkflow.java#L28-L39)

### Preset scenarios

- **Expense Demo - Auto Approve** runs the 25 EGP sample and returns `AUTO_APPROVED`.
- **Expense Demo - Approve** runs the 150 EGP sample, pauses, and resumes with `APPROVED`.
- **Expense Demo - Reject** runs the 150 EGP sample, pauses, and resumes with `REJECTED`.
- **Expense Demo - Interactive** runs the 150 EGP sample and waits for you to type `approve` or `reject`.

Run the same four scenarios from a terminal, in the order shown above.

```sh
java -jar target/spring-ai-agent-expense-demo.jar --expense=EXP-LOW
java -jar target/spring-ai-agent-expense-demo.jar --expense=EXP-HIGH --decision=approve
java -jar target/spring-ai-agent-expense-demo.jar --expense=EXP-HIGH --decision=reject
java -jar target/spring-ai-agent-expense-demo.jar --expense=EXP-HIGH
```

All three completed outcomes exit with code `0`. Invalid arguments, invalid input, unknown expense IDs, and end-of-input while waiting for an amount or decision exit with code `2`.

## How the workflow works

```mermaid
flowchart TD
    Request["ExpenseRequest"] --> Lookup["ToolCallLoop calls lookupExpense"]
    Lookup --> Draft["ExpenseDraft"]
    Draft --> Review{"Java review"}
    Review -->|Up to 100 EGP| Auto["AUTO_APPROVED"]
    Review -->|Above 100 EGP| Pause["Interrupt with an in-memory checkpoint"]
    Pause -->|ApprovalDecision| Resume["resumeResult with the same run ID"]
    Resume -->|approve| Approved["APPROVED"]
    Resume -->|reject| Rejected["REJECTED"]
```

- **Typed graph.** `ModelGraphAgent` implements the workflow as an `Agent<ExpenseRequest, ReviewOutcome>`. Each node declares its input and output types, so Java can check how the nodes are connected. [Graph definition](src/main/java/demo/expense/ExpenseWorkflow.java#L22-L60)
- **Tool calling and structured output.** `ScriptedChatModel` supplies a tool-call response and a JSON draft for the selected expense. Spring AI Agent runs the graph, dispatches the actual `lookupExpense` tool through `ToolCallLoop`, and converts the JSON into an `ExpenseDraft` record. [Expense lookup tool](src/main/java/demo/expense/ExpenseCatalog.java#L31-L35)
- **Deterministic review.** A Java node validates the draft's ID and amount against the local catalog. The graph then chooses a branch using the 100 EGP rule. [Review and routing](src/main/java/demo/expense/ExpenseWorkflow.java#L28-L53)
- **Human approval and checkpointing.** `AgentNodes.interrupt` pauses the run. The CLI turns your answer into an `ApprovalDecision` and passes it to `resumeResult` with the same run ID. `CheckpointFeature` uses an `InMemoryCheckpointStore`, so the checkpoint lasts only within the current JVM. Resuming skips the completed model and tool calls. [Pause and resume in the CLI](src/main/java/demo/expense/ExpenseCli.java#L63-L87)

The demo uses Spring Boot **4.2.0**, Spring AI **2.1.0**, and Spring AI Agent **0.8.0**. [Pinned versions](pom.xml) · [Spring AI Agent announcement](https://spring.io/blog/2026/12/03/spring-ai-agent-announcement/) · [Spring AI Agent 0.8.0 source](https://github.com/spring-projects-experimental/spring-ai-agent/tree/v0.8.0)

## Project layout

- [`ExpenseDemoApplication.java`](src/main/java/demo/expense/ExpenseDemoApplication.java) starts Spring Boot in non-web mode and connects the CLI to standard input and output.
- [`ExpenseCli.java`](src/main/java/demo/expense/ExpenseCli.java) reads the amount or preset ID, prints status messages, and collects and submits approval decisions.
- [`ExpenseWorkflow.java`](src/main/java/demo/expense/ExpenseWorkflow.java) builds the typed graph and configures the scripted model and checkpoint store.
- [`ExpenseCatalog.java`](src/main/java/demo/expense/ExpenseCatalog.java) holds the preset expenses and exposes the read-only lookup tool.
- [`src/test/java/demo/expense/`](src/test/java/demo/expense/) contains the workflow and CLI tests.
- [`.run/`](.run/) contains the shared IntelliJ run configurations.

## Tests

Run `./mvnw clean verify` from the project root, or `.\mvnw.cmd clean verify` in Windows PowerShell. In IntelliJ, you can also right-click the test source root and choose **Run 'All Tests'**.

The tests check the 100 EGP boundary, entered and preset expenses, invalid input, and both approval decisions. They also check that the review rejects a mismatched draft and that resuming a paused run leaves the model and tool call counts unchanged.

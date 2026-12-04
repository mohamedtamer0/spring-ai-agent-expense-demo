# Spring AI Agent Expense Demo

A Spring Boot CLI that reviews an amount you enter or one of two sample expenses. The model proposes an expense draft, Java applies a 100 EGP limit, and a person decides what happens above the limit.

## Open and run in IntelliJ IDEA

1. In IntelliJ IDEA, choose **File → Open** and select the `spring-ai-agent-expense-demo` folder containing `pom.xml`. If IntelliJ asks how to open the project, choose Maven.
2. Open **File → Project Structure → Project** and set **SDK** to a JDK 21 installation. If needed, use **Download JDK** or **Add JDK from disk** in the SDK selector. Leave the module SDK set to **Project SDK**.
3. Wait for Maven import to finish. If needed, right-click `pom.xml` and select **Add as Maven Project**, then reload the project from the **Maven** tool window. IntelliJ can use the project's Maven Wrapper under **Settings → Build, Execution, Deployment → Build Tools → Maven → Maven home path**.
4. In the run selector, choose **Expense Demo - Enter Amount** and click **Run**. Type a positive whole number in EGP in the **Run** console and press Enter. Try `80` for `AUTO_APPROVED`, or `250` to see `APPROVAL_REQUIRED`. When prompted, type `approve` or `reject` and press Enter.

The shared configurations also include four examples with preset amounts.

- **Expense Demo - Auto Approve** prints `AUTO_APPROVED` for `EXP-LOW`, which costs 25 EGP.
- **Expense Demo - Approve** prints `APPROVAL_REQUIRED`, asks about `EXP-HIGH` for 150 EGP, and prints `APPROVED`.
- **Expense Demo - Reject** shows the same approval question and prints `REJECTED`.
- **Expense Demo - Interactive** waits at the approval question. Click in the **Run** console, type `approve` or `reject`, and press Enter. The final output is `APPROVED` or `REJECTED`.

### Debug and test

- Open [`ExpenseWorkflow.java`](src/main/java/demo/expense/ExpenseWorkflow.java). Click in the gutter next to `var expected = catalog.find(request.expenseId()).orElseThrow();` in the `review` node. Select **Expense Demo - Auto Approve** and click **Debug**. At the breakpoint, inspect the requested expense and the model's draft, then click **Resume Program**.
- To run all tests, right-click the `src/test/java` source root in the Project view and select **Run 'All Tests'**. You can also click the gutter Run icon beside `ExpenseWorkflowTests` or `ExpenseCliTests` to run either class.

### Recreate a run configuration

If the shared configurations are missing, open **Run → Edit Configurations**, click **+**, and select **Application**. Set **Main class** to `demo.expense.ExpenseDemoApplication`, **Use classpath of module** to `spring-ai-agent-expense-demo`, **JRE** to the project's JDK 21, and **Working directory** to `$PROJECT_DIR$`. Enter one of these values in **Program arguments**. [IntelliJ Application configurations](https://www.jetbrains.com/help/idea/run-debug-configuration-java-application.html)

- Auto Approve uses `--expense=EXP-LOW`.
- Approve uses `--expense=EXP-HIGH --decision=approve`.
- Reject uses `--expense=EXP-HIGH --decision=reject`.
- Interactive uses `--expense=EXP-HIGH`.
- Enter Amount leaves **Program arguments** empty.

## Run from a terminal

Use JDK 21. The Maven Wrapper downloads Maven and the project dependencies on the first build. The packaged application runs without credentials or a model server. The build pins Spring Boot 4.2.0, Spring AI 2.1.0, and Spring AI Agent 0.8.0.

```sh
./mvnw clean verify
java -jar target/spring-ai-agent-expense-demo.jar
java -jar target/spring-ai-agent-expense-demo.jar --expense=EXP-LOW
java -jar target/spring-ai-agent-expense-demo.jar --expense=EXP-HIGH --decision=approve
java -jar target/spring-ai-agent-expense-demo.jar --expense=EXP-HIGH --decision=reject
java -jar target/spring-ai-agent-expense-demo.jar --expense=EXP-HIGH
```

- With no arguments, enter the amount at the prompt. The demo uses it for this run under the ID `EXP-ENTERED`.
- `EXP-LOW` costs 25 EGP. It prints `AUTO_APPROVED` without prompting.
- `EXP-HIGH` costs 150 EGP. It prints `APPROVAL_REQUIRED` and the approval question, then prints `APPROVED` or `REJECTED` based on the answer.

Omit `--decision` to type `approve` or `reject` at the prompt. Invalid input, end-of-input, and unknown expense IDs exit with code 2.

## Follow the workflow

```text
ExpenseRequest -> ToolCallLoop -> ExpenseDraft -> ExpenseReview
  amount <= 100 EGP -> AUTO_APPROVED
  amount >  100 EGP -> interrupt -> typed ApprovalDecision -> APPROVED or REJECTED
```

[`ExpenseWorkflow.java`](src/main/java/demo/expense/ExpenseWorkflow.java) defines the typed `ModelGraphAgent`. The official `ScriptedChatModel` emits a tool request and a JSON draft for the selected expense. Spring AI Agent runs the graph, dispatches the real `lookupExpense` tool and converts the draft to a Java record. The review node checks the ID and amount against the local catalog before branching.

[`ExpenseCli.java`](src/main/java/demo/expense/ExpenseCli.java) uses the interrupted run ID and the typed decision to resume from the in-memory checkpoint in the same JVM. The test suite verifies that the resumed run does not repeat the model or tool calls.

[Spring AI Agent announcement](https://spring.io/blog/2026/12/03/spring-ai-agent-announcement/) · [Spring AI Agent v0.8.0 source](https://github.com/spring-projects-experimental/spring-ai-agent/tree/v0.8.0)

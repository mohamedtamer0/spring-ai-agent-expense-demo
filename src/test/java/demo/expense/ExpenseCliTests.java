package demo.expense;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.DefaultApplicationArguments;

import static org.assertj.core.api.Assertions.assertThat;

class ExpenseCliTests {

    private final ExpenseCatalog catalog = new ExpenseCatalog();
    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();
    private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();

    @Test
    void automaticallyApprovesAnEnteredAmountAtTheLimit() throws IOException {
        assertThat(run("100\n")).isZero();
        assertThat(stdout.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "Enter the expense amount in whole EGP:", "AUTO_APPROVED");
    }

    @ParameterizedTest
    @CsvSource({"101, approve, APPROVED", "350, reject, REJECTED"})
    void reviewsAnEnteredAmountAndUsesTheStatedDecision(int amount, String decision, String outcome)
            throws IOException {
        assertThat(run(amount + "\n" + decision + "\n")).isZero();
        assertThat(stdout.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "Enter the expense amount in whole EGP:", "APPROVAL_REQUIRED",
                "Approve expense EXP-ENTERED for %d EGP? (approve/reject)".formatted(amount), outcome);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0", "-5", "5.5", "abc", "2147483648"})
    void rejectsAnInvalidEnteredAmount(String entered) throws IOException {
        assertThat(run(entered + "\n")).isEqualTo(2);
        assertThat(stdout.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "Enter the expense amount in whole EGP:");
        assertThat(stderr.toString(StandardCharsets.UTF_8)).contains("Invalid amount");
    }

    @Test
    void handlesEndOfInputBeforeAnAmountIsEntered() throws IOException {
        assertThat(run("")).isEqualTo(2);
        assertThat(stderr.toString(StandardCharsets.UTF_8)).contains("No expense amount received");
    }

    @Test
    void rejectsUnknownExpenseBeforeRunningTheAgent() throws IOException {
        assertThat(run("", "--expense=EXP-UNKNOWN")).isEqualTo(2);
        assertThat(stdout.size()).isZero();
        assertThat(stderr.toString(StandardCharsets.UTF_8)).contains("Unknown expense ID: EXP-UNKNOWN");
        assertThat(catalog.lookupCalls()).isZero();
    }

    @Test
    void readsInteractiveApproval() throws IOException {
        assertThat(run("approve\n", "--expense=EXP-HIGH")).isZero();
        assertThat(stdout.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "APPROVAL_REQUIRED", "Approve expense EXP-HIGH for 150 EGP? (approve/reject)", "APPROVED");
    }

    @Test
    void ignoresDecisionFlagOnAutomaticPath() throws IOException {
        assertThat(run("", "--expense=EXP-LOW", "--decision=reject")).isZero();
        assertThat(stdout.toString(StandardCharsets.UTF_8).lines()).containsExactly("AUTO_APPROVED");
    }

    @Test
    void invalidDecisionLeavesExpenseUnapproved() throws IOException {
        assertThat(run("", "--expense=EXP-HIGH", "--decision=maybe")).isEqualTo(2);
        assertThat(stdout.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "APPROVAL_REQUIRED", "Approve expense EXP-HIGH for 150 EGP? (approve/reject)");
        assertThat(stderr.toString(StandardCharsets.UTF_8)).contains("Invalid decision");
    }

    @Test
    void endOfInputLeavesExpenseUnapproved() throws IOException {
        assertThat(run("", "--expense=EXP-HIGH")).isEqualTo(2);
        assertThat(stdout.toString(StandardCharsets.UTF_8).lines()).containsExactly(
                "APPROVAL_REQUIRED", "Approve expense EXP-HIGH for 150 EGP? (approve/reject)");
        assertThat(stderr.toString(StandardCharsets.UTF_8)).contains("No approval decision received");
    }

    private int run(String input, String... args) throws IOException {
        var cli = new ExpenseCli(catalog);
        return cli.run(new DefaultApplicationArguments(args), new BufferedReader(new StringReader(input)),
                new PrintStream(stdout, true, StandardCharsets.UTF_8),
                new PrintStream(stderr, true, StandardCharsets.UTF_8));
    }
}

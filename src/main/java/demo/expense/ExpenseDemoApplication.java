package demo.expense;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import org.springframework.boot.Banner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ExpenseDemoApplication {

    public static void main(String[] args) throws IOException {
        DefaultApplicationArguments arguments;
        try {
            arguments = new DefaultApplicationArguments(args);
        }
        catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        }

        var app = new SpringApplication(ExpenseDemoApplication.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.setBannerMode(Banner.Mode.OFF);
        app.setLogStartupInfo(false);

        int exitCode;
        try (var context = app.run()) {
            var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            exitCode = context.getBean(ExpenseCli.class).run(arguments, input, System.out, System.err);
        }
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }
}

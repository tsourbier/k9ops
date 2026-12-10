package io.k9ops;

import io.k9ops.cli.CliExitException;
import io.k9ops.cli.K9OpsCli;
import java.util.Arrays;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Single entry point for both the web application and the one-off CLI.
 *
 * <p>Running {@code java -jar k9ops.jar} starts the web application. Running
 * {@code java -jar k9ops.jar cli <command>} starts the CLI profile with no web
 * server, which is how the installer and recovery commands execute.
 */
@SpringBootApplication
public class K9OpsApplication {

    public static void main(String[] args) {
        if (args.length > 0 && "cli".equals(args[0])) {
            System.exit(runCli(Arrays.copyOfRange(args, 1, args.length)));
        }
        SpringApplication.run(K9OpsApplication.class, args);
    }

    static int runCli(String[] args) {
        try (ConfigurableApplicationContext context =
                new SpringApplicationBuilder(K9OpsApplication.class)
                        .profiles("cli")
                        .web(WebApplicationType.NONE)
                        .run()) {
            return context.getBean(K9OpsCli.class).execute(args);
        } catch (CliExitException e) {
            if (e.getMessage() != null && !e.getMessage().isBlank()) {
                System.err.println(e.getMessage());
            }
            return e.exitCode();
        } catch (Exception e) {
            System.err.println("K9Ops CLI failed: " + e.getMessage());
            return 1;
        }
    }
}

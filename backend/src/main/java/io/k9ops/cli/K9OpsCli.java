package io.k9ops.cli;

import java.io.PrintStream;
import org.springframework.stereotype.Component;

/** Dispatches CLI subcommands and maps results to deterministic exit codes. */
@Component
public class K9OpsCli {

    private final InstallCommand installCommand;
    private final StatusCommand statusCommand;
    private final AdminRecoveryCommand adminRecoveryCommand;

    public K9OpsCli(InstallCommand installCommand, StatusCommand statusCommand,
            AdminRecoveryCommand adminRecoveryCommand) {
        this.installCommand = installCommand;
        this.statusCommand = statusCommand;
        this.adminRecoveryCommand = adminRecoveryCommand;
    }

    public int execute(String[] args) {
        try {
            if (args.length == 0 || "--help".equals(args[0]) || "-h".equals(args[0])) {
                usage(System.out);
                return 0;
            }
            if ("--version".equals(args[0])) {
                System.out.println("K9Ops 0.1.0");
                return 0;
            }
            return switch (args[0]) {
                case "install" -> installCommand.run(args);
                case "status" -> statusCommand.run(args);
                case "admin" -> adminRecoveryCommand.run(args);
                default -> {
                    System.err.println("Unknown command: " + args[0]);
                    usage(System.err);
                    yield 3;
                }
            };
        } catch (CliExitException e) {
            if (e.getMessage() != null && !e.getMessage().isBlank()) {
                System.err.println(e.getMessage());
            }
            return e.exitCode();
        }
    }

    private void usage(PrintStream out) {
        out.println("Usage: k9ops <command> [options]");
        out.println();
        out.println("Commands:");
        out.println("  install                              Create the first administrator");
        out.println("  status                               Report installation state (optional helper)");
        out.println("  admin reset-mfa --email <email>       Reset TOTP enrollment");
        out.println("  admin reset-password --email <email>  Issue a one-time temporary password");
        out.println("  admin unlock --email <email>          Clear sign-in throttling");
    }
}

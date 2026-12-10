package io.k9ops.cli;

import io.k9ops.application.install.InstallationResult;
import io.k9ops.application.install.InstallationService;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.io.Console;
import java.util.Arrays;
import org.springframework.stereotype.Component;

/** k9ops install: create the first administrator and complete the installation. */
@Component
public class InstallCommand {

    private final InstallationService installationService;
    private final CliConfiguration configuration;
    private final Terminal terminal;

    public InstallCommand(InstallationService installationService, CliConfiguration configuration,
            Terminal terminal) {
        this.installationService = installationService;
        this.configuration = configuration;
        this.terminal = terminal;
    }

    public int run(String[] args) {
        rejectPasswordArguments(args);
        configuration.validate();
        if (installationService.refuseIfInstalled()) {
            System.err.println("K9Ops is already installed; nothing was changed.");
            return 2;
        }
        Console console = terminal.requireConsole();
        String email = terminal.prompt(console, "Administrator email: ");
        String displayName = terminal.prompt(console, "Administrator display name: ");
        char[] password = terminal.promptPassword(console, "Administrator password: ");
        char[] confirmation = terminal.promptPassword(console, "Confirm password: ");
        try {
            if (!Arrays.equals(password, confirmation)) {
                throw new CliExitException(3, "Passwords do not match; nothing was changed.");
            }
            InstallationResult result = installationService.install(email, displayName, new String(password));
            System.out.println("K9Ops installation completed.");
            System.out.println("Administrator: " + result.administratorEmail());
            System.out.println("The web interface is ready. Sign in with the password you entered.");
            return 0;
        } catch (DomainException e) {
            if (ErrorCodes.INSTALL_ALREADY_COMPLETE.equals(e.code())) {
                System.err.println("K9Ops is already installed; nothing was changed.");
                return 2;
            }
            if (ErrorCodes.VALIDATION_FAILED.equals(e.code()) || ErrorCodes.POLICY_INVALID.equals(e.code())) {
                System.err.println("Invalid input: " + e.getMessage());
                return 3;
            }
            if (ErrorCodes.SECRETS_UNAVAILABLE.equals(e.code())) {
                System.err.println("Dependency unavailable: " + e.getMessage());
                return 4;
            }
            System.err.println("Installation failed: " + e.getMessage());
            return 1;
        } catch (CliExitException e) {
            throw e;
        } catch (Exception e) {
            System.err.println("Installation failed and was rolled back.");
            return 4;
        } finally {
            Terminal.clear(password);
            Terminal.clear(confirmation);
        }
    }

    private void rejectPasswordArguments(String[] args) {
        for (String arg : args) {
            if (arg.toLowerCase().startsWith("--password") || arg.toLowerCase().startsWith("--admin-password")) {
                throw new CliExitException(3, "Passwords must be entered at the interactive prompt, not as arguments.");
            }
        }
    }
}

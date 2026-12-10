package io.k9ops.cli;

import io.k9ops.application.port.UserRepository;
import io.k9ops.application.user.RecoveryService;
import io.k9ops.domain.identity.EmailAddress;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.shared.DomainException;
import java.io.Console;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Host-level, audited break-glass recovery commands. */
@Component
public class AdminRecoveryCommand {

    private final UserRepository userRepository;
    private final RecoveryService recoveryService;
    private final CliConfiguration configuration;
    private final Terminal terminal;

    public AdminRecoveryCommand(UserRepository userRepository, RecoveryService recoveryService,
            CliConfiguration configuration, Terminal terminal) {
        this.userRepository = userRepository;
        this.recoveryService = recoveryService;
        this.configuration = configuration;
        this.terminal = terminal;
    }

    public int run(String[] args) {
        if (args.length < 2) {
            throw new CliExitException(3, usage());
        }
        String subcommand = args[1];
        if (!subcommand.equals("reset-mfa") && !subcommand.equals("reset-password")
                && !subcommand.equals("unlock")) {
            throw new CliExitException(3, usage());
        }
        String email = option(args, "--email");
        if (email == null || email.isBlank()) {
            throw new CliExitException(3, "The --email option is required. " + usage());
        }
        configuration.validate();
        Console console = terminal.requireConsole();
        EmailAddress address;
        try {
            address = EmailAddress.of(email);
        } catch (DomainException e) {
            throw new CliExitException(3, "Invalid email address.");
        }
        User user = userRepository.findByEmail(address.value())
                .orElseThrow(() -> new CliExitException(6, "No user found for that email."));
        terminal.requireConfirmation(console, address.value());
        return switch (subcommand) {
            case "reset-mfa" -> resetMfa(user.id());
            case "reset-password" -> resetPassword(user.id());
            case "unlock" -> unlock(address.value());
            default -> throw new CliExitException(3, usage());
        };
    }

    private int resetMfa(UUID userId) {
        try {
            recoveryService.resetMfa(userId);
        } catch (DomainException e) {
            throw new CliExitException(4, "MFA reset failed: " + e.getMessage());
        }
        System.out.println("MFA was reset for the target account. Existing sessions were revoked.");
        return 0;
    }

    private int resetPassword(UUID userId) {
        String temporary;
        try {
            temporary = recoveryService.resetPassword(userId);
        } catch (DomainException e) {
            throw new CliExitException(1, "Password reset failed and was rolled back.");
        }
        System.out.println("Temporary password (shown once): " + temporary);
        System.out.println("The user must change it at the next sign-in.");
        return 0;
    }

    private int unlock(String email) {
        recoveryService.unlock(email);
        System.out.println("Sign-in throttling was cleared for the target account.");
        return 0;
    }

    private String option(String[] args, String name) {
        for (int i = 0; i < args.length; i++) {
            if (name.equals(args[i]) && i + 1 < args.length) {
                return args[i + 1];
            }
            if (args[i].startsWith(name + "=")) {
                return args[i].substring(name.length() + 1);
            }
        }
        return null;
    }

    private String usage() {
        return "Usage: k9ops admin <reset-mfa|reset-password|unlock> --email <email>";
    }
}

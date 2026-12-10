package io.k9ops.cli;

import java.io.Console;
import java.util.Arrays;
import org.springframework.stereotype.Component;

/** Interactive terminal access. Passwords never come from arguments, pipes or environment variables. */
@Component
public class Terminal {

    public Console requireConsole() {
        Console console = System.console();
        if (console == null) {
            throw new CliExitException(5, "Interactive terminal required: run the CLI in a TTY.");
        }
        return console;
    }

    public String prompt(Console console, String label) {
        String value = console.readLine(label);
        return value == null ? "" : value.trim();
    }

    public char[] promptPassword(Console console, String label) {
        char[] value = console.readPassword(label);
        if (value == null) {
            throw new CliExitException(5, "Interactive terminal required: run the CLI in a TTY.");
        }
        return value;
    }

    public void requireConfirmation(Console console, String expected) {
        String entered = prompt(console, "Type \"" + expected + "\" to confirm: ");
        if (!expected.equals(entered)) {
            throw new CliExitException(3, "Confirmation did not match; nothing was changed.");
        }
    }

    public static void clear(char[] value) {
        if (value != null) {
            Arrays.fill(value, '\0');
        }
    }
}

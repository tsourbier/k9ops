#!/usr/bin/env python3
"""Run an interactive command behind a pseudo-terminal and answer its prompts.

The K9Ops installer deliberately reads from a real console and uses
Console.readPassword, which flushes anything that was queued before the prompt
appeared. Answers therefore have to be written only after the matching prompt
has been printed, which is what this driver does.

Usage:
    pty-driver.py <answers.json> [--timeout SECONDS] -- <command> [args...]

The answers file is a JSON list of {"prompt": str, "answer": str} objects, in
the order the prompts appear. Keeping answers in a file instead of argv stops
passwords from showing up in the process list.
"""

import json
import os
import pty
import select
import subprocess
import sys
import time


def fail(message):
    print(message, file=sys.stderr)
    sys.exit(1)


def parse_arguments(argv):
    """Split `answers [--timeout=S] -- command...` without argparse.

    argparse's REMAINDER swallows options that follow the first positional, so
    it cannot express this shape.
    """
    if "--" not in argv:
        fail("expected: pty-driver.py <answers.json> [--timeout=S] -- <command...>")
    split = argv.index("--")
    options, command = argv[:split], argv[split + 1:]
    timeout = 300.0
    answers_path = None
    for option in options:
        if option.startswith("--timeout="):
            timeout = float(option.split("=", 1)[1])
        elif answers_path is None:
            answers_path = option
        else:
            fail(f"unexpected argument: {option}")
    if answers_path is None:
        fail("the answers file is required")
    if not command:
        fail("no command to run")
    return answers_path, timeout, command


def main():
    answers_path, timeout, command = parse_arguments(sys.argv[1:])

    with open(answers_path, encoding="utf-8") as handle:
        answers = json.load(handle)

    pending = list(answers)
    master, slave = pty.openpty()
    process = subprocess.Popen(
        command,
        stdin=slave,
        stdout=slave,
        stderr=slave,
        start_new_session=True,
        close_fds=True,
    )
    os.close(slave)

    output = []
    tail = ""
    deadline = time.monotonic() + timeout
    try:
        while True:
            if time.monotonic() > deadline:
                process.kill()
                print("".join(output), file=sys.stderr)
                fail(f"timed out after {timeout:.0f}s")
            ready, _, _ = select.select([master], [], [], 1.0)
            if ready:
                try:
                    chunk = os.read(master, 4096)
                except OSError:
                    break
                if not chunk:
                    break
                text = chunk.decode("utf-8", "replace")
                output.append(text)
                sys.stdout.write(text)
                sys.stdout.flush()
                tail = (tail + text)[-1024:]
                if pending and pending[0]["prompt"] in tail:
                    os.write(master, (pending[0]["answer"] + "\n").encode())
                    pending.pop(0)
                    tail = ""
            elif process.poll() is not None:
                break
    finally:
        os.close(master)

    status = process.wait()
    if pending:
        print(f"prompt never appeared: {pending[0]['prompt']!r}", file=sys.stderr)
        sys.exit(1)
    sys.exit(status)


if __name__ == "__main__":
    main()

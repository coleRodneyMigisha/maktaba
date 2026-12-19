package maktaba;

import java.util.ArrayList;
import java.util.List;

/** The `maktaba` command line. */
public final class Main {
    private Main() {}

    public static final String VERSION = "1.0.0";

    static final String USAGE = """
            usage: maktaba <command> [options]

            commands:
              tokens TEXT                  show how text is turned into search terms
              --version""";

    /** A command line split into options and the remaining words. */
    static final class Args {
        private final List<String> raw;

        Args(List<String> raw) {
            this.raw = new ArrayList<>(raw);
        }

        /** True (and removed) if `name` is present. */
        boolean flag(String... names) {
            for (String n : names) {
                if (raw.remove(n)) {
                    return true;
                }
            }
            return false;
        }

        /** The number after `name` (removed), or `fallback` if absent. */
        int number(int fallback, String... names) {
            for (String n : names) {
                int i = raw.indexOf(n);
                if (i >= 0) {
                    if (i + 1 >= raw.size()) {
                        throw new UsageError(n + " needs a number");
                    }
                    String v = raw.remove(i + 1);
                    raw.remove(i);
                    try {
                        return Integer.parseInt(v);
                    } catch (NumberFormatException e) {
                        throw new UsageError(n + " needs a number, not \"" + v + "\"");
                    }
                }
            }
            return fallback;
        }

        /** What is left after the options were taken out. Anything starting with "-" is a mistake. */
        List<String> words() {
            for (String w : raw) {
                if (w.startsWith("-") && w.length() > 1) {
                    throw new UsageError("unknown option " + w);
                }
            }
            return raw;
        }
    }

    /** A mistake in the command line: main() prints it with the usage text. */
    static final class UsageError extends RuntimeException {
        // Exceptions can be serialized (written out as bytes); -Xlint asks every one to carry a version number.
        @java.io.Serial
        private static final long serialVersionUID = 1L;

        UsageError(String message) {
            super(message);
        }
    }

    public static void main(String[] argv) throws Exception {
        System.exit(run(List.of(argv)));
    }

    public static int run(List<String> argv) throws Exception {
        if (argv.isEmpty() || argv.getFirst().equals("-h") || argv.getFirst().equals("--help")) {
            System.out.println(USAGE);
            return argv.isEmpty() ? 2 : 0;
        }
        if (argv.getFirst().equals("--version")) {
            System.out.println("maktaba " + VERSION);
            return 0;
        }
        Args args = new Args(argv.subList(1, argv.size()));
        try {
            return switch (argv.getFirst()) {
                case "tokens" -> cmdTokens(args);
                default -> throw new UsageError("unknown command " + argv.getFirst());
            };
        } catch (UsageError e) {
            System.err.println("maktaba: " + e.getMessage() + "\n\n" + USAGE);
            return 2;
        }
    }

    static int cmdTokens(Args args) {
        System.out.println(String.join(" ", Text.tokens(String.join(" ", args.words()))));
        return 0;
    }
}

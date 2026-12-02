package nextup.view;

import java.io.PrintStream;
import java.util.Scanner;

import nextup.model.Ticket;

/**
 * Console implementation of OfficeHoursView. Reads typed lines and prints
 * text. Holds no line data and enforces no rules.
 */
public class ConsoleView implements OfficeHoursView {

    private final Scanner in;
    private final PrintStream out;

    /**
     * @param in  source of typed input
     * @param out destination for all printed text
     * @throws IllegalArgumentException if either argument is null
     */
    public ConsoleView(Scanner in, PrintStream out) {
        if (in == null || out == null) {
            throw new IllegalArgumentException("Scanner and PrintStream must not be null.");
        }
        this.in = in;
        this.out = out;
    }

    @Override
    public String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        return in.hasNextLine() ? in.nextLine() : null;
    }

    @Override
    public String readSecret(String prompt) {
        java.io.Console console = System.console();
        if (console != null) {
            char[] chars = console.readPassword("%s", prompt);
            if (chars == null) {
                return null;
            }
            String result = new String(chars);
            java.util.Arrays.fill(chars, ' ');
            return result;
        }
        return readLine(prompt); // IDE fallback: input is echoed
    }

    @Override
    public void showJoined(int position, boolean quick, String leaveCode) {
        out.println("You're #" + position + " in the " + lineName(quick) + ".");
        out.println("Your leave code is " + leaveCode
                + ". Keep it to yourself. You'll need it to leave the line.");
    }

    @Override
    public void showAlreadyInLine(int position, boolean quick) {
        out.println("You're already #" + position + " in the " + lineName(quick) + ".");
    }

    @Override
    public void showLine(Ticket[] quickLine, Ticket[] regularLine) {
        if (isEmpty(quickLine) && isEmpty(regularLine)) {
            out.println("No one is waiting.");
            return;
        }
        printSection("Quick questions:", quickLine);
        printSection("Regular questions:", regularLine);
    }

    /** One labeled, numbered list. Numbering restarts at 1 for each line. */
    private void printSection(String heading, Ticket[] tickets) {
        out.println(heading);
        if (isEmpty(tickets)) {
            out.println("(none)");
            return;
        }
        for (int i = 0; i < tickets.length; i++) {
            out.println((i + 1) + ". " + describe(tickets[i]));
        }
    }

    private static boolean isEmpty(Ticket[] tickets) {
        return tickets == null || tickets.length == 0;
    }

    @Override
    public void showNextUp(Ticket ticket) {
        out.println("Up next: " + describe(ticket) + tag(ticket));
    }

    @Override
    public void showCalled(Ticket ticket) {
        out.println("Next up: " + describe(ticket) + tag(ticket));
    }

    @Override
    public void showError(String message) {
        out.println(message);
    }

    @Override
    public void showInfo(String message) {
        out.println(message);
    }

    @Override
    public void showIntro() {
        out.println("Welcome to Next Up, the CS 2114 office hours line.");
        out.println();
        out.println("How it works:");
        out.println("- Type join to get in line. A quick question (a minute");
        out.println("  or two) goes in the quick line. Everything else goes");
        out.println("  in the regular line.");
        out.println("- The TA takes turns between the two lines, so neither");
        out.println("  one gets stuck waiting.");
        out.println("- When you join, you get a 4-digit leave code. You need");
        out.println("  it, with your name, to leave the line.");
        out.println("- TAs: type ta and enter your PIN to call students.");
        out.println();
    }

    @Override
    public void showHelp(boolean taMode) {
        out.println("Commands:");
        out.println("  join     Get in line (asks if it's a quick question)");
        out.println("  line     See who is waiting");
        out.println("  leave    Give up your spot (asks for your name and leave code)");
        out.println("  ta       Enter TA mode (PIN required)");
        out.println("  help     Show this list");
        out.println("  quit     End the session");
        if (taMode) {
            out.println("TA commands:");
            out.println("  peek     See who is next without removing them");
            out.println("  next     Call the next student");
            out.println("  leave    Asks for a name and removes that student");
            out.println("  move     Moves a quick question to the back of the regular line");
            out.println("  student  Return to student mode");
        }
    }

    private static String describe(Ticket t) {
        return t.getName() + " (" + t.getTopic() + ")";
    }

    /** Marks quick questions when the TA peeks or calls, so they know which line it came from. */
    private static String tag(Ticket t) {
        return t.isQuick() ? " [quick question]" : "";
    }

    private static String lineName(boolean quick) {
        return quick ? "quick line" : "regular line";
    }
}

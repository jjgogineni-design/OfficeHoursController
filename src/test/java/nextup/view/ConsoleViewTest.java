package nextup.view;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Scanner;
import nextup.model.OfficeHours;
import nextup.model.Ticket;
import org.junit.jupiter.api.Test;

class ConsoleViewTest {

    private ByteArrayOutputStream bytes;

    private ConsoleView viewWith(String input) {
        bytes = new ByteArrayOutputStream();
        return new ConsoleView(new Scanner(input), new PrintStream(bytes));
    }

    private String printed() {
        return bytes.toString().replace("\r\n", "\n");
    }

    /** Tickets can only be made by the model, so build them through OfficeHours. */
    private Ticket[] tickets() {
        OfficeHours oh = new OfficeHours("1", Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        oh.join("Ann", "recursion question");
        oh.join("Ben", "linked lists");
        return oh.getRegularLine();
    }

    @Test
    void readLinePrintsPromptAndReturnsLine() {
        ConsoleView v = viewWith("hello\n");
        assertEquals("hello", v.readLine("> "));
        assertEquals("> ", printed());
    }

    @Test
    void readLineReturnsNullAtEndOfInput() {
        ConsoleView v = viewWith("");
        assertNull(v.readLine("> "));
    }

    @Test
    void readSecretFallsBackToReadLineWithoutConsole() {
        ConsoleView v = viewWith("2114\n");
        if (System.console() == null) {
            assertEquals("2114", v.readSecret("PIN: "));
        }
    }

    @Test
    void positionMessages() {
        ConsoleView v = viewWith("");
        v.showJoined(4, false, "0042");
        v.showJoined(2, true, "1234");
        v.showAlreadyInLine(3, false);
        v.showAlreadyInLine(1, true);
        assertEquals("You're #4 in the regular line.\n"
                + "Your leave code is 0042. Keep it to yourself. You'll need it to leave the line.\n"
                + "You're #2 in the quick line.\n"
                + "Your leave code is 1234. Keep it to yourself. You'll need it to leave the line.\n"
                + "You're already #3 in the regular line.\n"
                + "You're already #1 in the quick line.\n", printed());
    }

    @Test
    void showLineNumbersEntriesOrSaysEmpty() {
        ConsoleView v = viewWith("");
        v.showLine(new Ticket[0], new Ticket[0]);
        v.showLine(new Ticket[0], tickets());
        assertEquals("No one is waiting.\n"
                + "Quick questions:\n(none)\n"
                + "Regular questions:\n1. Ann (recursion question)\n2. Ben (linked lists)\n",
                printed());
    }

    @Test
    void showLineNumbersEachLineFromOneAndTagsCalledQuickQuestions() {
        OfficeHours oh = new OfficeHours("1", Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        oh.join("Ann", "a", false);
        oh.join("Ben", "b", true);
        oh.join("Cy", "c", true);
        ConsoleView v = viewWith("");
        v.showLine(oh.getQuickLine(), oh.getRegularLine());
        v.showCalled(oh.getQuickLine()[0]);
        assertEquals("Quick questions:\n1. Ben (b)\n2. Cy (c)\n"
                + "Regular questions:\n1. Ann (a)\n"
                + "Next up: Ben (b) [quick question]\n", printed());
    }

    @Test
    void showNextUpAndCalled() {
        ConsoleView v = viewWith("");
        Ticket t = tickets()[0];
        v.showNextUp(t);
        v.showCalled(t);
        assertEquals("Up next: Ann (recursion question)\nNext up: Ann (recursion question)\n",
                printed());
    }

    @Test
    void introExplainsTheLinesAndTheLeaveCode() {
        ConsoleView v = viewWith("");
        v.showIntro();
        String text = printed();
        assertTrue(text.startsWith("Welcome to Next Up, the CS 2114 office hours line.\n\nHow it works:\n"));
        assertTrue(text.contains("quick line"));
        assertTrue(text.contains("regular line"));
        assertTrue(text.contains("takes turns"));
        assertTrue(text.contains("4-digit leave code"));
        assertTrue(text.contains("- TAs: type ta and enter your PIN to call students.\n\n"));
    }

    @Test
    void helpShowsTaCommandsOnlyInTaMode() {
        ConsoleView v = viewWith("");
        v.showHelp(false);
        assertFalse(printed().contains("next"));
        v.showHelp(true);
        assertTrue(printed().contains("peek"));
        assertTrue(printed().contains("student"));
    }

    @Test
    void helpListsLeaveForStudentsAndTheTaVersionOnlyInTaMode() {
        ConsoleView v = viewWith("");
        v.showHelp(false);
        assertTrue(printed().contains("leave    Give up your spot"));
        assertFalse(printed().contains("removes that student"));
        bytes.reset();
        v.showHelp(true);
        assertTrue(printed().contains("leave    Give up your spot"));
        assertTrue(printed().contains("leave    Asks for a name and removes that student"));
    }

    @Test
    void showLineAfterARemovalRenumbersFromWhatItIsGiven() {
        OfficeHours oh = new OfficeHours("1", Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        oh.join("Ann", "a");
        oh.join("Ben", "b");
        oh.join("Cy", "c");
        oh.enterTaMode("1");
        oh.removeStudent("Ben");
        ConsoleView v = viewWith("");
        v.showLine(oh.getQuickLine(), oh.getRegularLine());
        assertEquals("Quick questions:\n(none)\nRegular questions:\n1. Ann (a)\n2. Cy (c)\n",
                printed());
    }

    @Test
    void constructorRejectsNulls() {
        assertThrows(IllegalArgumentException.class, () -> new ConsoleView(null, System.out));
        assertThrows(IllegalArgumentException.class, () -> new ConsoleView(new Scanner(""), null));
    }
}

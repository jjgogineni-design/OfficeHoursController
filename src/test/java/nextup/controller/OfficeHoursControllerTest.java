package nextup.controller;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Scanner;
import nextup.model.CountingRandom;
import nextup.model.OfficeHours;
import nextup.view.ConsoleView;
import org.junit.jupiter.api.Test;

/** Drives the whole stack with a scripted keyboard. No model or view internals touched. */
class OfficeHoursControllerTest {

    private OfficeHours model;

    private String run(String script) {
        // CountingRandom: the 1st join gets leave code 1111, the 2nd 2222, ...
        model = new OfficeHours("2114", Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
                new CountingRandom());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ConsoleView view = new ConsoleView(new Scanner(script), new PrintStream(bytes));
        new OfficeHoursController(model, view).run();
        return bytes.toString().replace("\r\n", "\n");
    }

    @Test
    void mvpWalkthrough() {
        String out = run("join\nAnn\nrecursion question\nn\njoin\nBen\nlists\nn\nline\n"
                + "ta\n2114\npeek\nnext\nnext\nnext\nquit\n");
        assertTrue(out.contains("You're #1 in the regular line."));
        assertTrue(out.contains("You're #2 in the regular line."));
        assertTrue(out.contains("Your leave code is 1111."));
        assertTrue(out.contains("Your leave code is 2222."));
        assertTrue(out.contains("1. Ann (recursion question)"));
        assertTrue(out.contains("TA mode on."));
        assertTrue(out.contains("Up next: Ann (recursion question)"));
        assertTrue(out.contains("Next up: Ann (recursion question)"));
        assertTrue(out.contains("Next up: Ben (lists)"));
        assertTrue(out.contains("No one is waiting."));
        assertTrue(out.contains("Session ended."));
        assertTrue(model.isEmpty());
    }

    @Test
    void introPrintsBeforeFirstPrompt() {
        String out = run("quit\n");
        assertTrue(out.startsWith("Welcome to Next Up, the CS 2114 office hours line.\n\n"
                + "How it works:\n"));
        int commands = out.indexOf("Commands:");
        int firstPrompt = out.indexOf("> ");
        assertTrue(commands > 0 && commands < firstPrompt);
        assertTrue(out.contains("  quit     End the session\n> "));
        assertFalse(out.substring(0, firstPrompt).contains("TA commands:"));
    }

    @Test
    void studentCannotSkipAhead() {
        String out = run("join\nAnn\nx\nn\nnext\npeek\nquit\n");
        assertTrue(out.contains("Only the TA can call the next student."));
        assertTrue(out.contains("Only the TA can see who's next."));
        assertEquals(1, model.lineSize());
    }

    @Test
    void duplicateJoinShowsExistingPosition() {
        String out = run("join\nVishnu\nx\nn\njoin\nvishnu\ny\nn\nquit\n");
        assertTrue(out.contains("You're already #1 in the regular line."));
        assertEquals(1, model.lineSize());
    }

    @Test
    void badNameAndTopicReprompt() {
        String out = run("join\n   \nAnn123\nAnn\n\nreal topic\nn\nquit\n");
        assertTrue(out.contains("Name can't be blank."));
        assertTrue(out.contains("Names can only use letters, spaces, hyphens, and apostrophes."));
        assertTrue(out.contains("Topic can't be blank."));
        assertTrue(out.contains("You're #1 in the regular line."));
    }

    @Test
    void cancelBacksOutOfJoin() {
        String out = run("join\ncancel\nquit\n");
        assertTrue(out.contains("Join cancelled."));
        assertTrue(model.isEmpty());
    }

    @Test
    void tenThousandCharacterNameAndTopicAreRejected() {
        String big = "a".repeat(10_000);
        String out = run("join\n" + big + "\nAnn\n" + big + "\nreal topic\nn\nquit\n");
        assertTrue(out.contains("Name must be 30 characters or fewer."));
        assertTrue(out.contains("Topic must be 80 characters or fewer."));
        assertTrue(out.contains("You're #1 in the regular line."));
        assertEquals(1, model.lineSize());
    }

    @Test
    void capsAndSpacesAroundNextStillWork() {
        String out = run("join\nAnn\nx\nn\nta\n2114\n  NEXT \nquit\n");
        assertTrue(out.contains("Next up: Ann (x)"));
        assertTrue(model.isEmpty());
    }

    @Test
    void messyCommandsAndTypos() {
        String out = run("nxt\n\nHELP\n   QUIT  \n");
        assertEquals(2, out.split("Unknown command, type help.", -1).length - 1);
        assertEquals(2, out.split("Commands:", -1).length - 1); // startup list + HELP
        assertTrue(out.contains("Session ended."));
    }

    @Test
    void wrongPinStaysStudentAndPromptShowsTaTag() {
        String out = run("ta\n0000\nta\n2114\nstudent\nquit\n");
        assertTrue(out.contains("Incorrect PIN."));
        assertTrue(out.contains("[TA] > "));
        assertTrue(out.contains("Back to student mode."));
        assertFalse(model.isTaMode());
    }

    @Test
    void nextOnEmptyLineDoesNotCrash() {
        String out = run("ta\n2114\nnext\nquit\n");
        assertTrue(out.contains("No one is waiting."));
    }

    @Test
    void endOfInputIsQuit() {
        assertDoesNotThrow(() -> run("join\nAnn\n"));
        assertDoesNotThrow(() -> run(""));
    }

    // ---- leave (the Deliverable 4 change feature) ----

    @Test
    void studentInTheMiddleLeavesWithNameAndCode() {
        String out = run("join\nAnn\na\nn\njoin\nBen\nb\nn\njoin\nCy\nc\nn\n"
                + "leave\nBen\n2222\nline\nquit\n");
        assertTrue(out.contains("Your name (or cancel): "));
        assertTrue(out.contains("Leave code (or cancel): "));
        assertTrue(out.contains("Ben, you left the line."));
        assertTrue(out.contains("1. Ann (a)\n2. Cy (c)\n"));
        assertEquals(2, model.lineSize());
    }

    @Test
    void studentLeaveWithSomeoneElsesCodeKeepsEveryoneInLine() {
        String out = run("join\nAnn\na\nn\njoin\nBen\nb\nn\nleave\nBen\n1111\nline\nquit\n");
        assertTrue(out.contains("That name and leave code don't match anyone in line."));
        assertTrue(out.contains("1. Ann (a)\n2. Ben (b)\n"));
        assertEquals(2, model.lineSize());
    }

    @Test
    void studentLeaveRepromptsBadNamesThenAsksForTheCode() {
        String out = run("join\nAnn\na\nn\nleave\n   \nAnn123\n  ANN \n1111\nquit\n");
        assertTrue(out.contains("Name can't be blank."));
        assertTrue(out.contains("Names can only use letters, spaces, hyphens, and apostrophes."));
        assertTrue(out.contains("Ann, you left the line."));
        assertTrue(model.isEmpty());
    }

    @Test
    void studentLeaveWithBlankCodeShowsMessage() {
        String out = run("join\nAnn\na\nn\nleave\nAnn\n   \nquit\n");
        assertTrue(out.contains("Leave code can't be blank."));
        assertEquals(1, model.lineSize());
    }

    @Test
    void cancelAtEitherStudentLeavePromptKeepsYouInLine() {
        String out = run("join\nAnn\na\nn\nleave\ncancel\nleave\nAnn\ncancel\nquit\n");
        assertEquals(2, out.split("Leave cancelled\\.", -1).length - 1);
        assertFalse(out.contains("Join cancelled."));
        assertEquals(1, model.lineSize());
    }

    @Test
    void endOfInputDuringStudentLeaveIsHandled() {
        assertDoesNotThrow(() -> run("join\nAnn\na\nn\nleave\n"));
        assertDoesNotThrow(() -> run("join\nAnn\na\nn\nleave\nAnn\n"));
        assertEquals(1, model.lineSize());
    }

    @Test
    void unknownNameIsTurnedAwayBeforeTheCodePrompt() {
        String out = run("join\nvishnu\nqueue\nn\njoin\njohn\nsigma\nn\n"
                + "leave\nasdf\nline\nquit\n");
        assertTrue(out.contains("Your name (or cancel): That name doesn't match anyone in line.\n> "));
        assertFalse(out.contains("Leave code (or cancel): "));
        assertTrue(out.contains("1. vishnu (queue)\n2. john (sigma)\n"));
        assertEquals(2, model.lineSize());
    }

    @Test
    void studentLeaveWithNobodyInLineShowsNoMatch() {
        String out = run("leave\nAnn\nquit\n");
        assertTrue(out.contains("That name doesn't match anyone in line."));
        assertFalse(out.contains("Leave code (or cancel): "));
        assertTrue(out.contains("Session ended."));
    }

    @Test
    void studentLeaveAfterBeingCalledShowsNoMatch() {
        String out = run("join\nAnn\na\nn\nta\n2114\nnext\nstudent\nleave\nAnn\nquit\n");
        assertTrue(out.contains("Next up: Ann (a)"));
        assertTrue(out.contains("That name doesn't match anyone in line."));
        assertTrue(model.isEmpty());
    }

    @Test
    void taLeaveAsksForANameAndRemovesThatStudent() {
        String out = run("join\nAnn\na\nn\njoin\nBen\nb\nn\njoin\nCy\nc\nn\n"
                + "ta\n2114\nleave\nben\nline\nquit\n");
        assertTrue(out.contains("Name to remove (or cancel): "));
        assertTrue(out.contains("Removed Ben from the line."));
        assertTrue(out.contains("1. Ann (a)\n2. Cy (c)\n"));
        assertEquals(2, model.lineSize());
    }

    @Test
    void taLeaveForANameNotInLineShowsMessageAndKeepsRunning() {
        String out = run("join\nAnn\na\nn\nta\n2114\nleave\nZed\nline\nquit\n");
        assertTrue(out.contains("That student isn't in line."));
        assertTrue(out.contains("1. Ann (a)"));
        assertTrue(out.contains("Session ended."));
        assertEquals(1, model.lineSize());
    }

    @Test
    void taLeaveRepromptsOnBadNamesThenWorks() {
        String out = run("join\nAnn\na\nn\nta\n2114\nleave\n   \nAnn123\n"
                + "a".repeat(10_000) + "\n  ANN \nquit\n");
        assertTrue(out.contains("Name can't be blank."));
        assertTrue(out.contains("Names can only use letters, spaces, hyphens, and apostrophes."));
        assertTrue(out.contains("Name must be 30 characters or fewer."));
        assertTrue(out.contains("Removed Ann from the line."));
        assertTrue(model.isEmpty());
    }

    @Test
    void cancelAtTaLeavePromptShowsRemoveMessageNotJoinMessage() {
        String out = run("join\nAnn\na\nn\nta\n2114\nleave\ncancel\nquit\n");
        assertTrue(out.contains("Remove cancelled."));
        assertFalse(out.contains("Join cancelled."));
        assertEquals(1, model.lineSize());
    }

    @Test
    void endOfInputDuringTaLeaveIsHandled() {
        assertDoesNotThrow(() -> run("join\nAnn\na\nn\nta\n2114\nleave\n"));
        assertEquals(1, model.lineSize());
    }

    @Test
    void leaveAppearsInHelpInBothModes() {
        String out = run("help\nta\n2114\nhelp\nquit\n");
        assertTrue(out.contains("leave    Give up your spot"));
        assertTrue(out.contains("leave    Asks for a name and removes that student"));
    }

    @Test
    void taRemovesANoShowThenCallsTheRightStudent() {
        String out = run("join\nAnn\na\nn\njoin\nBen\nb\nn\nta\n2114\nleave\nAnn\nnext\nquit\n");
        assertTrue(out.contains("Removed Ann from the line."));
        assertTrue(out.contains("Next up: Ben (b)"));
        assertTrue(model.isEmpty());
    }

    // ---- quick-question line (stretch goal) ----

    @Test
    void joinAsksQuickQuestionAndPutsYouInThatLine() {
        String out = run("join\nAnn\nlong bug\nn\njoin\nBen\ntypo\ny\nline\nquit\n");
        assertTrue(out.contains("Quick question? (y/n, or cancel): "));
        assertTrue(out.contains("You're #1 in the regular line."));
        assertTrue(out.contains("You're #1 in the quick line."));
        assertTrue(out.contains("Quick questions:\n1. Ben (typo)\nRegular questions:\n1. Ann (long bug)\n"));
        assertEquals(1, model.quickLineSize());
        assertEquals(1, model.regularLineSize());
    }

    @Test
    void quickPromptAcceptsYesNoInAnyCaseAndRepromptsOnAnythingElse() {
        String out = run("join\nAnn\na\nmaybe\n\n  YES \njoin\nBen\nb\nNo\nquit\n");
        assertEquals(2, out.split("Please type y or n\\.", -1).length - 1);
        assertTrue(model.isInQuickLine("Ann"));
        assertFalse(model.isInQuickLine("Ben"));
        assertEquals(2, model.lineSize());
    }

    @Test
    void cancelOrEndOfInputAtQuickPromptJoinsNobody() {
        String out = run("join\nAnn\na\ncancel\nline\nquit\n");
        assertTrue(out.contains("Join cancelled."));
        assertTrue(out.contains("No one is waiting."));
        assertDoesNotThrow(() -> run("join\nAnn\na\n"));
        assertTrue(model.isEmpty());
    }

    @Test
    void duplicateAcrossLinesNamesTheLineYouAreIn() {
        String out = run("join\nAnn\na\ny\njoin\nann\nb\nn\nquit\n");
        assertTrue(out.contains("You're already #1 in the quick line."));
        assertEquals(1, model.lineSize());
    }

    @Test
    void nextAlternatesBetweenLinesAndTagsQuickQuestions() {
        String out = run("join\nAnn\na\nn\njoin\nBen\nb\nn\njoin\nQuinn\nq\ny\n"
                + "join\nQuin\nr\ny\nta\n2114\npeek\nnext\nnext\nnext\nnext\nnext\nquit\n");
        int quinn = out.indexOf("Next up: Quinn (q) [quick question]");
        int ann = out.indexOf("Next up: Ann (a)\n");
        int quin = out.indexOf("Next up: Quin (r) [quick question]");
        int ben = out.indexOf("Next up: Ben (b)\n");
        assertTrue(out.contains("Up next: Quinn (q) [quick question]"));
        assertTrue(quinn >= 0 && quinn < ann && ann < quin && quin < ben);
        assertTrue(out.contains("No one is waiting."));
        assertTrue(model.isEmpty());
    }

    @Test
    void studentInTheQuickLineCanLeaveWithTheirCode() {
        String out = run("join\nAnn\na\nn\njoin\nBen\nb\ny\nleave\nBen\n2222\nline\nquit\n");
        assertTrue(out.contains("Ben, you left the line."));
        assertTrue(out.contains("Quick questions:\n(none)\nRegular questions:\n1. Ann (a)\n"));
    }

    @Test
    void taMovesALongQuickQuestionToTheBackOfTheRegularLine() {
        String out = run("join\nAnn\na\nn\njoin\nBen\nb\ny\nta\n2114\n"
                + "move\n  ben \nline\nnext\nquit\n");
        assertTrue(out.contains("Name to move (or cancel): "));
        assertTrue(out.contains("Moved Ben to the regular line, now #2."));
        assertTrue(out.contains("Quick questions:\n(none)\nRegular questions:\n1. Ann (a)\n2. Ben (b)\n"));
        assertTrue(out.contains("Next up: Ann (a)\n"));
        assertEquals(1, model.lineSize());
    }

    @Test
    void moveErrorsAreShownAndNothingChanges() {
        String out = run("join\nAnn\na\nn\nta\n2114\nmove\nAnn\nmove\nZed\n"
                + "move\nAnn123\ncancel\nquit\n");
        assertTrue(out.contains("That student is already in the regular line."));
        assertTrue(out.contains("That student isn't in line."));
        assertTrue(out.contains("Names can only use letters, spaces, hyphens, and apostrophes."));
        assertTrue(out.contains("Move cancelled."));
        assertEquals(1, model.regularLineSize());
    }

    @Test
    void studentCannotMoveAndIsNotAskedForAName() {
        String out = run("join\nBen\nb\ny\nmove\nquit\n");
        assertTrue(out.contains("Only the TA can move a student."));
        assertFalse(out.contains("Name to move"));
        assertTrue(model.isInQuickLine("Ben"));
    }

    @Test
    void moveIsInHelpOnlyInTaMode() {
        String student = run("help\nquit\n");
        assertFalse(student.contains("move     "));
        String ta = run("ta\n2114\nhelp\nquit\n");
        assertTrue(ta.contains("move     Moves a quick question to the back of the regular line"));
    }

    @Test
    void constructorRejectsNulls() {
        assertThrows(IllegalArgumentException.class, () -> new OfficeHoursController(null, null));
    }
}

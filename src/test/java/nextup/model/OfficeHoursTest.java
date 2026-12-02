package nextup.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OfficeHoursTest {

    private static final Instant T0 = Instant.parse("2026-11-09T12:00:00Z");
    private OfficeHours oh;

    @BeforeEach
    void setUp() {
        oh = new OfficeHours("2114", Clock.fixed(T0, ZoneOffset.UTC), new CountingRandom());
    }

    private void taOn() {
        assertTrue(oh.enterTaMode("2114"));
    }

    @Test
    void constructorStartsEmptyInStudentMode() {
        assertTrue(oh.isEmpty());
        assertFalse(oh.isTaMode());
    }

    @Test
    void constructorRejectsBadArguments() {
        Clock c = Clock.fixed(T0, ZoneOffset.UTC);
        assertThrows(IllegalArgumentException.class, () -> new OfficeHours("", c));
        assertThrows(IllegalArgumentException.class, () -> new OfficeHours(null, c));
        assertThrows(IllegalArgumentException.class, () -> new OfficeHours("2114", null));
        assertThrows(IllegalArgumentException.class, () -> new OfficeHours("2114", c, null));
    }

    @Test
    void cleanNameTrimsAndCollapses() {
        assertEquals("Ann Lee", OfficeHours.cleanName("  Ann   Lee "));
        assertEquals("Mary-Jane O'Neil", OfficeHours.cleanName("Mary-Jane O'Neil"));
    }

    @Test
    void cleanNameRejectsBlankLongAndBadCharacters() {
        assertEquals("Name can't be blank.",
                assertThrows(IllegalArgumentException.class, () -> OfficeHours.cleanName("   ")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> OfficeHours.cleanName(null));
        assertEquals("Name must be 30 characters or fewer.",
                assertThrows(IllegalArgumentException.class,
                        () -> OfficeHours.cleanName("a".repeat(31))).getMessage());
        assertEquals("a".repeat(30), OfficeHours.cleanName("a".repeat(30)));
        assertThrows(IllegalArgumentException.class, () -> OfficeHours.cleanName("Ann\u001B[2J"));
        assertThrows(IllegalArgumentException.class, () -> OfficeHours.cleanName("Ann123"));
    }

    @Test
    void cleanTopicTrimsAndAllowsPunctuation() {
        assertEquals("autograder down?", OfficeHours.cleanTopic(" autograder down? "));
        assertEquals("line1 line2", OfficeHours.cleanTopic("line1\nline2"));
    }

    @Test
    void cleanTopicRejectsBlankAndLong() {
        assertEquals("Topic can't be blank.",
                assertThrows(IllegalArgumentException.class, () -> OfficeHours.cleanTopic(" ")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> OfficeHours.cleanTopic(null));
        assertEquals("Topic must be 80 characters or fewer.",
                assertThrows(IllegalArgumentException.class,
                        () -> OfficeHours.cleanTopic("x".repeat(81))).getMessage());
    }

    @Test
    void joinReturnsPositionsAndStampsTime() {
        assertEquals(1, oh.join("Ann", "recursion").getPosition());
        assertEquals(2, oh.join("Ben", "linked lists").getPosition());
        assertEquals(T0, oh.getRegularLine()[1].getJoinedAt());
    }

    @Test
    void joinHandsOutALeaveCode() {
        JoinReceipt ann = oh.join("Ann", "x");
        assertEquals(1, ann.getPosition());
        assertEquals("1111", ann.getLeaveCode());
        assertEquals("2222", oh.join("Ben", "y").getLeaveCode());
    }

    @Test
    void realConstructorMakesFourDigitCodes() {
        OfficeHours real = new OfficeHours("2114", Clock.fixed(T0, ZoneOffset.UTC));
        for (int i = 0; i < 20; i++) {
            assertTrue(real.join(nameFor(i), "x").getLeaveCode().matches("\\d{4}"));
        }
    }

    @Test
    void joinRejectsDuplicateWithExistingPosition() {
        oh.join("Ann", "x");
        AlreadyInLineException e =
                assertThrows(AlreadyInLineException.class, () -> oh.join("ann ", "y"));
        assertEquals(1, e.getPosition());
        assertEquals(1, oh.lineSize());
    }

    @Test
    void joinRejectsInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> oh.join("", "x"));
        assertThrows(IllegalArgumentException.class, () -> oh.join("Ann", " "));
        assertEquals(0, oh.lineSize());
    }

    private String nameFor(int i) {
        return "S" + (char) ('a' + i / 26) + (char) ('a' + i % 26);
    }

    @Test
    void fullLineRejectsNewStudentButTellsExistingTheirSpot() {
        for (int i = 0; i < OfficeHours.MAX_LINE; i++) {
            oh.join(nameFor(i), "x");
        }
        assertEquals("Line is full.",
                assertThrows(IllegalStateException.class, () -> oh.join("Zed", "x")).getMessage());
        AlreadyInLineException e =
                assertThrows(AlreadyInLineException.class, () -> oh.join(nameFor(2), "x"));
        assertEquals(3, e.getPosition());
        assertEquals(OfficeHours.MAX_LINE, oh.lineSize());
    }

    @Test
    void peekNextReturnsHeadWithoutRemoving() {
        oh.join("Ann", "x");
        oh.join("Ben", "y");
        taOn();
        assertEquals("Ann", oh.peekNext().getName());
        assertEquals(2, oh.lineSize());
    }

    @Test
    void peekNextStudentModeAndEmptyThrow() {
        oh.join("Ann", "x");
        assertThrows(IllegalStateException.class, () -> oh.peekNext());
        assertEquals(1, oh.lineSize());
        oh.enterTaMode("2114");
        oh.callNext();
        assertEquals("No one is waiting.",
                assertThrows(EmptyQueueException.class, () -> oh.peekNext()).getMessage());
    }

    @Test
    void callNextRemovesHeadAndEveryoneMovesUp() {
        oh.join("Ann", "x");
        oh.join("Ben", "y");
        taOn();
        assertEquals("Ann", oh.callNext().getName());
        assertEquals(1, oh.getPosition("Ben"));
    }

    @Test
    void callNextEmptyAndStudentModeThrow() {
        taOn();
        assertEquals("No one is waiting.",
                assertThrows(EmptyQueueException.class, () -> oh.callNext()).getMessage());
        oh.exitTaMode();
        oh.join("Ann", "x");
        assertThrows(IllegalStateException.class, () -> oh.callNext());
        assertEquals(1, oh.lineSize());
    }

    @Test
    void getLineIsOrderedAndIsACopy() {
        oh.join("Ann", "x");
        oh.join("Ben", "y");
        oh.join("Cy", "z");
        Ticket[] arr = oh.getRegularLine();
        assertEquals("Ann", arr[0].getName());
        assertEquals("Cy", arr[2].getName());
        arr[0] = null;
        assertEquals("Ann", oh.getRegularLine()[0].getName());
        assertEquals(3, oh.lineSize());
    }

    @Test
    void getLineOnEmptyIsLengthZero() {
        assertEquals(0, oh.getRegularLine().length);
    }

    @Test
    void getPositionIgnoresCaseAndSpacing() {
        oh.join("Ann", "x");
        oh.join("Ben", "y");
        assertEquals(2, oh.getPosition("BEN"));
        assertEquals(2, oh.getPosition("  ben "));
        assertEquals(-1, oh.getPosition(null));
        assertEquals(-1, oh.getPosition("  "));
        assertEquals(-1, oh.getPosition("Zed"));
    }

    @Test
    void lineSizeAndIsEmpty() {
        oh.join("Ann", "x");
        assertEquals(1, oh.lineSize());
        assertThrows(AlreadyInLineException.class, () -> oh.join("Ann", "x"));
        assertEquals(1, oh.lineSize());
        assertFalse(oh.isEmpty());
        taOn();
        oh.callNext();
        assertTrue(oh.isEmpty());
    }

    @Test
    void enterTaModeChecksPin() {
        assertFalse(oh.enterTaMode("0000"));
        assertFalse(oh.enterTaMode(null));
        assertFalse(oh.isTaMode());
        assertTrue(oh.enterTaMode("2114"));
        assertTrue(oh.isTaMode());
    }

    @Test
    void exitTaModeReturnsToStudentMode() {
        oh.join("Ann", "x");
        taOn();
        oh.exitTaMode();
        assertFalse(oh.isTaMode());
        assertThrows(IllegalStateException.class, () -> oh.callNext());
        assertDoesNotThrow(() -> oh.exitTaMode());
    }

    // ---- leave and removeStudent (the Deliverable 4 change feature) ----

    private void joinAll(String... names) {
        for (String n : names) {
            oh.join(n, "topic");
        }
    }

    private String[] names() {
        Ticket[] line = oh.getRegularLine();
        String[] result = new String[line.length];
        for (int i = 0; i < line.length; i++) {
            result[i] = line[i].getName();
        }
        return result;
    }

    // leave(name, code): a student removes themselves with their leave code.
    // CountingRandom gives the 1st join 1111, the 2nd 2222, the 3rd 3333, ...

    @Test
    void studentInTheMiddleCanLeaveWithTheirCode() {
        joinAll("Ann", "Ben", "Cy");
        assertEquals("Ben", oh.leave("Ben", "2222").getName());
        assertArrayEquals(new String[] {"Ann", "Cy"}, names());
        assertEquals(2, oh.getPosition("Cy"));
    }

    @Test
    void headAndTailCanLeaveAndTheTailPointerStaysRight() {
        joinAll("Ann", "Ben", "Cy");
        assertEquals("Ann", oh.leave("Ann", "1111").getName());
        assertEquals("Cy", oh.leave("Cy", "3333").getName());
        assertArrayEquals(new String[] {"Ben"}, names());
        assertEquals(2, oh.join("Dee", "x").getPosition());
        assertArrayEquals(new String[] {"Ben", "Dee"}, names());
    }

    @Test
    void onlyStudentLeavesThenNewJoinIsFirst() {
        joinAll("Ann");
        oh.leave("Ann", "1111");
        assertTrue(oh.isEmpty());
        assertEquals(1, oh.join("Ben", "x").getPosition());
        taOn();
        assertEquals("Ben", oh.peekNext().getName());
    }

    @Test
    void leaveIgnoresNameCaseAndSpacesAroundTheCode() {
        joinAll("Ann Lee", "Ben");
        oh.leave("  ann   LEE ", " 1111 ");
        assertArrayEquals(new String[] {"Ben"}, names());
    }

    @Test
    void leaveWithSomeoneElsesCodeThrowsAndLineIsUnchanged() {
        joinAll("Ann", "Ben", "Cy");
        assertEquals("That name and leave code don't match anyone in line.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.leave("Ben", "1111")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> oh.leave("Ben", "12345"));
        assertArrayEquals(new String[] {"Ann", "Ben", "Cy"}, names());
    }

    @Test
    void leaveWithANameNotInLineSaysSoBeforeLookingAtTheCode() {
        assertEquals("That name doesn't match anyone in line.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.leave("Ann", "1111")).getMessage());
        joinAll("Ann");
        assertEquals("That name doesn't match anyone in line.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.leave("Zed", "1111")).getMessage());
        assertEquals("That name doesn't match anyone in line.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.leave("Zed", "   ")).getMessage());
        assertEquals(1, oh.lineSize());
    }

    @Test
    void checkInLineAcceptsAnyoneInLineAndRejectsEveryoneElse() {
        joinAll("Ann Lee", "Ben");
        assertDoesNotThrow(() -> oh.checkInLine("  ann   LEE "));
        assertDoesNotThrow(() -> oh.checkInLine("Ben"));
        assertEquals("That name doesn't match anyone in line.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.checkInLine("asdf")).getMessage());
        assertEquals("Name can't be blank.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.checkInLine(null)).getMessage());
        assertEquals(2, oh.lineSize());
    }

    @Test
    void leaveRejectsBlankCodesAndBadNames() {
        joinAll("Ann");
        assertEquals("Leave code can't be blank.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.leave("Ann", null)).getMessage());
        assertEquals("Leave code can't be blank.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.leave("Ann", "   ")).getMessage());
        assertEquals("Name can't be blank.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.leave(null, "1111")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> oh.leave("Ann\u001B[2J", "1111"));
        assertEquals(1, oh.lineSize());
    }

    @Test
    void leaveTwiceThrowsTheSecondTimeAndLineIsUnchanged() {
        joinAll("Ann", "Ben");
        oh.leave("Ben", "2222");
        assertThrows(IllegalArgumentException.class, () -> oh.leave("Ben", "2222"));
        assertArrayEquals(new String[] {"Ann"}, names());
    }

    @Test
    void leaveAfterBeingCalledThrows() {
        joinAll("Ann");
        taOn();
        oh.callNext();
        oh.exitTaMode();
        assertThrows(IllegalArgumentException.class, () -> oh.leave("Ann", "1111"));
        assertTrue(oh.isEmpty());
    }

    @Test
    void leaveAfterTaRemovedYouThrows() {
        joinAll("Ann", "Ben");
        taOn();
        oh.removeStudent("Ben");
        oh.exitTaMode();
        assertThrows(IllegalArgumentException.class, () -> oh.leave("Ben", "2222"));
        assertArrayEquals(new String[] {"Ann"}, names());
    }

    @Test
    void rejoiningGetsANewCodeAndTheOldOneStopsWorking() {
        joinAll("Ann");
        oh.leave("Ann", "1111");
        assertEquals("2222", oh.join("Ann", "x").getLeaveCode());
        assertThrows(IllegalArgumentException.class, () -> oh.leave("Ann", "1111"));
        assertEquals("Ann", oh.leave("Ann", "2222").getName());
    }

    @Test
    void failedJoinsDoNotHandOutCodes() {
        joinAll("Ann");
        assertThrows(AlreadyInLineException.class, () -> oh.join("ann", "x"));
        assertThrows(IllegalArgumentException.class, () -> oh.join("", "x"));
        assertEquals("2222", oh.join("Ben", "y").getLeaveCode());
    }

    // removeStudent(name): TA only

    @Test
    void removeStudentFromMiddleMovesLaterStudentsUp() {
        joinAll("Ann", "Ben", "Cy");
        taOn();
        assertEquals("Ben", oh.removeStudent("Ben").getName());
        assertArrayEquals(new String[] {"Ann", "Cy"}, names());
        assertEquals(2, oh.getPosition("Cy"));
        assertEquals(-1, oh.getPosition("Ben"));
    }

    @Test
    void removeStudentIgnoresCaseAndSpacing() {
        joinAll("Ann Lee", "Ben");
        taOn();
        oh.removeStudent("  ann   LEE ");
        assertArrayEquals(new String[] {"Ben"}, names());
    }

    @Test
    void removeStudentHeadMeansTaCallsTheNewHead() {
        joinAll("Ann", "Ben");
        taOn();
        oh.removeStudent("Ann");
        assertEquals("Ben", oh.callNext().getName());
        assertTrue(oh.isEmpty());
    }

    @Test
    void removeStudentTailThenJoinLandsAtTheBack() {
        joinAll("Ann", "Ben", "Cy");
        taOn();
        oh.removeStudent("Cy");
        assertEquals(3, oh.join("Dee", "x").getPosition());
        assertArrayEquals(new String[] {"Ann", "Ben", "Dee"}, names());
    }

    @Test
    void removeStudentOnlyStudentThenNewJoinIsFirst() {
        joinAll("Ann");
        taOn();
        oh.removeStudent("Ann");
        assertTrue(oh.isEmpty());
        assertEquals(1, oh.join("Ben", "x").getPosition());
        assertEquals("Ben", oh.peekNext().getName());
    }

    @Test
    void removeStudentInStudentModeThrowsAndLineIsUnchanged() {
        joinAll("Ann", "Ben");
        assertEquals("Only the TA can remove a student by name.",
                assertThrows(IllegalStateException.class,
                        () -> oh.removeStudent("Ann")).getMessage());
        assertArrayEquals(new String[] {"Ann", "Ben"}, names());
    }

    @Test
    void removeStudentNotInLineThrowsAndLineIsUnchanged() {
        taOn();
        assertEquals("That student isn't in line.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.removeStudent("Ann")).getMessage());
        joinAll("Ann", "Ben");
        assertThrows(IllegalArgumentException.class, () -> oh.removeStudent("Zed"));
        assertArrayEquals(new String[] {"Ann", "Ben"}, names());
    }

    @Test
    void removeStudentRejectsNullBlankLongAndBadCharacters() {
        joinAll("Ann");
        taOn();
        assertEquals("Name can't be blank.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.removeStudent(null)).getMessage());
        assertEquals("Name can't be blank.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.removeStudent("   ")).getMessage());
        assertEquals("Name must be 30 characters or fewer.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.removeStudent("a".repeat(10_000))).getMessage());
        assertThrows(IllegalArgumentException.class, () -> oh.removeStudent("Ann\u001B[2J"));
        assertEquals(1, oh.lineSize());
    }

    @Test
    void orderHoldsAcrossInterleavedJoinsCallsAndRemovals() {
        joinAll("Ann", "Ben");
        taOn();
        assertEquals("Ann", oh.callNext().getName());
        joinAll("Cy", "Dee");
        oh.removeStudent("Cy");
        joinAll("Eve");
        oh.exitTaMode();
        assertEquals("Eve", oh.leave("Eve", "5555").getName());
        joinAll("Fay");
        assertArrayEquals(new String[] {"Ben", "Dee", "Fay"}, names());
        taOn();
        assertEquals("Ben", oh.callNext().getName());
        assertEquals("Dee", oh.callNext().getName());
        assertEquals("Fay", oh.callNext().getName());
        assertTrue(oh.isEmpty());
    }

    @Test
    void fullLineHasRoomAgainAfterARemoval() {
        for (int i = 0; i < OfficeHours.MAX_LINE; i++) {
            oh.join(nameFor(i), "x");
        }
        assertThrows(IllegalStateException.class, () -> oh.join("Zed", "x"));
        taOn();
        oh.removeStudent(nameFor(10));
        assertEquals(OfficeHours.MAX_LINE, oh.join("Zed", "x").getPosition());
    }

    // ---- quick-question line (stretch goal) ----
    // CountingRandom still hands out 1111, 2222, ... in join order across both lines.

    private String[] quickNames() {
        Ticket[] line = oh.getQuickLine();
        String[] result = new String[line.length];
        for (int i = 0; i < line.length; i++) {
            result[i] = line[i].getName();
        }
        return result;
    }

    @Test
    void quickAndRegularJoinsAreNumberedWithinTheirOwnLine() {
        JoinReceipt ann = oh.join("Ann", "a", false);
        JoinReceipt ben = oh.join("Ben", "b", true);
        JoinReceipt cy = oh.join("Cy", "c", true);
        assertEquals(1, ann.getPosition());
        assertFalse(ann.isQuick());
        assertEquals(1, ben.getPosition());
        assertTrue(ben.isQuick());
        assertEquals(2, cy.getPosition());
        assertArrayEquals(new String[] {"Ben", "Cy"}, quickNames());
        assertArrayEquals(new String[] {"Ann"}, names());
        assertEquals(3, oh.lineSize());
        assertEquals(2, oh.quickLineSize());
        assertEquals(1, oh.regularLineSize());
        assertTrue(oh.getQuickLine()[0].isQuick());
        assertFalse(oh.getRegularLine()[0].isQuick());
    }

    @Test
    void twoArgumentJoinStillMeansTheRegularLine() {
        assertFalse(oh.join("Ann", "a").isQuick());
        assertEquals(0, oh.quickLineSize());
    }

    @Test
    void getPositionAndIsInQuickLineCoverBothLines() {
        oh.join("Ann", "a", false);
        oh.join("Ben", "b", true);
        oh.join("Cy", "c", true);
        assertEquals(2, oh.getPosition(" CY "));
        assertTrue(oh.isInQuickLine("cy"));
        assertEquals(1, oh.getPosition("Ann"));
        assertFalse(oh.isInQuickLine("Ann"));
        assertFalse(oh.isInQuickLine("Zed"));
        assertFalse(oh.isInQuickLine(null));
    }

    @Test
    void duplicateCheckSpansBothLinesAndReportsTheLineYouAreIn() {
        oh.join("Ann", "a", false);
        oh.join("Ben", "b", true);
        AlreadyInLineException e =
                assertThrows(AlreadyInLineException.class, () -> oh.join("ben", "x", false));
        assertEquals(1, e.getPosition());
        assertTrue(e.isQuick());
        assertEquals("You're already #1 in the quick line.", e.getMessage());
        e = assertThrows(AlreadyInLineException.class, () -> oh.join("ANN", "x", true));
        assertFalse(e.isQuick());
        assertEquals(2, oh.lineSize());
    }

    @Test
    void fiftyCapCountsBothLinesTogether() {
        for (int i = 0; i < OfficeHours.MAX_LINE; i++) {
            oh.join(nameFor(i), "x", i % 2 == 0);
        }
        assertEquals("Line is full.",
                assertThrows(IllegalStateException.class,
                        () -> oh.join("Zed", "x", true)).getMessage());
        assertThrows(IllegalStateException.class, () -> oh.join("Zed", "x", false));
    }

    @Test
    void callsAlternateQuickThenRegularWhenBothLinesHaveStudents() {
        oh.join("R one", "x", false);
        oh.join("R two", "x", false);
        oh.join("Q one", "x", true);
        oh.join("Q two", "x", true);
        taOn();
        assertEquals("Q one", oh.callNext().getName());
        assertEquals("R one", oh.callNext().getName());
        assertEquals("Q two", oh.callNext().getName());
        assertEquals("R two", oh.callNext().getName());
        assertTrue(oh.isEmpty());
    }

    @Test
    void whenOneLineIsEmptyTheOtherIsCalledInOrder() {
        oh.join("R one", "x", false);
        oh.join("R two", "x", false);
        taOn();
        assertEquals("R one", oh.callNext().getName());
        assertEquals("R two", oh.callNext().getName());
        oh.join("Q one", "x", true);
        oh.join("Q two", "x", true);
        assertEquals("Q one", oh.callNext().getName());
        assertEquals("Q two", oh.callNext().getName());
    }

    @Test
    void aNewQuickQuestionWaitsItsTurnAfterAQuickCall() {
        oh.join("Q one", "x", true);
        oh.join("R one", "x", false);
        taOn();
        assertEquals("Q one", oh.callNext().getName());
        oh.join("Q two", "x", true);
        assertEquals("R one", oh.callNext().getName());
        assertEquals("Q two", oh.callNext().getName());
    }

    @Test
    void peekShowsWhoCallNextWillReturnAndDoesNotChangeTheTurn() {
        oh.join("R one", "x", false);
        oh.join("Q one", "x", true);
        taOn();
        assertEquals("Q one", oh.peekNext().getName());
        assertEquals("Q one", oh.peekNext().getName());
        assertEquals("Q one", oh.callNext().getName());
        assertEquals("R one", oh.peekNext().getName());
        assertEquals(1, oh.lineSize());
    }

    @Test
    void studentCanLeaveTheQuickLineFromTheMiddle() {
        oh.join("Ann", "a", true);
        oh.join("Ben", "b", true);
        oh.join("Cy", "c", true);
        assertEquals("Ben", oh.leave("Ben", "2222").getName());
        assertArrayEquals(new String[] {"Ann", "Cy"}, quickNames());
        assertEquals(2, oh.getPosition("Cy"));
    }

    @Test
    void taCanRemoveFromTheQuickLine() {
        oh.join("Ann", "a", true);
        oh.join("Ben", "b", false);
        taOn();
        oh.removeStudent("ann");
        assertEquals(0, oh.quickLineSize());
        assertArrayEquals(new String[] {"Ben"}, names());
    }

    @Test
    void moveToRegularSendsTheTicketToTheBackAndKeepsItsDetails() {
        oh.join("Ann", "a", false);
        oh.join("Ben", "b", true);
        oh.join("Cy", "c", true);
        taOn();
        Ticket moved = oh.moveToRegular(" ben ");
        assertEquals("Ben", moved.getName());
        assertEquals("b", moved.getTopic());
        assertEquals(T0, moved.getJoinedAt());
        assertFalse(moved.isQuick());
        assertArrayEquals(new String[] {"Cy"}, quickNames());
        assertArrayEquals(new String[] {"Ann", "Ben"}, names());
        assertEquals(2, oh.getPosition("Ben"));
        assertFalse(oh.isInQuickLine("Ben"));
        assertEquals(3, oh.lineSize());
        oh.exitTaMode();
        assertEquals("Ben", oh.leave("Ben", "2222").getName());
    }

    @Test
    void movedStudentIsCalledFromTheRegularLine() {
        oh.join("Q one", "x", true);
        oh.join("R one", "x", false);
        taOn();
        oh.moveToRegular("Q one");
        assertEquals("R one", oh.callNext().getName());
        assertEquals("Q one", oh.callNext().getName());
        assertTrue(oh.isEmpty());
    }

    @Test
    void moveToRegularRejectsStudentModeRegularMissingAndBadNames() {
        oh.join("Ann", "a", false);
        oh.join("Ben", "b", true);
        assertEquals("Only the TA can move a student.",
                assertThrows(IllegalStateException.class,
                        () -> oh.moveToRegular("Ben")).getMessage());
        taOn();
        assertEquals("That student is already in the regular line.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.moveToRegular("Ann")).getMessage());
        assertEquals("That student isn't in line.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.moveToRegular("Zed")).getMessage());
        assertEquals("Name can't be blank.",
                assertThrows(IllegalArgumentException.class,
                        () -> oh.moveToRegular(null)).getMessage());
        assertArrayEquals(new String[] {"Ben"}, quickNames());
        assertArrayEquals(new String[] {"Ann"}, names());
    }

    @Test
    void quickLineArrayIsACopy() {
        oh.join("Ann", "a", true);
        Ticket[] arr = oh.getQuickLine();
        arr[0] = null;
        assertEquals("Ann", oh.getQuickLine()[0].getName());
        assertEquals(0, new OfficeHours("1", Clock.fixed(T0, ZoneOffset.UTC)).getQuickLine().length);
    }
}

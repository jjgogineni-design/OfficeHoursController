package nextup.view;

import nextup.model.Ticket;

/**
 * Every input and display operation the controller may ask of a view.
 * Implementations hold no line data and know nothing about OfficeHours,
 * LinkedQueue, or any rule. The controller pushes everything they show.
 */
public interface OfficeHoursView {

    /** Prints the prompt and returns the typed line, or null at end of input. */
    String readLine(String prompt);

    /** Like readLine, but hides what is typed when a real console exists. */
    String readSecret(String prompt);

    /** Shows "You're #N in the quick/regular line." and the private leave code. */
    void showJoined(int position, boolean quick, String leaveCode);

    /** Shows "You're already #N in the quick/regular line." */
    void showAlreadyInLine(int position, boolean quick);

    /**
     * Shows both lines as labeled, numbered lists, or "No one is waiting."
     * when both are empty.
     */
    void showLine(Ticket[] quickLine, Ticket[] regularLine);

    /** Shows who is up next (peek). */
    void showNextUp(Ticket ticket);

    /** Shows who was just called (next). */
    void showCalled(Ticket ticket);

    /** Prints an error message. */
    void showError(String message);

    /** Prints an informational message. */
    void showInfo(String message);

    /**
     * Shows the welcome and a short explanation of how the line works.
     * The controller shows this once at startup, right before the help list.
     */
    void showIntro();

    /** Lists commands; adds peek, next, and student when taMode is true. */
    void showHelp(boolean taMode);
}

package nextup.controller;

import nextup.model.AlreadyInLineException;
import nextup.model.JoinReceipt;
import nextup.model.OfficeHours;
import nextup.model.Ticket;
import nextup.view.OfficeHoursView;

/** Reads one command at a time, calls the model, and pushes the result to the view. */
public class OfficeHoursController {

    private final OfficeHours model;
    private final OfficeHoursView view;
    private boolean running;

    public OfficeHoursController(OfficeHours model, OfficeHoursView view) {
        if (model == null || view == null) {
            throw new IllegalArgumentException("Model and view must not be null.");
        }
        this.model = model;
        this.view = view;
        this.running = false;
    }

    /** Loops until quit or end of input. */
    public void run() {
        view.showIntro();
        view.showHelp(model.isTaMode());
        running = true;
        while (running) {
            String prompt = model.isTaMode() ? "[TA] > " : "> ";
            String input = view.readLine(prompt);
            if (input == null) {
                running = false; // end of input is quit
            } else {
                running = handleCommand(input);
            }
        }
    }

    /** Runs one command. Returns false only for quit. */
    public boolean handleCommand(String input) {
        String command = input == null ? "" : input.trim().toLowerCase();
        try {
            switch (command) {
                case "join":
                    doJoin();
                    break;
                case "line":
                    view.showLine(model.getQuickLine(), model.getRegularLine());
                    break;
                case "move":
                    if (model.isTaMode()) {
                        doMove();
                    } else {
                        // The model enforces this too; checking here just skips a pointless prompt.
                        view.showError("Only the TA can move a student.");
                    }
                    break;
                case "leave":
                    if (model.isTaMode()) {
                        doRemove();
                    } else {
                        doLeave();
                    }
                    break;
                case "peek":
                    view.showNextUp(model.peekNext());
                    break;
                case "next":
                    view.showCalled(model.callNext());
                    break;
                case "ta":
                    doTa();
                    break;
                case "student":
                    model.exitTaMode();
                    view.showInfo("Back to student mode.");
                    break;
                case "help":
                    view.showHelp(model.isTaMode());
                    break;
                case "quit":
                    view.showInfo("Session ended.");
                    return false;
                default:
                    view.showInfo("Unknown command, type help.");
                    break;
            }
        } catch (AlreadyInLineException e) {
            view.showAlreadyInLine(e.getPosition(), e.isQuick());
        } catch (RuntimeException e) {
            view.showError(e.getMessage());
        }
        return true;
    }

    private void doJoin() {
        String name = promptUntilValid("Name (or cancel): ", true, "Join cancelled.");
        if (name == null) {
            return;
        }
        String topic = promptUntilValid("Topic (or cancel): ", false, "Join cancelled.");
        if (topic == null) {
            return;
        }
        Boolean quick = promptYesNo("Quick question? (y/n, or cancel): ", "Join cancelled.");
        if (quick == null) {
            return;
        }
        JoinReceipt receipt = model.join(name, topic, quick);
        view.showJoined(receipt.getPosition(), receipt.isQuick(), receipt.getLeaveCode());
    }

    /**
     * Re-prompts until the answer is y/yes or n/no (any case, spaces ignored).
     * Shows cancelMessage and returns null on cancel or end of input. Typed
     * answers only exist in the console, so this parsing lives here and not
     * in the model; a GUI would use a checkbox.
     */
    private Boolean promptYesNo(String prompt, String cancelMessage) {
        while (true) {
            String raw = view.readLine(prompt);
            String answer = raw == null ? "cancel" : raw.trim().toLowerCase();
            switch (answer) {
                case "y":
                case "yes":
                    return Boolean.TRUE;
                case "n":
                case "no":
                    return Boolean.FALSE;
                case "cancel":
                    view.showInfo(cancelMessage);
                    return null;
                default:
                    view.showError("Please type y or n.");
            }
        }
    }

    /** TA mode: asks for a name and moves that quick question to the back of the regular line. */
    private void doMove() {
        String name = promptUntilValid("Name to move (or cancel): ", true, "Move cancelled.");
        if (name == null) {
            return;
        }
        Ticket moved = model.moveToRegular(name);
        view.showInfo("Moved " + moved.getName() + " to the regular line, now #"
                + model.getPosition(moved.getName()) + ".");
    }

    /**
     * Student mode: asks for your name and your leave code, then removes your
     * ticket from wherever it is. A name nobody in line has is turned away
     * before the code prompt. The code is read like the PIN, so it isn't
     * echoed on a real terminal.
     */
    private void doLeave() {
        String name = promptUntilValid("Your name (or cancel): ", true, "Leave cancelled.");
        if (name == null) {
            return;
        }
        model.checkInLine(name); // throws, and handleCommand shows the message
        String code = view.readSecret("Leave code (or cancel): ");
        if (code == null || code.trim().equalsIgnoreCase("cancel")) {
            view.showInfo("Leave cancelled.");
            return;
        }
        Ticket removed = model.leave(name, code);
        view.showInfo(removed.getName() + ", you left the line.");
    }

    /** TA mode: asks for a name and removes that student. */
    private void doRemove() {
        String name = promptUntilValid("Name to remove (or cancel): ", true, "Remove cancelled.");
        if (name == null) {
            return;
        }
        Ticket removed = model.removeStudent(name);
        view.showInfo("Removed " + removed.getName() + " from the line.");
    }

    /**
     * Re-prompts until the model accepts the field. Shows cancelMessage and
     * returns null on cancel or end of input.
     */
    private String promptUntilValid(String prompt, boolean isName, String cancelMessage) {
        while (true) {
            String raw = view.readLine(prompt);
            if (raw == null || raw.trim().equalsIgnoreCase("cancel")) {
                view.showInfo(cancelMessage);
                return null;
            }
            try {
                return isName ? OfficeHours.cleanName(raw) : OfficeHours.cleanTopic(raw);
            } catch (IllegalArgumentException e) {
                view.showError(e.getMessage());
            }
        }
    }

    private void doTa() {
        String pin = view.readSecret("PIN: ");
        if (model.enterTaMode(pin)) {
            view.showInfo("TA mode on.");
        } else {
            view.showInfo("Incorrect PIN.");
        }
    }
}

package nextup.model;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.Locale;
import java.util.Random;

/**
 * Owns both lines and enforces every rule. Knows nothing about any view.
 *
 * Students join either the quick-question line or the regular line. When
 * both have students waiting, the TA's calls alternate between them (quick,
 * regular, quick, ...), so a stream of quick questions can't starve the
 * regular line and a long regular line can't bury a quick question.
 */
public class OfficeHours {

    public static final int MAX_LINE = 50;
    public static final int MAX_NAME_LENGTH = 30;
    public static final int MAX_TOPIC_LENGTH = 80;

    private final LinkedQueue<Ticket> quickLine;
    private final LinkedQueue<Ticket> regularLine;
    private final String taPin;
    private final Clock clock;
    private final Random codeSource;
    private boolean taMode;
    /** Which line the last call came from. Starts false, so the first alternating call is quick. */
    private boolean lastCallWasQuick;

    /** Real sessions: leave codes come from a SecureRandom. */
    public OfficeHours(String taPin, Clock clock) {
        this(taPin, clock, new SecureRandom());
    }

    /**
     * Tests pass their own Random so leave codes are predictable, the same
     * way they pass Clock.fixed(...) so join times are predictable.
     */
    public OfficeHours(String taPin, Clock clock, Random codeSource) {
        if (taPin == null || taPin.isBlank() || clock == null || codeSource == null) {
            throw new IllegalArgumentException("A PIN, a clock, and a code source are required.");
        }
        this.quickLine = new LinkedQueue<>();
        this.regularLine = new LinkedQueue<>();
        this.taPin = taPin;
        this.clock = clock;
        this.codeSource = codeSource;
        this.taMode = false;
        this.lastCallWasQuick = false;
    }

    /** Strips control characters, trims, collapses spaces, then validates. */
    public static String cleanName(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Name can't be blank.");
        }
        String cleaned = normalize(raw, "");
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("Name can't be blank.");
        }
        if (cleaned.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Name must be 30 characters or fewer.");
        }
        for (int i = 0; i < cleaned.length(); i++) {
            char c = cleaned.charAt(i);
            if (!Character.isLetter(c) && c != ' ' && c != '-' && c != '\'') {
                throw new IllegalArgumentException(
                        "Names can only use letters, spaces, hyphens, and apostrophes.");
            }
        }
        return cleaned;
    }

    /** Replaces control characters with spaces, trims, collapses spaces, then validates. */
    public static String cleanTopic(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Topic can't be blank.");
        }
        String cleaned = normalize(raw, " ");
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("Topic can't be blank.");
        }
        if (cleaned.length() > MAX_TOPIC_LENGTH) {
            throw new IllegalArgumentException("Topic must be 80 characters or fewer.");
        }
        return cleaned;
    }

    /** Swaps each control character for the replacement, trims, and collapses space runs. */
    private static String normalize(String raw, String controlReplacement) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            sb.append(Character.isISOControl(c) ? controlReplacement : String.valueOf(c));
        }
        return sb.toString().trim().replaceAll(" {2,}", " ");
    }

    /** Joins the regular line. Same as join(name, topic, false). */
    public JoinReceipt join(String name, String topic) {
        return join(name, topic, false);
    }

    /**
     * Joins the quick-question line or the regular line. Returns the new
     * 1-based position in that line and a fresh 4-digit leave code. The code
     * is only ever handed out here, so only the student who just joined sees
     * it. The duplicate check and the 50-ticket cap cover both lines together.
     *
     * @throws AlreadyInLineException if the name is already in either line,
     *         carrying that existing position and line
     * @throws IllegalStateException "Line is full." when both lines together
     *         hold MAX_LINE students
     */
    public JoinReceipt join(String name, String topic, boolean quick) {
        String cleanedName = cleanName(name);
        String cleanedTopic = cleanTopic(topic);
        Ticket existing = findTicket(cleanedName);
        if (existing != null) {
            throw new AlreadyInLineException(getPosition(cleanedName), existing.isQuick());
        }
        if (lineSize() >= MAX_LINE) {
            throw new IllegalStateException("Line is full.");
        }
        String code = String.format("%04d", codeSource.nextInt(10_000));
        Ticket ticket = new Ticket(cleanedName, cleanedTopic, clock.instant(), code, quick);
        LinkedQueue<Ticket> lane = laneOf(ticket);
        lane.enqueue(ticket);
        return new JoinReceipt(lane.size(), code, quick);
    }

    /** TA only. Returns the ticket callNext() would return, without removing it. */
    public Ticket peekNext() {
        if (!taMode) {
            throw new IllegalStateException("Only the TA can see who's next.");
        }
        if (isEmpty()) {
            throw new EmptyQueueException("No one is waiting.");
        }
        return nextLane().peek();
    }

    /**
     * TA only. Removes and returns the head of whichever line is up next
     * (see nextLane), and everyone behind them in that line moves up one spot.
     */
    public Ticket callNext() {
        if (!taMode) {
            throw new IllegalStateException("Only the TA can call the next student.");
        }
        if (isEmpty()) {
            throw new EmptyQueueException("No one is waiting.");
        }
        LinkedQueue<Ticket> lane = nextLane();
        lastCallWasQuick = (lane == quickLine);
        return lane.dequeue();
    }

    /**
     * The line the next call comes from. If only one line has students, it is
     * that one. If both do, it is the one the last call did not come from.
     * Callers have already checked that at least one line is non-empty.
     */
    private LinkedQueue<Ticket> nextLane() {
        if (quickLine.isEmpty()) {
            return regularLine;
        }
        if (regularLine.isEmpty()) {
            return quickLine;
        }
        return lastCallWasQuick ? regularLine : quickLine;
    }

    /**
     * Student self-removal. The console can't tell who is typing, so the
     * student proves it is their spot with the leave code they got from
     * join. Works from anywhere in either line, and everyone behind them
     * moves up one spot.
     *
     * @param name the student's name (case and spacing ignored)
     * @param code the 4-digit leave code from join (surrounding spaces ignored)
     * @return the ticket that was removed
     * @throws IllegalArgumentException the same messages as cleanName for a
     *         badly formed name, "That name doesn't match anyone in line."
     *         (checked before the code), "Leave code can't be blank." for a
     *         null or blank code, or "That name and leave code don't match
     *         anyone in line." when the code is wrong
     */
    public Ticket leave(String name, String code) {
        String cleanedName = cleanName(name);
        checkInLine(cleanedName);
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Leave code can't be blank.");
        }
        Ticket ticket = findTicket(cleanedName);
        if (!ticket.getLeaveCode().equals(code.trim())) {
            throw new IllegalArgumentException(
                    "That name and leave code don't match anyone in line.");
        }
        laneOf(ticket).remove(ticket);
        return ticket;
    }

    /**
     * TA only. Removes the named student's ticket from anywhere in either
     * line, for example a no-show. No leave code needed. Everyone behind them
     * moves up one spot.
     *
     * @param name the student's name (case and spacing ignored)
     * @return the ticket that was removed
     * @throws IllegalStateException in student mode
     * @throws IllegalArgumentException the same messages as cleanName for a
     *         null, blank, too long, or badly formed name, or
     *         "That student isn't in line." if no ticket matches
     */
    public Ticket removeStudent(String name) {
        if (!taMode) {
            throw new IllegalStateException("Only the TA can remove a student by name.");
        }
        Ticket ticket = findTicket(cleanName(name));
        if (ticket == null) {
            throw new IllegalArgumentException("That student isn't in line.");
        }
        laneOf(ticket).remove(ticket);
        return ticket;
    }

    /**
     * TA only. Moves a "quick" question that turned out to be long from the
     * quick line to the back of the regular line. The student keeps their
     * name, topic, join time, and leave code. Everyone behind them in the
     * quick line moves up one spot.
     *
     * @param name the student's name (case and spacing ignored)
     * @return the student's ticket as it now sits in the regular line
     * @throws IllegalStateException "Only the TA can move a student." in
     *         student mode
     * @throws IllegalArgumentException the same messages as cleanName for a
     *         badly formed name, "That student isn't in line." if no ticket
     *         matches, or "That student is already in the regular line."
     */
    public Ticket moveToRegular(String name) {
        if (!taMode) {
            throw new IllegalStateException("Only the TA can move a student.");
        }
        Ticket ticket = findTicket(cleanName(name));
        if (ticket == null) {
            throw new IllegalArgumentException("That student isn't in line.");
        }
        if (!ticket.isQuick()) {
            throw new IllegalArgumentException("That student is already in the regular line.");
        }
        quickLine.remove(ticket);
        Ticket moved = ticket.asRegular();
        regularLine.enqueue(moved);
        return moved;
    }

    /**
     * Lets the controller reject an unknown name before it asks for a leave
     * code. Names are already public through the line display, so this
     * reveals nothing new.
     *
     * @param name the student's name (case and spacing ignored)
     * @throws IllegalArgumentException the same messages as cleanName for a
     *         badly formed name, or "That name doesn't match anyone in line."
     */
    public void checkInLine(String name) {
        if (findTicket(cleanName(name)) == null) {
            throw new IllegalArgumentException("That name doesn't match anyone in line.");
        }
    }

    /** The queue a ticket belongs in, based on its quick flag. */
    private LinkedQueue<Ticket> laneOf(Ticket ticket) {
        return ticket.isQuick() ? quickLine : regularLine;
    }

    /**
     * The ticket whose name matches in either line (case and spacing
     * ignored), or null. The arrays from getQuickLine() and getRegularLine()
     * are copies, but they hold the same Ticket objects that sit in the
     * queues, so LinkedQueue.remove(ticket) finds this exact one by identity.
     */
    private Ticket findTicket(String name) {
        String key = matchKey(name);
        if (key == null) {
            return null;
        }
        for (Ticket t : getQuickLine()) {
            if (t.getName().toLowerCase(Locale.ROOT).equals(key)) {
                return t;
            }
        }
        for (Ticket t : getRegularLine()) {
            if (t.getName().toLowerCase(Locale.ROOT).equals(key)) {
                return t;
            }
        }
        return null;
    }

    /** Lowercased, normalized form used to compare names, or null if blank. */
    private static String matchKey(String name) {
        if (name == null) {
            return null;
        }
        String key = normalize(name, "").toLowerCase(Locale.ROOT);
        return key.isEmpty() ? null : key;
    }

    /** A new array of the quick line in order. Does not change the line. */
    public Ticket[] getQuickLine() {
        return toTickets(quickLine);
    }

    /** A new array of the regular line in order. Does not change the line. */
    public Ticket[] getRegularLine() {
        return toTickets(regularLine);
    }

    private static Ticket[] toTickets(LinkedQueue<Ticket> lane) {
        Object[] raw = lane.toArray();
        Ticket[] result = new Ticket[raw.length];
        for (int i = 0; i < raw.length; i++) {
            result[i] = (Ticket) raw[i];
        }
        return result;
    }

    /**
     * 1-based position of the matching name within its own line (case and
     * spacing ignored), or -1. Use isInQuickLine to tell which line.
     */
    public int getPosition(String name) {
        String key = matchKey(name);
        if (key == null) {
            return -1;
        }
        Ticket[][] lanes = {getQuickLine(), getRegularLine()};
        for (Ticket[] lane : lanes) {
            for (int i = 0; i < lane.length; i++) {
                if (lane[i].getName().toLowerCase(Locale.ROOT).equals(key)) {
                    return i + 1;
                }
            }
        }
        return -1;
    }

    /** True if the matching name is in the quick line. False if regular or not found. */
    public boolean isInQuickLine(String name) {
        Ticket ticket = findTicket(name);
        return ticket != null && ticket.isQuick();
    }

    /** Students waiting in both lines together. */
    public int lineSize() {
        return quickLine.size() + regularLine.size();
    }

    public int quickLineSize() {
        return quickLine.size();
    }

    public int regularLineSize() {
        return regularLine.size();
    }

    /** True when nobody is waiting in either line. */
    public boolean isEmpty() {
        return quickLine.isEmpty() && regularLine.isEmpty();
    }

    /** Turns TA mode on and returns true only if the PIN matches. */
    public boolean enterTaMode(String pin) {
        if (pin != null && pin.equals(taPin)) {
            taMode = true;
            return true;
        }
        return false;
    }

    public void exitTaMode() {
        taMode = false;
    }

    public boolean isTaMode() {
        return taMode;
    }
}

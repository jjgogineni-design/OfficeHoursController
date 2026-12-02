package nextup.model;

/**
 * Thrown on a duplicate join. Carries the student's existing 1-based
 * position and which line (quick or regular) that position is in.
 */
public class AlreadyInLineException extends RuntimeException {

    private final int position;
    private final boolean quick;

    public AlreadyInLineException(int position, boolean quick) {
        super("You're already #" + position + " in the "
                + (quick ? "quick" : "regular") + " line.");
        this.position = position;
        this.quick = quick;
    }

    public int getPosition() {
        return position;
    }

    public boolean isQuick() {
        return quick;
    }
}

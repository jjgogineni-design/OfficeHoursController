package nextup.model;

/**
 * What a student gets back from a successful join: which line they are in,
 * their spot in it, and the private code they need to leave it. Immutable.
 * Only the model makes one.
 */
public class JoinReceipt {

    private final int position;
    private final String leaveCode;
    private final boolean quick;

    JoinReceipt(int position, String leaveCode, boolean quick) {
        this.position = position;
        this.leaveCode = leaveCode;
        this.quick = quick;
    }

    /** 1-based position in their line (quick or regular) right after joining. */
    public int getPosition() {
        return position;
    }

    /** The 4-digit code this student types (with their name) to leave. */
    public String getLeaveCode() {
        return leaveCode;
    }

    /** True if the student joined the quick-question line. */
    public boolean isQuick() {
        return quick;
    }
}

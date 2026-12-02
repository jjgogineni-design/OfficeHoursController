package nextup.model;

import java.time.Instant;

/** One student's spot in line. Immutable. Only model code can create one. */
public class Ticket {

    private final String name;
    private final String topic;
    private final Instant joinedAt;
    private final String leaveCode;
    private final boolean quick;

    /** Stores already-cleaned values. Only OfficeHours calls this. */
    Ticket(String name, String topic, Instant joinedAt, String leaveCode, boolean quick) {
        this.name = name;
        this.topic = topic;
        this.joinedAt = joinedAt;
        this.leaveCode = leaveCode;
        this.quick = quick;
    }

    public String getName() {
        return name;
    }

    public String getTopic() {
        return topic;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    /** True if this ticket is in the quick-question line. */
    public boolean isQuick() {
        return quick;
    }

    /**
     * Package-private on purpose: the view and controller get Tickets from
     * getQuickLine() and getRegularLine(), and they must never be able to
     * read anyone's leave code.
     */
    String getLeaveCode() {
        return leaveCode;
    }

    /**
     * A copy of this ticket for the regular line, used when the TA moves a
     * quick question. Tickets are immutable, so moving makes a new one. The
     * name, topic, join time, and leave code all carry over.
     */
    Ticket asRegular() {
        return new Ticket(name, topic, joinedAt, leaveCode, false);
    }
}

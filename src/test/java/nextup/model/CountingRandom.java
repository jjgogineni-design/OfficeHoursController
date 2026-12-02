package nextup.model;

import java.util.Random;

/**
 * Test stand-in for the leave-code source, like Clock.fixed(...) for time.
 * Hands out codes 1111, 2222, 3333, ... in join order, so tests know each
 * student's code without reading it from the model.
 */
public class CountingRandom extends Random {

    private static final long serialVersionUID = 1L;
    private int next = 1111;

    @Override
    public int nextInt(int bound) {
        int value = next % bound;
        next += 1111;
        return value;
    }
}

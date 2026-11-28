package me.thanhtnt2.fluidcompat.compat.adastra;

import java.util.function.IntUnaryOperator;

/**
 * What one Ad Astra Water Pump remembers: how much water the world already paid for but the pump has not received yet,
 * and whether the hook gave up on it. It lives as a field added to the pump, so nothing is stored anywhere else.
 *
 * <p>Pure numbers, no Minecraft types: the accounting can be tested on its own.
 *
 * <p>Why a balance is needed: the pump makes a small amount every tick (often less than one level of 125 mB), while the
 * world can only be charged in whole levels. The pump is charged in whole levels and the unused part is kept here and
 * used by the following ticks, so over time the pump never receives more than the world paid for. If the pump is removed
 * the balance is lost, which costs the world a little water and never creates any.
 */
public final class AdAstraPumpState {

    /** What happened when the pump asked to run one more tick. */
    public enum Outcome {
        /** The water for this tick is covered: the pump may run. */
        PAID,
        /** The world could not give enough yet: the pump waits, nothing is lost, what was paid stays in the balance. */
        WAIT,
        /** The intake is not managed (finite water is off for this fluid): the pump keeps its original behaviour. */
        UNMANAGED
    }

    private static final int FAILURES_BEFORE_SWITCH_OFF = 5;

    private long paidMillibuckets;
    private int consecutiveFailures;
    private boolean switchedOff;

    /**
     * Covers {@code wantMillibuckets} for one pump tick.
     *
     * @param payer asks the world for a number of levels and returns how many it really gave, or a negative number when
     *              the intake is not managed
     */
    public Outcome settle(long wantMillibuckets, int millibucketsPerLevel, IntUnaryOperator payer) {
        long missing = wantMillibuckets - paidMillibuckets;
        if (missing > 0L) {
            int levelsAsked = (int) Math.min(Integer.MAX_VALUE, (missing + millibucketsPerLevel - 1L) / millibucketsPerLevel);
            int levelsGiven = payer.applyAsInt(levelsAsked);
            if (levelsGiven < 0) {
                return Outcome.UNMANAGED;
            }
            // A bad backend must never be able to hand the pump more than it was asked for
            paidMillibuckets += (long) Math.min(levelsGiven, levelsAsked) * millibucketsPerLevel;
        }
        if (paidMillibuckets >= wantMillibuckets) {
            paidMillibuckets -= wantMillibuckets;
            return Outcome.PAID;
        }
        return Outcome.WAIT;
    }

    /**
     * The common case: the balance already covers this tick, so no world call and no allocation is needed.
     *
     * @return true when the balance covered {@code wantMillibuckets} and was reduced by it
     */
    public boolean tryUsePaid(long wantMillibuckets) {
        if (paidMillibuckets < wantMillibuckets) {
            return false;
        }
        paidMillibuckets -= wantMillibuckets;
        return true;
    }

    long paidMillibuckets() {
        return paidMillibuckets;
    }

    boolean isSwitchedOff() {
        return switchedOff;
    }

    void recordSuccess() {
        consecutiveFailures = 0;
    }

    /** @return true when this failure is the one that switched the hook off for this pump */
    boolean recordFailure() {
        consecutiveFailures++;
        if (!switchedOff && consecutiveFailures >= FAILURES_BEFORE_SWITCH_OFF) {
            switchedOff = true;
            return true;
        }
        return false;
    }
}

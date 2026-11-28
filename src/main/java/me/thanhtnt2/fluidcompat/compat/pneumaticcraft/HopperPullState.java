package me.thanhtnt2.fluidcompat.compat.pneumaticcraft;

/**
 * What one Liquid Hopper remembers between calls: the game time before which it does not look for leftover water again.
 * Lives as a field added to the hopper itself, so nothing is stored anywhere else and nothing has to be cleaned up.
 * Deliberately not saved with the block entity: an idle hopper must never mark its chunk as changed.
 */
public final class HopperPullState {

    private long idleUntilGameTime;

    boolean isIdle(long gameTime) {
        return gameTime < idleUntilGameTime;
    }

    void idleUntil(long gameTime) {
        idleUntilGameTime = gameTime;
    }
}

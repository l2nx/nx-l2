/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.character.model.PlayTime;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;

/** How long a character is played. A new one counts from its first login. */
public final class PlayTimes {
    private static final int MILLIS_OF_A_SECOND = 1_000;

    private PlayTimes() {}

    /** The character is in memory from now on. */
    public static void startWith(Player player, long storedSeconds) {
        PlayTime.KEY.attach(
                player,
                PlayTime.builder()
                        .storedSeconds(storedSeconds)
                        .loadedAt(ClockBridge.gameMillis())
                        .build());
    }

    /** Of earlier sessions only. */
    public static long storedSecondsOf(Player player) {
        final PlayTime time = PlayTime.KEY.get(player);
        return time == null ? 0 : time.storedSeconds();
    }

    /** @param until game time in milliseconds */
    public static long secondsOf(Player player, long until) {
        final PlayTime time = PlayTime.KEY.get(player);
        return time == null ? 0 : time.storedSeconds() + ((until - time.loadedAt()) / MILLIS_OF_A_SECOND);
    }

    /** Of this session, in milliseconds. */
    public static long sessionOf(Player player) {
        final PlayTime time = PlayTime.KEY.get(player);
        return time == null ? 0 : ClockBridge.gameMillis() - time.loadedAt();
    }
}

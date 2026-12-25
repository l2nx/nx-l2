/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.character.model.PlayTime;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** How long a character is played, and when it was in the game last. */
@Component
public class PlayTimes implements PlayerLifecycle {
    private static final int MILLIS_OF_A_SECOND = 1_000;

    /** The character is in memory from now on. */
    public static void startWith(Player player, long storedSeconds, Instant lastAccessAt) {
        PlayTime.KEY.attach(
                player,
                PlayTime.builder()
                        .storedSeconds(storedSeconds)
                        .loadedAt(ClockBridge.gameMillis())
                        .countedUntil(PlayTime.RUNNING)
                        .previousAccessAt(lastAccessAt)
                        .lastAccessAt(now())
                        .build());
    }

    /** Nobody plays the character any more, though it stays in the world to trade. */
    public static void stop(Player player) {
        PlayTime.KEY.attach(
                player,
                PlayTime.KEY.require(player).toBuilder()
                        .countedUntil(ClockBridge.gameMillis())
                        .build());
    }

    @Override
    public void leaving(Player player) {
        seen(player);
    }

    /** The character is in the game now: a crash later on leaves this moment as the one it was last there. */
    public static void seen(Player player) {
        PlayTime.KEY.attach(
                player,
                PlayTime.KEY.require(player).toBuilder().lastAccessAt(now()).build());
    }

    // As exact as the database keeps it, so a save finds it unchanged.
    private static Instant now() {
        return Instant.ofEpochMilli(ClockBridge.wallMillis());
    }

    public static Instant lastAccessOf(Player player) {
        return PlayTime.KEY.require(player).lastAccessAt();
    }

    /** In milliseconds. */
    public static long previousAccessOf(Player player) {
        return PlayTime.KEY.require(player).previousAccessAt().toEpochMilli();
    }

    /** @param until game time in milliseconds */
    public static long secondsOf(Player player, long until) {
        final PlayTime time = PlayTime.KEY.require(player);
        return time.storedSeconds() + ((Math.min(until, time.countedUntil()) - time.loadedAt()) / MILLIS_OF_A_SECOND);
    }

    /** Of this session, in milliseconds. */
    public static long sessionOf(Player player) {
        final PlayTime time = PlayTime.KEY.get(player);
        return time == null ? 0 : ClockBridge.gameMillis() - time.loadedAt();
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.pvp;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.faction.FactionSides;
import app.l2nx.highfive.replication.RelationUpdates;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

/** Who fights players may be attacked by everybody for a while. The client shows the name purple, and lets it blink at the end. */
public final class PvpFlag {
    private static final ComponentKey<Flag> FLAG = ComponentKey.of(Flag.class);
    private static final int NONE = 0;
    private static final int STEADY = 1;
    private static final int BLINKING = 2;
    private static final int BLINKS_FOR = 20_000;

    private PvpFlag() {}

    /**
     * @param until game time in milliseconds, of the last deed
     * @param keepers what keeps it up whatever the time is
     */
    private record Flag(byte value, long until, Set<Keeper> keepers) {
        private static final Flag DOWN = new Flag((byte) NONE, 0, Set.of());
    }

    /**
     * A zone or a skill, by its number. They are named and not counted: an effect may end that has never begun, and one laid on
     * twice is still one.
     */
    public record Keeper(Kind kind, int id) {
        private enum Kind {
            ZONE,
            SKILL
        }

        public static Keeper zone(int id) {
            return new Keeper(Kind.ZONE, id);
        }

        public static Keeper skill(int id) {
            return new Keeper(Kind.SKILL, id);
        }
    }

    /** @return as the client is told: 0 for none */
    public static byte of(Player player) {
        return flagOf(player).value();
    }

    /** A servitor, a pet and a trap show the flag of their owner. */
    public static byte of(WorldObject object) {
        final Player player = object.controller();
        return player == null ? NONE : of(player);
    }

    /** @return game time in milliseconds */
    public static long until(Player player) {
        return flagOf(player).until();
    }

    private static Flag flagOf(Player player) {
        final Flag flag = FLAG.get(player);
        return flag == null ? Flag.DOWN : flag;
    }

    /** For a blow at the target, or anything else that does it harm. */
    public static void raiseAgainst(Player player, Creature target) {
        final Player enemy = target.controller();
        if ((enemy == null) || (player == enemy)) {
            return;
        }
        if (FactionSystemConfig.FACTION_SYSTEM_ENABLED && target.isPlayer() && FactionSides.areOpposed(player, enemy)) {
            return;
        }
        if (Duels.areInOneDuel(player, enemy)
                || (player.isInsideZone(ZoneId.PVP) && target.isInsideZone(ZoneId.PVP))
                || (Karma.of(enemy) != 0)) {
            return;
        }
        final PvpSettings.Flag lasts = GameSettings.PVP.get().flag();
        raiseFor(player, isFairFight(player, enemy) ? lasts.afterFlagged() : lasts.afterInnocent());
    }

    /** For help to somebody who may be attacked, and for whatever else exposes the player. */
    public static void raise(Player player) {
        if (!player.isInsideZone(ZoneId.PVP)) {
            raiseFor(player, GameSettings.PVP.get().flag().afterInnocent());
        }
    }

    public static void raiseFor(Player player, Duration time) {
        final Flag before = flagOf(player);
        FLAG.attach(player, new Flag(before.value(), ClockBridge.gameMillis() + time.toMillis(), before.keepers()));
        if (before.value() == NONE) {
            set(player, STEADY);
        }
        PvpFlagWatch.getInstance().add(player);
    }

    /** Until {@link #release}, as long as the player is in a place or under an effect that shows it to everybody. */
    public static void hold(Player player, Keeper keeper) {
        final Set<Keeper> keepers = new HashSet<>(flagOf(player).keepers());
        keepers.add(keeper);
        keep(player, keepers);
        set(player, STEADY);
    }

    /** The time of a deed runs on. */
    public static void release(Player player, Keeper keeper) {
        final Set<Keeper> keepers = new HashSet<>(flagOf(player).keepers());
        keepers.remove(keeper);
        keep(player, keepers);
        follow(player, ClockBridge.gameMillis());
    }

    private static void keep(Player player, Set<Keeper> keepers) {
        final Flag before = flagOf(player);
        FLAG.attach(player, new Flag(before.value(), before.until(), Set.copyOf(keepers)));
    }

    /** What the client is shown; the time stays as it is. */
    public static void set(Player player, int value) {
        final Flag before = flagOf(player);
        if (before.value() == value) {
            return;
        }
        FLAG.attach(player, new Flag((byte) value, before.until(), before.keepers()));

        player.updateUserInfo();
        if (player.hasSummon()) {
            RelationUpdates.tell(player.getSummon(), player);
        }
        RelationUpdates.tellViewers(player);
    }

    static void follow(Player player, long now) {
        final long left = until(player) - now;
        if (!flagOf(player).keepers().isEmpty()) {
            set(player, STEADY);
        } else if (left < 0) {
            end(player);
        } else {
            set(player, left < BLINKS_FOR ? BLINKING : STEADY);
        }
    }

    public static void end(Player player) {
        leaveTheGame(player);
        set(player, NONE);
        FLAG.detach(player);
    }

    public static void leaveTheGame(Player player) {
        PvpFlagWatch.getInstance().remove(player);
    }

    /** The other one is flagged, and neither is a murderer. */
    static boolean isFairFight(Player player, Player enemy) {
        return (Karma.of(player) == 0) && (Karma.of(enemy) == 0) && (of(enemy) != NONE);
    }
}

/*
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
package app.l2nx.highfive.scripts.custom.events.Elpies;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.event.StartableEvent;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Pack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** A hundred elpies run around a town for two minutes, and each of them drops two things when it is killed. */
@RequiredArgsConstructor
public final class Elpies implements Script, StartableEvent {
    private static final int ELPY = 900100;
    private static final int ELPIES = 100;
    private static final Duration TIME = Duration.ofMinutes(2);

    // Item, the lowest roll of 100 that brings it, least and most of it.
    // @formatter:off
    private static final int[][] CONSUMABLES = {
        {1540, 80, 10, 15}, // Quick Healing Potion
        {1538, 60, 5, 10}, // Blessed Scroll of Escape
        {3936, 40, 5, 10}, // Blessed Scroll of Resurrection
        {6387, 25, 5, 10}, // Blessed Scroll of Resurrection for Pets
        {22025, 15, 5, 10}, // Powerful Healing Potion
        {6622, 10, 1, 1}, // Giant's Codex
        {20034, 5, 1, 1}, // Revita-Pop
        {20004, 0, 1, 1} // Energy Ginseng
    };
    private static final int[][] CRYSTALS = {
        {1458, 80, 50, 100}, // D-grade
        {1459, 60, 40, 80}, // C-grade
        {1460, 40, 30, 60}, // B-grade
        {1461, 20, 20, 30}, // A-grade
        {1462, 0, 10, 20} // S-grade
    };
    // @formatter:on

    private final Drops drops;
    private final EventStarts starts;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final Life world = Lives.begin();
    private final ScriptState<Hunt> hunts = ScriptState.of(Hunt.class, this::noHunt);

    @RequiredArgsConstructor
    private static final class Hunt {
        private final TimerScope course;
        private Pack elpies = new Pack();
        private int stillToCome;
    }

    /** With the corners of the ground they run on. */
    @RequiredArgsConstructor
    private enum Town {
        ADEN("Aden", 146558, 148341, 26622, 28560, -2200),
        DION("Dion", 18564, 19200, 144377, 145782, -3081),
        GLUDIN("Gludin", -84040, -81420, 150257, 151175, -3125),
        HUNTERS_VILLAGE("Hunters Village", 116094, 117141, 75776, 77072, -2700),
        OREN("Oren", 82048, 82940, 53240, 54126, -1490);

        @Getter
        private final String title;

        private final int west;
        private final int east;
        private final int north;
        private final int south;
        private final int z;

        private Location somewhere() {
            final RandomGenerator random = ClockBridge.random();
            return new Location(random.nextInt(west, east + 1), random.nextInt(north, south + 1), z);
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        if (starts.define(on, this)) {
            on.npc(ELPY).kill(this::killed);
        }
    }

    private Hunt noHunt() {
        return new Hunt(timers.with(world));
    }

    private Hunt hunt() {
        return hunts.of(world);
    }

    @Override
    public boolean isRunning() {
        return hunt().course.isRunning();
    }

    @Override
    public void begin() {
        final Hunt hunt = hunt();
        final Town town = Town.values()[ClockBridge.random().nextInt(Town.values().length)];
        hunt.elpies = new Pack();
        hunt.stillToCome = ELPIES;
        for (int i = 0; i < ELPIES; i++) {
            hunt.course.inTurn(() -> {
                hunt.stillToCome--;
                hunt.elpies.add(List.of(spawns.spawnNear(ELPY, town.somewhere())));
            });
        }
        speech.announce(ServerLineShown.announcing(ScriptText.ELPIES_INVADE)
                .text(town.getTitle())
                .number((int) TIME.toMinutes())
                .build());
        hunt.course.after(TIME, this::timeIsUp);
    }

    private void killed(Kill kill) {
        if (!isRunning()) {
            return;
        }
        drop(kill, CONSUMABLES);
        drop(kill, CRYSTALS);
        final Hunt hunt = hunt();
        if (hunt.elpies.fell(kill.npc()) && (hunt.stillToCome == 0)) {
            speech.announce(ServerLineShown.announcement(ScriptText.ELPIES_ALL_KILLED));
            cancel();
        }
    }

    private void drop(Kill kill, int[][] loot) {
        final RandomGenerator random = ClockBridge.random();
        final int roll = random.nextInt(100);
        for (int[] drop : loot) {
            if (roll >= drop[1]) {
                drops.drop(kill.npc(), kill.player(), drop[0], random.nextInt(drop[2], drop[3] + 1));
                return;
            }
        }
    }

    private void timeIsUp() {
        announce(ScriptText.EVENT_TIME_UP);
        cancel();
    }

    @Override
    public void cancel() {
        final Hunt hunt = hunt();
        hunt.course.cancelAll();
        final TimerScope leaving = timers.with(world);
        hunt.elpies.standing().forEach(handle -> leaving.inTurn(() -> takeAway(handle)));
        announce(ScriptText.EVENT_OVER);
    }

    /** The handle may belong to somebody else once its elpy is gone. */
    private void takeAway(int handle) {
        if ((World.findObject(handle) instanceof Npc npc) && (npc.getId() == ELPY)) {
            spawns.despawn(npc);
        }
    }

    private void announce(ScriptText line) {
        speech.announce(
                ServerLineShown.announcing(line).text(ScriptText.NAME_OF_ELPIES).build());
    }
}

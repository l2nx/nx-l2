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
package app.l2nx.highfive.scripts.ai.areas.FantasyIsle.Parade;

import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Four times a day of the game, first at eight in the morning, the artists of the Fantasy Isle walk around it, on five stretches of the
 * way at once.
 *
 * @author JOJO, Mobius
 */
@RequiredArgsConstructor
public final class Parade implements Script {
    private static final int FIRST_HOUR = 8;
    private static final Duration BETWEEN_PARADES = Duration.ofMillis(GameTime.MILLIS_PER_IG_DAY / 4);
    private static final Duration BETWEEN_ROWS = Duration.ofSeconds(5);
    private static final Duration BETWEEN_LOOKS = Duration.ofSeconds(1);
    private static final Duration LONGEST_WALK = Duration.ofMinutes(7);
    private static final int AT_THE_GOAL = 100;
    private static final int NOBODY = 0;

    /** Who walks side by side, row after row. */
    // @formatter:off
    private static final int[][] ROWS = {
        {32379, NOBODY, 32379},
        {32379, NOBODY, 32379},
        {32379, NOBODY, 32379},
        {NOBODY, NOBODY, NOBODY},
        {32380, NOBODY, 32380},
        {32380, 32381, 32380},
        {32380, NOBODY, 32380},
        {32380, 32381, 32380},
        {NOBODY, NOBODY, NOBODY},
        {32382, 32382, 32382},
        {32382, 32383, 32382},
        {32383, 32384, 32383},
        {32383, 32384, 32383},
        {NOBODY, NOBODY, NOBODY},
        {NOBODY, 32385, NOBODY},
        {32385, NOBODY, 32385},
        {NOBODY, 32385, NOBODY},
        {NOBODY, NOBODY, NOBODY},
        {32412, NOBODY, 32411},
        {NOBODY, NOBODY, NOBODY},
        {32421, NOBODY, 32409},
        {32423, NOBODY, 32422},
        {NOBODY, NOBODY, NOBODY},
        {32420, 32419, 32417},
        {32418, NOBODY, 32416},
        {NOBODY, NOBODY, NOBODY},
        {32414, NOBODY, 32414},
        {NOBODY, 32413, NOBODY},
        {32414, NOBODY, 32414},
        {NOBODY, NOBODY, NOBODY},
        {32393, NOBODY, 32394},
        {NOBODY, 32430, NOBODY},
        {32392, NOBODY, 32391},
        {NOBODY, NOBODY, NOBODY},
        {NOBODY, 32404, NOBODY},
        {32403, NOBODY, 32401},
        {NOBODY, NOBODY, NOBODY},
        {NOBODY, 32408, NOBODY},
        {32406, NOBODY, 32407},
        {NOBODY, 32405, NOBODY},
        {NOBODY, NOBODY, NOBODY},
        {32390, 32389, 32387},
        {32388, NOBODY, 32386},
        {NOBODY, NOBODY, NOBODY},
        {NOBODY, 32400, NOBODY},
        {32397, 32398, 32396},
        {NOBODY, NOBODY, NOBODY},
        {NOBODY, 32450, NOBODY},
        {32448, 32449, 32447},
        {NOBODY, NOBODY, NOBODY},
        {32380, NOBODY, 32380},
        {32380, 32381, 32380},
        {32380, NOBODY, 32380},
        {32380, 32381, 32380},
        {NOBODY, NOBODY, NOBODY},
        {32379, NOBODY, 32379},
        {32379, NOBODY, 32379},
        {32379, NOBODY, 32379},
        {NOBODY, NOBODY, NOBODY},
        {NOBODY, 32415, NOBODY},
    };
    // @formatter:on

    private static final List<Stretch> STRETCHES = List.of(
            new Stretch(
                    List.of(
                            place(-54780, -56810, -2015, 49152),
                            place(-54860, -56810, -2015, 49152),
                            place(-54940, -56810, -2015, 49152)),
                    List.of(
                            place(-54780, -57965, -2015, 49152),
                            place(-54860, -57965, -2015, 49152),
                            place(-54940, -57965, -2015, 49152))),
            new Stretch(
                    List.of(
                            place(-55715, -58900, -2015, 32768),
                            place(-55715, -58820, -2015, 32768),
                            place(-55715, -58740, -2015, 32768)),
                    List.of(
                            place(-60850, -58900, -2015, 32768),
                            place(-60850, -58820, -2015, 32768),
                            place(-60850, -58740, -2015, 32768))),
            new Stretch(
                    List.of(
                            place(-61790, -57965, -2015, 16384),
                            place(-61710, -57965, -2015, 16384),
                            place(-61630, -57965, -2015, 16384)),
                    List.of(
                            place(-61790, -53890, -2116, 16384),
                            place(-61710, -53890, -2116, 16384),
                            place(-61630, -53890, -2116, 16384))),
            new Stretch(
                    List.of(
                            place(-60840, -52990, -2108, 0),
                            place(-60840, -53070, -2108, 0),
                            place(-60840, -53150, -2108, 0)),
                    List.of(
                            place(-58620, -52990, -2015, 0),
                            place(-58620, -53070, -2015, 0),
                            place(-58620, -53150, -2015, 0))),
            new Stretch(
                    List.of(
                            place(-57233, -53554, -2015, 57344),
                            place(-57290, -53610, -2015, 57344),
                            place(-57346, -53667, -2015, 57344)),
                    List.of(
                            place(-55338, -55435, -2015, 57344),
                            place(-55395, -55491, -2015, 57344),
                            place(-55451, -55547, -2015, 57344))));

    private final Movements movements;
    private final Spawns spawns;
    private final Timers timers;

    private final Life world = Lives.begin();

    /** From the first place of each column to its last one. */
    private record Stretch(List<Location> starts, List<Location> goals) {}

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(() -> timers.with(world).every(GameTime.until(FIRST_HOUR, 0), BETWEEN_PARADES, this::begin));
    }

    private void begin() {
        final TimerScope parade = timers.with(world);
        for (int i = 0; i < ROWS.length; i++) {
            final int[] row = ROWS[i];
            final Duration start = BETWEEN_ROWS.multipliedBy(i);
            parade.after(start, () -> send(row, LONGEST_WALK.minus(start)));
        }
    }

    private void send(int[] row, Duration untilTheEnd) {
        for (int column = 0; column < row.length; column++) {
            if (row[column] == NOBODY) {
                continue;
            }
            for (Stretch stretch : STRETCHES) {
                final Npc artist = spawns.spawn(row[column], stretch.starts.get(column));
                final Location goal = stretch.goals.get(column);
                movements.runTo(artist, goal);
                final TimerScope walk = timers.with(artist);
                walk.every(BETWEEN_LOOKS, () -> walkOn(artist, goal));
                walk.after(untilTheEnd, () -> spawns.despawn(artist));
            }
        }
    }

    private void walkOn(Npc artist, Location goal) {
        if (artist.calculateDistance2D(goal) < AT_THE_GOAL) {
            spawns.despawn(artist);
        } else if (!artist.isMoving()) {
            movements.moveTo(artist, goal);
        }
    }

    private static Location place(int x, int y, int z, int heading) {
        return new Location(x, y, z, heading);
    }
}

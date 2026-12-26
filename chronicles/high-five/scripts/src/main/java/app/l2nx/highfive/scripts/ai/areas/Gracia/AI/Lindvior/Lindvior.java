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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.Lindvior;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * Every Tuesday and Friday evening Lindvior flies past Keucereus, and two of the alliance see him come.
 *
 * @author nonom
 */
@RequiredArgsConstructor
public final class Lindvior implements Script {
    private static final int CAMERA = 18669;
    private static final int TOMARIS = 32552;
    private static final int ARTIUS = 32559;
    private static final LocalTime TIME = LocalTime.of(18, 58);

    /**
     * {@link TimerScope} refuses a longer timer, which a restart would lose. The day of a visit comes from the calendar at
     * every start, so nothing is stored: the script looks at the clock again.
     */
    private static final Duration LONGEST_TIMER = Duration.ofDays(1);

    private static final int SEEN_FROM = 4_000;
    private static final int LOWEST = 1_100;
    private static final int HIGHEST = 3_100;

    private final Neighbours neighbours;
    private final Scenes scenes;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final Life world = Lives.begin();

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(() -> awaitTheVisitAfter(ZonedDateTime.now(ClockBridge.wallClock())));
    }

    private void awaitTheVisitAfter(ZonedDateTime moment) {
        final ZonedDateTime now = ZonedDateTime.now(ClockBridge.wallClock());
        // The timer may fire a moment early by the clock on the wall, which would bring the same visit again.
        await(visitAfter(now.isAfter(moment) ? now : moment));
    }

    private void await(ZonedDateTime visit) {
        final Duration left = Duration.between(ZonedDateTime.now(ClockBridge.wallClock()), visit);
        if (left.compareTo(LONGEST_TIMER) > 0) {
            timers.with(world).after(LONGEST_TIMER, () -> await(visit));
        } else {
            timers.with(world).after(left, () -> {
                announce();
                awaitTheVisitAfter(visit);
            });
        }
    }

    static ZonedDateTime visitAfter(ZonedDateTime moment) {
        return Stream.of(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY)
                .map(day -> moment.with(TemporalAdjusters.nextOrSame(day)).with(TIME))
                .map(visit -> visit.isAfter(moment) ? visit : visit.plusWeeks(1))
                .min(Comparator.naturalOrder())
                .orElseThrow();
    }

    private void announce() {
        final Npc camera = spawns.find(CAMERA);
        final Npc tomaris = spawns.find(TOMARIS);
        final Npc artius = spawns.find(ARTIUS);
        if ((camera == null) || (tomaris == null) || (artius == null)) {
            return;
        }
        final TimerScope visit = timers.with(world);
        visit.after(
                Duration.ofSeconds(1), () -> speech.shout(tomaris, NpcStringId.HUH_THE_SKY_LOOKS_FUNNY_WHAT_S_THAT));
        visit.after(
                Duration.ofMinutes(1),
                () -> speech.shout(
                        artius,
                        NpcStringId.A_POWERFUL_SUBORDINATE_IS_BEING_HELD_BY_THE_BARRIER_ORB_THIS_REACTION_MEANS));
        visit.after(Duration.ofSeconds(90), () -> speech.shout(tomaris, NpcStringId.BE_CAREFUL_SOMETHING_S_COMING));
        visit.after(Duration.ofMinutes(2), () -> flyPast(camera));
    }

    private void flyPast(Npc camera) {
        final List<Player> watchers = new ArrayList<>();
        neighbours.forEach(camera, SEEN_FROM, Player.class, player -> {
            if ((player.getZ() >= LOWEST) && (player.getZ() <= HIGHEST)) {
                watchers.add(player);
            }
        });
        scenes.forPlayers(watchers).movie(Movie.SC_LINDVIOR);
    }
}

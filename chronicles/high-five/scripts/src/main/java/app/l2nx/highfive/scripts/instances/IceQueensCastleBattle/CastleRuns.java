/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.instances.IceQueensCastleBattle;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import java.time.Duration;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import org.springframework.stereotype.Component;

/** The easy and the hard battle are two templates, and everywhere but at the entry they are one. */
@Component
class CastleRuns {
    private static final int TEMPLATE_ID_EASY = 139;
    private static final int TEMPLATE_ID_HARD = 144;
    private static final Duration A_LINE_STAYS = Duration.ofSeconds(6);
    private static final EntryRule[] RULES = {
        EntryRule.fromLevel(82), EntryRule.near(1_000), EntryRule.noneLocked(TEMPLATE_ID_EASY, TEMPLATE_ID_HARD)
    };

    private final ReflectionScope<Run> easy;
    private final ReflectionScope<Run> hard;

    CastleRuns(Reflections reflections) {
        easy = reflections.of(TEMPLATE_ID_EASY, Run.class, () -> new Run(Run.Mode.EASY));
        hard = reflections.of(TEMPLATE_ID_HARD, Run.class, () -> new Run(Run.Mode.HARD));
    }

    /** The script hears of these NPCs only inside. */
    NpcHooks npc(ScriptRegistration on, int... npcIds) {
        return on.npcWhen(this::isInside, npcIds);
    }

    boolean isInside(WorldObject object) {
        return easy.isInside(object) || hard.isInside(object);
    }

    Run of(WorldObject inside) {
        return scopeOf(inside).of(inside);
    }

    private ReflectionScope<Run> scopeOf(WorldObject inside) {
        return hard.isInside(inside) ? hard : easy;
    }

    EntryOutcome enter(
            Run.Mode mode,
            Player leader,
            List<Player> raid,
            Function<Run, Location> place,
            Predicate<Player> mayBegin) {
        return (mode == Run.Mode.HARD ? hard : easy).enterTogether(leader, raid, place, mayBegin, RULES);
    }

    List<Player> playersInside(WorldObject inside) {
        return scopeOf(inside).playersInside(inside);
    }

    void show(WorldObject inside, NpcStringId line) {
        show(inside, ScreenLineShown.of(line, A_LINE_STAYS));
    }

    void show(WorldObject inside, ViewEvent event) {
        Replication.tell(playersInside(inside), event);
    }

    /** In the order they came, the dead among them. */
    List<Npc> findAll(WorldObject inside, int... npcIds) {
        return scopeOf(inside).findAll(inside, npcIds);
    }

    /** They end with the run. */
    TimerScope timers(WorldObject inside) {
        return scopeOf(inside).timers(inside);
    }

    void openDoor(WorldObject inside, int doorId) {
        scopeOf(inside).openDoor(inside, doorId);
    }

    void closeDoor(WorldObject inside, int doorId) {
        scopeOf(inside).closeDoor(inside, doorId);
    }

    /** Nobody of this run may enter either battle before the reset. */
    void lock(Npc inside) {
        Reentries.lockRunOf(inside);
    }

    /** The run is over, won or lost: who is inside still has some time to go. */
    void close(Npc inside) {
        lock(inside);
        final ReflectionScope<Run> run = scopeOf(inside);
        run.endIn(inside, GameSettings.REFLECTION.get().closesAfter());
        run.closeOnceEmpty(inside);
    }
}

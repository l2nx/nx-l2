/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.warden;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * The dungeons of one quest: behind each warden the same one, in a template of its own.
 *
 * @param <R> what the script keeps for one run
 */
public final class WardenDungeons<R> {
    private final Parties parties;
    private final DungeonRow row;
    private final List<ReflectionScope<R>> dungeons;

    public WardenDungeons(Reflections reflections, Parties parties, DungeonRow row, Class<R> type, Supplier<R> fresh) {
        this.parties = parties;
        this.row = row;
        dungeons = IntStream.range(0, row.wardens().size())
                .mapToObj(number -> reflections.of(row.firstTemplate() + number, type, fresh))
                .toList();
    }

    /** The script hears of these NPCs only inside of one of the dungeons. */
    public NpcHooks npc(ScriptRegistration on, int... npcIds) {
        return on.npcWhen(npc -> find(npc).isPresent(), npcIds);
    }

    public ReflectionScope<R> around(WorldObject inside) {
        return find(inside)
                .orElseThrow(() -> new IllegalStateException(inside + " is in none of the dungeons of " + row));
    }

    private Optional<ReflectionScope<R>> find(WorldObject object) {
        return dungeons.stream().filter(dungeon -> dungeon.isInside(object)).findFirst();
    }

    public int templateOf(Npc warden) {
        return row.firstTemplate() + row.wardens().indexOf(warden.getId());
    }

    /**
     * The party of the leader into a new run, or the leader alone back into their own. Whoever is put out comes to where the leader
     * stands now.
     *
     * @return whether a run has begun: the leader is in it, the others follow
     */
    public boolean enter(Player leader, Npc warden, Location entrance, Predicate<Player> mayBegin, EntryRule... rules) {
        final ReflectionScope<R> dungeon = dungeons.get(row.wardens().indexOf(warden.getId()));
        final Location outside = new Location(leader);
        final EntryOutcome outcome = dungeon.enterTogether(leader, parties.partyOf(leader), entrance, mayBegin, rules);
        if (outcome != EntryOutcome.NEW) {
            return false;
        }

        dungeon.setExit(leader, outside);
        return true;
    }

    /** Those of the party that was let in who are there now: who has joined it later has not fought here. */
    public List<Player> fightersBeside(Npc npc) {
        return around(npc).members(npc).stream()
                .filter(member -> member.getInstanceId() == npc.getInstanceId())
                .toList();
    }
}

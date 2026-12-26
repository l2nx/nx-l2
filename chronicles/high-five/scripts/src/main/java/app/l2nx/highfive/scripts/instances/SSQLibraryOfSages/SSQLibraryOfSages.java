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
package app.l2nx.highfive.scripts.instances.SSQLibraryOfSages;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/**
 * Library of Sages instance zone.
 * @author Adry_85
 */
public final class SSQLibraryOfSages implements Script {
    // NPCs
    private static final int SOPHIA_OUTSIDE = 32596;
    private static final int SOPHIA_IN_THE_LIBRARY = 32861;
    private static final int SOPHIA_UNDERGROUND = 32863;
    private static final int ELCADIA = 32785;
    private static final int[] WITH_A_PAGE = {SOPHIA_IN_THE_LIBRARY, ELCADIA, 32809, 32810, 32811, 32812, 32813};

    private static final Location ENTRANCE = new Location(37063, -49813, -1128);

    private static final Location UNDERGROUND = new Location(37355, -50065, -1127);

    private static final List<NpcStringId> ELCADIA_DIALOGS = List.of(
            NpcStringId.I_MUST_ASK_LIBRARIAN_SOPHIA_ABOUT_THE_BOOK,
            NpcStringId.THIS_LIBRARY_IT_S_HUGE_BUT_THERE_AREN_T_MANY_USEFUL_BOOKS_RIGHT,
            NpcStringId.AN_UNDERGROUND_LIBRARY_I_HATE_DAMP_AND_SMELLY_PLACES,
            NpcStringId.THE_BOOK_THAT_WE_SEEK_IS_CERTAINLY_HERE_SEARCH_INCH_BY_INCH);

    // Misc
    private static final int TEMPLATE_ID = 156;

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final Speech speech;

    private final ReflectionScope<Run> library;

    private static final class Run {
        private int elcadia;
    }

    SSQLibraryOfSages(Reflections reflections, Timers timers, Spawns spawns, Movements movements, Speech speech) {
        library = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.speech = speech;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SOPHIA_OUTSIDE).talk(this::enter);
        for (int npcId : WITH_A_PAGE) {
            library.npc(on, npcId).firstTalk(npcId + ".html");
        }
        library.npc(on, SOPHIA_IN_THE_LIBRARY)
                .link("TELEPORT2", click -> takeBothTo(click, UNDERGROUND))
                .link("exit", this::leave);
        library.npc(on, SOPHIA_UNDERGROUND).link("ENTER", click -> takeBothTo(click, ENTRANCE));
    }

    private void enter(Talk talk) {
        final Player player = talk.player();
        library.enter(player, ENTRANCE);
        if (library.isInside(player)) {
            withElcadia(player, spawns::despawn);
            bringElcadia(player);
        }
    }

    private void bringElcadia(Player player) {
        final Npc elcadia = spawns.spawn(ELCADIA, player.getLocation(), player.getInstanceId());
        library.of(player).elcadia = elcadia.getObjectId();
        timers.with(elcadia, player)
                .every(Duration.ofSeconds(3), Duration.ofSeconds(10), () -> accompany(elcadia, player));
    }

    private void accompany(Npc elcadia, Player player) {
        movements.run(elcadia);
        movements.follow(elcadia, player);
        speech.say(elcadia, ELCADIA_DIALOGS.get(ClockBridge.random().nextInt(ELCADIA_DIALOGS.size())));
    }

    private void takeBothTo(Click click, Location place) {
        movements.teleport(click.player(), place);
        withElcadia(click.npc(), elcadia -> movements.teleport(elcadia, place));
    }

    /** The player may come back until the library closes. */
    private void leave(Click click) {
        movements.teleport(click.player(), ENTRANCE, 0);
        withElcadia(click.npc(), spawns::despawn);
    }

    private void withElcadia(WorldObject inside, Consumer<Npc> action) {
        if (World.findObject(library.of(inside).elcadia) instanceof Npc elcadia) {
            action.accept(elcadia);
        }
    }
}

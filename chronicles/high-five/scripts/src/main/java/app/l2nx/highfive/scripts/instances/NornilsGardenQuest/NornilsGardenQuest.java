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
package app.l2nx.highfive.scripts.instances.NornilsGardenQuest;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00236_SeedsOfChaos.Q00236_SeedsOfChaos;
import java.time.Duration;

/**
 * Nornil's Garden Quest instant zone.
 * @author Zoey76
 */
public final class NornilsGardenQuest implements Script {
    // NPCs
    private static final int VICE_HIERARCH_MAO = 32190;
    private static final int RODENPICULA = 32237;
    private static final int MOTHER_NORNIL = 32239;

    // Location
    private static final Location START = new Location(-119538, 87177, -12592);

    // Misc
    private static final int TEMPLATE_ID = 12;
    private static final Duration REST = Duration.ofSeconds(5);
    private static final String COME_BACK_LATER = "32190-03.html";

    private final Quests quests;
    private final ReflectionScope<Visit> garden;

    private static final class Visit {
        private Location origin;
    }

    NornilsGardenQuest(Reflections reflections, Quests quests) {
        garden = reflections.of(TEMPLATE_ID, Visit.class, Visit::new);
        this.quests = quests;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(VICE_HIERARCH_MAO).link("enter", this::enter);
        for (int npcId : new int[] {RODENPICULA, MOTHER_NORNIL}) {
            on.npc(npcId).firstTalk(talk -> talk.open(npcId + (isCompleted(talk.player()) ? "-02.html" : "-01.html")));
        }
        garden.npc(on, MOTHER_NORNIL).link("exit", this::leave);
    }

    private void enter(Click click) {
        final Player player = click.player();
        if (!Q00236_SeedsOfChaos.isExpectedInTheGarden(quests, player)) {
            click.open(COME_BACK_LATER);
            return;
        }

        final Location origin = player.getLocation();
        garden.enter(player, START);
        // Who belongs to another run is kept out.
        if (!garden.isInside(player)) {
            click.open(COME_BACK_LATER);
            return;
        }

        garden.of(player).origin = origin;
        Q00236_SeedsOfChaos.enterTheGarden(quests, player);
        click.open("32190-02.html");
    }

    private void leave(Click click) {
        final Player player = click.player();
        if (!isCompleted(player)) {
            return;
        }

        final Location origin = garden.of(click.npc()).origin;
        garden.endIn(click.npc(), REST);
        garden.closeOnceEmpty(click.npc());
        garden.leave(player, origin);
        click.open("32239-03.html");
    }

    private boolean isCompleted(Player player) {
        return quests.of(player, Q00236_SeedsOfChaos.class).isCompleted();
    }
}

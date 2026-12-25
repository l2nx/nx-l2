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
package app.l2nx.highfive.scripts.quests.Q00279_TargetOfOpportunity;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Target of Opportunity (279)
 * @author GKR
 */
@RequiredArgsConstructor
public final class Q00279_TargetOfOpportunity implements Script {
    // NPCs
    private static final int JERIAN = 32302;
    private static final int COSMIC_SCOUT = 22373;
    private static final int COSMIC_WATCHER = 22374;
    private static final int COSMIC_PRIEST = 22375;
    private static final int COSMIC_LORD = 22376;

    // Items
    private static final int[] SEAL_COMPONENTS = {15517, 15518, 15519, 15520};
    private static final int[] SEAL_BREAKERS = {15515, 15516};
    private static final Map<Integer, Integer> COMPONENT_OF = Map.of(
            COSMIC_SCOUT, SEAL_COMPONENTS[0],
            COSMIC_WATCHER, SEAL_COMPONENTS[1],
            COSMIC_PRIEST, SEAL_COMPONENTS[2],
            COSMIC_LORD, SEAL_COMPONENTS[3]);

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final double COMPONENT_CHANCE = 0.311;

    private static final int COLLECT_THE_COMPONENTS = 1;
    private static final int BRING_THE_COMPONENTS = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 279).items(SEAL_COMPONENTS);

        quest.start(JERIAN)
                .requires(Q00279_TargetOfOpportunity::isSeasoned, "32302-02.html")
                .offer("32302-01.htm")
                .pages("32302-03.htm", "32302-04.htm")
                .accept("32302-05.html");
        quest.talk(JERIAN)
                .atStep(COLLECT_THE_COMPONENTS, BRING_THE_COMPONENTS)
                .run(talk -> talk.open(hasAllComponents(talk.player()) ? "32302-07.html" : "32302-06.html"));
        quest.link(JERIAN, "32302-08.html")
                .atStep(COLLECT_THE_COMPONENTS, BRING_THE_COMPONENTS)
                .run(this::assembleTheBreakers);

        // Also at the next step: who has lost a component since then finds it again.
        COMPONENT_OF.forEach((monster, component) -> quest.kill(monster)
                .atStep(COLLECT_THE_COMPONENTS, BRING_THE_COMPONENTS)
                .byRandomMember(player -> !items.has(player, component))
                .run(kill -> find(kill, component)));
    }

    private static boolean isSeasoned(Player player) {
        return player.getLevel() >= MIN_LEVEL;
    }

    private boolean hasAllComponents(Player player) {
        return items.hasAll(player, SEAL_COMPONENTS);
    }

    private void find(QuestKill kill, int component) {
        if (items.collectUntil(kill.player(), kill.npc(), component, 1, 1, COMPONENT_CHANCE, this::hasAllComponents)) {
            kill.progress().advanceQuietlyTo(BRING_THE_COMPONENTS);
        }
    }

    private void assembleTheBreakers(QuestClick click) {
        if (!isSeasoned(click.player()) || !hasAllComponents(click.player())) {
            click.openNothingHere();
            return;
        }

        for (int breaker : SEAL_BREAKERS) {
            items.give(click.player(), breaker, 1);
        }
        click.progress().finishRepeatable();
        click.open("32302-08.html");
    }
}

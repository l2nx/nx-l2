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
package app.l2nx.highfive.scripts.quests.Q00654_JourneyToASettlement;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00119_LastImperialPrince.Q00119_LastImperialPrince;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Journey to a Settlement (654)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00654_JourneyToASettlement implements Script {
    // NPC
    private static final int NAMELESS_SPIRIT = 31453;

    // Items
    private static final int ANTELOPE_SKIN = 8072;
    private static final int FRINTEZZAS_SCROLL = 8073;

    // Misc
    private static final int MIN_LEVEL = 74;

    private static final Map<Integer, Double> CHANCES_OF_A_SKIN = Map.of(
            21294, 0.840, // Canyon Antelope
            21295, 0.893); // Canyon Antelope Slave

    private static final int HEAR_THE_SPIRIT = 1;
    private static final int HUNT = 2;
    private static final int RETURN = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 654).items(ANTELOPE_SKIN);

        quest.start(NAMELESS_SPIRIT)
                .requires(this::mayHearTheSpirit, "31453-04.htm")
                .offer("31453-01.htm")
                .accept("31453-02.htm");
        quest.talk(NAMELESS_SPIRIT).atStep(HEAR_THE_SPIRIT).run(talk -> {
            talk.progress().advanceTo(HUNT);
            talk.open("31453-03.html");
        });
        quest.link(NAMELESS_SPIRIT, "31453-03.html").atStep(HEAR_THE_SPIRIT).run(click -> {
            click.progress().advanceTo(HUNT);
            click.open("31453-03.html");
        });
        quest.talk(NAMELESS_SPIRIT).atStep(HUNT).open("31453-05.html");
        quest.talk(NAMELESS_SPIRIT).atStep(RETURN).open("31453-06.html");
        quest.link(NAMELESS_SPIRIT, "31453-07.html").atStep(RETURN).run(this::reward);

        CHANCES_OF_A_SKIN.forEach((antelope, chance) ->
                quest.kill(antelope).atStep(HUNT).byRandomMember().run(kill -> skin(kill, chance)));
    }

    private boolean mayHearTheSpirit(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q00119_LastImperialPrince.class).isCompleted();
    }

    private void skin(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), ANTELOPE_SKIN, 1, 1, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestClick click) {
        if (items.has(click.player(), ANTELOPE_SKIN)) {
            items.give(click.player(), FRINTEZZAS_SCROLL, 1);
            click.progress().finishRepeatable();
            click.open("31453-07.html");
        }
    }
}

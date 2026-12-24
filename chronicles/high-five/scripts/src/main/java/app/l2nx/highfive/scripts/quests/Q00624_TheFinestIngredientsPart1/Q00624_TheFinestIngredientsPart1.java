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
package app.l2nx.highfive.scripts.quests.Q00624_TheFinestIngredientsPart1;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * The Finest Ingredients - Part 1.
 * @author Citizen, jurchiks, xban1x
 */
@RequiredArgsConstructor
public final class Q00624_TheFinestIngredientsPart1 implements Script {
    // NPC
    private static final int JEREMY = 31521;

    // Items
    private static final int TRUNK_OF_NEPENTHES = 7202;
    private static final int FOOT_OF_BANDERSNATCHLING = 7203;
    private static final int SECRET_SPICE = 7204;

    // Monsters
    private static final Map<Integer, Integer> INGREDIENTS = Map.of(
            21314, FOOT_OF_BANDERSNATCHLING, // Hot Springs Bandersnatchling
            21317, SECRET_SPICE, // Hot Springs Atroxspawn
            21319, TRUNK_OF_NEPENTHES, // Hot Springs Nepenthes
            21321, SECRET_SPICE); // Hot Springs Atrox

    // Rewards
    private static final int ICE_CRYSTAL = 7080;
    private static final int SOY_SAUCE_JAR = 7205;

    // Misc
    private static final int MIN_LEVEL = 73;
    private static final int TROPHIES_OF_A_KIND = 50;
    private static final int TROPHIES_IN_ALL = 150;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 624).items(TRUNK_OF_NEPENTHES, FOOT_OF_BANDERSNATCHLING, SECRET_SPICE);

        quest.start(JEREMY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31521-00.htm")
                .offer("31521-01.htm")
                .accept("31521-02.htm");
        quest.talk(JEREMY).atStep(COLLECT).open("31521-03.html");
        quest.talk(JEREMY).atStep(RETURN).open("31521-04.html");
        quest.link(JEREMY, "31521-05.html").atStep(RETURN).run(this::reward);

        INGREDIENTS.forEach((monster, item) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, item)));
    }

    private void collect(QuestKill kill, int item) {
        final Player player = kill.player();
        final long held = items.count(player, item);
        if (held < TROPHIES_OF_A_KIND) {
            // The last of a kind has a fanfare of its own, so the sound is not left to the collecting.
            final boolean last = items.collect(player, kill.npc(), item, 1, 1, TROPHIES_OF_A_KIND, 1, false);
            if (items.count(player, item) > held) {
                player.tell(new SoundPlayed(last ? "ItemSound.quest_fanfare_middle" : "ItemSound.quest_itemget"));
            }
        }
        if (hasAll(player)) {
            kill.progress().advanceTo(RETURN);
        }
    }

    private void reward(QuestClick click) {
        if (!hasAll(click.player())) {
            click.open("31521-06.html");
            return;
        }

        items.give(click.player(), ICE_CRYSTAL, 1);
        items.give(click.player(), SOY_SAUCE_JAR, 1);
        click.progress().finishRepeatable();
        click.open("31521-05.html");
    }

    private boolean hasAll(Player player) {
        return (items.count(player, TRUNK_OF_NEPENTHES)
                        + items.count(player, FOOT_OF_BANDERSNATCHLING)
                        + items.count(player, SECRET_SPICE))
                >= TROPHIES_IN_ALL;
    }
}

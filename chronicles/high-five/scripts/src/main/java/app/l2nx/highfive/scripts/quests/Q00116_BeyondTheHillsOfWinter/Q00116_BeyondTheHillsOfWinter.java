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
package app.l2nx.highfive.scripts.quests.Q00116_BeyondTheHillsOfWinter;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Beyond the Hills of Winter (116)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00116_BeyondTheHillsOfWinter implements Script {
    // NPCs
    private static final int FILAUR = 30535;
    private static final int OBI = 32052;

    // Items
    private static final int THIEF_KEY = 1661;
    private static final int BANDAGE = 1833;
    private static final int ENERGY_STONE = 5589;
    private static final int SUPPLYING_GOODS = 8098;

    // Reward
    private static final int SOULSHOT_D = 1463;

    // Misc
    private static final int MIN_LEVEL = 30;
    private static final List<ItemHolder> SUPPLIES =
            List.of(Items.item(BANDAGE, 20), Items.item(ENERGY_STONE, 5), Items.item(THIEF_KEY, 10));

    private static final int GATHER = 1;
    private static final int DELIVER = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 116).items(SUPPLYING_GOODS);

        quest.start(FILAUR)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30535-03.htm")
                .offer("30535-01.htm")
                .accept("30535-02.htm");
        quest.talk(FILAUR)
                .atStep(GATHER)
                .run(talk -> talk.open(hasSupplies(talk.player()) ? "30535-04.html" : "30535-06.html"));
        quest.link(FILAUR, "30535-05.html").atStep(GATHER).run(click -> {
            if (!items.take(click.player(), SUPPLIES)) {
                click.open("30535-06.html");
                return;
            }

            click.progress().advanceTo(DELIVER);
            items.give(click.player(), SUPPLYING_GOODS, 1);
            click.open("30535-05.html");
        });
        quest.giveAgain(items, FILAUR, SUPPLYING_GOODS, DELIVER);
        quest.talk(FILAUR).atStep(DELIVER).open("30535-07.html");

        quest.talk(OBI).atStep(DELIVER).run(this::meetObi);
        quest.link(OBI, "32052-02.html").atStep(DELIVER).open();
        quest.link(OBI, "MATERIAL").atStep(DELIVER).run(click -> {
            items.reward(click.player(), SOULSHOT_D, 1740);
            complete(click);
        });
        quest.link(OBI, "ADENA").atStep(DELIVER).run(click -> {
            items.rewardAdena(click.player(), 17387);
            complete(click);
        });
    }

    private boolean hasSupplies(Player player) {
        return SUPPLIES.stream().allMatch(supply -> items.count(player, supply.getId()) >= supply.getCount());
    }

    private void meetObi(QuestTalk talk) {
        if (items.has(talk.player(), SUPPLYING_GOODS)) {
            talk.open("32052-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void complete(QuestClick click) {
        quests.rewardExperience(click.player(), 82792, 4981);
        click.progress().finish();
        click.open("32052-03.html");
    }
}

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
package app.l2nx.highfive.scripts.quests.Q00289_NoMoreSoupForYou;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00252_ItSmellsDelicious.Q00252_ItSmellsDelicious;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * No More Soup For You (289)
 * @author kostantinos
 */
@RequiredArgsConstructor
public final class Q00289_NoMoreSoupForYou implements Script {
    // NPC
    private static final int STAN = 30200;

    // Item
    private static final int SOUP = 15712;

    // Monsters
    private static final int[] MONSTERS = {18908, 22779, 22786, 22787, 22788};

    // Rewards
    private static final List<ItemHolder> WEAPONS = List.of(
            Items.item(10377, 1),
            Items.item(10401, 1),
            Items.item(10401, 2),
            Items.item(10401, 3),
            Items.item(10401, 4),
            Items.item(10401, 5),
            Items.item(10401, 6));

    private static final List<ItemHolder> ARMORS = List.of(
            Items.item(15812, 1),
            Items.item(15813, 1),
            Items.item(15814, 1),
            Items.item(15791, 1),
            Items.item(15787, 1),
            Items.item(15784, 1),
            Items.item(15781, 1),
            Items.item(15778, 1),
            Items.item(15775, 1),
            Items.item(15774, 5),
            Items.item(15773, 5),
            Items.item(15772, 5),
            Items.item(15693, 5),
            Items.item(15657, 5),
            Items.item(15654, 5),
            Items.item(15651, 5),
            Items.item(15648, 5),
            Items.item(15645, 5));

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final int SOUP_OF_A_KILL = 5;
    private static final int WEAPON_PRICE = 500;
    private static final int ARMOR_PRICE = 100;
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 289);

        quest.start(STAN)
                .requires(this::mayStart, "30200-00.htm")
                .offer("30200-01.htm")
                .pages("30200-02.htm")
                .accept("30200-03.htm");
        quest.talk(STAN).atAnyStep().run(this::greet);
        quest.link(STAN, "30200-05.htm").atAnyStep().run(click -> trade(click, WEAPON_PRICE, WEAPONS));
        quest.link(STAN, "30200-06.htm").atAnyStep().run(click -> trade(click, ARMOR_PRICE, ARMORS));

        quest.kill(MONSTERS).atAnyStep().byKiller().run(this::collect);
    }

    private boolean mayStart(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q00252_ItSmellsDelicious.class).isCompleted();
    }

    private void collect(QuestKill kill) {
        items.collect(kill.player(), kill.npc(), SOUP, SOUP_OF_A_KILL, NO_LIMIT);
    }

    private void greet(QuestTalk talk) {
        talk.open(items.count(talk.player(), SOUP) < ARMOR_PRICE ? "30200-03.htm" : "30200-04.htm");
    }

    private void trade(QuestClick click, int price, List<ItemHolder> rewards) {
        if (items.count(click.player(), SOUP) < price) {
            click.open("30200-07.htm");
            return;
        }

        final ItemHolder reward = rewards.get(ClockBridge.random().nextInt(rewards.size()));
        items.give(click.player(), reward.getId(), reward.getCount());
        items.take(click.player(), SOUP, price);
        quests.playMilestone(click.player());
        click.open("30200-04.htm");
    }
}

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
package app.l2nx.highfive.scripts.quests.Q00644_GraveRobberAnnihilation;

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
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Grave Robber Annihilation (644)
 * @author netvirus
 */
@RequiredArgsConstructor
public final class Q00644_GraveRobberAnnihilation implements Script {
    // NPC
    private static final int KARUDA = 32017;

    // Item
    private static final int ORC_GOODS = 8088;

    // Misc
    private static final int MIN_LEVEL = 20;
    private static final int REQUIRED_GOODS_COUNT = 120;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_GOODS = Map.of(
            22003, 0.714, // Grave Robber Scout
            22004, 0.841, // Grave Robber Lookout
            22005, 0.778, // Grave Robber Ranger
            22006, 0.746, // Grave Robber Guard
            22008, 0.810); // Grave Robber Fighter

    // Rewards
    private static final Map<String, ItemHolder> REWARDS = Map.of(
            "varnish", Items.item(1865, 30), // Varnish
            "animalskin", Items.item(1867, 40), // Animal Skin
            "animalbone", Items.item(1872, 40), // Animal Bone
            "charcoal", Items.item(1871, 30), // Charcoal
            "coal", Items.item(1870, 30), // Coal
            "ironore", Items.item(1869, 30)); // Iron Ore

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 644).items(ORC_GOODS);

        quest.start(KARUDA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32017-02.htm")
                .offer("32017-01.htm")
                .accept("32017-03.htm");
        quest.talk(KARUDA).atAnyStep().run(this::report);
        quest.link(KARUDA, "32017-06.html").atStep(RETURN).run(this::handOver);
        REWARDS.forEach(
                (event, reward) -> quest.link(KARUDA, event).atStep(RETURN).run(click -> reward(click, reward)));

        CHANCES_OF_GOODS.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), ORC_GOODS, 1, REQUIRED_GOODS_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void report(QuestTalk talk) {
        talk.open(talk.progress().isAtStep(RETURN) && hasTheGoods(talk.player()) ? "32017-04.html" : "32017-05.html");
    }

    private void handOver(QuestClick click) {
        if (hasTheGoods(click.player())) {
            click.open("32017-06.html");
        }
    }

    private void reward(QuestClick click, ItemHolder reward) {
        items.reward(click.player(), reward.getId(), reward.getCount());
        click.progress().finishRepeatable();
        click.open("32017-07.html");
    }

    private boolean hasTheGoods(Player player) {
        return items.count(player, ORC_GOODS) >= REQUIRED_GOODS_COUNT;
    }
}

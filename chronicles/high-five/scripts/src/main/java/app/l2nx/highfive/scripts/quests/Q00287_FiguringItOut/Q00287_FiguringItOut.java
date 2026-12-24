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
package app.l2nx.highfive.scripts.quests.Q00287_FiguringItOut;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00250_WatchWhatYouEat.Q00250_WatchWhatYouEat;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Figuring It Out! (287)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00287_FiguringItOut implements Script {
    // NPC
    private static final int LAKI = 32742;

    // Item
    private static final int VIAL_OF_TANTA_BLOOD = 15499;

    // Chances in a thousand, by the monster
    private static final Map<Integer, Integer> MONSTERS = Map.of(
            22768, 509, // Tanta Lizardman Scout
            22769, 689, // Tanta Lizardman Warrior
            22770, 123, // Tanta Lizardman Soldier
            22771, 159, // Tanta Lizardman Berserker
            22772, 739, // Tanta Lizardman Archer
            22773, 737, // Tanta Lizardman Magician
            22774, 261); // Tanta Lizardman Summoner

    // Rewards
    private static final List<ItemHolder> MOIRAI = List.of(
            Items.item(15776, 1),
            Items.item(15779, 1),
            Items.item(15782, 1),
            Items.item(15785, 1),
            Items.item(15788, 1),
            Items.item(15812, 1),
            Items.item(15813, 1),
            Items.item(15814, 1),
            Items.item(15646, 5),
            Items.item(15649, 5),
            Items.item(15652, 5),
            Items.item(15655, 5),
            Items.item(15658, 5),
            Items.item(15772, 1),
            Items.item(15773, 1),
            Items.item(15774, 1));

    private static final List<ItemHolder> ICARUS = List.of(
            Items.item(10381, 1),
            Items.item(10405, 1),
            Items.item(10405, 4),
            Items.item(10405, 4),
            Items.item(10405, 6));

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final int MOIRAI_PRICE = 100;
    private static final int ICARUS_PRICE = 500;
    private static final int NO_LIMIT = 0;

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 287).items(VIAL_OF_TANTA_BLOOD);

        quest.start(LAKI)
                .requires(this::mayStart, "32742-14.htm")
                .offer("32742-01.htm")
                .pages("32742-02.htm")
                .accept("32742-03.htm");
        quest.talk(LAKI).atAnyStep().run(this::greet);
        quest.link(LAKI, "Icarus")
                .atAnyStep()
                .run(click -> trade(click, ICARUS_PRICE, ICARUS, "32742-06.html", "32742-07.html"));
        quest.link(LAKI, "Moirai")
                .atAnyStep()
                .run(click -> trade(click, MOIRAI_PRICE, MOIRAI, "32742-08.html", "32742-09.html"));
        quest.link(LAKI, "32742-10.html").atAnyStep().open();
        quest.link(LAKI, "32742-11.html").atAnyStep().run(this::askToStay);
        quest.link(LAKI, "32742-13.html").atAnyStep().run(click -> quit(click, "32742-13.html"));

        MONSTERS.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private boolean mayStart(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q00250_WatchWhatYouEat.class).isCompleted();
    }

    private void collect(QuestKill kill, int chance) {
        items.collect(kill.player(), kill.npc(), VIAL_OF_TANTA_BLOOD, 1, NO_LIMIT, chance / 1000.0);
    }

    private void greet(QuestTalk talk) {
        talk.open(items.count(talk.player(), VIAL_OF_TANTA_BLOOD) < MOIRAI_PRICE ? "32742-04.html" : "32742-05.html");
    }

    private void trade(QuestClick click, int price, List<ItemHolder> rewards, String paidPage, String shortPage) {
        if (items.count(click.player(), VIAL_OF_TANTA_BLOOD) < price) {
            click.open(shortPage);
            return;
        }

        final ItemHolder reward = rewards.get(ClockBridge.random().nextInt(rewards.size()));
        items.give(click.player(), reward.getId(), reward.getCount());
        items.take(click.player(), VIAL_OF_TANTA_BLOOD, price);
        click.player().tell(new SoundPlayed("ItemSound.quest_finish"));
        click.open(paidPage);
    }

    private void askToStay(QuestClick click) {
        if (items.has(click.player(), VIAL_OF_TANTA_BLOOD)) {
            click.open("32742-11.html");
        } else {
            quit(click, "32742-12.html");
        }
    }

    private void quit(QuestClick click, String page) {
        click.progress().finishRepeatable();
        click.open(page);
    }
}

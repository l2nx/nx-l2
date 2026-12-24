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
package app.l2nx.highfive.scripts.quests.Q00278_HomeSecurity;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;

/**
 * Home Security (278)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00278_HomeSecurity implements Script {
    // NPC
    private static final int TUNATUN = 31537;

    // Monsters
    private static final int FARM_RAVAGER = 18905;
    private static final int FARM_BANDIT = 18906;
    private static final int BEAST_DEVOURER = 18907;

    // Item
    private static final int SEL_MAHUM_MANE = 15531;

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final int SEL_MAHUM_MANE_COUNT = 300;
    private static final double CHANCE = 0.85;

    private static final int HUNT = 1;
    private static final int RETURN = 2;

    // By the upper bound of a draw of 100
    private static final TreeMap<Integer, ItemHolder> REWARDS = new TreeMap<>();

    static {
        REWARDS.put(10, Items.item(960, 1));
        REWARDS.put(19, Items.item(960, 2));
        REWARDS.put(27, Items.item(960, 3));
        REWARDS.put(34, Items.item(960, 4));
        REWARDS.put(40, Items.item(960, 5));
        REWARDS.put(45, Items.item(960, 6));
        REWARDS.put(49, Items.item(960, 7));
        REWARDS.put(52, Items.item(960, 8));
        REWARDS.put(54, Items.item(960, 9));
        REWARDS.put(55, Items.item(960, 10));
        REWARDS.put(75, Items.item(9553, 1));
        REWARDS.put(90, Items.item(9553, 2));
        REWARDS.put(100, Items.item(959, 1));
    }

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 278).items(SEL_MAHUM_MANE);

        quest.start(TUNATUN)
                .offer("31537-01.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "31537-03.html")
                .link("31537-02.htm", player -> player.getLevel() >= MIN_LEVEL ? "31537-02.htm" : "31537-03.html")
                .accept("31537-04.htm");
        quest.talk(TUNATUN).atStep(HUNT).open("31537-06.html");
        quest.talk(TUNATUN).atStep(RETURN).run(this::greet);
        quest.link(TUNATUN, "31537-07.html").atStep(RETURN).run(this::reward);

        quest.kill(FARM_RAVAGER).atStep(HUNT).byRandomMember().run(this::collectFromRavager);
        quest.kill(FARM_BANDIT, BEAST_DEVOURER).atStep(HUNT).byRandomMember().run(this::collectOne);
    }

    private void collectFromRavager(QuestKill kill) {
        final int count = ClockBridge.random().nextInt(1000) < 486
                ? ClockBridge.random().nextInt(6) + 1
                : ClockBridge.random().nextInt(5) + 1;
        if (items.collect(kill.player(), kill.npc(), SEL_MAHUM_MANE, count, SEL_MAHUM_MANE_COUNT)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void collectOne(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), SEL_MAHUM_MANE, 1, SEL_MAHUM_MANE_COUNT, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void greet(QuestTalk talk) {
        talk.open(
                items.count(talk.player(), SEL_MAHUM_MANE) < SEL_MAHUM_MANE_COUNT ? "31537-06.html" : "31537-05.html");
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), SEL_MAHUM_MANE) < SEL_MAHUM_MANE_COUNT) {
            return;
        }

        final ItemHolder reward =
                REWARDS.higherEntry(ClockBridge.random().nextInt(100)).getValue();
        items.give(click.player(), reward.getId(), reward.getCount());
        click.progress().finishRepeatable();
        click.open("31537-07.html");
    }
}

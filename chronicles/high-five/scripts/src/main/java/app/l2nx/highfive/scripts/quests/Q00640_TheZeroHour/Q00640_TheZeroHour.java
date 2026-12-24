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
package app.l2nx.highfive.scripts.quests.Q00640_TheZeroHour;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00109_InSearchOfTheNest.Q00109_InSearchOfTheNest;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The Zero Hour (640)<br>
 * @author Sacrifice
 */
@RequiredArgsConstructor
public final class Q00640_TheZeroHour implements Script {
    // NPCs
    private static final int KAHMAN = 31554;
    /** Settles the quests of hunting grounds that have changed, for who still has one. */
    private static final int NEWS_INFORMER = 32648;

    // Monsters
    private static final int[] MONSTERS_TO_HUNT = {
        22617, // Spiked Stakato
        22618, // Spiked Stakato Worker
        22619, // Spiked Stakato Guard
        22620, // Female Spiked Stakato
        22621, // Male Spiked Stakato
        22622, // Male Spiked Stakato
        22623, // Spiked Stakato Sorcerer
        22625, // Cannibalistic Stakato Leader
        22626, // Cannibalistic Stakato Leader
        22627, // Spiked Stakato Soldier
        22628, // Spiked Stakato Drone
        22629, // Spiked Stakato Captain
        22630, // Spike Stakato Nurse
        22631, // Spike Stakato Nurse
        22633 // Spiked Stakato Shaman
    };

    // Item
    private static final int FANG_OF_STAKATO = 8085;

    // Misc
    private static final int MIN_LEVEL = 66;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;

    @Builder(toBuilder = true)
    private record Reward(int fangs, int itemId, int count) {}

    private static final Map<String, Reward> REWARDS = Map.of(
            "1", Reward.builder().fangs(12).itemId(4042).count(1).build(), // Enria
            "2", Reward.builder().fangs(6).itemId(4043).count(1).build(), // Asofe
            "3", Reward.builder().fangs(6).itemId(4044).count(1).build(), // Thons
            "4", Reward.builder().fangs(81).itemId(1887).count(10).build(), // Varnish of Purity
            "5", Reward.builder().fangs(33).itemId(1888).count(5).build(), // Synthetic Cokes
            "6", Reward.builder().fangs(30).itemId(1889).count(10).build(), // Compound Braid
            "7", Reward.builder().fangs(150).itemId(5550).count(10).build(), // Durable Metal Plate
            "8", Reward.builder().fangs(131).itemId(1890).count(10).build(), // Mithril Alloy
            "9", Reward.builder().fangs(123).itemId(1893).count(5).build()); // Oriharukon

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 640).items(FANG_OF_STAKATO);

        quest.start(KAHMAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31554-00.htm")
                .requires(
                        player -> quests.of(player, Q00109_InSearchOfTheNest.class)
                                .isCompleted(),
                        "31554-10.htm")
                .offer("31554-01.htm")
                .accept("31554-02.htm");
        for (int npc : new int[] {KAHMAN, NEWS_INFORMER}) {
            quest.talk(npc).atStep(HUNT).run(this::report);
            quest.link(npc, "31554-05.htm", "31554-07.htm").atAnyStep().open();
            quest.link(npc, "31554-08.htm").atAnyStep().run(this::quit);
            REWARDS.forEach(
                    (event, reward) -> quest.link(npc, event).atAnyStep().run(click -> exchange(click, reward)));
        }

        quest.kill(MONSTERS_TO_HUNT).atAnyStep().byRandomMember().run(this::collect);
    }

    private void collect(QuestKill kill) {
        items.collect(kill.player(), kill.npc(), FANG_OF_STAKATO, 1, NO_LIMIT);
    }

    private void report(QuestTalk talk) {
        talk.open(items.has(talk.player(), FANG_OF_STAKATO) ? "31554-04.htm" : "31554-03.htm");
    }

    private void exchange(QuestClick click, Reward reward) {
        if (!items.take(click.player(), FANG_OF_STAKATO, reward.fangs())) {
            click.open("31554-07.htm");
            return;
        }

        items.reward(click.player(), reward.itemId(), reward.count());
        click.open("31554-09.htm");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("31554-08.htm");
    }
}

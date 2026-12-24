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
package app.l2nx.highfive.scripts.quests.Q00292_BrigandsSweep;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Brigands Sweep (292)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00292_BrigandsSweep implements Script {
    // NPCs
    private static final int SPIRON = 30532;
    private static final int BALANKI = 30533;

    // Items
    private static final int GOBLIN_NECKLACE = 1483;
    private static final int GOBLIN_PENDANT = 1484;
    private static final int GOBLIN_LORD_PENDANT = 1485;
    private static final int SUSPICIOUS_MEMO = 1486;
    private static final int SUSPICIOUS_CONTRACT = 1487;

    // Monsters
    private static final Map<Integer, Integer> TROPHIES = Map.of(
            20322, GOBLIN_NECKLACE, // Goblin Brigand
            20323, GOBLIN_PENDANT, // Goblin Brigand Leader
            20324, GOBLIN_NECKLACE, // Goblin Brigand Lieutenant
            20327, GOBLIN_NECKLACE, // Goblin Snooper
            20528, GOBLIN_LORD_PENDANT); // Goblin Lord

    // Misc
    private static final int MIN_LEVEL = 5;
    private static final int MEMOS = 3;
    private static final int NO_LIMIT = 0;

    private static final int GOBLIN_HUNTING = 1;
    private static final int SUSPICIOUS_CONTRACT_FOUND = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 292)
                .items(GOBLIN_NECKLACE, GOBLIN_PENDANT, GOBLIN_LORD_PENDANT, SUSPICIOUS_MEMO, SUSPICIOUS_CONTRACT);

        quest.start(SPIRON)
                .requires(player -> player.getRace() == Race.DWARF, "30532-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30532-01.htm")
                .offer("30532-02.htm")
                .accept("30532-03.htm");
        quest.talk(SPIRON).atAnyStep().run(this::reward);
        quest.talk(BALANKI).atAnyStep().run(this::buyContract);
        quest.link(SPIRON, "30532-06.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("30532-06.html");
        });
        quest.link(SPIRON, "30532-07.html").atAnyStep().open();

        TROPHIES.forEach(
                (monster, trophy) -> quest.kill(monster).atAnyStep().byKiller().run(kill -> collect(kill, trophy)));
    }

    private void collect(QuestKill kill, int trophy) {
        final int roll = ClockBridge.random().nextInt(10);
        if (roll > 5) {
            items.collect(kill.player(), kill.npc(), trophy, 1, NO_LIMIT);
        } else if ((roll == 5)
                && kill.progress().isAtStep(GOBLIN_HUNTING)
                && !items.has(kill.player(), SUSPICIOUS_CONTRACT)) {
            collectMemo(kill);
        }
    }

    private void collectMemo(QuestKill kill) {
        final boolean allFound = items.collect(kill.player(), kill.npc(), SUSPICIOUS_MEMO, 1, 1, MEMOS, 1, false);
        quests.playFound(kill.player());
        if (allFound) {
            items.give(kill.player(), SUSPICIOUS_CONTRACT, 1);
            items.takeAll(kill.player(), SUSPICIOUS_MEMO);
            kill.progress().advanceTo(SUSPICIOUS_CONTRACT_FOUND);
        }
    }

    private void reward(QuestTalk talk) {
        final long necklaces = items.count(talk.player(), GOBLIN_NECKLACE);
        final long pendants = items.count(talk.player(), GOBLIN_PENDANT);
        final long lordPendants = items.count(talk.player(), GOBLIN_LORD_PENDANT);
        final long sum = necklaces + pendants + lordPendants;
        final long memos = items.count(talk.player(), SUSPICIOUS_MEMO);
        final boolean contract = items.has(talk.player(), SUSPICIOUS_CONTRACT);
        if (sum > 0) {
            items.rewardAdena(
                    talk.player(), (necklaces * 12) + (pendants * 36) + (lordPendants * 33) + (sum >= 10 ? 1000 : 0));
            items.takeAll(talk.player(), GOBLIN_NECKLACE, GOBLIN_PENDANT, GOBLIN_LORD_PENDANT);
        }

        if (memos == 1) {
            talk.open("30532-08.html");
        } else if (memos >= 2) {
            talk.open("30532-09.html");
        } else if (contract) {
            // Paid apart from the necklaces, as on retail.
            items.rewardAdena(talk.player(), 1120);
            items.takeAll(talk.player(), SUSPICIOUS_CONTRACT);
            talk.open("30532-10.html");
        } else {
            talk.open(sum > 0 ? "30532-05.html" : "30532-04.html");
        }
    }

    private void buyContract(QuestTalk talk) {
        if (!items.has(talk.player(), SUSPICIOUS_CONTRACT)) {
            talk.open("30533-01.html");
            return;
        }

        items.rewardAdena(talk.player(), 620);
        items.takeAll(talk.player(), SUSPICIOUS_CONTRACT);
        talk.open("30533-02.html");
    }
}

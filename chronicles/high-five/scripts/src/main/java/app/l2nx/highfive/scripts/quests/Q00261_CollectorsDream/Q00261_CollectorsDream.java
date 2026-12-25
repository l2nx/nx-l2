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
package app.l2nx.highfive.scripts.quests.Q00261_CollectorsDream;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import lombok.RequiredArgsConstructor;

/**
 * Collector's Dream (261)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00261_CollectorsDream implements Script {
    // NPC
    private static final int ALSHUPES = 30222;

    // Monsters
    private static final int[] MONSTERS = {
        20308, // Hook Spider
        20460, // Crimson Spider
        20466, // Pincer Spider
    };

    // Item
    private static final int SPIDER_LEG = 1087;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int MAX_LEG_COUNT = 8;
    private static final int GUIDE_ERRAND = 10_000_000;

    private static final int COLLECT_THE_LEGS = 1;
    private static final int BRING_THE_LEGS = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 261).items(SPIDER_LEG);

        quest.start(ALSHUPES)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30222-01.htm")
                .offer("30222-02.htm")
                .accept("30222-03.htm");
        quest.talk(ALSHUPES).atStep(COLLECT_THE_LEGS).open("30222-04.html");
        quest.talk(ALSHUPES).atStep(BRING_THE_LEGS).run(this::takeTheLegs);

        // Also at the next step: who has lost legs since then finds them again.
        quest.kill(MONSTERS).atStep(COLLECT_THE_LEGS, BRING_THE_LEGS).byKiller().run(this::findALeg);
    }

    private void findALeg(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), SPIDER_LEG, 1, MAX_LEG_COUNT)
                && kill.progress().isAtStep(COLLECT_THE_LEGS)) {
            kill.progress().advanceQuietlyTo(BRING_THE_LEGS);
        }
    }

    private void takeTheLegs(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, SPIDER_LEG) < MAX_LEG_COUNT) {
            talk.open("30222-04.html");
            return;
        }

        items.rewardAdena(player, 1000);
        quests.rewardExperience(player, 2000, 0);
        talk.progress().finishRepeatable();
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open("30222-05.html");
    }
}

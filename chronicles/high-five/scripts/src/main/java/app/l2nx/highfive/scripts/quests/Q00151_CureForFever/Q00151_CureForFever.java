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
package app.l2nx.highfive.scripts.quests.Q00151_CureForFever;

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
 * Cure for Fever (151)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00151_CureForFever implements Script {
    // NPCs
    private static final int ELLIAS = 30050;
    private static final int YOHANES = 30032;

    // Monsters
    private static final int[] MOBS = {
        20103, // Giant Spider
        20106, // Talon Spider
        20108, // Blade Spider
    };

    // Items
    private static final int ROUND_SHIELD = 102;
    private static final int POISON_SAC = 703;
    private static final int FEVER_MEDICINE = 704;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final double SAC_CHANCE = 0.2;
    private static final int GUIDE_ERRAND = 10_000_000;

    private static final int COLLECT_THE_SAC = 1;
    private static final int BRING_THE_SAC = 2;
    private static final int BRING_THE_MEDICINE = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 151).items(POISON_SAC, FEVER_MEDICINE);

        quest.start(ELLIAS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30050-01.htm")
                .offer("30050-02.htm")
                .accept("30050-03.htm");
        quest.talk(ELLIAS)
                .atStep(COLLECT_THE_SAC, BRING_THE_SAC, BRING_THE_MEDICINE)
                .run(this::askForTheMedicine);
        quest.talk(YOHANES).atStep(BRING_THE_SAC, BRING_THE_MEDICINE).run(this::brew);

        quest.giveAgain(items, YOHANES, FEVER_MEDICINE, BRING_THE_MEDICINE);

        // Also at the next step: who has lost the sac since then finds it again.
        quest.kill(MOBS).atStep(COLLECT_THE_SAC, BRING_THE_SAC).byKiller().run(this::findTheSac);
    }

    private void findTheSac(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), POISON_SAC, 1, 1, SAC_CHANCE)
                && kill.progress().isAtStep(COLLECT_THE_SAC)) {
            kill.progress().advanceQuietlyTo(BRING_THE_SAC);
        }
    }

    private void askForTheMedicine(QuestTalk talk) {
        final Player player = talk.player();
        if (talk.progress().isAtStep(BRING_THE_MEDICINE) && items.has(player, FEVER_MEDICINE)) {
            handOver(player);
            talk.progress().finish();
            talk.open("30050-06.html");
        } else if (talk.progress().isAtStep(BRING_THE_SAC) && items.has(player, POISON_SAC)) {
            talk.open("30050-05.html");
        } else {
            talk.open("30050-04.html");
        }
    }

    private void brew(QuestTalk talk) {
        final Player player = talk.player();
        if (talk.progress().isAtStep(BRING_THE_SAC) && items.has(player, POISON_SAC)) {
            items.takeAll(player, POISON_SAC);
            items.give(player, FEVER_MEDICINE, 1);
            talk.progress().advanceTo(BRING_THE_MEDICINE);
            talk.open("30032-01.html");
        } else if (talk.progress().isAtStep(BRING_THE_MEDICINE) && items.has(player, FEVER_MEDICINE)) {
            talk.open("30032-02.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void handOver(Player player) {
        items.give(player, ROUND_SHIELD, 1);
        quests.rewardExperience(player, 13106, 613);
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
    }
}

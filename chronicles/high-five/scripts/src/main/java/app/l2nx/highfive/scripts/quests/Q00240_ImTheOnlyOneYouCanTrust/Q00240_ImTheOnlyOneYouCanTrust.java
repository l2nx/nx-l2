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
package app.l2nx.highfive.scripts.quests.Q00240_ImTheOnlyOneYouCanTrust;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * I'm the Only One You Can Trust (240)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00240_ImTheOnlyOneYouCanTrust implements Script {
    // NPC
    private static final int KINTAIJIN = 32640;

    // Monsters
    private static final int[] MOBS = {
        22617, 22618, 22619, 22620, 22621, 22622, 22623, 22624, 22625, 22626, 22627, 22628, 22629, 22630, 22631, 22632,
        22633
    };

    // Item
    private static final int STAKATO_FANG = 14879;

    // Misc
    private static final int MIN_LEVEL = 81;
    private static final int REQUIRED_FANGS = 25;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 240).items(STAKATO_FANG);

        quest.start(KINTAIJIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32640-0.htm")
                .offer("32640-1.htm")
                .pages("32640-2.htm", "32640-4.htm", "32640-5.html", "32640-6.html", "32640-7.html")
                .accept("32640-3.htm");
        quest.talk(KINTAIJIN).atStep(COLLECT).run(this::askForFangs);
        quest.talk(KINTAIJIN).atStep(RETURN).run(this::reward);
        quest.talkAfterwards(KINTAIJIN).open("32640-11.html");

        quest.kill(MOBS).atStep(COLLECT).byRandomMember().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), STAKATO_FANG, 1, REQUIRED_FANGS)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void askForFangs(QuestTalk talk) {
        talk.open(items.has(talk.player(), STAKATO_FANG) ? "32640-9.html" : "32640-8.html");
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), STAKATO_FANG) < REQUIRED_FANGS) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(talk.player(), 147200);
        items.takeAll(talk.player(), STAKATO_FANG);
        quests.rewardExperience(talk.player(), 589542, 36800);
        talk.progress().finish();
        talk.open("32640-10.html");
    }
}

/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.soulcloak;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course all quests for an embroidered soul cloak take. */
@Component
@RequiredArgsConstructor
public class SoulCloakCourse {
    private static final int OLF_ADAMS = 32612;

    private static final int FRAGMENTS = 20;
    private static final int LEAST_OF_A_BOSS = 1;
    private static final int MOST_OF_A_BOSS = 3;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, SoulCloak cloak) {
        final QuestRegistration quest = quests.define(on, cloak.questId()).items(cloak.fragment());

        quest.start(OLF_ADAMS)
                .requires(player -> player.getLevel() >= cloak.minLevel(), "32612-02.html")
                .offer("32612-01.htm")
                .accept("32612-04.html");
        quest.talk(OLF_ADAMS).atStep(COLLECT).open("32612-05.html");
        quest.talk(OLF_ADAMS).atStep(RETURN).run(talk -> reward(talk, cloak));
        quest.talkAfterwards(OLF_ADAMS).open("32612-03.html");

        cloak.bosses()
                .forEach(boss -> quest.kill(boss)
                        .atStep(COLLECT)
                        .byEveryRaidMember()
                        .run(kill -> collect(kill, cloak.fragment())));
    }

    private void collect(QuestKill kill, int fragment) {
        if (items.collect(kill.player(), kill.npc(), fragment, LEAST_OF_A_BOSS, MOST_OF_A_BOSS, FRAGMENTS, 1, true)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk, SoulCloak cloak) {
        if (items.count(talk.player(), cloak.fragment()) < FRAGMENTS) {
            talk.openNothingHere();
            return;
        }

        items.giveQuestItem(talk.player(), cloak.cloak(), 1);
        talk.progress().finish();
        talk.open("32612-06.html");
    }
}

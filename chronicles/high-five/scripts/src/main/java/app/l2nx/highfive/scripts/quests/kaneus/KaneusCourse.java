/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.kaneus;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the quests for the tissues of the mutated Kaneus take. */
@Component
@RequiredArgsConstructor
public class KaneusCourse {
    private static final int LOTS_OF_THE_KILLER = 1;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, Kaneus kaneus) {
        final QuestRegistration quest = quests.define(on, kaneus.questId())
                .items(kaneus.specimens().stream()
                        .mapToInt(Kaneus.Specimen::tissue)
                        .toArray());

        quest.start(kaneus.npc())
                .requires(player -> player.getLevel() >= kaneus.minLevel(), kaneus.npcPage("-00"))
                .offer(kaneus.npc() + "-01.htm")
                .pages(kaneus.npc() + "-02.htm")
                .accept(kaneus.npcPage("-03"));
        quest.talk(kaneus.npc())
                .atAnyStep()
                .run(talk -> talk.open(kaneus.npcPage(hasAll(talk.player(), kaneus) ? "-05" : "-04")));
        quest.talkAfterwards(kaneus.npc()).open(kaneus.npcPage("-06"));
        quest.talk(kaneus.magister())
                .atAnyStep()
                .run(talk -> talk.open(kaneus.magisterPage(hasAll(talk.player(), kaneus) ? "-02" : "-01")));
        quest.link(kaneus.magister(), kaneus.magisterPage("-03")).atAnyStep().run(click -> reward(click, kaneus));

        for (Kaneus.Specimen specimen : kaneus.specimens()) {
            quest.kill(specimen.monster())
                    .atAnyStep()
                    .byRandomMemberWithKillerLots(LOTS_OF_THE_KILLER, member -> !items.has(member, specimen.tissue()))
                    .run(kill -> extract(kill, specimen.tissue()));
        }
    }

    private void extract(QuestKill kill, int tissue) {
        items.give(kill.player(), tissue, 1);
        quests.playFound(kill.player());
    }

    private void reward(QuestClick click, Kaneus kaneus) {
        if (hasAll(click.player(), kaneus)) {
            items.rewardAdena(click.player(), kaneus.adena());
            click.progress().finish();
            click.open(kaneus.magisterPage("-03"));
        }
    }

    private boolean hasAll(Player player, Kaneus kaneus) {
        return kaneus.specimens().stream().allMatch(specimen -> items.has(player, specimen.tissue()));
    }
}

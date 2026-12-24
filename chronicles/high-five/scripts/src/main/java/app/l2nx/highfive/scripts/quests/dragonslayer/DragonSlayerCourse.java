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
package app.l2nx.highfive.scripts.quests.dragonslayer;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course all quests of the slayer of a dragon take. */
@Component
@RequiredArgsConstructor
public class DragonSlayerCourse {
    private static final int MIN_LEVEL = 83;
    private static final int REACH = 8_000;

    private static final int SLAY_THE_DRAGON = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, DragonSlayer slayer) {
        final QuestRegistration quest = quests.define(on, slayer.questId()).items(slayer.proof(), slayer.necklace());
        final int npc = slayer.npc();

        quest.start(npc)
                .requires(player -> player.getLevel() >= MIN_LEVEL, npc + "-00.htm")
                .requires(player -> items.has(player, slayer.entryStone()), npc + "-01.htm")
                .offer(npc + "-02.htm")
                .pages(npc + "-03.html", npc + "-04.htm")
                .accept(npc + "-05.htm", click -> {
                    items.give(click.player(), slayer.necklace(), 1);
                    click.open(npc + "-05.htm");
                });
        quest.talk(npc).atStep(SLAY_THE_DRAGON).run(talk -> remind(talk, slayer));
        quest.talk(npc).atStep(RETURN).run(talk -> reward(talk, slayer));
        quest.talkAfterwards(npc).open(npc + "-09.html");

        quest.kill(slayer.dragon())
                .atStep(SLAY_THE_DRAGON)
                .byRaidOnly(REACH)
                .run(kill -> changeTheNecklace(kill, slayer));
    }

    private void remind(QuestTalk talk, DragonSlayer slayer) {
        if (items.has(talk.player(), slayer.necklace())) {
            talk.open(slayer.npc() + "-06.html");
            return;
        }

        items.give(talk.player(), slayer.necklace(), 1);
        talk.open(slayer.npc() + "-07.html");
    }

    private void changeTheNecklace(QuestKill kill, DragonSlayer slayer) {
        if (!items.has(kill.player(), slayer.necklace())) {
            return;
        }

        items.takeAll(kill.player(), slayer.necklace());
        items.give(kill.player(), slayer.proof(), 1);
        kill.progress().advanceTo(RETURN);
    }

    private void reward(QuestTalk talk, DragonSlayer slayer) {
        if (!items.has(talk.player(), slayer.proof())) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(talk.player(), slayer.adena());
        quests.rewardExperience(talk.player(), slayer.experience(), slayer.skillPoints());
        items.give(talk.player(), slayer.circlet(), 1);
        talk.progress().finish();
        talk.open(slayer.npc() + "-08.html");
    }
}

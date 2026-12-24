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
package app.l2nx.highfive.scripts.quests.dragonjewel;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course all quests for the jewel of a dragon take. */
@Component
@RequiredArgsConstructor
public class DragonJewelCourse {
    private static final int SLAY_THE_DRAGON = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, DragonJewel jewel) {
        final QuestRegistration quest =
                quests.define(on, jewel.questId()).items(jewel.emptyCrystal(), jewel.filledCrystal());
        final int npc = jewel.npc();

        quest.start(npc)
                .requires(player -> player.getLevel() >= jewel.minLevel(), npc + "-02.html")
                .requires(player -> items.has(player, jewel.entryStone()), npc + "-04.html")
                .offer(npc + "-01.htm")
                .pages(npc + "-05.htm", npc + "-06.htm")
                .accept(npc + "-07.html", click -> {
                    items.give(click.player(), jewel.emptyCrystal(), 1);
                    click.open(npc + "-07.html");
                });
        quest.talk(npc).atStep(SLAY_THE_DRAGON).run(talk -> remind(talk, jewel));
        quest.talk(npc).atStep(RETURN).run(talk -> reward(talk, jewel));
        quest.talkAfterwards(npc).open(npc + "-03.html");

        quest.kill(jewel.dragon()).atStep(SLAY_THE_DRAGON).byEveryRaidMember().run(kill -> fillTheCrystal(kill, jewel));
    }

    private void remind(QuestTalk talk, DragonJewel jewel) {
        if (items.has(talk.player(), jewel.emptyCrystal())) {
            talk.open(jewel.npc() + "-08.html");
            return;
        }

        items.give(talk.player(), jewel.emptyCrystal(), 1);
        talk.open(jewel.npc() + "-09.html");
    }

    private void fillTheCrystal(QuestKill kill, DragonJewel jewel) {
        items.takeAll(kill.player(), jewel.emptyCrystal());
        items.giveQuestItem(kill.player(), jewel.filledCrystal(), 1);
        kill.progress().advanceTo(RETURN);
    }

    private void reward(QuestTalk talk, DragonJewel jewel) {
        items.giveQuestItem(talk.player(), jewel.jewel(), 1);
        talk.progress().finish();
        talk.open(jewel.npc() + "-10.html");
    }
}

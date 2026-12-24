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
package app.l2nx.highfive.scripts.quests.dragontrophy;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course both daily quests for the trophy of a dragon take. */
@Component
@RequiredArgsConstructor
public class DragonTrophyCourse {
    private static final int MEDAL_OF_GLORY = 21874;
    private static final int MEDALS = 30;
    private static final int MIN_LEVEL = 84;

    private static final int DEFEAT_THE_DRAGON = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, DragonTrophy trophy) {
        final QuestRegistration quest = quests.define(on, trophy.questId());
        final int npc = trophy.npcId();

        quest.start(npc)
                .daily(npc + "-03.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, npc + "-02.html")
                .requires(player -> items.has(player, trophy.entryItem()), npc + "-04.html")
                .offer(npc + "-01.htm")
                .pages(npc + "-05.htm", npc + "-06.htm")
                .accept(npc + "-07.html");
        quest.talk(npc).atStep(DEFEAT_THE_DRAGON).open(npc + "-08.html");
        quest.talk(npc).atStep(RETURN).run(this::reward);

        quest.kill(trophy.dragonId())
                .atStep(DEFEAT_THE_DRAGON)
                .byEveryRaidMember()
                .run(kill -> kill.progress().advanceTo(RETURN));
    }

    private void reward(QuestTalk talk) {
        items.giveQuestItem(talk.player(), MEDAL_OF_GLORY, MEDALS);
        talk.progress().finish();
        talk.open(talk.npc().getId() + "-09.html");
    }
}

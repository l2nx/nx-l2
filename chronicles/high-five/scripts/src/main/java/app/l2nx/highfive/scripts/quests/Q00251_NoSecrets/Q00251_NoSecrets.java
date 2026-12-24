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
package app.l2nx.highfive.scripts.quests.Q00251_NoSecrets;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * No Secrets (251)
 * @author Dumpster
 */
@RequiredArgsConstructor
public final class Q00251_NoSecrets implements Script {
    // NPC
    private static final int PINAPS = 30201;

    // Monsters
    private static final int[] DIARY_CARRIERS = {22783, 22785, 22780, 22782, 22784};
    private static final int[] TABLE_CARRIERS = {22775, 22776, 22778};

    // Items
    private static final int DIARY = 15508;
    private static final int TABLE = 15509;

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final int DIARIES = 10;
    private static final int TABLES = 5;
    private static final double CHANCE_OF_A_DIARY = 0.1;
    private static final double CHANCE_OF_A_TABLE = 0.05;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 251).items(DIARY, TABLE);

        quest.start(PINAPS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30201-00.htm")
                .offer("30201-01.htm")
                .pages("30201-02.htm")
                .accept("30201-03.htm");
        quest.talk(PINAPS).atStep(COLLECT).open("30201-05.htm");
        quest.talk(PINAPS).atStep(RETURN).run(this::reward);
        quest.talkAfterwards(PINAPS).open("30201-06.htm");

        quest.kill(DIARY_CARRIERS)
                .atStep(COLLECT)
                .byKiller()
                .run(kill -> collect(kill, DIARY, DIARIES, CHANCE_OF_A_DIARY));
        quest.kill(TABLE_CARRIERS)
                .atStep(COLLECT)
                .byKiller()
                .run(kill -> collect(kill, TABLE, TABLES, CHANCE_OF_A_TABLE));
    }

    private void collect(QuestKill kill, int item, int limit, double chance) {
        if (items.collect(kill.player(), kill.npc(), item, 1, limit, chance) && hasAll(kill.player())) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (!hasAll(talk.player())) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(talk.player(), 313355);
        quests.rewardExperience(talk.player(), 56787, 160578);
        talk.progress().finish();
        talk.open("30201-04.htm");
    }

    private boolean hasAll(Player player) {
        return (items.count(player, DIARY) >= DIARIES) && (items.count(player, TABLE) >= TABLES);
    }
}

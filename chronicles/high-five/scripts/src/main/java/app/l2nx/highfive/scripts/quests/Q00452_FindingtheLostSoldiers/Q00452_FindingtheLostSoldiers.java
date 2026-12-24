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
package app.l2nx.highfive.scripts.quests.Q00452_FindingtheLostSoldiers;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * Finding the Lost Soldiers (452)
 * @author Gigiikun
 * @version 2012-08-10
 */
@RequiredArgsConstructor
public final class Q00452_FindingtheLostSoldiers implements Script {
    private static final int JAKAN = 32773;
    private static final int TAG_ID = 15513;
    private static final int[] SOLDIER_CORPSES = {32769, 32770, 32771, 32772};

    private static final int MIN_LEVEL = 84;

    private static final int SEARCH = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 452).items(TAG_ID);

        quest.start(JAKAN)
                .daily("32773-6.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32773-0.html")
                .offer("32773-1.htm")
                .pages("32773-2.htm")
                .accept("32773-3.htm");
        quest.talk(JAKAN).atStep(SEARCH).open("32773-4.html");
        quest.talk(JAKAN).atStep(RETURN).run(this::reward);

        for (int corpse : SOLDIER_CORPSES) {
            quest.talk(corpse).atStep(SEARCH).open("corpse-1.html");
            quest.link(corpse, "corpse-2.html").atStep(SEARCH).run(this::search);
        }
    }

    private void search(QuestClick click) {
        final boolean found = ClockBridge.random().nextBoolean();
        if (found) {
            items.give(click.player(), TAG_ID, 1);
        }
        click.progress().advanceTo(RETURN);
        spawns.despawn(click.npc());
        click.open(found ? "corpse-2.html" : "corpse-3.html");
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 95200);
        quests.rewardExperience(talk.player(), 435024, 50366);
        talk.progress().finish();
        talk.open("32773-5.html");
    }
}

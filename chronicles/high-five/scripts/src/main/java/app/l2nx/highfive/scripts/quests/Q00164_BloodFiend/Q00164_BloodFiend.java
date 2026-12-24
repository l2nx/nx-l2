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
package app.l2nx.highfive.scripts.quests.Q00164_BloodFiend;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Blood Fiend (164)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00164_BloodFiend implements Script {
    // NPC
    private static final int CREAMEES = 30149;

    // Monster
    private static final int KIRUNAK = 27021;

    // Item
    private static final int KIRUNAK_SKULL = 1044;

    // Misc
    private static final int MIN_LEVEL = 21;

    private static final int KILL_KIRUNAK = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;
    private final Speech speech;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 164).items(KIRUNAK_SKULL);

        quest.start(CREAMEES)
                .requires(player -> player.getRace() != Race.DARK_ELF, "30149-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30149-02.htm")
                .offer("30149-03.htm")
                .accept("30149-04.htm");
        quest.talk(CREAMEES).atStep(KILL_KIRUNAK).open("30149-05.html");
        quest.talk(CREAMEES).atStep(RETURN).run(this::reward);

        quest.kill(KIRUNAK).atStep(KILL_KIRUNAK).byKiller().run(this::takeTheSkull);
    }

    private void takeTheSkull(QuestKill kill) {
        speech.say(kill.npc(), NpcStringId.I_HAVE_FULFILLED_MY_CONTRACT_WITH_TRADER_CREAMEES);
        items.give(kill.player(), KIRUNAK_SKULL, 1);
        kill.progress().advanceTo(RETURN);
    }

    private void reward(QuestTalk talk) {
        if (!items.has(talk.player(), KIRUNAK_SKULL)) {
            talk.open("30149-05.html");
            return;
        }

        items.rewardAdena(talk.player(), 42130);
        quests.rewardExperience(talk.player(), 35637, 1854);
        talk.progress().finish();
        talk.open("30149-06.html");
    }
}

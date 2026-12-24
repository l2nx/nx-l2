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
package app.l2nx.highfive.scripts.quests.Q00170_DangerousSeduction;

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
 * Dangerous Seduction (170)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00170_DangerousSeduction implements Script {
    // NPC
    private static final int VELLIOR = 30305;

    // Monster
    private static final int MERKENIS = 27022;

    // Item
    private static final int NIGHTMARE_CRYSTAL = 1046;

    // Misc
    private static final int MIN_LEVEL = 21;

    private static final int KILL_MERKENIS = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;
    private final Speech speech;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 170).items(NIGHTMARE_CRYSTAL);

        quest.start(VELLIOR)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30305-03.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30305-02.htm")
                .offer("30305-01.htm")
                .accept("30305-04.htm");
        quest.talk(VELLIOR).atStep(KILL_MERKENIS).open("30305-05.html");
        quest.talk(VELLIOR).atStep(RETURN).run(this::reward);

        quest.kill(MERKENIS).atStep(KILL_MERKENIS).byKiller().run(this::takeTheCrystal);
    }

    private void takeTheCrystal(QuestKill kill) {
        kill.progress().advanceTo(RETURN);
        items.give(kill.player(), NIGHTMARE_CRYSTAL, 1);
        speech.say(kill.npc(), NpcStringId.SEND_MY_SOUL_TO_LICH_KING_ICARUS);
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 102680);
        quests.rewardExperience(talk.player(), 38607, 4018);
        talk.progress().finish();
        talk.open("30305-06.html");
    }
}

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
package app.l2nx.highfive.scripts.quests.Q00158_SeedOfEvil;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import lombok.RequiredArgsConstructor;

/**
 * Seed of Evil (158)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00158_SeedOfEvil implements Script {
    // NPC
    private static final int BIOTIN = 30031;

    // Monster
    private static final int NERKAS = 27016;

    // Items
    private static final int ENCHANT_ARMOR_D = 956;
    private static final int CLAY_TABLET = 1025;

    // Misc
    private static final int MIN_LEVEL = 21;

    private static final int DESTROY_THE_EVIL = 1;
    private static final int BRING_THE_TABLET = 2;

    private final Quests quests;
    private final Items items;
    private final Speech speech;

    private final ScriptState<Nerkas> challenged = ScriptState.of(Nerkas.class, Nerkas::new);

    private static final class Nerkas {
        private boolean done;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 158).items(CLAY_TABLET);

        quest.start(BIOTIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30031-01.html")
                .offer("30031-02.htm")
                .accept("30031-03.htm");
        quest.talk(BIOTIN).atStep(DESTROY_THE_EVIL).open("30031-04.html");
        quest.talk(BIOTIN).atStep(BRING_THE_TABLET).run(this::takeTheTablet);

        // Also at the next step: who has lost the tablet since then finds it again.
        quest.kill(NERKAS).atStep(DESTROY_THE_EVIL, BRING_THE_TABLET).byKiller().run(this::findTheTablet);

        on.npc(NERKAS)
                .attack(this::greet)
                .kill(kill -> speech.say(kill.npc(), NpcStringId.THE_POWER_OF_LORD_BELETH_RULES_THE_WHOLE_WORLD));
    }

    private void greet(Attack attack) {
        final Nerkas nerkas = challenged.of(attack.npc());
        if (!nerkas.done) {
            nerkas.done = true;
            speech.say(attack.npc(), NpcStringId.HOW_DARE_YOU_CHALLENGE_ME);
        }
    }

    private void findTheTablet(QuestKill kill) {
        final Player player = kill.player();
        if (items.has(player, CLAY_TABLET)) {
            return;
        }

        items.give(player, CLAY_TABLET, 1);
        kill.progress().advanceTo(BRING_THE_TABLET);
    }

    private void takeTheTablet(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, CLAY_TABLET)) {
            talk.open("30031-04.html");
            return;
        }

        items.give(player, ENCHANT_ARMOR_D, 1);
        quests.rewardExperience(player, 17818, 927);
        items.rewardAdena(player, 1495);
        talk.progress().finish();
        talk.open("30031-05.html");
    }
}

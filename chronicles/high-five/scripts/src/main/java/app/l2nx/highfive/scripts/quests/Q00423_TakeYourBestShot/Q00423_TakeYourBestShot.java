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
package app.l2nx.highfive.scripts.quests.Q00423_TakeYourBestShot;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.quests.Q00249_PoisonedPlainsOfTheLizardmen.Q00249_PoisonedPlainsOfTheLizardmen;
import lombok.RequiredArgsConstructor;

/**
 * Take Your Best Shot (423)
 * @author Gnacik
 * @version 2010-06-26 Based on official server Franz
 */
@RequiredArgsConstructor
public final class Q00423_TakeYourBestShot implements Script {
    // NPCs
    private static final int BATRACOS = 32740;
    private static final int JOHNNY = 32744;

    // Monster
    private static final int TANTA_GUARD = 18862;

    // Item
    private static final int SEER_UGOROS_PASS = 15496;

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final int CHALLENGE_THE_GUARD = 1;
    private static final int GO_TO_BATRACOS = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 423);

        quest.start(JOHNNY)
                .requires(this::isExperienced, "32744-00.htm")
                .requires(player -> !items.has(player, SEER_UGOROS_PASS), "32744-07.htm")
                .offer("32744-01.htm")
                .pages("32744-02.html", "32744-03.htm", "32744-quit.html")
                .accept("32744-04.htm");
        quest.talk(JOHNNY).atStep(CHALLENGE_THE_GUARD).open("32744-05.html");
        quest.talk(JOHNNY).atStep(GO_TO_BATRACOS).open("32744-06.html");

        quest.kill(TANTA_GUARD)
                .atStep(CHALLENGE_THE_GUARD)
                .byKiller()
                .run(kill -> kill.progress().advanceTo(GO_TO_BATRACOS));

        on.npc(BATRACOS).firstTalk(Q00423_TakeYourBestShot::greet).pages("32740.html", "32740-01.html");
        quest.start(BATRACOS)
                .requires(player -> items.has(player, SEER_UGOROS_PASS), "32740-00.html")
                .closed("32740-05.html");
        quest.talk(BATRACOS).atStep(CHALLENGE_THE_GUARD).open("32740-02.html");
        quest.talk(BATRACOS).atStep(GO_TO_BATRACOS).run(this::handOutThePass);
    }

    private boolean isExperienced(Player player) {
        return quests.of(player, Q00249_PoisonedPlainsOfTheLizardmen.class).isCompleted()
                && (player.getLevel() >= MIN_LEVEL);
    }

    private static void greet(Talk talk) {
        // Another one stands in the room of Ugoros after the fight and leads out of it.
        final boolean inTheRoom = talk.npc().isInsideRadius2D(96782, 85918, 0, 100);
        talk.open(inTheRoom ? "32740-ugoros.html" : "32740.html");
    }

    private void handOutThePass(QuestTalk talk) {
        items.give(talk.player(), SEER_UGOROS_PASS, 1);
        talk.progress().finishRepeatable();
        talk.open("32740-04.html");
    }
}

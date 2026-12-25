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
package app.l2nx.highfive.scripts.quests.Q00715_PathToBecomingALordGoddard;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.lordship.CastleLords;
import lombok.RequiredArgsConstructor;

/**
 * Path to Becoming a Lord - Goddard (715)
 * @author Sacrifice
 */
@RequiredArgsConstructor
public final class Q00715_PathToBecomingALordGoddard implements Script {
    private static final int GODDARD_CASTLE = 7;

    private static final int ALFRED = 35363;

    // Raid bosses
    private static final int WATER_SPIRIT_ASHUTAR = 25316;
    private static final int FIRE_SPIRIT_NASTRON = 25306;

    // Steps: the lord chooses which of the two spirits falls first.
    private static final int CHOOSE_A_SIDE = 1;
    private static final int NASTRON_FIRST = 2;
    private static final int ASHUTAR_FIRST = 3;
    private static final int REPORT_NASTRON = 4;
    private static final int REPORT_ASHUTAR = 5;
    private static final int THEN_ASHUTAR = 6;
    private static final int THEN_NASTRON = 7;
    private static final int RETURN_AFTER_NASTRON = 8;
    private static final int RETURN_AFTER_ASHUTAR = 9;

    private final Quests quests;
    private final CastleLords lords;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 715);

        lords.offer(quest, GODDARD_CASTLE, ALFRED).pages("35363-02.html").accept("35363-03.html");
        quest.talk(ALFRED).atStep(CHOOSE_A_SIDE).run(lords.atCourt(GODDARD_CASTLE, "35363-03.html"));
        quest.link(ALFRED, "35363-04a.html").atStep(CHOOSE_A_SIDE).run(lords.byLord(GODDARD_CASTLE, click -> {
            click.progress().advanceTo(ASHUTAR_FIRST);
            click.open("35363-04a.html");
        }));
        quest.link(ALFRED, "35363-04b.html").atStep(CHOOSE_A_SIDE).run(lords.byLord(GODDARD_CASTLE, click -> {
            click.progress().advanceTo(NASTRON_FIRST);
            click.open("35363-04b.html");
        }));
        quest.talk(ALFRED).atStep(NASTRON_FIRST).run(lords.atCourt(GODDARD_CASTLE, "35363-05b.html"));
        quest.talk(ALFRED).atStep(ASHUTAR_FIRST).run(lords.atCourt(GODDARD_CASTLE, "35363-05a.html"));
        quest.talk(ALFRED).atStep(REPORT_NASTRON).run(lords.atCourt(GODDARD_CASTLE, talk -> {
            talk.progress().advanceTo(THEN_ASHUTAR);
            talk.open("35363-06b.html");
        }));
        quest.talk(ALFRED).atStep(REPORT_ASHUTAR).run(lords.atCourt(GODDARD_CASTLE, talk -> {
            talk.progress().advanceTo(THEN_NASTRON);
            talk.open("35363-06a.html");
        }));
        quest.talk(ALFRED).atStep(THEN_ASHUTAR).run(lords.atCourt(GODDARD_CASTLE, "35363-06b.html"));
        quest.talk(ALFRED).atStep(THEN_NASTRON).run(lords.atCourt(GODDARD_CASTLE, "35363-06a.html"));
        quest.talk(ALFRED)
                .atStep(RETURN_AFTER_NASTRON, RETURN_AFTER_ASHUTAR)
                .run(lords.atCourt(GODDARD_CASTLE, "35363-07.html"));
        quest.link(ALFRED, "35363-08.html")
                .atStep(RETURN_AFTER_NASTRON, RETURN_AFTER_ASHUTAR)
                .run(lords.crowning(
                        GODDARD_CASTLE,
                        NpcStringId
                                .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_GODDARD_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_GODDARD,
                        "35363-08.html"));

        on.npc(FIRE_SPIRIT_NASTRON).kill(kill -> {
            advance(kill.player(), NASTRON_FIRST, REPORT_NASTRON);
            advance(kill.player(), THEN_NASTRON, RETURN_AFTER_NASTRON);
        });
        on.npc(WATER_SPIRIT_ASHUTAR).kill(kill -> {
            advance(kill.player(), ASHUTAR_FIRST, REPORT_ASHUTAR);
            advance(kill.player(), THEN_ASHUTAR, RETURN_AFTER_ASHUTAR);
        });
    }

    /** The chamberlain tells the lord to trust the followers and wait, so what a member of the clan has killed counts. */
    private void advance(Player killer, int from, int to) {
        final QuestProgress progress = quests.of(killer, getClass()).isStarted()
                ? quests.of(killer, getClass())
                : lords.questOfLord(killer, GODDARD_CASTLE, getClass());
        if (killer.isOnline() && (progress != null) && progress.isAtStep(from)) {
            progress.advanceTo(to);
        }
    }
}

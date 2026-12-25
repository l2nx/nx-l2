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
package app.l2nx.highfive.scripts.quests.Q00713_PathToBecomingALordAden;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.lordship.CastleLords;
import app.l2nx.highfive.scripts.quests.lordship.Followers;
import lombok.RequiredArgsConstructor;

/**
 * Path to Becoming a Lord - Aden (713)
 * @author Sacrifice
 */
@RequiredArgsConstructor
public final class Q00713_PathToBecomingALordAden implements Script {
    private static final int ADEN_CASTLE = 5;

    // NPCs
    private static final int LOGAN = 35274;
    private static final int ORVEN = 30857;

    private static final int[] TAIK_ORCS = {
        20669, // Taik Orc Supply Leader
        20665 // Taik Orc Supply
    };

    private static final int KILLS_NEEDED = 100;
    private static final QuestCounter KILLS = QuestCounter.named("orcsKilled");

    /** Those who lay the dead of Aden to rest for Orven. */
    private static final Followers FOLLOWERS = new Followers(Q00713_PathToBecomingALordAden.class, 5);

    // Steps: the orcs and the errands of the followers may be done in either order.
    private static final int MEET_ORVEN = 1;
    private static final int SHOW_PRIDE = 2;
    private static final int WAIT_FOR_THE_FOLLOWERS = 3;
    private static final int DEFEAT_THE_ORCS = 4;
    private static final int RETURN_AFTER_THE_ORCS = 5;
    private static final int RETURN_AFTER_THE_FOLLOWERS = 6;
    private static final int RETURN_TO_LOGAN = 7;

    private final Quests quests;
    private final CastleLords lords;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 713);

        lords.offer(quest, ADEN_CASTLE, LOGAN).accept("35274-02.html");
        quest.talk(LOGAN).atStep(MEET_ORVEN).run(lords.atCourt(ADEN_CASTLE, "35274-03.html"));
        quest.talk(LOGAN).atStep(RETURN_TO_LOGAN).run(lords.atCourt(ADEN_CASTLE, "35274-04.html"));
        quest.link(LOGAN, "35274-05.html")
                .atStep(RETURN_TO_LOGAN)
                .run(lords.crowning(
                        ADEN_CASTLE,
                        NpcStringId
                                .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_ADEN_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_ADEN,
                        "35274-05.html"));

        quest.talk(ORVEN).atStep(MEET_ORVEN).run(lords.toLord(ADEN_CASTLE, "30857-01.html"));
        quest.link(ORVEN, "30857-02.html").atStep(MEET_ORVEN).open();
        quest.link(ORVEN, "30857-03.html").atStep(MEET_ORVEN).run(lords.byLord(ADEN_CASTLE, click -> {
            click.progress().advanceTo(SHOW_PRIDE);
            click.open("30857-03.html");
        }));
        quest.talk(ORVEN).atStep(SHOW_PRIDE, WAIT_FOR_THE_FOLLOWERS).run(lords.toLord(ADEN_CASTLE, "30857-04.html"));
        quest.talk(ORVEN).atStep(DEFEAT_THE_ORCS).run(lords.toLord(ADEN_CASTLE, "30857-05.html"));
        quest.talk(ORVEN)
                .atStep(RETURN_AFTER_THE_ORCS, RETURN_AFTER_THE_FOLLOWERS)
                .run(lords.toLord(ADEN_CASTLE, talk -> {
                    talk.progress().advanceTo(RETURN_TO_LOGAN);
                    talk.open("30857-06.html");
                }));
        quest.talk(ORVEN).atStep(RETURN_TO_LOGAN).run(lords.toLord(ADEN_CASTLE, "30857-06.html"));

        quest.kill(TAIK_ORCS).atStep(SHOW_PRIDE, DEFEAT_THE_ORCS).byKiller().run(this::countAnOrc);
    }

    private void countAnOrc(QuestKill kill) {
        final QuestProgress progress = kill.progress();
        final int kills = progress.get(KILLS) + 1;
        progress.set(KILLS, kills);
        if (kills >= KILLS_NEEDED) {
            progress.advanceTo(progress.isAtStep(SHOW_PRIDE) ? WAIT_FOR_THE_FOLLOWERS : RETURN_AFTER_THE_ORCS);
        }
    }

    /** Somebody has laid the dead of Aden to rest, for their lord perhaps. */
    public static void countFollower(Quests quests, Player follower) {
        final QuestProgress ofTheLord = FOLLOWERS.count(quests, follower, SHOW_PRIDE, WAIT_FOR_THE_FOLLOWERS);
        if ((ofTheLord != null) && FOLLOWERS.areAllReady(ofTheLord)) {
            ofTheLord.advanceTo(ofTheLord.isAtStep(SHOW_PRIDE) ? DEFEAT_THE_ORCS : RETURN_AFTER_THE_FOLLOWERS);
        }
    }
}

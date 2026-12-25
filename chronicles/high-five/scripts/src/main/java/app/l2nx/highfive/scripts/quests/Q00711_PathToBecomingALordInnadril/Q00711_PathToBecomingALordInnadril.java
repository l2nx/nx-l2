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
package app.l2nx.highfive.scripts.quests.Q00711_PathToBecomingALordInnadril;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.lordship.Appointment;
import app.l2nx.highfive.scripts.quests.lordship.CastleLords;
import app.l2nx.highfive.scripts.quests.lordship.Confidants;
import app.l2nx.highfive.scripts.quests.lordship.Followers;
import lombok.RequiredArgsConstructor;

/**
 * Path to Becoming a Lord - Innadril (711)
 * @author Sacrifice
 */
@RequiredArgsConstructor
public final class Q00711_PathToBecomingALordInnadril implements Script {
    private static final int INNADRIL_CASTLE = 6;

    // NPCs
    private static final int NEURATH = 35316;
    private static final int IASON_HEINE = 30969;

    private static final int[] ALLIGATORS = {
        20789, // Crokian
        20790, // Dailaon
        20791, // Crokian Warrior
        20792, // Farhite
        20793, // Nos
        20804, // Crokian Lad
        20805, // Dailaon Lad
        20806, // Crokian Lad Warrior
        20807, // Farhite Lad
        20808 // Nos Lad
    };

    private static final int KILLS_NEEDED = 100;
    private static final QuestCounter KILLS = QuestCounter.named("alligatorsKilled");

    /** Those who find the freight of the Heine family. */
    private static final Followers FOLLOWERS = new Followers(Q00711_PathToBecomingALordInnadril.class, 10);

    // Steps: the freight may be found before or after the alligators are gone.
    private static final int WAIT_FOR_NEURATH = 1;
    private static final int FIND_A_CONFIDANT = 2;
    private static final int WAIT_FOR_THE_CONFIDANT = 3;
    private static final int HEAR_THE_REQUEST = 4;
    private static final int HUNT_THE_ALLIGATORS = 5;
    private static final int RETURN_TO_NEURATH = 6;
    private static final int WAIT_FOR_THE_FREIGHT = 7;

    private final Quests quests;
    private final CastleLords lords;
    private final Confidants confidants;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 711);

        registerNeurath(on, quest);
        lords.toMember(quest, IASON_HEINE, this::pageOfHeine);
        on.npc(IASON_HEINE).pages("30969-02.html");
        on.npc(IASON_HEINE).link("30969-03.html", this::promiseHelp);
        quest.kill(ALLIGATORS).atStep(HUNT_THE_ALLIGATORS).byKiller().run(this::countAnAlligator);
    }

    private void registerNeurath(ScriptRegistration on, QuestRegistration quest) {
        lords.offer(quest, INNADRIL_CASTLE, NEURATH).pages("35316-02.html").accept("35316-03.html");
        quest.talk(NEURATH).atStep(WAIT_FOR_NEURATH).run(lords.atCourt(INNADRIL_CASTLE, "35316-04.html"));
        quest.link(NEURATH, "35316-05.html").atStep(WAIT_FOR_NEURATH).run(lords.byLord(INNADRIL_CASTLE, click -> {
            click.progress().advanceTo(FIND_A_CONFIDANT);
            click.open("35316-05.html");
        }));
        quest.talk(NEURATH).atStep(FIND_A_CONFIDANT).run(lords.atCourt(INNADRIL_CASTLE, "35316-06.html"));
        quest.talk(NEURATH).atStep(WAIT_FOR_THE_CONFIDANT).run(lords.atCourt(INNADRIL_CASTLE, "35316-09.html"));
        quest.talk(NEURATH).atStep(HEAR_THE_REQUEST).run(lords.atCourt(INNADRIL_CASTLE, talk -> {
            talk.progress().advanceTo(HUNT_THE_ALLIGATORS);
            talk.open("35316-10.html");
        }));
        quest.talk(NEURATH)
                .atStep(HUNT_THE_ALLIGATORS, WAIT_FOR_THE_FREIGHT)
                .run(lords.atCourt(INNADRIL_CASTLE, "35316-10.html"));
        quest.talk(NEURATH).atStep(RETURN_TO_NEURATH).run(lords.atCourt(INNADRIL_CASTLE, "35316-11.html"));
        quest.link(NEURATH, "35316-12.html")
                .atStep(RETURN_TO_NEURATH)
                .run(lords.crowning(
                        INNADRIL_CASTLE,
                        NpcStringId
                                .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_INNADRIL_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_INNADRIL,
                        "35316-12.html"));

        confidants.appoint(
                on,
                quest,
                Appointment.builder()
                        .quest(getClass())
                        .castleId(INNADRIL_CASTLE)
                        .chamberlain(NEURATH)
                        .chooseStep(FIND_A_CONFIDANT)
                        .waitStep(WAIT_FOR_THE_CONFIDANT)
                        .question("35316-07.html")
                        .lordAbsent("35316-07a.html")
                        .accepted("35316-08.html")
                        .underway("35316-00b.html")
                        .build());
    }

    /** @return {@code null} when he has nothing for this player */
    private String pageOfHeine(Player player) {
        final QuestProgress progress = lords.questOfLord(player, INNADRIL_CASTLE, getClass());
        if (progress == null) {
            return null;
        }

        final boolean isWaitedFor = progress.isAtStep(WAIT_FOR_THE_CONFIDANT, HEAR_THE_REQUEST);
        if (confidants.questOfLord(player, INNADRIL_CASTLE, getClass()) == null) {
            return isWaitedFor ? "30969-00.html" : null;
        }
        if (!isWaitedFor) {
            return "30969-00a.html";
        }
        return progress.isAtStep(WAIT_FOR_THE_CONFIDANT) ? "30969-01.html" : "30969-03.html";
    }

    private void promiseHelp(Click click) {
        final QuestProgress progress = confidants.questOfLord(click.player(), INNADRIL_CASTLE, getClass());
        if ((progress == null) || !progress.isAtStep(WAIT_FOR_THE_CONFIDANT)) {
            click.open("30969-00a.html");
            return;
        }

        progress.advanceTo(HEAR_THE_REQUEST);
        click.open("30969-03.html");
    }

    private void countAnAlligator(QuestKill kill) {
        final int kills = kill.progress().get(KILLS) + 1;
        kill.progress().set(KILLS, kills);
        if (kills >= KILLS_NEEDED) {
            kill.progress()
                    .advanceTo(FOLLOWERS.areAllReady(kill.progress()) ? RETURN_TO_NEURATH : WAIT_FOR_THE_FREIGHT);
        }
    }

    /** Somebody has returned freight to Heine, for their lord perhaps. */
    public static void countFollower(Quests quests, Player follower) {
        final QuestProgress ofTheLord =
                FOLLOWERS.count(quests, follower, HEAR_THE_REQUEST, HUNT_THE_ALLIGATORS, WAIT_FOR_THE_FREIGHT);
        if ((ofTheLord != null) && ofTheLord.isAtStep(WAIT_FOR_THE_FREIGHT) && FOLLOWERS.areAllReady(ofTheLord)) {
            ofTheLord.advanceTo(RETURN_TO_NEURATH);
        }
    }
}

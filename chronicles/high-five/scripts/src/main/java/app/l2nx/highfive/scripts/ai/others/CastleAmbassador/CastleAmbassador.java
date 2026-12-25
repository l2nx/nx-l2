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
package app.l2nx.highfive.scripts.ai.others.CastleAmbassador;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptEvent;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.siege.FortContracts;
import app.l2nx.highfive.siege.FortContracts.Answer;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Comes to a fortress that has been taken and offers its new owner a contract with the lord of a castle. No answer within an hour is a
 * refusal.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class CastleAmbassador implements Script {
    // @formatter:off
    private static final int[] AMBASSADORS = {
        36393, 36394, 36437, 36435, // Gludio
        36395, 36436, 36439, 36441, // Dion
        36396, 36440, 36444, 36449, 36451, // Giran
        36397, 36438, 36442, 36443, 36446, // Oren
        36398, 36399, 36445, 36448, // Aden
        36400, 36450, // Innadril
        36401, 36447, 36453, // Goddard
        36433, 36452, 36454, // Rune
        36434, 36455, // Schuttgart
    };
    // @formatter:on

    private static final Duration TIME_TO_ANSWER = Duration.ofHours(1);
    private static final Duration FAREWELL = Duration.ofSeconds(3);
    private static final int EARSHOT = 1_000;

    private static final String OFFER_TO_A_TERRITORY = "ambassador.html";
    private static final String OFFER_TO_A_BORDER = "ambassador-01.html";
    private static final String REFUSED = "ambassador-02.html";
    private static final String NOT_THE_LEADER = "ambassador-03.html";
    private static final String TOO_LATE = "ambassador-04.html";
    private static final String SIGNED = "ambassador-05.html";

    private final FortContracts contracts;
    private final ScriptEvents events;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Visit> visits = ScriptState.of(Visit.class, Visit::new);

    /** One of them goes, and the others around go with it. */
    private record Leaving() implements ScriptEvent {}

    private static final class Visit {
        private TimerScope end;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(AMBASSADORS)
                .spawn(this::arrive)
                .firstTalk(this::offer)
                .link("signed", this::sign)
                .link("rejected", this::refuse)
                .hears(Leaving.class, heard -> spawns.despawn(heard.npc()));
    }

    private void arrive(Npc ambassador) {
        final Castle castle = contracts.castleOf(ambassador);
        if ((castle == null) || (castle.getOwnerId() == 0)) {
            spawns.despawn(ambassador);
            return;
        }
        leaveAfter(ambassador, TIME_TO_ANSWER);
    }

    private void leaveAfter(Npc ambassador, Duration time) {
        final Visit visit = visits.of(ambassador);
        if (visit.end != null) {
            visit.end.cancelAll();
        }
        visit.end = timers.with(ambassador);
        visit.end.after(time, () -> leave(ambassador));
    }

    private void leave(Npc ambassador) {
        if (contracts.answerTo(ambassador) == Answer.NONE) {
            contracts.answer(ambassador, Answer.REFUSED);
        }
        events.send(ambassador, EARSHOT, new Leaving());
        spawns.despawn(ambassador);
    }

    private void offer(Talk talk) {
        final String page;
        if (!contracts.mayAnswer(talk.player(), talk.npc())) {
            page = NOT_THE_LEADER;
        } else {
            page = talk.npc().getFort().isBorderFortress() ? OFFER_TO_A_BORDER : OFFER_TO_A_TERRITORY;
        }
        talk.open(page, nameOfTheCastle(talk.npc()));
    }

    private void sign(Click click) {
        if (!isAnsweredByTheLeader(click)) {
            return;
        }
        switch (contracts.answerTo(click.npc())) {
            case NONE -> {
                contracts.answer(click.npc(), Answer.SIGNED);
                leaveAfter(click.npc(), FAREWELL);
                open(click, SIGNED);
            }
            case REFUSED -> open(click, TOO_LATE);
            case SIGNED -> {}
        }
    }

    private void refuse(Click click) {
        if (!isAnsweredByTheLeader(click)) {
            return;
        }
        switch (contracts.answerTo(click.npc())) {
            case NONE -> {
                contracts.answer(click.npc(), Answer.REFUSED);
                leaveAfter(click.npc(), FAREWELL);
                open(click, REFUSED);
            }
            case SIGNED -> open(click, REFUSED);
            case REFUSED -> {}
        }
    }

    /** The clan may have another leader since the offer was shown. */
    private boolean isAnsweredByTheLeader(Click click) {
        final Player player = click.player();
        if (contracts.mayAnswer(player, click.npc())) {
            return true;
        }
        open(click, NOT_THE_LEADER);
        return false;
    }

    private void open(Click click, String page) {
        click.open(page, nameOfTheCastle(click.npc()));
    }

    private Map<String, String> nameOfTheCastle(Npc ambassador) {
        return Map.of("castleName", contracts.castleOf(ambassador).getName());
    }
}

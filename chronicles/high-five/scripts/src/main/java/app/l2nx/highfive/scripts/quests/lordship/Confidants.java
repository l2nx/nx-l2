/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.lordship;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestSubject;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The lord's quest keeps who the confidant is, the confidant needs no quest of their own.
 * Another one can be chosen at any step once the confidant has left the clan.
 */
@Component
@RequiredArgsConstructor
public class Confidants {
    private static final QuestSubject CONFIDANT = QuestSubject.named("confidantId");

    private static final int REACH_OF_THE_LORD = 200;

    private final CastleLords lords;
    private final IdManager ids;

    public void appoint(ScriptRegistration on, QuestRegistration quest, Appointment appointment) {
        on.requirePage(appointment.question());
        on.requirePage(appointment.lordAbsent());
        on.requirePage(appointment.accepted());
        if (appointment.underway() != null) {
            on.requirePage(appointment.underway());
        }

        final int chamberlain = appointment.chamberlain();
        quest.talkToHelperFirst(
                chamberlain,
                member -> mayBeChosen(member, appointment)
                        || ((appointment.underway() != null) && isConfidant(member, appointment)),
                talk -> talk.open(pageFor(talk.player(), talk.npc(), appointment)));
        on.npc(chamberlain).link(appointment.accepted(), click -> accept(click, appointment));
    }

    /**
     * @return {@code null} for everybody but the confidant, and when the lord is not in the game
     */
    public QuestProgress questOfLord(Player player, int castleId, Class<?> quest) {
        final QuestProgress progress = lords.questOfLord(player, castleId, quest);
        return (progress != null) && progress.isAbout(CONFIDANT, player.getCharacterId()) ? progress : null;
    }

    private boolean isConfidant(Player player, Appointment appointment) {
        return questOfLord(player, appointment.castleId(), appointment.quest()) != null;
    }

    private boolean mayBeChosen(Player member, Appointment appointment) {
        final QuestProgress progress = lords.questOfLord(member, appointment.castleId(), appointment.quest());
        if (progress == null) {
            return false;
        }
        if (progress.knows(CONFIDANT) && hasLeft(member.getClan(), progress)) {
            return true;
        }
        return progress.isAtStep(appointment.chooseStep())
                || (progress.isAtStep(appointment.waitStep()) && !progress.knows(CONFIDANT));
    }

    private boolean hasLeft(Clan clan, QuestProgress ofTheLord) {
        return clan.getMembers().stream()
                .flatMap(member -> ids.findId(member.getObjectId()).stream())
                .noneMatch(id -> ofTheLord.isAbout(CONFIDANT, id));
    }

    private String pageFor(Player member, Npc chamberlain, Appointment appointment) {
        if (!mayBeChosen(member, appointment)) {
            return appointment.underway();
        }
        return isLordBeside(chamberlain, appointment) ? appointment.question() : appointment.lordAbsent();
    }

    private boolean isLordBeside(Npc chamberlain, Appointment appointment) {
        return chamberlain.calculateDistance2D(lords.lordOf(appointment.castleId())) <= REACH_OF_THE_LORD;
    }

    private void accept(Click click, Appointment appointment) {
        final Player member = click.player();
        if (!mayBeChosen(member, appointment) || !isLordBeside(click.npc(), appointment)) {
            click.open(appointment.lordAbsent());
            return;
        }

        final QuestProgress progress = lords.questOfLord(member, appointment.castleId(), appointment.quest());
        progress.remember(CONFIDANT, member.getCharacterId());
        if (progress.isAtStep(appointment.chooseStep())) {
            progress.advanceTo(appointment.waitStep());
        }
        click.open(appointment.accepted());
    }
}

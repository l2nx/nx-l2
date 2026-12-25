/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.others.CastleSiegeManager;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;

/**
 * The siege managers of the castles and of two clan halls register clans for the siege.
 *
 * @author St3eT
 */
public final class CastleSiegeManager implements Script {
    private static final int[] SIEGE_MANAGERS = {
        35104, // Gludio Castle
        35146, // Dion Castle
        35188, // Giran Castle
        35232, // Oren Castle
        35278, // Aden Castle
        35320, // Innadril Castle
        35367, // Goddard Castle
        35513, // Rune Castle
        35559, // Schuttgart Castle
        35639, // Fortress of the Dead
        35420, // Devastated Castle
    };

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SIEGE_MANAGERS).firstTalk(this::welcome);
    }

    private void welcome(Talk talk) {
        final SiegableHall hall = talk.npc().getConquerableHall();
        if (hall != null) {
            welcomeToTheHall(talk, hall);
        } else {
            welcomeToTheCastle(talk, talk.npc().getCastle());
        }
    }

    private static void welcomeToTheHall(Talk talk, SiegableHall hall) {
        if (hall.isInSiege()) {
            talk.open("CastleSiegeManager-02.html");
        } else {
            NpcServices.open(talk.player(), NpcService.HALL_SIEGE_REGISTRATION, talk.npc());
            hall.showSiegeInfo(talk.player());
        }
    }

    private static void welcomeToTheCastle(Talk talk, Castle castle) {
        final Player player = talk.player();
        final boolean inSiege = castle.getSiege().isInProgress();
        if (player.isClanLeader() && (player.getClanId() == castle.getOwnerId())) {
            talk.open(inSiege ? "CastleSiegeManager.html" : "CastleSiegeManager-01.html");
        } else if (inSiege) {
            talk.open("CastleSiegeManager-02.html");
        } else {
            NpcServices.open(player, NpcService.SIEGE_REGISTRATION, talk.npc());
            castle.getSiege().listRegisterClan(player);
        }
    }
}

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
package app.l2nx.highfive.siege.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.siege.SiegeWindows;
import app.l2nx.highfive.util.PacketLimit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class ChooseSiegeTimeHandler implements ContextCommandHandler<Player, ChooseSiegeTime> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ChooseSiegeTime command) {
        final int castleId = command.castleId();
        final Castle castle = CastleManager.getInstance().getCastleById(castleId);
        if (castle == null) {
            return;
        }
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        if (!NpcServices.admits(
                player, NpcService.SIEGE_REGISTRATION, npc -> npc.getCastle().getResidenceId() == castleId)) {
            return;
        }
        if ((castle.getOwnerId() != player.getClanId())
                || !player.isClanLeader()
                || castle.isTimeRegistrationOver()
                || !SiegeWindows.choices(castle).contains(command.time())) {
            if (player.getClient().mayReport("ChooseSiegeTime")) {
                log.warn("{} may not set the siege of castle {} to {}", player, castleId, command.time());
            }
            return;
        }

        castle.setSiegeDate(command.time().toEpochMilli());
        castle.setTimeRegistrationOver(true);
        castle.getSiege().saveSiegeDate();
        World.broadcastToAllOnlinePlayers(MessageShown.builder(MessageKey.S1_HAS_ANNOUNCED_THE_NEXT_CASTLE_SIEGE_TIME)
                .residence(castleId)
                .build());
        player.tell(SiegeWindows.of(castle, player));
    }
}

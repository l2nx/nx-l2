/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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

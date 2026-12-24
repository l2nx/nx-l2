/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.siege.SiegeEntry;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ChangeSiegeEntryHandler implements ContextCommandHandler<Player, ChangeSiegeEntry> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ChangeSiegeEntry command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        final int residenceId = command.residenceId();
        final Castle castle = CastleManager.getInstance().getCastleById(residenceId);
        final boolean opened = (castle != null)
                ? NpcServices.admits(
                        player,
                        NpcService.SIEGE_REGISTRATION,
                        npc -> npc.getCastle().getResidenceId() == residenceId)
                : NpcServices.admits(
                        player,
                        NpcService.HALL_SIEGE_REGISTRATION,
                        npc -> npc.getConquerableHall().getId() == residenceId);
        if (!opened) {
            return;
        }
        if (!player.hasAccess(ClanAccess.CASTLE_SIEGE)) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        final Clan clan = player.getClan();
        if ((command.entry() != SiegeEntry.WITHDRAW) && (ClockBridge.wallMillis() < clan.getDissolvingExpiryTime())) {
            player.tell(
                    MessageKey
                            .YOUR_CLAN_MAY_NOT_REGISTER_TO_PARTICIPATE_IN_A_SIEGE_WHILE_UNDER_A_GRACE_PERIOD_OF_THE_CLAN_S_DISSOLUTION);
            return;
        }

        final SiegableHall hall =
                (castle == null) ? CHSiegeManager.getInstance().getSiegableHall(residenceId) : null;
        if (castle != null) {
            change(player, castle.getSiege(), command.entry());
        } else if (hall != null) {
            change(player, clan, hall, command.entry());
        }
    }

    private static void change(Player player, Siege siege, SiegeEntry entry) {
        switch (entry) {
            case ATTACK -> siege.registerAttacker(player);
            case DEFEND -> siege.registerDefender(player);
            case WITHDRAW -> siege.removeSiegeClan(player);
        }
        siege.listRegisterClan(player);
    }

    private static void change(Player player, Clan clan, SiegableHall hall, SiegeEntry entry) {
        if (entry == SiegeEntry.WITHDRAW) {
            CHSiegeManager.getInstance().unRegisterClan(clan, hall);
        } else {
            CHSiegeManager.getInstance().registerClan(clan, hall, player);
        }
        hall.showSiegeInfo(player);
    }
}

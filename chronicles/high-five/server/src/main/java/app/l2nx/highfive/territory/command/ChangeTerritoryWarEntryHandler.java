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
package app.l2nx.highfive.territory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.territory.view.TerritoryView;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ChangeTerritoryWarEntryHandler implements ContextCommandHandler<Player, ChangeTerritoryWarEntry> {
    private static final int ANY_CASTLE = -1;
    private static final int LEVEL_OF_A_MERCENARY = 40;
    private static final int CLASS_OF_A_MERCENARY = 2;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ChangeTerritoryWarEntry command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        final int castleId = command.territoryId() - TerritoryView.FIRST_ID;
        if (!NpcServices.admits(
                player,
                NpcService.TERRITORY_WAR_REGISTRATION,
                npc -> npc.getCastle().getResidenceId() == castleId)) {
            return;
        }
        final TerritoryWarManager war = TerritoryWarManager.getInstance();
        if (war.isRegistrationOver()) {
            player.tell(
                    MessageKey.IT_IS_NOT_A_TERRITORY_WAR_REGISTRATION_PERIOD_SO_A_REQUEST_CANNOT_BE_MADE_AT_THIS_TIME);
            return;
        }
        final Clan clan = player.getClan();
        if ((clan != null) && (war.getTerritory(castleId).getOwnerClan() == clan)) {
            player.tell(
                    MessageKey.THE_CLAN_WHO_OWNS_THE_TERRITORY_CANNOT_PARTICIPATE_IN_THE_TERRITORY_WAR_AS_MERCENARIES);
            return;
        }

        final boolean changed = command.clan()
                ? changeClan(war, castleId, player, command.joins())
                : changeMercenary(war, castleId, player, command.joins());
        if (changed) {
            player.tell(TerritoryWarShown.of(castleId, player));
        }
    }

    private static boolean changeClan(TerritoryWarManager war, int castleId, Player player, boolean joins) {
        if (!player.hasAccess(ClanAccess.CASTLE_SIEGE)) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return false;
        }
        final Clan clan = player.getClan();
        if (!joins) {
            war.removeClan(castleId, clan);
            return true;
        }
        if (ClockBridge.wallMillis() < clan.getDissolvingExpiryTime()) {
            player.tell(
                    MessageKey
                            .YOUR_CLAN_MAY_NOT_REGISTER_TO_PARTICIPATE_IN_A_SIEGE_WHILE_UNDER_A_GRACE_PERIOD_OF_THE_CLAN_S_DISSOLUTION);
            return false;
        }
        if (war.checkIsRegistered(ANY_CASTLE, clan)) {
            player.tell(MessageKey.YOU_VE_ALREADY_REQUESTED_A_TERRITORY_WAR_IN_ANOTHER_TERRITORY_ELSEWHERE);
            return false;
        }
        war.registerClan(castleId, clan);
        return true;
    }

    private static boolean changeMercenary(TerritoryWarManager war, int castleId, Player player, boolean joins) {
        if ((player.getLevel() < LEVEL_OF_A_MERCENARY)
                || (player.getPlayerClass().level() < CLASS_OF_A_MERCENARY)) {
            return false;
        }
        if (!joins) {
            war.removeMerc(castleId, player);
            return true;
        }
        final Clan clan = player.getClan();
        if (war.checkIsRegistered(ANY_CASTLE, player.getObjectId())
                || ((clan != null) && war.checkIsRegistered(ANY_CASTLE, clan))) {
            player.tell(MessageKey.YOU_VE_ALREADY_REQUESTED_A_TERRITORY_WAR_IN_ANOTHER_TERRITORY_ELSEWHERE);
            return false;
        }
        war.registerMerc(castleId, player);
        return true;
    }
}

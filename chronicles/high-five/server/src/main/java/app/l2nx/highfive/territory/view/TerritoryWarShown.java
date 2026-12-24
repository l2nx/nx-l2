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
package app.l2nx.highfive.territory.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.TerritoryWarManager;
import java.time.Instant;
import java.util.List;
import lombok.Builder;

/**
 * The window that registers a clan or a mercenary for the war.
 *
 * @param owner {@code null} when no clan holds the territory
 * @param clans how many fight for it, like the mercenaries
 */
@Builder(toBuilder = true)
public record TerritoryWarShown(
        int territoryId,
        Owner owner,
        int clans,
        int mercenaries,
        Instant start,
        Instant now,
        boolean clanRegistered,
        boolean playerRegistered,
        List<TerritoryView> territories)
        implements ViewEvent {
    /** @param alliance {@code null} without one */
    public record Owner(String clan, String leader, String alliance) {}

    public static TerritoryWarShown of(int castleId, Player viewer) {
        final TerritoryWarManager war = TerritoryWarManager.getInstance();
        final Clan owner = war.getTerritory(castleId).getOwnerClan();
        final List<Clan> clans = war.getRegisteredClans(castleId);
        final List<Integer> mercenaries = war.getRegisteredMercenaries(castleId);
        return TerritoryWarShown.builder()
                .territoryId(TerritoryView.FIRST_ID + castleId)
                .owner(owner == null ? null : new Owner(owner.getName(), owner.getLeaderName(), owner.getAllyName()))
                .clans(clans.size())
                .mercenaries(mercenaries.size())
                .start(Instant.ofEpochMilli(war.getTWStartTimeInMillis()))
                .now(ClockBridge.wallClock().instant())
                .clanRegistered((viewer.getClan() != null) && clans.contains(viewer.getClan()))
                .playerRegistered(mercenaries.contains(viewer.getObjectId()))
                .territories(TerritoryView.all())
                .build();
    }
}

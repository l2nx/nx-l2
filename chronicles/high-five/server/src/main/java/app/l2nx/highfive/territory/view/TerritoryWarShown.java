/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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

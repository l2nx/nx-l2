/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.TerritoryNames;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.territory.view.TerritoriesShown;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.territory.view.TerritoryWarShown.Owner;
import app.l2nx.highfive.territory.view.TerritoryWardsShown;
import app.l2nx.protocol.game.p557.wire.SExReplyDominionInfo;
import app.l2nx.protocol.game.p557.wire.SExShowDominionRegistry;
import app.l2nx.protocol.game.p557.wire.SExShowOwnthingPos;
import java.util.List;
import org.springframework.stereotype.Component;

/** Fields as in {@code p267}; no real client confirms these packets. */
@Component
final class TerritoryMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(TerritoriesShown.class, TerritoryMappers::territories),
                shared(TerritoryWardsShown.class, TerritoryMappers::wards),
                shared(TerritoryWarShown.class, TerritoryMappers::war));
    }

    private static SExReplyDominionInfo territories(TerritoriesShown event) {
        return new SExReplyDominionInfo(event.territories().stream()
                .map(territory -> SExReplyDominionInfo.Dominion.builder()
                        .id(territory.id())
                        .name(TerritoryNames.of(territory))
                        .ownerName(territory.owner())
                        .wards(territory.wards())
                        .start((int) event.start().getEpochSecond())
                        .build())
                .toList());
    }

    private static SExShowOwnthingPos wards(TerritoryWardsShown event) {
        return new SExShowOwnthingPos(event.wards().stream()
                .map(ward -> new SExShowOwnthingPos.Thing(ward.territoryId(), ward.x(), ward.y(), ward.z()))
                .toList());
    }

    private static SExShowDominionRegistry war(TerritoryWarShown event) {
        final Owner owner = TerritoryNames.ownerOf(event);
        return SExShowDominionRegistry.builder()
                .dominionId(event.territoryId())
                .ownerName(owner.clan())
                .leaderName(owner.leader())
                .allyName(owner.alliance())
                .clans(event.clans())
                .mercenaries(event.mercenaries())
                .start((int) event.start().getEpochSecond())
                .now((int) event.now().getEpochSecond())
                .clanRegistered(event.clanRegistered())
                .playerRegistered(event.playerRegistered())
                .dominions(event.territories().stream()
                        .map(territory -> new SExShowDominionRegistry.Dominion(territory.id(), territory.wards()))
                        .toList())
                .build();
    }
}

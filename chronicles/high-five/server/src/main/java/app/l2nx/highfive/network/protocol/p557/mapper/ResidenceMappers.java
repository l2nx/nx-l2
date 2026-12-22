/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.residence.view.CastlesShown;
import app.l2nx.highfive.residence.view.ClanHallsShown;
import app.l2nx.highfive.residence.view.FortressMapShown;
import app.l2nx.highfive.residence.view.FortressesShown;
import app.l2nx.highfive.residence.view.SeedsShown;
import app.l2nx.protocol.game.p557.wire.SExShowAgitInfo;
import app.l2nx.protocol.game.p557.wire.SExShowCastleInfo;
import app.l2nx.protocol.game.p557.wire.SExShowFortressInfo;
import app.l2nx.protocol.game.p557.wire.SExShowFortressMapInfo;
import app.l2nx.protocol.game.p557.wire.SExShowSeedMapInfo;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ResidenceMappers implements P557Table {
    private static final int LIST_SIZE_HINT = 1_024;
    private static final int SOLD_AT_AUCTION = 0;
    private static final int TAKEN_IN_WAR = 1;
    private static final int SEED_OF_DESTRUCTION = 1;
    private static final int SEED_OF_INFINITY = 2;
    private static final int FIRST_MESSAGE_OF_DESTRUCTION = 2_770;
    private static final int FIRST_MESSAGE_OF_INFINITY = 2_765;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(CastlesShown.class, ResidenceMappers::castles).sizeHint(LIST_SIZE_HINT),
                shared(ClanHallsShown.class, ResidenceMappers::halls).sizeHint(LIST_SIZE_HINT),
                shared(
                        FortressMapShown.class,
                        event -> SExShowFortressMapInfo.builder()
                                .fortressId(event.fortressId())
                                .underSiege(event.underSiege())
                                .barracks(event.barracks())
                                .taken(event.barracksTaken())
                                .build()),
                shared(FortressesShown.class, ResidenceMappers::fortresses).sizeHint(LIST_SIZE_HINT),
                shared(
                        SeedsShown.class,
                        event -> new SExShowSeedMapInfo(event.entrances().stream()
                                .map(ResidenceMappers::seed)
                                .toList())));
    }

    private static SExShowCastleInfo castles(CastlesShown event) {
        return new SExShowCastleInfo(event.castles().stream()
                .map(castle -> SExShowCastleInfo.Castle.builder()
                        .castleId(castle.castleId())
                        .owner(castle.owner())
                        .taxPercent(castle.taxPercent())
                        .siegeEpochSeconds((int) castle.nextSiege().getEpochSecond())
                        .underSiege(castle.underSiege())
                        .build())
                .toList());
    }

    private static SExShowAgitInfo halls(ClanHallsShown event) {
        return new SExShowAgitInfo(event.halls().stream()
                .map(hall -> SExShowAgitInfo.Hall.builder()
                        .hallId(hall.hallId())
                        .owner(hall.owner())
                        .leader(hall.leader())
                        .kind(hall.grade() < 1 ? TAKEN_IN_WAR : SOLD_AT_AUCTION)
                        .build())
                .toList());
    }

    private static SExShowFortressInfo fortresses(FortressesShown event) {
        return new SExShowFortressInfo(event.fortresses().stream()
                .map(fortress -> SExShowFortressInfo.Fortress.builder()
                        .fortressId(fortress.fortressId())
                        .owner(fortress.owner())
                        .underSiege(fortress.underSiege())
                        .ownedSeconds((int) fortress.owned().toSeconds())
                        .build())
                .toList());
    }

    private static SExShowSeedMapInfo.Seed seed(SeedsShown.Entrance entrance) {
        return switch (entrance.seed()) {
            case DESTRUCTION ->
                new SExShowSeedMapInfo.Seed(SEED_OF_DESTRUCTION, FIRST_MESSAGE_OF_DESTRUCTION + entrance.stage());
            case INFINITY ->
                new SExShowSeedMapInfo.Seed(SEED_OF_INFINITY, FIRST_MESSAGE_OF_INFINITY + entrance.stage());
        };
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.view.DeathShown;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.serverpackets.SDie;
import app.l2nx.protocol.game.p557.serverpackets.SRevive;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class CombatMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        DeathShown.class,
                        event -> SDie.builder()
                                .objectId(event.handle())
                                .restartPoints(event.restartPoints().stream()
                                        .mapToLong(CombatMappers::flagOf)
                                        .sum())
                                .sweepable(event.sweepable())
                                .build()),
                shared(Revived.class, event -> new SRevive(event.handle())));
    }

    private static long flagOf(RestartPoint point) {
        return switch (point) {
            case TOWN -> SDie.TOWN;
            case CLAN_HALL -> SDie.CLAN_HALL;
            case CASTLE -> SDie.CASTLE;
            case FORTRESS -> SDie.FORTRESS;
            case SIEGE_HQ -> SDie.SIEGE_HQ;
            case IN_PLACE -> SDie.IN_PLACE;
        };
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.view.DeathShown;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p267.serverpackets.SDie;
import app.l2nx.protocol.game.p267.serverpackets.SRevive;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class CombatMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        DeathShown.class,
                        event -> SDie.builder()
                                .objectId(event.handle())
                                .canTeleport(event.restartPoints().contains(RestartPoint.TOWN))
                                .toClanHall(event.restartPoints().contains(RestartPoint.CLAN_HALL))
                                .toCastle(event.restartPoints().contains(RestartPoint.CASTLE))
                                .toSiegeFlag(event.restartPoints().contains(RestartPoint.SIEGE_HQ))
                                .sweepable(event.sweepable())
                                .toFixed(event.restartPoints().contains(RestartPoint.IN_PLACE))
                                .toFortress(event.restartPoints().contains(RestartPoint.FORTRESS))
                                .build()),
                shared(Revived.class, event -> new SRevive(event.handle())));
    }
}

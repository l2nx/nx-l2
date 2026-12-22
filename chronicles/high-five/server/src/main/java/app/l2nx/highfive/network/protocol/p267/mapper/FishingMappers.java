/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.fishing.view.FishFought;
import app.l2nx.highfive.fishing.view.FishHooked;
import app.l2nx.highfive.fishing.view.LineCast;
import app.l2nx.highfive.fishing.view.LineReeledIn;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExFishingEnd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExFishingHpRegen;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExFishingStart;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExFishingStartCombat;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class FishingMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        LineCast.class,
                        event -> new ExFishingStart(
                                event.handle(), event.fishGroup().getClientId(), event.bait(), event.nightLure())),
                shared(LineReeledIn.class, event -> new ExFishingEnd(event.handle(), event.caught())),
                shared(
                        FishHooked.class,
                        event -> new ExFishingStartCombat(
                                event.handle(),
                                event.secondsLeft(),
                                event.health(),
                                event.struggling(),
                                switch (event.difficulty()) {
                                    case BEGINNER -> 0;
                                    case NORMAL -> 1;
                                    case UPPER -> 2;
                                },
                                event.deceptive())),
                shared(
                        FishFought.class,
                        event -> new ExFishingHpRegen(
                                event.handle(),
                                event.secondsLeft(),
                                event.health(),
                                event.struggling(),
                                switch (event.outcome()) {
                                    case null -> 0;
                                    case HURT -> 1;
                                    case HEALED -> 2;
                                },
                                switch (event.action()) {
                                    case null -> 0;
                                    case PUMPING -> 1;
                                    case REELING -> 2;
                                },
                                event.penalty(),
                                event.deceptive())));
    }
}

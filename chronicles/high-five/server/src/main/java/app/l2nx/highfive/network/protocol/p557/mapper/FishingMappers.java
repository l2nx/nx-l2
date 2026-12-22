/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.fishing.view.FishFought;
import app.l2nx.highfive.fishing.view.FishHooked;
import app.l2nx.highfive.fishing.view.LineCast;
import app.l2nx.highfive.fishing.view.LineReeledIn;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SExFishingEnd;
import app.l2nx.protocol.game.p557.wire.SExFishingHpRegen;
import app.l2nx.protocol.game.p557.wire.SExFishingStart;
import app.l2nx.protocol.game.p557.wire.SExFishingStartCombat;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class FishingMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        LineCast.class,
                        event -> SExFishingStart.builder()
                                .objectId(event.handle())
                                .fishGroup(event.fishGroup().getClientId())
                                .x(event.bait().getX())
                                .y(event.bait().getY())
                                .z(event.bait().getZ())
                                .nightLure(event.nightLure())
                                .build()),
                shared(LineReeledIn.class, event -> new SExFishingEnd(event.handle(), event.caught())),
                shared(
                        FishHooked.class,
                        event -> SExFishingStartCombat.builder()
                                .objectId(event.handle())
                                .secondsLeft(event.secondsLeft())
                                .health(event.health())
                                .struggling(event.struggling())
                                .difficulty(
                                        switch (event.difficulty()) {
                                            case BEGINNER -> 0;
                                            case NORMAL -> 1;
                                            case UPPER -> 2;
                                        })
                                .deceptive(event.deceptive())
                                .build()),
                shared(
                        FishFought.class,
                        event -> SExFishingHpRegen.builder()
                                .objectId(event.handle())
                                .secondsLeft(event.secondsLeft())
                                .health(event.health())
                                .struggling(event.struggling())
                                .outcome(
                                        switch (event.outcome()) {
                                            case null -> 0;
                                            case HURT -> 1;
                                            case HEALED -> 2;
                                        })
                                .action(
                                        switch (event.action()) {
                                            case null -> 0;
                                            case PUMPING -> 1;
                                            case REELING -> 2;
                                        })
                                .penalty(event.penalty())
                                .deceptive(event.deceptive())
                                .build()));
    }
}

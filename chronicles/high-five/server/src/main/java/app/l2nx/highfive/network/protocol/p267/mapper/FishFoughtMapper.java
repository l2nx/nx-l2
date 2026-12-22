/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.fishing.view.FishFought;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExFishingHpRegen;
import org.springframework.stereotype.Component;

@Component
public final class FishFoughtMapper implements SharedMapper<FishFought> {
    @Override
    public Class<FishFought> eventType() {
        return FishFought.class;
    }

    @Override
    public ExFishingHpRegen map(FishFought event) {
        return new ExFishingHpRegen(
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
                event.deceptive());
    }
}

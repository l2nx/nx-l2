/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.fishing.view.FishHooked;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExFishingStartCombat;
import org.springframework.stereotype.Component;

@Component
public final class FishHookedMapper implements SharedMapper<FishHooked> {
    @Override
    public Class<FishHooked> eventType() {
        return FishHooked.class;
    }

    @Override
    public ExFishingStartCombat map(FishHooked event) {
        return new ExFishingStartCombat(
                event.handle(),
                event.secondsLeft(),
                event.health(),
                event.struggling(),
                switch (event.difficulty()) {
                    case BEGINNER -> 0;
                    case NORMAL -> 1;
                    case UPPER -> 2;
                },
                event.deceptive());
    }
}

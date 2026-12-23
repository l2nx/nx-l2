/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.mechanics.events.holders;

import app.l2nx.highfive.mechanics.events.EventType;

public record OnSeedOfInfinityStage(int stage) implements IBaseEvent {
    @Override
    public EventType getType() {
        return EventType.ON_SEED_OF_INFINITY_STAGE;
    }
}

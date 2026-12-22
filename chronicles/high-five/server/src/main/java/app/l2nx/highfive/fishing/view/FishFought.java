/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.fishing.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;
import lombok.Builder;

/**
 * The state of the fish after a second or after an action of the player.
 * @param action {@code null} when only a second has passed
 * @param outcome {@code null} when only a second has passed or the fish has resisted
 */
@Builder(toBuilder = true)
public record FishFought(
        int handle,
        int secondsLeft,
        int health,
        boolean struggling,
        boolean deceptive,
        Action action,
        Outcome outcome,
        int penalty)
        implements ViewEvent, CrowdEvent {
    public enum Action {
        PUMPING,
        REELING
    }

    public enum Outcome {
        HURT,
        HEALED
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}

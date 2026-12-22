/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.fishing.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

@Builder(toBuilder = true)
public record FishHooked(
        int handle, int secondsLeft, int health, boolean struggling, boolean deceptive, Difficulty difficulty)
        implements ViewEvent {
    public enum Difficulty {
        BEGINNER,
        NORMAL,
        UPPER
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** @param bonusPercent what the recommendations add to the experience now */
@Builder(toBuilder = true)
public record RecommendationsShown(
        int leftToGive, int received, int bonusSecondsLeft, int bonusPercent, BonusTime bonusTime)
        implements ViewEvent {
    public enum BonusTime {
        RUNNING,
        PAUSED,
        OVER
    }
}

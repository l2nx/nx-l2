/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** The options are on the item, or nothing was taken. */
@Builder(toBuilder = true)
public record AugmentationRolled(boolean succeeded, int option1, int option2) implements ViewEvent {
    public static final AugmentationRolled REFUSED = new AugmentationRolled(false, 0, 0);
}

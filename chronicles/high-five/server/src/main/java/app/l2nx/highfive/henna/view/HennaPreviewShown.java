/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** One henna before it is drawn or erased, with the base stats now and then. */
@Builder(toBuilder = true)
public record HennaPreviewShown(boolean erased, HennaPrice price, long adena, BaseStats now, BaseStats then)
        implements ViewEvent {
    @Builder(toBuilder = true)
    public record BaseStats(int str, int con, int dex, int intel, int wit, int men) {}
}

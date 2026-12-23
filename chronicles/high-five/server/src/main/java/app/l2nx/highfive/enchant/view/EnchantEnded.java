/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/**
 * The scroll is used up.
 *
 * @param crystalTemplateId what the broken item became, 0 for nothing
 * @param level of the item after it, 0 for one that is gone
 */
@Builder(toBuilder = true)
public record EnchantEnded(End end, int crystalTemplateId, int crystals, int level) implements ViewEvent {
    public enum End {
        SUCCEEDED,
        /** The item is gone, for crystals or for nothing. */
        DESTROYED,
        /** A blessed scroll: the item lost its level. */
        RESET,
        /** A safe scroll: the item is as it was. */
        RETAINED
    }
}

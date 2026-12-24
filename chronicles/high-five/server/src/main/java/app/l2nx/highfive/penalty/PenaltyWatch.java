/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.penalty;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.PlayerInventoryHook;
import org.springframework.stereotype.Component;

@Component
class PenaltyWatch implements PlayerInventoryHook {
    @Override
    public void weightChanged(Player player) {
        LoadPenalty.refresh(player);
    }

    @Override
    public void wornChanged(Player player) {
        GradePenalty.refresh(player);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.territory.view.TerritoryView;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TerritoryWars {
    private final TerritoryWarManager manager;

    /** Whether the fight itself is on, not only the channel around it. */
    public boolean isOn() {
        return manager.isTWInProgress();
    }

    /** @return {@code null} for who fought for nobody in the last war, or has taken the reward */
    public @Nullable WarReward rewardOf(Player player) {
        final int[] territoryAndBadges = manager.calcReward(player);
        if (territoryAndBadges[0] == 0) {
            return null;
        }
        final int castleId = territoryAndBadges[0] - TerritoryView.FIRST_ID;
        return new WarReward(
                castleId, CastleManager.getInstance().getCastleById(castleId).getName(), territoryAndBadges[1]);
    }
}

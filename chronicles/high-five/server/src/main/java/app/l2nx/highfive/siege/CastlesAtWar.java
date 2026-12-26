/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CastlesAtWar {
    private final TerritoryWarManager territoryWar;

    /** A war of the territories is fought at every castle. */
    public boolean isFoughtOver(Castle castle) {
        return castle.getSiege().isInProgress() || territoryWar.isTWInProgress();
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import app.l2nx.highfive.managers.TerritoryWarManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TerritoryWars {
    private final TerritoryWarManager manager;

    /** Whether the fight itself is on, not only the channel around it. */
    public boolean isOn() {
        return manager.isTWInProgress();
    }
}

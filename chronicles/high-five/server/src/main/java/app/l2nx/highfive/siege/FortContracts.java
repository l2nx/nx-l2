/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.partition.WorldPartition;
import org.springframework.stereotype.Service;

/** The fortresses that have bound themselves to a castle. */
@Service
public class FortContracts {
    public boolean hasAny(int castleId) {
        WorldPartition.assertOwner();
        return FortManager.getInstance().getForts().stream().anyMatch(fort -> fort.getContractedCastleId() == castleId);
    }
}

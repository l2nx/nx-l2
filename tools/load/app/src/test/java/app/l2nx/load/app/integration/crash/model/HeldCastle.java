/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Map;
import lombok.Builder;

/**
 * What a lord has: the adena in the bag and in the treasury, what was bought for the castle, and the Blood Alliances.
 *
 * @param gates the level of each kind of gate that is stronger than at first
 * @param functions the level of each function
 * @param earned Blood Alliances the clan has not taken from the warehouse keeper yet
 * @param alliances Blood Alliances in the bag
 * @param oaths Blood Oaths in the bag
 */
@Builder(toBuilder = true)
public record HeldCastle(
        long adena,
        long treasury,
        Map<Integer, Integer> gates,
        Map<Integer, Integer> functions,
        long earned,
        long alliances,
        long oaths) {
    public HeldCastle {
        gates = Map.copyOf(gates);
        functions = Map.copyOf(functions);
    }
}

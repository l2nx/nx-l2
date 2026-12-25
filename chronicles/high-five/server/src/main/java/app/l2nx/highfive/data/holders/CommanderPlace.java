/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.holders;

import app.l2nx.highfive.util.StatSet;
import lombok.Builder;

/** @param number from 1 to 4, decides what the commander shouts when it falls */
@Builder(toBuilder = true)
public record CommanderPlace(int number, int npcId, SpawnPoint spawnPoint) {
    public static CommanderPlace of(StatSet set) {
        return CommanderPlace.builder()
                .number(set.getInt("number"))
                .npcId(set.getInt("npcId"))
                .spawnPoint(SpawnPoint.of(set))
                .build();
    }
}

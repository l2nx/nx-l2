/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.holders;

import app.l2nx.highfive.util.StatSet;
import lombok.Builder;

/** Where a combat flag of a fortress lies. */
@Builder(toBuilder = true)
public record FlagPlace(int itemId, int x, int y, int z) {
    public static FlagPlace of(StatSet set) {
        return FlagPlace.builder()
                .itemId(set.getInt("itemId"))
                .x(set.getInt("x"))
                .y(set.getInt("y"))
                .z(set.getInt("z"))
                .build();
    }
}

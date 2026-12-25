/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.holders;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.util.StatSet;
import java.util.Arrays;
import java.util.List;
import lombok.Builder;

/**
 * Where a tower of a castle stands during a siege.
 *
 * @param zones the traps a flame tower works, none for a control tower
 */
@Builder(toBuilder = true)
public record TowerPlace(int npcId, int x, int y, int z, List<Integer> zones) {
    public TowerPlace {
        zones = List.copyOf(zones);
    }

    public static TowerPlace of(StatSet set) {
        return TowerPlace.builder()
                .npcId(set.getInt("npcId"))
                .x(set.getInt("x"))
                .y(set.getInt("y"))
                .z(set.getInt("z"))
                .zones(
                        set.contains("zones")
                                ? Arrays.stream(set.getIntArray("zones", " "))
                                        .boxed()
                                        .toList()
                                : List.of())
                .build();
    }

    public Location toLocation() {
        return new Location(x, y, z);
    }
}

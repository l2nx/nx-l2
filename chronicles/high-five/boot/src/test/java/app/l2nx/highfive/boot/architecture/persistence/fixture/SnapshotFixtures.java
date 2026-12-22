/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence.fixture;

import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

public final class SnapshotFixtures {
    private SnapshotFixtures() {}

    private interface NoRows extends Snapshot<UUID, String> {
        @Override
        default Set<UUID> keys() {
            return Set.of();
        }

        @Override
        default Map<UUID, String> rows(Function<UUID, String> saved) {
            return Map.of();
        }
    }

    private record Value(UUID id, List<String> names) {}

    private static final class Changing {
        int count;
    }

    private record HoldsChanging(Changing inside) {}

    public record OfValues(UUID id, Map<UUID, Value> values) implements NoRows {}

    public record OfALiveObject(Changing live) implements NoRows {}

    public record OfALiveObjectDeepInside(Map<UUID, HoldsChanging> values) implements NoRows {}

    public record OfAMutableCollection(ArrayList<String> names) implements NoRows {}

    public record OfAnArray(int[] counts) implements NoRows {}

    public record OfALambda(Supplier<String> later) implements NoRows {}

    public static final class NotFinal implements NoRows {
        int count;
    }
}

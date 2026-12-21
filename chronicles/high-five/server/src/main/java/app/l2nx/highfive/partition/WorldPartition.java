/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.engine.core.persistence.value.PendingItems;
import lombok.Builder;

// TODO: remove WorldPartition when legacy singletons become beans that receive the loop (#41).

public final class WorldPartition {
    private static final boolean ASSERT_OWNER = WorldPartition.class.desiredAssertionStatus();
    private static volatile Bound world;

    private WorldPartition() {}

    static void bind(Loop loop) {
        world = new Bound(loop);
    }

    static Loop swap(Loop next) {
        final Bound previous = world;
        world = next == null ? null : new Bound(next);
        return previous == null ? null : previous.loop();
    }

    public static Loop loop() {
        return bound().loop();
    }

    /** Always on: for the entry points another thread can reach, such as the {@code World} registry. */
    public static void checkOwner() {
        loop().checkOwner();
    }

    /**
     * The check of every single-writer method, on only with {@code -ea} (tests, load runs, the test server): always
     * on it cost 35-54% on the stat and skill paths, and production relies on the entry points and the build gates.
     */
    public static void assertOwner() {
        if (ASSERT_OWNER) {
            loop().checkOwner();
        }
    }

    public static void offer(Runnable work) {
        loop().execute(work);
    }

    /** World loop only, checked: a second writer would corrupt the marks that guard value. */
    public static InFlightAggregates inFlightAggregates() {
        final Bound bound = bound();
        bound.loop().checkOwner();
        return bound.inFlight();
    }

    /** World loop only. */
    public static LoadedCharacters loadedCharacters() {
        return bound().loaded();
    }

    /** World loop only. */
    public static LoadedGameAccounts loadedGameAccounts() {
        return bound().gameAccounts();
    }

    /** World loop only, checked. */
    public static PendingItems pendingItems() {
        final Bound bound = bound();
        bound.loop().checkOwner();
        return bound.pending();
    }

    /** World loop only, checked. */
    public static AwaitedStacks awaitedStacks() {
        final Bound bound = bound();
        bound.loop().checkOwner();
        return bound.awaited();
    }

    /** World loop only, checked. */
    public static WriteBehind writeBehind() {
        final Bound bound = bound();
        bound.loop().checkOwner();
        if (bound.writeBehind() == null) {
            throw new IllegalStateException("The write-behind of the world partition is not installed");
        }
        return bound.writeBehind();
    }

    // Installed by its world system in the startup pass: it is built on this partition's in-flight registry.
    static void install(WriteBehind writeBehind) {
        world = bound().toBuilder().writeBehind(writeBehind).build();
    }

    private static Bound bound() {
        final Bound bound = world;
        if (bound == null) {
            throw new IllegalStateException("The world partition is not running");
        }
        return bound;
    }

    @Builder(toBuilder = true)
    private record Bound(
            Loop loop,
            InFlightAggregates inFlight,
            LoadedCharacters loaded,
            LoadedGameAccounts gameAccounts,
            PendingItems pending,
            AwaitedStacks awaited,
            WriteBehind writeBehind) {
        Bound(Loop loop) {
            this(
                    loop,
                    new InFlightAggregates(),
                    new LoadedCharacters(),
                    new LoadedGameAccounts(),
                    new PendingItems(),
                    new AwaitedStacks(),
                    null);
        }
    }
}

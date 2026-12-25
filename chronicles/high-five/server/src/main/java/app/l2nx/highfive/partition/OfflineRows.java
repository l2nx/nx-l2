/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A character being read, built and not yet in the world, or out of the world and not saved for the last time yet, is
 * neither online nor offline: the writer's decision waits until it entered the world or left memory.
 */
public final class OfflineRows {
    /** In flight while a statement changes the rows of everybody who is not loaded. Whoever enters meanwhile is read after it. */
    public static final UUID OF_EVERYBODY = AggregateIds.named("offline-rows");

    private OfflineRows() {}

    /**
     * @param write begins once no other such statement is under way, and finds out only then whom it has to spare: who
     *     is loading already may have read the rows. It runs what it is given when the statement has its answer
     */
    public static void writeForEverybody(Consumer<Runnable> write) {
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        if (!inFlight.tryBegin(OF_EVERYBODY)) {
            inFlight.whenIdle(OF_EVERYBODY, () -> writeForEverybody(write));
            return;
        }
        final boolean[] ended = new boolean[1];
        final Runnable answered = () -> {
            if (!ended[0]) {
                ended[0] = true;
                inFlight.end(OF_EVERYBODY);
            }
        };
        try {
            write.accept(answered);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            // Nobody could enter the game any more.
            answered.run();
            throw e;
        }
    }

    public static void whenSettled(int characterHandle, Runnable decision) {
        final Optional<UUID> characterId = IdManager.getInstance().findId(characterHandle);
        if (characterId.isEmpty()) {
            decision.run();
            return;
        }
        WorldPartition.loadedCharacters().whenSettled(characterId.get(), decision);
    }

    public static void whenSettled(String characterName, Runnable decision) {
        final int handle = CharInfoTable.getInstance().getIdByName(characterName);
        if (handle < 0) {
            decision.run();
            return;
        }
        whenSettled(handle, decision);
    }

    /** Nothing happens for a character who is not in the world and is not about to enter it. */
    public static void whenInWorld(int characterHandle, Consumer<Player> action) {
        whenSettled(characterHandle, () -> {
            final Player player = World.getPlayer(characterHandle);
            if (player != null) {
                action.accept(player);
            }
        });
    }

    public static boolean isLoaded(int characterHandle) {
        if (World.getPlayer(characterHandle) != null) {
            return true;
        }
        return IdManager.getInstance()
                .findId(characterHandle)
                .map(id -> WorldPartition.loadedCharacters().isBusy(id)
                        || WorldPartition.loadedCharacters().find(id).isPresent())
                .orElse(false);
    }

    public static boolean isBusy(int characterHandle) {
        return IdManager.getInstance()
                .findId(characterHandle)
                .map(WorldPartition.loadedCharacters()::isBusy)
                .orElse(false);
    }
}

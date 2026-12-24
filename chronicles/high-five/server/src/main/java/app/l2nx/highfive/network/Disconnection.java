/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network;

import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Metrics;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.backoff.BackOffExecution;

/**
 * @author NB4L1, Mobius
 */
@Slf4j
public class Disconnection {

    private static final Logger ACCOUNTING_LOG = LoggerFactory.getLogger("accounting");
    private static final Counter SAVE_FAILURES = Counter.builder("l2nx.character.logout.save.failures")
            .description("Logout saves that failed")
            .register(Metrics.globalRegistry);

    private final GameClient client;
    private final Player player;

    private Disconnection(GameClient client, Player player) {
        this.client = client != null ? client : player != null ? player.getClient() : null;
        this.player = player != null ? player : client != null ? client.getPlayer() : null;

        // A session closes off the loop before it authed and once the loop has stopped; then no world task runs.
        if ((this.player != null) && WorldPartition.loop().inLoop()) {
            PlayerLifecycles.guarded("tasks", this.player, this.player::stopAllTasks);
            PlayerLifecycles.guarded(
                    "anti-feed",
                    this.player,
                    () -> AntiFeedManager.getInstance().onDisconnect(this.client, this.player));
        }

        if (this.client != null) {
            this.client.setPlayer(null);
            if ((this.player == null) && WorldPartition.loop().inLoop()) {
                AntiFeedManager.getInstance().onDisconnect(this.client, null);
            }
        }

        if (this.player != null) {
            this.player.setClient(null);
            if (WorldPartition.loop().inLoop()) {
                // At once: the connection may go on with the list of characters, and nothing of this world belongs
                // there.
                PlayerLifecycles.guarded(
                        "client view",
                        this.player,
                        () -> this.player.clientView().clear());
            }
        }
    }

    public static Disconnection of(GameClient client) {
        return new Disconnection(client, null);
    }

    public static Disconnection of(Player player) {
        return new Disconnection(null, player);
    }

    public static Disconnection of(GameClient client, Player player) {
        return new Disconnection(client, player);
    }

    /**
     * Repeats until a commit leaves nothing unsaved: a value transaction may apply while a write is in flight.
     * Players leave the world first, so a save of memory cannot undo a committed move.
     * Failed saves retry with the character loaded: mail delta-writes offline characters that stale memory would overwrite.
     */
    public void storeAndDelete() {
        if (player == null) {
            if (client != null) {
                ACCOUNTING_LOG.info("Logged out, {}", client);
            }
            return;
        }
        characterId().ifPresentOrElse(this::leaveAndSave, this::logOut);
    }

    private Optional<UUID> characterId() {
        return IdManager.getInstance().findId(player.getObjectId());
    }

    private void leaveAndSave(UUID characterId) {
        if (player.isOnline()) {
            player.leaveWorld();
        }
        WorldPartition.loadedCharacters().left(characterId, player);
        WorldPartition.inFlightAggregates().whenIdle(characterId, () -> {
            if (!WorldPartition.loadedCharacters().isSaveRetried(player)) {
                saveAndRelease(characterId, ScheduledRetry.pauses());
            }
        });
    }

    private void saveAndRelease(UUID characterId, BackOffExecution pauses) {
        if (!registeredFor(characterId)) {
            logOutAndRelease(characterId);
            return;
        }
        WorldPartition.writeBehind().save(characterId, CommitMode.SYNCHRONOUS, outcome -> {
            switch (outcome) {
                case SaveOutcome.Committed committed -> committed(characterId, pauses);
                case SaveOutcome.Failed failed -> saveFailed(characterId, pauses, failed.cause());
            }
        });
    }

    private void committed(UUID characterId, BackOffExecution pauses) {
        if (registeredFor(characterId) && WorldPartition.writeBehind().hasUnsavedChanges(characterId)) {
            saveAndRelease(characterId, pauses);
        } else {
            unregisterAndRelease(characterId);
        }
    }

    // A logout that comes after the character was released, and maybe loaded again, has no aggregate of its own.
    private boolean registeredFor(UUID characterId) {
        return WorldPartition.writeBehind()
                .find(characterId)
                .filter(aggregate -> aggregate instanceof CharacterAggregate character && character.player() == player)
                .isPresent();
    }

    private void saveFailed(UUID characterId, BackOffExecution pauses, Throwable failure) {
        SAVE_FAILURES.increment();
        final long pause = pauses.nextBackOff();
        log.error("Could not save {} on logout; it stays loaded and is saved again in {} ms", player, pause, failure);
        WorldPartition.loop().schedule(() -> retry(characterId, pauses), pause, TimeUnit.MILLISECONDS);
        WorldPartition.loadedCharacters().markSaveRetried(characterId, player);
    }

    /**
     * For the shutdown, once every aggregate committed: a save after a party member left would overwrite the
     * dissolved offline play group the shutdown saved.
     */
    public void deleteSavedWith(ServerPacket packet) {
        characterId().ifPresentOrElse(this::unregisterAndRelease, this::logOut);
        if (client != null) {
            client.close(packet);
        }
    }

    /** For the shutdown, once every aggregate committed: a player whose logout save is retried is saved already. */
    public static void deleteSaveRetried() {
        WorldPartition.loadedCharacters()
                .saveRetried()
                .forEach((player, characterId) -> Disconnection.of(player).unregisterAndRelease(characterId));
    }

    private void unregisterAndRelease(UUID characterId) {
        if (registeredFor(characterId)) {
            WorldPartition.writeBehind().unregister(characterId);
        }
        logOutAndRelease(characterId);
    }

    private void logOutAndRelease(UUID characterId) {
        try {
            logOut();
        } finally {
            WorldPartition.loadedCharacters().release(characterId, player);
        }
    }

    // The shutdown may have released the player before this retry.
    private void retry(UUID characterId, BackOffExecution pauses) {
        WorldPartition.inFlightAggregates().whenIdle(characterId, () -> {
            if (WorldPartition.loadedCharacters().isSaveRetried(player)) {
                saveAndRelease(characterId, pauses);
            }
        });
    }

    private void logOut() {
        try {
            if (player.isOnline() || player.hasLeftWorld()) {
                player.deleteMe();

                ACCOUNTING_LOG.info("Logged out, {}", player);
            }
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Could not take {} out of the world on logout", player, e);
        } finally {
            WorldPartition.loadedGameAccounts().detach(player, player.getAccountId());
        }
    }

    /**
     * For many together: from now on the client is not listened to. First the connections of all of them end in turns, then the characters leave.
     */
    public static void throwOut(Player player, ServerPacket packet) {
        final GameClient client = player.getClient();
        if (client != null) {
            client.session().holdForGood();
        }
        MassWork.run(Kind.PLAYER, () -> {
            if (client != null) {
                client.close(packet);
            }
            MassWork.run(Kind.PLAYER, () -> of(player).storeAndDelete());
        });
    }

    public void storeAndDeleteWith(ServerPacket packet) {
        storeAndDelete();

        if (client != null) {
            client.close(packet);
        }
    }

    public void storeAndCloseWith(ViewEvent event) {
        storeAndDelete();

        if (client != null) {
            client.port().emitAndClose(event);
        }
    }

    // On a failure it waits like a player in combat: leaving at once could be a way out of a fight.
    private boolean mayLeaveAtOnce() {
        try {
            return player.canLogout();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Could not tell whether {} may log out now", player, e);
            return false;
        }
    }

    /** The character leaves as after a lost connection, so to be thrown out is no way out of a fight. */
    public void dropWith(ViewEvent event) {
        onDisconnection();
        if (client != null) {
            client.port().emitAndClose(event);
        }
    }

    /** @see #dropWith(ViewEvent) */
    public void dropWith(ServerPacket packet) {
        onDisconnection();
        if (client != null) {
            client.close(packet);
        }
    }

    public void onDisconnection() {
        if (player == null) {
            return;
        }

        if (!WorldPartition.loop().inLoop()) {
            log.warn("{} was not saved on disconnection: the world loop has stopped.", player);
            return;
        }

        if (mayLeaveAtOnce()) {
            storeAndDelete();
        } else {
            characterId().ifPresent(id -> WorldPartition.loadedCharacters().markStaying(id, player));
            try {
                WorldPartition.loop()
                        .schedule(
                                // To end a connection costs less than to leave, so the ends of this time come faster
                                // than the exits.
                                () -> MassWork.run(Kind.PLAYER, () -> {
                                    if (player.isOnline()) {
                                        storeAndDelete();
                                    }
                                }),
                                AttackStanceTaskManager.COMBAT_TIME,
                                TimeUnit.MILLISECONDS);
            } catch (RejectedExecutionException e) {
                // The world loop has stopped, so no other writer is left and nobody waits for the combat delay.
                if (player.isOnline()) {
                    storeAndDelete();
                }
            }
        }
    }
}

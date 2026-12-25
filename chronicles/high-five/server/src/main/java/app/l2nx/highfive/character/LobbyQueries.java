/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.query.EntryQueries;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.managers.DailyResetManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.partition.WorldSystem;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * What the clients of the lobby wait for from the database, and the end of that wait. After a restart thousands enter at once, so a queue
 * is no reason to throw anybody out: a client whose query stands in it is disconnected when the database has answered none of them for
 * {@link #LIMIT}. One that waits for something else, as for the save of its last exit, has the same time from its choice on.
 *
 * <p>The connection is closed, not the session freed: every way of the lobby knows what to do with an answer for a client that has gone.
 */
@Slf4j
@Component
@SingleWriter
@RequiredArgsConstructor
public class LobbyQueries implements WorldSystem {
    static final Duration LIMIT = Duration.ofSeconds(10);
    private static final Duration LOOK = Duration.ofSeconds(1);

    private final EntryQueries queries;
    private final AggregateWriter saves;
    private final Map<GameClient, Wait> waits = new LinkedHashMap<>();
    private long lastAnswer;

    private static final class Wait {
        private final int hold;
        private long since;
        private boolean inTheQueue;

        private Wait(int hold, long since) {
            this.hold = hold;
            this.since = since;
        }
    }

    @Override
    public void install(Loop loop) {
        WorldPartition.assertOwner();
        loop.scheduleAtFixedRate(this::endLongWaits, LOOK.toMillis(), LOOK.toMillis(), TimeUnit.MILLISECONDS);
    }

    /** Known by the saves. Whoever comes now is refused at once: nothing has begun for it yet. */
    public boolean isDatabaseAway() {
        WorldPartition.assertOwner();
        return saves.isDatabaseKnownToBeAway();
    }

    /** Holds the session of the client, which its answer releases. */
    public void await(GameClient client) {
        WorldPartition.assertOwner();
        await(client, Duration.ZERO);
    }

    /** @param before what passes before the database is asked */
    public void await(GameClient client, Duration before) {
        WorldPartition.assertOwner();
        client.session().hold();
        waits.put(
                client,
                new Wait(client.session().currentHold(), WorldPartition.loop().gameNow() + before.toMillis()));
    }

    /** The client waits already ({@link #await}). */
    public <T> void run(GameClient client, Supplier<T> query, Consumer<T> onResult, Consumer<Throwable> onFailure) {
        WorldPartition.assertOwner();
        final Wait wait = waits.get(client);
        if (wait != null) {
            wait.inTheQueue = true;
        }
        queries.run(
                query,
                WorldPartition::offer,
                result -> {
                    lastAnswer = WorldPartition.loop().gameNow();
                    waits.remove(client);
                    onResult.accept(result);
                },
                failure -> {
                    waits.remove(client);
                    onFailure.accept(failure);
                });
    }

    private void endLongWaits() {
        final long now = WorldPartition.loop().gameNow();
        // Every load waits for the daily reset, long with many characters: that is no silence of the database.
        if (WorldPartition.inFlightAggregates().isInFlight(DailyResetManager.OFFLINE_RESET_ID) && !isDatabaseAway()) {
            waits.values().forEach(wait -> wait.since = Math.max(wait.since, now));
            return;
        }
        for (Iterator<Map.Entry<GameClient, Wait>> all = waits.entrySet().iterator(); all.hasNext(); ) {
            final Map.Entry<GameClient, Wait> entry = all.next();
            final GameClient client = entry.getKey();
            final Wait wait = entry.getValue();
            // It has its session back, and maybe somebody else holds it by now.
            if (client.session().currentHold() != wait.hold) {
                all.remove();
                continue;
            }
            final long since = wait.inTheQueue ? Math.max(wait.since, lastAnswer) : wait.since;
            if (now - since >= LIMIT.toMillis()) {
                all.remove();
                log.warn("{} is disconnected: the database has not answered for {} s", client, LIMIT.toSeconds());
                // Thousands may have waited.
                MassWork.run(Kind.LOGIN, () -> client.port().emitAndClose(ServerClosed.INSTANCE));
            }
        }
    }
}

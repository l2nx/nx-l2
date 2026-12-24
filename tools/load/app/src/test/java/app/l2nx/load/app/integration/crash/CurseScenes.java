/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.app.integration.client.GroundItem;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;

/**
 * Somebody gets a cursed weapon again and again. It falls in a death and is picked up, and the curse ends, also while its
 * holder is out of the game.
 */
@RequiredArgsConstructor
final class CurseScenes {
    static final String HOLDER = "crashcursed";
    private static final String MASTER = "crashcurser";
    static final List<String> NAMES = List.of(HOLDER, MASTER);

    /** Where no guard stands, away from {@link DeathScenes}. */
    private static final String PLACE = "x = -58500, y = -56889, z = -2032";

    private static final int LEVEL = 40;
    private static final long EXPERIENCE = 16_000_000;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;
    private P267Protocol protocol;
    private GameClient holder;
    private GameMaster master;

    /** A weapon always falls when its holder dies, where half of them would vanish. */
    static void configure(Path gameDistribution, LocalServers servers) throws IOException {
        final Path file = gameDistribution.resolve("data/CursedWeapons.xml");
        final String text = Files.readString(file);
        final String falling = text.replaceAll("<disapearChance val=\"\\d+\"", "<disapearChance val=\"-1\"");
        if (falling.equals(text)) {
            throw new IllegalStateException("No cursed weapon has a chance to vanish");
        }
        Files.writeString(file, falling);
        servers.askNothingBefore("cw_add");
    }

    /** No server is running. */
    void store() throws SQLException {
        final String names = "('" + String.join("', '", NAMES) + "')";
        execute("DELETE FROM game.items WHERE owner_id IN (SELECT id FROM game.characters WHERE name IN " + names
                + ")");
        execute("UPDATE game.characters SET character_level = %d, exp = %d, karma = 0, pk_kills = %d WHERE name = '%s'"
                .formatted(LEVEL, EXPERIENCE, CurseLaws.PK_KILLS, HOLDER));
    }

    /** No server is running. */
    void place() throws SQLException {
        execute("UPDATE game.characters SET " + PLACE + " WHERE name IN ('" + String.join("', '", NAMES) + "')");
        execute("UPDATE game.characters SET access_level = " + GameMaster.ACCESS_LEVEL + " WHERE name = '" + MASTER
                + "'");
    }

    /** The holder may have been killed with the weapon in its hand. */
    void enter(P267Protocol newProtocol) throws Exception {
        protocol = newProtocol;
        master = new GameMaster(loop, MASTER);
        master.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        enterHolder();
        if (isStoredCursed()) {
            await("the weapon is in the bag after the restart", this::isHeld);
            master.endCurse();
            awaitFree();
        }
    }

    /** The weapon may stay with its holder at the end. */
    void play(Duration time) throws Exception {
        final long end = System.nanoTime() + time.toNanos();
        while (System.nanoTime() < end) {
            turn();
        }
        if (random.nextBoolean()) {
            giveTheWeapon();
        }
    }

    void turn() throws Exception {
        giveTheWeapon();
        if (random.nextBoolean()) {
            // Else the beginning and the end are often in one commit.
            await("the curse is stored", this::isStoredCursed);
        }
        switch (random.nextInt(3)) {
            case 0 -> {
                master.kill(holder.objectId());
                await("the weapon falls", () -> fallen() != null && !isHeld());
                final GroundItem weapon = fallen();
                if (random.nextBoolean()) {
                    awaitFree();
                }
                master.resurrect(holder.objectId());
                await("the holder sees the weapon", () -> holder.ground().containsKey(weapon.objectId()));
                await("the weapon is picked up", () -> {
                    if (!isHeld()) {
                        holder.click(weapon.objectId());
                    }
                    return isHeld();
                });
                master.endCurse();
            }
            case 1 -> {
                holder.leave();
                holder.stopped().get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
                await("the holder is stored out of the game", this::isStoredOutOfTheGame);
                master.endCurse();
                awaitFree();
                enterHolder();
            }
            default -> master.endCurse();
        }
        await("the weapon is gone", () -> !isHeld());
        awaitFree();
    }

    private void giveTheWeapon() throws Exception {
        master.giveCurse(holder.objectId());
        await("the weapon is in the bag", this::isHeld);
    }

    void assertNotBroken() throws Exception {
        for (GameClient client : List.of(holder, master)) {
            if (client.stopped().isDone()) {
                client.stopped().get();
                throw new AssertionError(client.account() + " was thrown out");
            }
        }
    }

    List<GameClient> clients() {
        return List.of(holder, master);
    }

    private void enterHolder() throws Exception {
        holder = new GameClient(loop, HOLDER, HOLDER, null, 0);
        holder.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    private boolean isHeld() {
        return holder.bag().values().stream().anyMatch(item -> item.templateId() == CurseLaws.WEAPON);
    }

    private GroundItem fallen() {
        return master.ground().values().stream()
                .filter(item -> item.templateId() == CurseLaws.WEAPON)
                .findFirst()
                .orElse(null);
    }

    private boolean isStoredCursed() throws SQLException {
        return count("SELECT count(*) FROM game.cursed_weapons WHERE item_template_id = " + CurseLaws.WEAPON) == 1;
    }

    /** Before it the login server may take the account for one in the game. */
    private boolean isStoredOutOfTheGame() throws SQLException {
        return count("SELECT count(*) FROM game.characters WHERE name = '%s' AND online_status = 'OFFLINE'"
                        .formatted(HOLDER))
                == 1;
    }

    private void awaitFree() throws Exception {
        await(
                "the holder is stored without the curse",
                () -> !isStoredCursed()
                        && count(
                                        "SELECT count(*) FROM game.characters WHERE name = '%s' AND karma = 0 AND pk_kills = %d"
                                                .formatted(HOLDER, CurseLaws.PK_KILLS))
                                == 1);
    }

    private void await(String event, Callable<Boolean> happened) throws Exception {
        CrashRunTest.await(event, happened);
    }

    private long count(String query) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(query)) {
            row.next();
            return row.getLong(1);
        }
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}

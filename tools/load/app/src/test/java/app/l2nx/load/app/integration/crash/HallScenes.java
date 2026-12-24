/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.HeldBids;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/** Two clans bid for a clan hall beside the bidders of {@link AuctionScenes}. */
@RequiredArgsConstructor
final class HallScenes {
    /** The leaders. */
    static final List<String> NAMES = List.of("crashhalla", "crashhallb");
    /** The first hall in the list of the auctioneer, and its lease. */
    static final int HALL = 22;

    static final long LEASE = 500_000;
    private static final long STARTING_BID = 20_000_000;

    private static final long ADENA = 50_000_000_000L;
    private static final int CLAN_LEVEL = 5;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;
    private List<HallBidClient> clients = List.of();
    private String highest;

    static void write(Path gameDistribution) throws IOException {
        Files.writeString(
                gameDistribution.resolve("data/spawns/Others/crash_hall_auction.xml"),
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <list enabled="true">
                <spawn name="crash_hall_auction">
                <npc id="%d" x="81070" y="149430" z="-3464" heading="0" respawnDelay="60" />
                </spawn>
                </list>
                """.formatted(HallBidClient.AUCTIONEER),
                StandardCharsets.UTF_8);
    }

    /** No server is running. The kill may have come before the sale of the hall was saved: the list would show it last. */
    void store() throws SQLException {
        execute("""
            INSERT INTO game.clan_hall_auctions (clan_hall_id, starting_bid, ends_at)
            VALUES (%d, %d, now() + interval '7 days') ON CONFLICT (clan_hall_id) DO NOTHING
            """.formatted(HALL, STARTING_BID));
        for (String leader : NAMES) {
            execute("""
                WITH clan AS (
                    INSERT INTO game.clans (id, name, clan_level, leader_character_id)
                    SELECT uuidv7(), '%1$sclan', %2$d, id FROM game.characters WHERE name = '%1$s'
                    RETURNING id),
                member AS (
                    UPDATE game.characters SET clan_id = clan.id, power_grade = 1 FROM clan WHERE name = '%1$s')
                INSERT INTO game.items (id, owner_id, item_template_id, count, enchant_level, location,
                    custom_type1, custom_type2)
                SELECT uuidv7(), id, %3$d, %4$d, 0, 'CLANWH', 0, 0 FROM clan
                """.formatted(leader, CLAN_LEVEL, SeededItems.ADENA, ADENA));
        }
    }

    /** Holds the end of the sale together with that of the last auction of an item. */
    void install(int lock) throws SQLException {
        execute("""
            CREATE CONSTRAINT TRIGGER held_end AFTER DELETE ON game.clan_hall_auctions
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (OLD.clan_hall_id = %d)
                EXECUTE FUNCTION crash_test.wait_for_the_test('%d')
            """.formatted(HALL, lock));
    }

    void enter(P267Protocol protocol) throws Exception {
        final List<HallBidClient> entered = new ArrayList<>();
        for (String name : NAMES) {
            final HallBidClient client = new HallBidClient(loop, name, random.split(), HALL);
            client.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            final HeldBids stored = stored(name);
            onTheLoop(client, bidder -> bidder.begin(stored));
            entered.add(client);
        }
        clients = List.copyOf(entered);
    }

    /** Until the server is killed. */
    void play() throws Exception {
        for (HallBidClient client : clients) {
            onTheLoop(client, HallBidClient::play);
        }
    }

    /** No server is running, and one is about to start. */
    void letItEnd(Duration left) throws SQLException {
        execute("UPDATE game.clan_hall_auctions SET ends_at = now() + interval '%d seconds' WHERE clan_hall_id = %d"
                .formatted(left.toSeconds(), HALL));
    }

    /** Both have a bid when the sale ends. */
    void bidForTheEnd() throws Exception {
        for (HallBidClient client : clients) {
            onTheLoop(client, bidder -> {
                if (bidder.has().bids().isEmpty()) {
                    bidder.bid();
                }
            });
            CrashRunTest.await(client.account() + " has a bid for the hall", () -> {
                assertNotBroken();
                return loop.submit(client::isIdle).get()
                        && !loop.submit(client::has).get().bids().isEmpty();
            });
        }
        long most = 0;
        for (HallBidClient client : clients) {
            final long bid = loop.submit(client::has).get().bids().get(HALL);
            if (bid > most) {
                most = bid;
                highest = client.account();
            }
        }
    }

    /**
     * No server is running, and one is about to start. The kill has taken the first lease with it, and the server would ask
     * for it a day later.
     */
    void letTheLeaseFallDue() throws SQLException {
        execute("UPDATE game.clan_hall_states SET paid_until = now() - interval '7 days' WHERE clan_hall_id = " + HALL);
    }

    boolean isSold() throws SQLException {
        return owner() != null;
    }

    /** By the next server: the hall is with the highest bidder, paid for once, and the sale does not come back. */
    void assertSold() throws Exception {
        CrashRunTest.await("the first lease of the hall", () -> count("""
            SELECT count(*) FROM game.clan_hall_states WHERE clan_hall_id = %d AND paid
            """.formatted(HALL)) == 1);
        assertThat(owner()).as("the owner of the hall").isEqualTo(highest);
        assertThat(count("SELECT count(*) FROM game.clan_hall_auctions WHERE clan_hall_id = " + HALL))
                .as("sales of the hall")
                .isZero();
    }

    List<HallBidClient> clients() {
        return clients;
    }

    void assertNotBroken() throws Exception {
        for (HallBidClient client : clients) {
            if (client.stopped().isDone()) {
                client.stopped().get();
                throw new AssertionError(client.account() + " was thrown out");
            }
        }
    }

    /** What the database has of a clan. */
    HeldBids stored(String leader) throws SQLException {
        final Map<Integer, Long> bids = new HashMap<>();
        final long bid = count("""
            SELECT coalesce(sum(b.bid_amount), 0) FROM game.clan_hall_auction_bids b
            JOIN game.clans k ON k.id = b.clan_id JOIN game.characters c ON c.id = k.leader_character_id
            WHERE c.name = '%s'
            """.formatted(leader));
        if (bid > 0) {
            bids.put(HALL, bid);
        }
        final long adena = count("""
            SELECT coalesce(sum(i.count), 0) FROM game.items i
            JOIN game.clans k ON k.id = i.owner_id JOIN game.characters c ON c.id = k.leader_character_id
            WHERE c.name = '%s'
            """.formatted(leader));
        return new HeldBids(adena, bids);
    }

    private String owner() throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT c.name FROM game.clan_hall_states s JOIN game.clans k ON k.id = s.owner_clan_id
                    JOIN game.characters c ON c.id = k.leader_character_id WHERE s.clan_hall_id = %d
                    """.formatted(HALL))) {
            return row.next() ? row.getString(1) : null;
        }
    }

    private void onTheLoop(HallBidClient client, Consumer<HallBidClient> work) throws Exception {
        loop.submit(() -> work.accept(client)).sync();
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

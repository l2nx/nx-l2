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
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * Three clans bid for clan halls beside the bidders of {@link AuctionScenes}: for one of the server, for one that its clan
 * sells, and for one whose clan cancels the sale.
 */
@RequiredArgsConstructor
final class HallScenes {
    private static final List<String> BIDDERS = List.of("crashhalla", "crashhallb", "crashhallc");
    private static final String SELLER = "crashseller";
    private static final String CANCELLER = "crashcancel";
    /** The leaders. */
    static final List<String> NAMES =
            Stream.concat(BIDDERS.stream(), Stream.of(SELLER, CANCELLER)).toList();

    private static final int OF_THE_SERVER = 22;
    private static final int OF_THE_SELLER = 23;
    private static final int OF_THE_CANCELLER = 24;
    static final Set<Integer> HALLS = Set.of(OF_THE_SERVER, OF_THE_SELLER, OF_THE_CANCELLER);
    private static final Set<Integer> SOLD = Set.of(OF_THE_SERVER, OF_THE_SELLER);

    /** Of each of the three. */
    static final long LEASE = 500_000;

    static final long STARTING_BID = 20_000_000;
    private static final long ADENA = 50_000_000_000L;
    private static final int CLAN_LEVEL = 5;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration PLAY = Duration.ofSeconds(8);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;
    private Map<String, HallBidClient> clients = Map.of();
    private Map<Integer, String> winners = Map.of();

    static void write(Path gameDistribution) throws IOException {
        Files.writeString(
                gameDistribution.resolve("data/spawns/Others/crash_hall_auction.xml"),
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <list enabled="true" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="../../xsd/spawns.xsd">
                <spawn name="crash_hall_auction">
                <npc id="%d" x="81070" y="149430" z="-3464" heading="0" respawnDelay="60" />
                </spawn>
                </list>
                """.formatted(HallBidClient.AUCTIONEER),
                StandardCharsets.UTF_8);
    }

    /** No server is running. The kill may have come before the sale of the first hall was saved: the list would show it last. */
    void store() throws SQLException {
        execute("""
            INSERT INTO game.clan_hall_auctions (clan_hall_id, starting_bid, ends_at)
            VALUES (%d, %d, now() + interval '7 days') ON CONFLICT (clan_hall_id) DO NOTHING
            """.formatted(OF_THE_SERVER, STARTING_BID));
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
        own(OF_THE_SELLER, SELLER);
        own(OF_THE_CANCELLER, CANCELLER);
    }

    private void own(int hall, String leader) throws SQLException {
        execute("DELETE FROM game.clan_hall_auctions WHERE clan_hall_id = " + hall);
        execute("""
            INSERT INTO game.clan_hall_states (clan_hall_id, owner_clan_id, paid_until, paid)
            SELECT %d, k.id, now() + interval '6 days', true
            FROM game.clans k JOIN game.characters c ON c.id = k.leader_character_id WHERE c.name = '%s'
            ON CONFLICT (clan_hall_id) DO UPDATE
            SET owner_clan_id = excluded.owner_clan_id, paid_until = excluded.paid_until, paid = excluded.paid
            """.formatted(hall, leader));
    }

    /** Holds the end of both sales together with that of the last auction of an item. */
    void install(int lock) throws SQLException {
        execute("""
            CREATE CONSTRAINT TRIGGER held_end AFTER DELETE ON game.clan_hall_auctions
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (OLD.clan_hall_id IN (%d, %d))
                EXECUTE FUNCTION crash_test.wait_for_the_test('%d')
            """.formatted(OF_THE_SERVER, OF_THE_SELLER, lock));
    }

    void enter(P267Protocol protocol) throws Exception {
        final Map<String, HallBidClient> entered = new LinkedHashMap<>();
        for (String name : NAMES) {
            final HallBidClient client = new HallBidClient(loop, name, random.split());
            client.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            final HeldBids stored = stored(name);
            onTheLoop(client, leader -> leader.begin(stored));
            entered.put(name, client);
        }
        clients = entered;
    }

    /** Two halls are put up for sale and one of them is taken back with a bid on it; after that bids at random until the kill. */
    void play() throws Exception {
        for (String seller : List.of(SELLER, CANCELLER)) {
            onTheLoop(clients.get(seller), HallBidClient::sell);
        }
        CrashRunTest.await("the sales of two clans", () -> sales(HALLS) == HALLS.size());
        for (String bidder : BIDDERS) {
            onTheLoop(clients.get(bidder), leader -> leader.play(List.copyOf(HALLS)));
        }
        TimeUnit.MILLISECONDS.sleep(PLAY.toMillis());
        for (String bidder : BIDDERS) {
            onTheLoop(clients.get(bidder), HallBidClient::rest);
        }
        awaitIdle();
        onTheLoop(clients.get(BIDDERS.getFirst()), leader -> leader.settleOn(OF_THE_CANCELLER));
        awaitIdle();
        onTheLoop(clients.get(CANCELLER), HallBidClient::cancelTheSale);
        CrashRunTest.await("the end of a cancelled sale", () -> sales(Set.of(OF_THE_CANCELLER)) == 0);
        for (String bidder : BIDDERS) {
            onTheLoop(clients.get(bidder), leader -> {
                if (leader.has().bids().containsKey(OF_THE_CANCELLER)) {
                    leader.bidWasReturned();
                }
                leader.play(List.copyOf(SOLD));
            });
        }
    }

    /** No server is running, and one is about to start. */
    void letThemEnd(Duration left) throws SQLException {
        execute(
                "UPDATE game.clan_hall_auctions SET ends_at = now() + interval '%d seconds' WHERE clan_hall_id IN (%d, %d)"
                        .formatted(left.toSeconds(), OF_THE_SERVER, OF_THE_SELLER));
    }

    /** One hall has two bids when its sale ends, the other one has one. */
    void bidForTheEnd() throws Exception {
        final Map<String, Integer> halls =
                Map.of(BIDDERS.get(0), OF_THE_SERVER, BIDDERS.get(1), OF_THE_SERVER, BIDDERS.get(2), OF_THE_SELLER);
        for (String bidder : BIDDERS) {
            onTheLoop(clients.get(bidder), leader -> leader.settleOn(halls.get(bidder)));
            // One after the other: whoever is outbid while bidding has no bid.
            awaitIdle();
        }
        final Map<Integer, String> highest = new HashMap<>();
        final Map<Integer, Long> most = new HashMap<>();
        for (String bidder : BIDDERS) {
            final int hall = halls.get(bidder);
            final Map<Integer, Long> bids =
                    loop.submit(() -> clients.get(bidder).has().bids()).get();
            assertThat(bids).as("the bid of %s", bidder).containsOnlyKeys(hall);
            if (bids.get(hall) > most.getOrDefault(hall, 0L)) {
                most.put(hall, bids.get(hall));
                highest.put(hall, bidder);
            }
        }
        assertThat(sales(SOLD)).as("sales that still go on when all have bid").isEqualTo(SOLD.size());
        winners = highest;
    }

    /** No server is running, and one is about to start. The kill has taken the first leases with it, and the server would ask for them a day later. */
    void letTheLeasesFallDue() throws SQLException {
        execute("UPDATE game.clan_hall_states SET paid_until = now() - interval '7 days' WHERE clan_hall_id IN (%d, %d)"
                .formatted(OF_THE_SERVER, OF_THE_SELLER));
    }

    boolean areSold() throws SQLException {
        return sales(SOLD) == 0;
    }

    /** By the next server: the halls are with the highest bidders, paid for, and the sales do not come back. */
    void assertSold() throws Exception {
        CrashRunTest.await(
                "the first leases of the halls",
                () -> count("""
            SELECT count(*) FROM game.clan_hall_states WHERE clan_hall_id IN (%d, %d) AND paid AND paid_until > now()
            """.formatted(OF_THE_SERVER, OF_THE_SELLER)) == SOLD.size());
        assertThat(owners()).as("the owners of the halls").containsAllEntriesOf(winners);
        assertThat(owners()).containsEntry(OF_THE_CANCELLER, CANCELLER);
        assertThat(sales(HALLS)).as("sales of the halls").isZero();
    }

    Collection<HallBidClient> clients() {
        return clients.values();
    }

    private void awaitIdle() throws Exception {
        CrashRunTest.await("the leaders have done what they were asked for", () -> {
            assertNotBroken();
            return loop.submit(() -> clients.values().stream().allMatch(HallBidClient::isIdle))
                    .get();
        });
    }

    void assertNotBroken() throws Exception {
        for (HallBidClient client : clients.values()) {
            if (client.stopped().isDone()) {
                client.stopped().get();
                throw new AssertionError(client.account() + " was thrown out");
            }
        }
    }

    /** What the database has of a clan. */
    HeldBids stored(String leader) throws SQLException {
        final Map<Integer, Long> bids = new HashMap<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT b.clan_hall_id, b.bid_amount FROM game.clan_hall_auction_bids b
                    JOIN game.clans k ON k.id = b.clan_id JOIN game.characters c ON c.id = k.leader_character_id
                    WHERE c.name = '%s'
                    """.formatted(leader))) {
            while (row.next()) {
                bids.put(row.getInt(1), row.getLong(2));
            }
        }
        final long adena = count("""
            SELECT coalesce(sum(i.count), 0) FROM game.items i
            JOIN game.clans k ON k.id = i.owner_id JOIN game.characters c ON c.id = k.leader_character_id
            WHERE c.name = '%s'
            """.formatted(leader));
        return new HeldBids(adena, bids);
    }

    private long sales(Set<Integer> halls) throws SQLException {
        return count("SELECT count(*) FROM game.clan_hall_auctions WHERE clan_hall_id IN (%s)"
                .formatted(halls.stream().map(String::valueOf).collect(Collectors.joining(", "))));
    }

    private Map<Integer, String> owners() throws SQLException {
        final Map<Integer, String> owners = new HashMap<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT s.clan_hall_id, c.name FROM game.clan_hall_states s
                    JOIN game.clans k ON k.id = s.owner_clan_id JOIN game.characters c ON c.id = k.leader_character_id
                    """)) {
            while (row.next()) {
                owners.put(row.getInt(1), row.getString(2));
            }
        }
        return owners;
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

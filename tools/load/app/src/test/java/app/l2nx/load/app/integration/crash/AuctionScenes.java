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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;

/**
 * Four bid for the items of three auctioneers. A bid in the last ten minutes makes an auction longer, so the end is played
 * by the next server: the test sets the time while none is running.
 */
@RequiredArgsConstructor
final class AuctionScenes {
    /** The last one is not in the game when the auction it has won ends. */
    static final List<String> NAMES = List.of("crashbida", "crashbidb", "crashbidc", "crashbidaway");
    /** In Giran, where the first auctioneer stands. */
    static final String PLACE = "x = 81085, y = 149410, z = -3464";

    private static final int WON_AT_HOME = 32_320;
    private static final int WON_FROM_AFAR = 32_321;
    /** Its end is at the commit when the server is killed. */
    private static final int KILLED_AT_THE_END = 32_322;

    static final List<Integer> AUCTIONEERS = List.of(WON_AT_HOME, WON_FROM_AFAR, KILLED_AT_THE_END);
    /** Weapons, which do not stack and which nobody else has. */
    static final Map<Integer, Integer> PRIZES =
            Map.of(WON_AT_HOME, 9_901, WON_FROM_AFAR, 9_902, KILLED_AT_THE_END, 9_903);

    private static final long FIRST_BID = 1_000;
    private static final long ADENA = 1_000_000_000;
    /** The advisory lock the test holds while the end of an auction has to wait at its commit. */
    static final int HELD_END = 32_322;

    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration PLAY = Duration.ofSeconds(25);
    /** For the bidders to enter and to bid, on a machine that needs no time to start a server. */
    private static final Duration BIDDING = Duration.ofSeconds(30);
    /** The end that has to wait comes after the others. */
    private static final Duration BETWEEN_THE_ENDS = Duration.ofSeconds(15);
    /** Longer than two save windows. */
    private static final Duration SAVES = Duration.ofSeconds(5);

    private static final int LAST_DEEDS = 3;

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;
    private List<AuctionClient> clients = List.of();

    /** The auctions of the server take the place of its own, and the other two auctioneers come to the first one. */
    static void write(Path gameDistribution) throws IOException {
        // The server creates the next auction of each at this hour: far from the run, whenever it is.
        final int hour = (LocalTime.now().getHour() + 12) % 24;
        final StringBuilder auctions = new StringBuilder("""
            <?xml version="1.0" encoding="UTF-8"?>
            <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="xsd/ItemAuctions.xsd">
            """);
        final StringBuilder spawns = new StringBuilder("""
            <?xml version="1.0" encoding="UTF-8"?>
            <list enabled="true" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="../../xsd/spawns.xsd">
            <spawn name="crash_auctions">
            """);
        int x = 81_100;
        for (int auctioneer : AUCTIONEERS) {
            auctions.append("""
                <instance id="%d" interval="1" hour_of_day="%d">
                    <item auctionItemId="1" itemId="%d" itemCount="1" auctionInitBid="%d" auctionLength="300" />
                </instance>
                """.formatted(auctioneer, hour, PRIZES.get(auctioneer), FIRST_BID));
            if (auctioneer != WON_AT_HOME) {
                spawns.append("<npc id=\"%d\" x=\"%d\" y=\"149430\" z=\"-3464\" heading=\"0\" respawnDelay=\"60\" />\n"
                        .formatted(auctioneer, x));
                x += 30;
            }
        }
        final Path data = gameDistribution.resolve("data");
        Files.writeString(data.resolve("ItemAuctions.xml"), auctions.append("</list>\n"), StandardCharsets.UTF_8);
        Files.writeString(
                data.resolve("spawns").resolve("Others").resolve("crash_auctions.xml"),
                spawns.append("</spawn>\n</list>\n"),
                StandardCharsets.UTF_8);
    }

    /** No server is running. */
    void store() throws SQLException {
        execute("""
            DELETE FROM game.items USING game.characters
            WHERE owner_id = characters.id AND characters.name IN (%s)
            """.formatted(quoted(NAMES)));
        for (String name : NAMES) {
            SeededItems.store(connection, name, Map.of(SeededItems.ADENA, ADENA));
        }
        for (int auctioneer : AUCTIONEERS) {
            execute("""
                INSERT INTO game.item_auctions (npc_id, auction_item_id, starts_at, ends_at, state)
                VALUES (%d, 1, now() - interval '1 hour', now() + interval '5 days', 'STARTED')
                """.formatted(auctioneer));
        }
    }

    /** Lets the end of the third auction pass, unless the test holds the lock. */
    void install() throws SQLException {
        execute("""
            CREATE CONSTRAINT TRIGGER held_end AFTER UPDATE ON game.item_auctions
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                WHEN (NEW.npc_id = %d AND NEW.state = 'FINISHED' AND OLD.state <> 'FINISHED')
                EXECUTE FUNCTION crash_test.wait_for_the_test('%d')
            """.formatted(KILLED_AT_THE_END, HELD_END));
    }

    /** All bid at each auction, and the one who goes away has the highest bid of the second one. */
    void playBids(P267Protocol protocol) throws Exception {
        enter(protocol, NAMES);
        for (AuctionClient client : clients) {
            onTheLoop(client, bidder -> AUCTIONEERS.forEach(bidder::bid));
        }
        final AuctionClient away = clients.getLast();
        final List<AuctionClient> others = clients.subList(0, clients.size() - 1);
        for (AuctionClient client : others) {
            onTheLoop(client, AuctionClient::play);
        }
        TimeUnit.MILLISECONDS.sleep(PLAY.toMillis());
        for (AuctionClient client : others) {
            onTheLoop(client, AuctionClient::rest);
        }
        awaitIdle();
        onTheLoop(away, bidder -> bidder.bid(WON_FROM_AFAR));
        awaitIdle();
        away.leave();
        away.stopped().get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        for (int deed = 0; deed < LAST_DEEDS; deed++) {
            for (AuctionClient client : others) {
                final int auctioneer = random.nextBoolean() ? WON_AT_HOME : KILLED_AT_THE_END;
                final boolean bids = random.nextInt(3) > 0;
                onTheLoop(client, bidder -> {
                    if (bids) {
                        bidder.bid(auctioneer);
                    } else {
                        bidder.takeBack(auctioneer);
                    }
                });
            }
        }
        TimeUnit.MILLISECONDS.sleep(random.nextLong(SAVES.toMillis()));
    }

    /**
     * The date is set before the server starts: a machine that is slow to start it is slow to let the bidders in too.
     *
     * @param longestStart of the servers so far
     */
    static Duration untilTheHeldEnd(Duration longestStart) {
        return untilTheEnd(longestStart).plus(BETWEEN_THE_ENDS);
    }

    private static Duration untilTheEnd(Duration longestStart) {
        return longestStart.multipliedBy(2).plus(BIDDING);
    }

    /** No server is running, and one is about to start. */
    void letThemEnd(Duration longestStart) throws SQLException {
        for (int auctioneer : AUCTIONEERS) {
            final Duration left =
                    auctioneer == KILLED_AT_THE_END ? untilTheHeldEnd(longestStart) : untilTheEnd(longestStart);
            execute(
                    "UPDATE game.item_auctions SET ends_at = now() + interval '%d seconds' WHERE npc_id = %d AND state = 'STARTED'"
                            .formatted(left.toSeconds(), auctioneer));
        }
        LateCommits.hold(connection, HELD_END);
    }

    /** Two auctions end, one of them without its winner, and the losers have their bids back. The third is at its commit then. */
    void playEnds(P267Protocol protocol) throws Exception {
        enter(protocol, NAMES.subList(0, NAMES.size() - 1));
        // Who has been outbid may have it back before the end as well; one of the two is not the highest.
        for (AuctionClient client : clients.subList(0, 2)) {
            onTheLoop(client, bidder -> bidder.takeBack(WON_AT_HOME));
        }
        assertThat(winners())
                .as("auctions that ended before the bidders were there")
                .isEmpty();
        CrashRunTest.await(
                "the end of two auctions",
                () -> winners().keySet(),
                ended -> ended.containsAll(List.of(WON_AT_HOME, WON_FROM_AFAR)));
        takeEverythingBack(List.of(WON_AT_HOME, WON_FROM_AFAR));
        CrashRunTest.await(
                "the end of the third auction and those of two clan halls wait at their commit",
                () -> LateCommits.heldCommits(connection),
                held -> held == 3);
        takeEverythingBack(List.of(KILLED_AT_THE_END));
        TimeUnit.MILLISECONDS.sleep(SAVES.toMillis());
    }

    /** The server is killed, and the database still works on the end. */
    void letTheEndCommit() throws Exception {
        LateCommits.letGo(connection, HELD_END);
        CrashRunTest.await("the end that was open", () -> winners().containsKey(KILLED_AT_THE_END));
    }

    /** By the next server: nothing ends again, and nobody but the winners has a bid left. */
    void assertEnded(P267Protocol protocol) throws Exception {
        final Map<Integer, String> winners = winners();
        assertThat(winners).as("who has won").containsOnlyKeys(AUCTIONEERS);
        assertThat(winners).containsEntry(WON_FROM_AFAR, NAMES.getLast());
        enter(protocol, NAMES);
        takeEverythingBack(AUCTIONEERS);
        for (AuctionClient client : clients) {
            assertThat(loop.submit(client::has).get().bids().keySet())
                    .as("the bids %s has left", client.account())
                    .isEqualTo(winners.keySet().stream()
                            .filter(auctioneer -> winners.get(auctioneer).equals(client.account()))
                            .collect(Collectors.toSet()));
        }
        assertThat(prizes()).as("who has the items").isEqualTo(winners);
        for (AuctionClient client : clients) {
            client.leave();
            client.stopped().get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        }
    }

    List<AuctionClient> clients() {
        return clients;
    }

    /** What the database has of a bidder. */
    HeldBids stored(String name) throws SQLException {
        final Map<Integer, Long> bids = new HashMap<>();
        long adena = 0;
        try (Statement statement = connection.createStatement()) {
            try (ResultSet row = statement.executeQuery("""
                SELECT a.npc_id, b.bid_amount FROM game.item_auction_bids b
                JOIN game.item_auctions a ON a.id = b.item_auction_id
                JOIN game.characters c ON c.id = b.character_id
                WHERE c.name = '%s' AND b.bid_amount IS NOT NULL
                """.formatted(name))) {
                while (row.next()) {
                    bids.put(row.getInt(1), row.getLong(2));
                }
            }
            try (ResultSet row = statement.executeQuery("""
                SELECT coalesce(sum(i.count), 0) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
                WHERE c.name = '%s' AND i.item_template_id = %d
                """.formatted(name, SeededItems.ADENA))) {
                row.next();
                adena = row.getLong(1);
            }
        }
        return new HeldBids(adena, bids);
    }

    void assertNotBroken() throws Exception {
        for (AuctionClient client : clients) {
            if (client.stopped().isDone() && !client.account().equals(NAMES.getLast())) {
                client.stopped().get();
                throw new AssertionError(client.account() + " was thrown out");
            }
        }
    }

    private void enter(P267Protocol protocol, List<String> names) throws Exception {
        final List<AuctionClient> entered = new ArrayList<>();
        for (String name : names) {
            final AuctionClient client = new AuctionClient(loop, name, random.split());
            client.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            final HeldBids stored = stored(name);
            onTheLoop(client, bidder -> bidder.begin(stored));
            entered.add(client);
        }
        clients = List.copyOf(entered);
    }

    private void takeEverythingBack(List<Integer> auctioneers) throws Exception {
        for (AuctionClient client : clients) {
            onTheLoop(client, bidder -> auctioneers.forEach(bidder::takeBack));
        }
        awaitIdle();
    }

    private void awaitIdle() throws Exception {
        CrashRunTest.await("the bidders have done what they were asked for", () -> {
            assertNotBroken();
            return loop.submit(() -> clients.stream().allMatch(AuctionClient::isIdle))
                    .get();
        });
    }

    private void onTheLoop(AuctionClient client, Consumer<AuctionClient> work) throws Exception {
        loop.submit(() -> work.accept(client)).sync();
    }

    private Map<Integer, String> winners() throws SQLException {
        return names("""
            SELECT a.npc_id, c.name FROM game.item_auctions a
            JOIN game.characters c ON c.id = a.winner_character_id WHERE a.state = 'FINISHED'
            """);
    }

    private Map<Integer, String> prizes() throws SQLException {
        final Map<Integer, String> prizes = new HashMap<>();
        for (Map.Entry<Integer, Integer> prize : PRIZES.entrySet()) {
            prizes.putAll(names("""
                SELECT %d, c.name FROM game.items i JOIN game.characters c ON c.id = i.owner_id
                WHERE i.item_template_id = %d
                """.formatted(prize.getKey(), prize.getValue())));
        }
        return prizes;
    }

    private Map<Integer, String> names(String query) throws SQLException {
        final Map<Integer, String> names = new HashMap<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(query)) {
            while (row.next()) {
                assertThat(names.put(row.getInt(1), row.getString(2)))
                        .as("another one at %d", row.getInt(1))
                        .isNull();
            }
        }
        return names;
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static String quoted(List<String> names) {
        return names.stream().collect(Collectors.joining("', '", "'", "'"));
    }
}

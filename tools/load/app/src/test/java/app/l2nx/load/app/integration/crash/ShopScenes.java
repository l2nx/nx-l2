/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.TownClient.Window;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Two of one clan, which owns the castle of the town, deal with a merchant. */
@Slf4j
@RequiredArgsConstructor
final class ShopScenes {
    private static final String CLAN = "crashshopclan";
    private static final int CASTLE = 1;
    /** A run has some thousand deals, and each purchase costs about 1,000. */
    private static final long ADENA = 1_000_000_000;
    /** Every privilege of a clan. */
    private static final int ALL_PRIVILEGES = (1 << 24) - 2;

    /** The advisory locks the test holds while a save has to wait at its commit; no save has a key like these. */
    private static final int HELD_PURCHASE = 907;

    private static final int HELD_SALE = 1_514;

    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);
    /** Longer than two save windows: whoever is saved apart from the held purchase is saved by then. */
    private static final Duration SAVES = Duration.ofSeconds(5);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;
    private final ShopGoods goods;
    private final Deque<Integer> lastPieces = new ArrayDeque<>(ShopGoods.LAST_PIECES);
    private final Map<Integer, String> winners = new HashMap<>();
    private ShopClient shop;
    private ShopClient buyer;

    /** No server is running. The buyer leads the clan: only a leader takes something out of its warehouse. */
    void store() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                DELETE FROM game.items USING game.characters
                WHERE owner_id = characters.id AND characters.name IN ('%1$s', '%2$s');
                WITH clan AS (
                    INSERT INTO game.clans (id, name, clan_level, leader_character_id)
                    SELECT uuidv7(), '%3$s', 5, id FROM game.characters WHERE name = '%2$s'
                    RETURNING id),
                ranks AS (
                    INSERT INTO game.clan_rank_privileges (clan_id, power_grade, privilege_mask)
                    SELECT id, grade, %4$d FROM clan, generate_series(1, 9) AS grade)
                UPDATE game.characters SET clan_id = clan.id, power_grade = CASE name WHEN '%2$s' THEN 1 ELSE 5 END
                FROM clan WHERE name IN ('%1$s', '%2$s');
                INSERT INTO game.castle_states (castle_id, owner_clan_id, tax_percent)
                SELECT %5$d, id, %6$d FROM game.clans WHERE name = '%3$s'
                ON CONFLICT (castle_id) DO UPDATE
                SET owner_clan_id = excluded.owner_clan_id, tax_percent = excluded.tax_percent, treasury = 0
                """.formatted(
                            ShopClient.NAMES.getFirst(),
                            ShopClient.NAMES.getLast(),
                            CLAN,
                            ALL_PRIVILEGES,
                            CASTLE,
                            ShopLaws.TAX_OF_THE_CASTLE));
        }
        for (String name : ShopClient.NAMES) {
            SeededItems.store(connection, name, Map.of(SeededItems.ADENA, ADENA));
        }
    }

    /** Triggers that let every new necklace and every sale of a book pass, unless the test holds the lock. */
    void install() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            // Asks for the lock again and again: a save gives up a lock it waits for after five seconds.
            statement.execute("""
                CREATE FUNCTION crash_test.wait_for_the_test() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    WHILE NOT pg_try_advisory_xact_lock_shared(TG_ARGV[0]::integer) LOOP
                        PERFORM pg_sleep(0.05);
                    END LOOP;
                    RETURN NULL;
                END
                $$;
                CREATE CONSTRAINT TRIGGER held_purchase AFTER INSERT ON game.items
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.item_template_id = %1$d)
                    EXECUTE FUNCTION crash_test.wait_for_the_test('%2$d');
                CREATE CONSTRAINT TRIGGER held_sale AFTER UPDATE ON game.items
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                    WHEN (NEW.item_template_id = %3$d AND NEW.count < OLD.count)
                    EXECUTE FUNCTION crash_test.wait_for_the_test('%4$d')
                """.formatted(ShopGoods.NECKLACE, HELD_PURCHASE, ShopGoods.BOOK, HELD_SALE));
        }
    }

    void enter(P267Protocol protocol) throws Exception {
        shop = enter(protocol, ShopClient.NAMES.getFirst());
        buyer = enter(protocol, ShopClient.NAMES.getLast());
        awaitBagsStored();
    }

    private ShopClient enter(P267Protocol protocol, String name) throws Exception {
        final ShopClient client = new ShopClient(loop, name, random.split(), goods);
        client.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        return client;
    }

    /** What has to happen in every round, and then deals at random until the server is killed. */
    void play() throws Exception {
        openShop(shop);
        openShop(buyer);
        for (int race = 0; race < 2; race++) {
            raceForTheLastPiece();
        }
        sellWhatWasPassedOn(this::exchange);
        sellWhatWasPassedOn(this::passThroughTheWarehouse);
        sellWhatWasPassedOnWhileBeingSaved();
        takeBackAfterASave();
        openShop(shop);
        openShop(buyer);
        loop.submit(() -> List.of(shop, buyer).forEach(ShopClient::play)).sync();
    }

    void assertNotBroken() throws Exception {
        for (ShopClient client : List.of(shop, buyer)) {
            if (client.stopped().isDone()) {
                client.stopped().get();
                throw new AssertionError(client.account() + " was thrown out");
            }
        }
        log.info(
                "{} deals of {} and {} of {}",
                loop.submit(shop::deals).get(),
                shop.account(),
                loop.submit(buyer::deals).get(),
                buyer.account());
    }

    /** Whoever was told it has a last piece has it. */
    void assertLastPiecesStored() throws SQLException {
        final Map<String, Map<Integer, Long>> stored = storedBags();
        winners.forEach((template, winner) -> assertThat(stored.get(winner))
                .as("the last piece %d of %s", template, winner)
                .containsEntry(template, 1L));
    }

    /**
     * What the two were told is stored, but for the last moments. An old state that is right in itself breaks no law, so
     * saves that have stopped show only here.
     */
    void assertDealsStored(long killedAt, Duration allowance) throws Exception {
        final Map<String, Map<Integer, Long>> stored = storedBags();
        for (ShopClient client : List.of(shop, buyer)) {
            final List<ShopClient.SeenBag> seen = loop.submit(client::seenBags).get();
            int last = seen.size() - 1;
            while (last >= 0 && !seen.get(last).counts().equals(stored.get(client.account()))) {
                last--;
            }
            // One the client has not seen is newer than all it was told.
            final Duration outOfDate = last < 0 || last == seen.size() - 1
                    ? Duration.ZERO
                    : Duration.ofNanos(killedAt - seen.get(last + 1).since());
            log.info(
                    "the stored bag of {} is {} of {}, out of date for {}",
                    client.account(),
                    last + 1,
                    seen.size(),
                    outOfDate);
            assertThat(outOfDate)
                    .as("how long before the kill the stored bag of %s was out of date", client.account())
                    .isLessThanOrEqualTo(allowance);
        }
    }

    /** What the merchant shows is the stock of the database, and what is sold out is not in the list. */
    void assertStockShown() throws Exception {
        openShop(shop);
        final Map<Integer, Long> expected = new HashMap<>(goods.limited());
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("SELECT item_template_id, stock_count FROM game.buylist_stocks"
                        + " WHERE buylist_id = " + ShopGoods.LIST)) {
            while (row.next()) {
                expected.put(row.getInt(1), row.getLong(2));
            }
        }
        expected.values().removeIf(count -> count == 0);
        final Map<Integer, Long> shown = new HashMap<>(loop.submit(shop::offers).get());
        shown.keySet().retainAll(goods.limited().keySet());
        assertThat(shown).as("the limited stock").isEqualTo(expected);
    }

    void leave() throws Exception {
        for (ShopClient client : List.of(shop, buyer)) {
            client.leave();
            client.stopped().get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        }
    }

    /** Both ask for it at the same moment. One has it, and the other one is shown the list anew. */
    private void raceForTheLastPiece() throws Exception {
        final int template = lastPieces.removeFirst();
        final int deals = sum(shop.deals(), buyer.deals());
        final int refusals = sum(shop.refusals(), buyer.refusals());
        final int lists = sum(shop.lists(), buyer.lists());
        loop.submit(() -> List.of(shop, buyer).forEach(client -> client.buy(template, 1)))
                .sync();
        CrashRunTest.await(
                "one of two has the last piece " + template + ", the other one a new list",
                () -> loop.submit(() -> "%d deals, %d refusals, %d lists"
                                .formatted(
                                        shop.deals() + buyer.deals() - deals,
                                        shop.refusals() + buyer.refusals() - refusals,
                                        shop.lists() + buyer.lists() - lists))
                        .get(),
                "1 deals, 1 refusals, 1 lists"::equals);
        // The bag may follow the answer.
        CrashRunTest.await(
                "the last piece " + template + " is in one bag", () -> having(template), names -> names.size() == 1);
        winners.put(template, having(template).getFirst());
    }

    private List<String> having(int template) {
        return List.of(shop, buyer).stream()
                .filter(client -> held(client, template) != null)
                .map(ShopClient::account)
                .toList();
    }

    private static int sum(int first, int second) {
        return first + second;
    }

    /** The purchase is still at its commit when the next holder has sold the thing: both have to be saved together. */
    private void sellWhatWasPassedOn(Passing passing) throws Exception {
        hold(HELD_PURCHASE);
        try {
            final HeldItem bought = buyANecklace();
            awaitHeldCommits(1);
            passing.pass(bought);
            openShop(buyer);
            deal(buyer, () -> buyer.sell(held(buyer, bought), 1));
            TimeUnit.MILLISECONDS.sleep(SAVES.toMillis());
        } finally {
            letGo(HELD_PURCHASE);
        }
        awaitBagsStored();
    }

    /** The same, while a save of the next holder is at its commit that knows nothing of the thing, and ends first. */
    private void sellWhatWasPassedOnWhileBeingSaved() throws Exception {
        deal(buyer, () -> buyer.buy(ShopGoods.BOOK, 2));
        CrashRunTest.await(buyer.account() + " has books", () -> held(buyer, ShopGoods.BOOK) != null);
        awaitBagsStored();
        hold(HELD_PURCHASE);
        try {
            hold(HELD_SALE);
            try {
                final HeldItem bought = buyANecklace();
                awaitHeldCommits(1);
                deal(buyer, () -> buyer.sell(held(buyer, ShopGoods.BOOK), 1));
                awaitHeldCommits(2);
                exchange(bought);
                openShop(buyer);
                deal(buyer, () -> buyer.sell(held(buyer, bought), 1));
            } finally {
                letGo(HELD_SALE);
            }
            awaitHeldCommits(1);
            TimeUnit.MILLISECONDS.sleep(SAVES.toMillis());
        } finally {
            letGo(HELD_PURCHASE);
        }
        awaitBagsStored();
    }

    private void hold(int lock) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("SELECT pg_advisory_lock(" + lock + ")");
        }
    }

    private void letGo(int lock) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("SELECT pg_advisory_unlock(" + lock + ")");
        }
    }

    private void awaitHeldCommits(int count) throws Exception {
        CrashRunTest.await(
                count + " saves wait at their commit",
                () -> LateCommits.heldCommits(connection),
                held -> held == count);
    }

    private void exchange(HeldItem item) throws Exception {
        loop.submit(() -> shop.handOver(item, buyer)).sync();
        CrashRunTest.await(buyer.account() + " has got it", () -> held(buyer, item) != null);
    }

    private void passThroughTheWarehouse(HeldItem item) throws Exception {
        open(shop, Window.SHOP_CLAN_DEPOSIT);
        CrashRunTest.await(
                "the warehouse of the clan is open",
                () -> loop.submit(() -> shop.isOpenForDeposit(Window.SHOP_CLAN_DEPOSIT) ? "" : shop.lastWords())
                        .get(),
                String::isEmpty);
        loop.submit(() -> shop.deposit(item)).sync();
        CrashRunTest.await(shop.account() + " has put it away", () -> held(shop, item) == null);
        open(buyer, Window.SHOP_CLAN_WITHDRAW);
        CrashRunTest.await(
                "the warehouse of the clan shows it", () -> buyer.shelf().containsKey(item.objectId()));
        loop.submit(() -> buyer.withdraw(item)).sync();
        CrashRunTest.await(buyer.account() + " has taken it out", () -> held(buyer, item) != null);
        openShop(shop);
    }

    /** The row of the thing is gone by then, and it gets a new one. */
    private void takeBackAfterASave() throws Exception {
        final HeldItem bought = buyANecklace();
        awaitBagsStored();
        deal(shop, () -> shop.sell(bought, 1));
        // The bag may follow the answer, and the old one is stored already.
        CrashRunTest.await(shop.account() + " has sold it", () -> held(shop, bought) == null);
        awaitBagsStored();
        deal(shop, shop::takeBackTheLast);
        CrashRunTest.await(
                shop.account() + " has it back",
                () -> shop.bag().values().stream().anyMatch(item -> item.templateId() == ShopGoods.NECKLACE));
        awaitBagsStored();
    }

    private HeldItem buyANecklace() throws Exception {
        final Set<Integer> before = new HashSet<>(shop.bag().keySet());
        deal(shop, () -> shop.buy(ShopGoods.NECKLACE, 1));
        final Callable<HeldItem> bought = () -> shop.bag().values().stream()
                .filter(item -> item.templateId() == ShopGoods.NECKLACE && !before.contains(item.objectId()))
                .findFirst()
                .orElse(null);
        CrashRunTest.await(shop.account() + " has a necklace", () -> bought.call() != null);
        return bought.call();
    }

    private void deal(ShopClient client, Runnable ask) throws Exception {
        final int before = loop.submit(client::deals).get();
        loop.submit(ask).sync();
        CrashRunTest.await(
                "a deal of " + client.account(),
                () -> loop.submit(() -> client.deals() > before ? "made" : client.lastWords())
                        .get(),
                "made"::equals);
    }

    private void openShop(ShopClient client) throws Exception {
        final int before = loop.submit(client::lists).get();
        follow(client, ShopClient.MERCHANT, "Buy " + ShopGoods.LIST);
        CrashRunTest.await(
                "the list of the merchant for " + client.account(),
                () -> loop.submit(client::lists).get() > before);
    }

    private void open(ShopClient client, Window window) throws Exception {
        follow(client, window.npc(), window.page(), window.link());
    }

    /** Talks to the NPC and follows its links, each as soon as it is shown. */
    private void follow(ShopClient client, int npc, String... links) throws Exception {
        loop.submit(() -> client.talkTo(npc)).sync();
        for (String link : links) {
            CrashRunTest.await(
                    "the link [%s] for %s".formatted(link, client.account()),
                    () -> loop.submit(() -> client.isOffered(link) ? "" : client.lastWords())
                            .get(),
                    String::isEmpty);
            loop.submit(() -> client.follow(npc, link)).sync();
        }
    }

    private static HeldItem held(ShopClient client, HeldItem item) {
        return client.bag().get(item.objectId());
    }

    private static HeldItem held(ShopClient client, int template) {
        return client.bag().values().stream()
                .filter(item -> item.templateId() == template)
                .findFirst()
                .orElse(null);
    }

    private void awaitBagsStored() throws Exception {
        CrashRunTest.await(
                "the database has what the two see in their bags",
                () -> {
                    final Map<String, Map<Integer, Long>> stored = storedBags();
                    final Map<String, Map<Integer, Long>> seen = new TreeMap<>();
                    for (ShopClient client : List.of(shop, buyer)) {
                        final Map<Integer, Long> counts = new TreeMap<>();
                        client.bag().values().forEach(item -> counts.merge(item.templateId(), item.count(), Long::sum));
                        seen.put(client.account(), counts);
                    }
                    return seen.equals(stored) ? "" : "seen %s, stored %s".formatted(seen, stored);
                },
                String::isEmpty);
    }

    private Map<String, Map<Integer, Long>> storedBags() throws SQLException {
        final Map<String, Map<Integer, Long>> counts = new TreeMap<>();
        ShopClient.NAMES.forEach(name -> counts.put(name, new TreeMap<>()));
        try (PreparedStatement statement = connection.prepareStatement("""
            SELECT name, item_template_id, sum(count) FROM game.items JOIN game.characters ON characters.id = owner_id
            WHERE name = ANY (?) AND location IN ('INVENTORY', 'PAPERDOLL') GROUP BY 1, 2
            """)) {
            statement.setArray(1, connection.createArrayOf("text", ShopClient.NAMES.toArray()));
            try (ResultSet row = statement.executeQuery()) {
                while (row.next()) {
                    counts.get(row.getString(1)).put(row.getInt(2), row.getLong(3));
                }
            }
        }
        return counts;
    }

    /** A way from the first to the second. */
    @FunctionalInterface
    private interface Passing {
        void pass(HeldItem item) throws Exception;
    }
}

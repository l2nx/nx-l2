/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.app.integration.client.GroundItem;
import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.TownClient.Window;
import app.l2nx.load.app.integration.crash.model.Holder;
import app.l2nx.load.app.integration.crash.model.Holder.Place;
import app.l2nx.load.app.integration.crash.model.Letter;
import app.l2nx.load.app.integration.crash.model.Round;
import app.l2nx.load.app.integration.crash.model.SaleKind;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.protocol.c621.C621Settings;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Item laws are checked after every commit, since any may be the last before a crash. A seed does not fix the server's
 * thread timing, so a failure may not recur: its evidence stays in {@code build/crash-run}.
 */
@Slf4j
@Tag("crash")
class CrashRunTest {
    private static final int BOTS = 12;
    private static final int CLANS = 2;
    private static final int ALL_CLAN_PRIVILEGES = (1 << 24) - 2;
    /** A saved ground comes last: a round that does not save it would leave those items in the database, not the game. */
    private static final List<Round> ROUNDS = List.of(
            Round.builder().name("ground-not-saved").goodsOnlySold(true).build(),
            Round.builder()
                    .name("late-commits")
                    .lateCommits(true)
                    .goodsOnlySold(true)
                    .build(),
            Round.builder().name("ground-saved").groundSaved(true).build());

    private static final Round LAST =
            Round.builder().name("last").groundSaved(true).build();

    /** A third before the owners of the restored traders come back, a third before one of the new ones does, and a third. */
    private static final Duration PLAY = Duration.ofSeconds(90);
    /** Who logs out with a store in each round; one comes back before the kill. */
    private static final int TRADERS = 3;

    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);
    /** Until the server has sent a character all of its items. */
    private static final Duration SETTLE = Duration.ofSeconds(3);

    /** A bot finishes first what it waits for. */
    private static final Duration LEAVE_TIMEOUT = Duration.ofSeconds(90);

    private static final Duration LATE_SALE_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration DIALOG_PAUSE = Duration.ofMillis(500);
    private static final Duration DIALOG_TIMEOUT = Duration.ofSeconds(10);

    private static final Duration SAVE_WINDOW = Duration.ofSeconds(2);
    /** A move is saved at once or with the next window, and the client is told before that. */
    private static final Duration LOSS_ALLOWANCE = SAVE_WINDOW.plusSeconds(5);
    /** A save whose answer was lost ends late, is tried again and is followed by what waited for it. */
    private static final Duration LATE_SAVES = Duration.ofSeconds(15);

    /** A line put into a warehouse and taken out between two saves is rare: two visits take longer than the save window. */
    private static final long MAX_FEES_WITHOUT_A_LINE = 5L * ItemLaws.WAREHOUSE_FEE;

    private static final Pattern ERROR_LINE = Pattern.compile("^\\S+ +ERROR .*");
    private static final Pattern RESTORED = Pattern.compile("Loaded (\\d+) offline traders");
    private static final Pattern FAILED_SAVE =
            Pattern.compile(".*(Save of .* failed and was rolled back|Could not save .* on logout; it stays loaded).*");
    private static final Pattern THREAD = Pattern.compile("\\[game-server] \\[([^]]+)]");
    private static final String LOST_ANSWER = " has an unknown outcome";
    /** A mail waits for the mailbox of a late one until the server gives up; it is sure not to have committed. */
    private static final Pattern FAILED_MAIL =
            Pattern.compile(".*Value transaction MAIL_\\w+ \\S+ failed and was rolled back.*");
    /** Spring's own line about a transaction whose connection broke before its commit. */
    private static final Pattern LOST_CONNECTION =
            Pattern.compile(".*Application exception overridden by rollback exception.*");

    /** Spring's own line about the same save. */
    private static final Pattern LOST_COMMIT = Pattern.compile(".*Commit exception overridden by rollback exception.*");

    private final long seed = Long.getLong("l2nx.crash.seed", 1);
    private final SplittableRandom random = new SplittableRandom(seed);
    private final PostgreSQLContainer database = new PostgreSQLContainer(PostgresDatabase.IMAGE)
            .withCommand("postgres", "-c", "fsync=off", "-c", "wal_level=logical");
    private final List<String> names =
            IntStream.range(0, BOTS).mapToObj(index -> "crash" + index).toList();
    private Path evidence;
    private SeededItems items;
    private LocalServers servers;
    private CommitStream commits;
    /** Whose character the server has to put back into the world at its next start. */
    private Set<String> traders = Set.of();

    private int restoredTraders;
    private int soldAfterARestore;
    private final Map<SaleKind, Integer> sales = new EnumMap<>(SaleKind.class);

    @BeforeEach
    void prepare() throws Exception {
        evidence =
                Files.createTempDirectory(Files.createDirectories(Path.of("build", "crash-run")), "seed-" + seed + "-");
        commits = new CommitStream(evidence.resolve("commits.txt"));
        items = SeededItems.read(Path.of(System.getProperty("l2nx.load.test.game-distribution")), BOTS);
        database.start();
        servers = new LocalServers(database, database.getDatabaseName(), evidence);
        // Two members may ask for the last piece of one item in the clan warehouse, which is no crime here.
        servers.configureGame("General.ini", Map.of("AutoDestroyDroppedItemAfter", "0", "DefaultPunish", "NONE"));
        servers.configureGame(
                "FloodProtector.ini",
                Map.of(
                        "FloodProtectorTransactionInterval", "0",
                        "FloodProtectorDropItemInterval", "0",
                        "FloodProtectorServerBypassInterval", "0",
                        "FloodProtectorPlayerActionInterval", "0"));
        // All bots stand in one spot.
        servers.configureGame(
                "Custom/PrivateStoreRange.ini", Map.of("ShopMinRangeFromPlayer", "0", "ShopMinRangeFromNpc", "0"));
        servers.configureGame("Custom/OfflineTrade.ini", Map.of("RestoreOffliners", "True"));
        servers.configureGame(
                "Player.ini",
                Map.of(
                        "AltWeightLimit", "10",
                        "PlayerSpawnProtection", "0",
                        "AltMembersCanWithdrawFromClanWH", "True"));
    }

    @AfterEach
    void stop() throws Exception {
        servers.close();
        database.stop();
    }

    @Test
    @Timeout(value = 15, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem() throws Exception {
        log.info("Seed {}, evidence in {}", seed, evidence.toAbsolutePath());
        try (Connection connection = database.createConnection("");
                MultiThreadIoEventLoopGroup group =
                        new MultiThreadIoEventLoopGroup(1, protocol(1, 1).ioHandlerFactory())) {
            seed(connection, group.next());

            try {
                killEachRound(connection, group.next());
            } finally {
                // A failed run is judged by its commits.
                commits.drain(connection);
            }
        }
    }

    private void killEachRound(Connection connection, EventLoop loop) throws Exception {
        LateCommits.install(connection);
        for (Round round : ROUNDS) {
            startGame(connection, round);
            playAndKill(connection, loop, round);
        }
        startGame(connection, LAST);
        final List<CrashBot> bots = enter(connection, loop, names);
        assertShelvesShown(connection, bots, Window.WITHDRAW, "WAREHOUSE", CrashBot::account);
        assertShelvesShown(
                connection, bots, Window.CLAN_WITHDRAW, "CLANWH", bot -> clanOf(names.indexOf(bot.account())));
        assertMailShown(connection, bots);
        for (CrashBot bot : bots) {
            leave(bot);
        }
        assertFreightShown(connection, loop);
        assertThat(restoredTraders)
                .as("traders the server put back after a kill")
                .isPositive();
        assertThat(soldAfterARestore)
                .as("traders the server put back and others bought from")
                .isPositive();
        assertThat(sales).as("sales by kind of store").containsOnlyKeys(SaleKind.values());
        assertThat(valueTransactions(connection))
                .as("everything that can become of a mail")
                .contains("MAIL_SEND", "MAIL_RECEIVE", "MAIL_RETURN", "MAIL_CANCEL");
        final ItemLaws laws = assertItemLaws(connection);
        assertThat(laws.feesWithoutALine())
                .as("warehouse fees nothing was put in for")
                .isLessThanOrEqualTo(MAX_FEES_WITHOUT_A_LINE);
        assertNoErrors(LAST.name());
    }

    private void seed(Connection connection, EventLoop loop) throws Exception {
        execute(connection, "CREATE SCHEMA login");
        execute(connection, "CREATE SCHEMA game");
        servers.startLogin("login", "load,load-seed");
        servers.startGame("seed", "load,load-seed");
        final P267Protocol protocol = protocol(servers.loginPort(), servers.serverId());
        for (String name : names) {
            for (String character : List.of(name, receiverOf(name))) {
                final GameClient client = new GameClient(
                        loop,
                        name,
                        name,
                        CreateCharacter.builder()
                                .name(character)
                                .race(0)
                                .classId(0)
                                .build(),
                        0);
                client.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
                leave(client);
            }
        }
        killGame(connection);

        commits.open(connection);
        connection.setAutoCommit(false);
        items.store(connection, names);
        // In a village: nothing there attacks, and everybody is within reach of everybody.
        execute(connection, "UPDATE game.characters SET access_level = 0, " + TownClient.PLACE);
        storeClans(connection);
        CommitStream.mark(connection, StreamMark.SEEDED);
        connection.commit();
        connection.setAutoCommit(true);
    }

    private void storeClans(Connection connection) throws SQLException {
        for (int clan = 0; clan < CLANS; clan++) {
            final List<String> members = new ArrayList<>();
            for (int index = clan; index < BOTS; index += CLANS) {
                members.add(names.get(index));
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                WITH clan AS (
                    INSERT INTO game.clans (id, name, clan_level, leader_character_id)
                    SELECT uuidv7(), ?, 1, id FROM game.characters WHERE name = ?
                    RETURNING id),
                ranks AS (
                    INSERT INTO game.clan_rank_privileges (clan_id, power_grade, privilege_mask)
                    SELECT id, grade, ? FROM clan, generate_series(1, 9) AS grade)
                UPDATE game.characters SET clan_id = clan.id, clan_privileges = ?, power_grade = 5
                FROM clan WHERE name = ANY (?)
                """)) {
                statement.setString(1, clanOf(clan));
                statement.setString(2, members.getFirst());
                statement.setInt(3, ALL_CLAN_PRIVILEGES);
                statement.setInt(4, ALL_CLAN_PRIVILEGES);
                statement.setArray(5, connection.createArrayOf("text", members.toArray()));
                assertThat(statement.executeUpdate()).isEqualTo(members.size());
            }
        }
    }

    private static String clanOf(int index) {
        return "crashclan" + index % CLANS;
    }

    /** The second character of the account, which freight goes to. */
    private static String receiverOf(String name) {
        return name + "b";
    }

    private static void leave(GameClient client) throws Exception {
        client.leave();
        client.stopped().get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    private void startGame(Connection connection, Round round) throws Exception {
        servers.configureGame("General.ini", Map.of("SaveDroppedItem", round.groundSaved() ? "True" : "False"));
        CommitStream.mark(connection, StreamMark.STARTING);
        if (round.groundSaved()) {
            CommitStream.mark(connection, StreamMark.GROUND_SAVED);
        }
        if (round.goodsOnlySold()) {
            CommitStream.mark(connection, StreamMark.GOODS_ONLY_SOLD);
        }
        final List<String> options = new ArrayList<>();
        options.add("--l2nx.persistence.write-behind-interval=" + SAVE_WINDOW.toSeconds() + "s");
        options.add("--l2nx.mail.send-interval=0s");
        if (round.lateCommits()) {
            options.add("--spring.datasource.hikari.data-source-properties.socketTimeout="
                    + LateCommits.PATIENCE.toSeconds());
        }
        final int left = (int) count(connection, "SELECT count(*) FROM game.character_offline_trades");
        servers.startGame(round.name(), "load", options.toArray(String[]::new));
        assertThat(restoredTraders(round.name()))
                .as("traders the server put back in %s", round.name())
                .isEqualTo(left);
        restoredTraders += left;
        CommitStream.mark(connection, StreamMark.STARTED);
        assertItemLaws(connection);
    }

    private void playAndKill(Connection connection, EventLoop loop, Round round) throws Exception {
        final Set<String> restored = traders;
        final List<CrashBot> bots = new ArrayList<>(enter(
                connection,
                loop,
                names.stream().filter(name -> !restored.contains(name)).toList()));
        final Journal journal = new Journal(InstantSource.system(), holders(connection));
        final Map<String, Long> freightBefore = storedFreight(connection);
        loop.submit(() -> bots.forEach(bot -> bot.play(bots, journal, round))).sync();
        if (round.lateCommits()) {
            LateCommits.start(connection);
        }
        final Map<String, Map<Integer, Long>> asRestored = storedGoods(connection);
        final Set<String> awaited = new HashSet<>(restored);
        if (round.lateCommits()) {
            final String owner = keptTrader(connection);
            comeBackDuringALateSale(connection, loop, bots, owner, journal, round);
            awaited.remove(owner);
        }
        TimeUnit.MILLISECONDS.sleep(PLAY.toMillis() / 3);
        final Map<String, Map<Integer, Long>> asLeft = storedGoods(connection);
        soldAfterARestore += (int) awaited.stream()
                .filter(name -> !asRestored.get(name).equals(asLeft.get(name)))
                .count();
        leaveAsTraders(loop, bots);
        for (String owner : awaited) {
            comeBack(loop, bots, owner, journal, round);
        }
        TimeUnit.MILLISECONDS.sleep(PLAY.toMillis() / 3);
        final String returning = traders.stream().sorted().findFirst().orElseThrow();
        comeBack(loop, bots, returning, journal, round);
        traders = traders.stream().filter(name -> !name.equals(returning)).collect(Collectors.toSet());
        TimeUnit.MILLISECONDS.sleep(PLAY.toMillis() / 3 + random.nextLong(SAVE_WINDOW.toMillis()));
        assertThat(playing(loop, bots))
                .as("a bot the server threw out")
                .noneMatch(bot -> bot.stopped().isDone());
        if (round.lateCommits()) {
            assertThat(LateCommits.wereBothLate(connection))
                    .as("a drop and a value transaction that committed late")
                    .isTrue();
            // A start would delete what a late commit brought back, and nobody would miss what it took from a bag.
            LateCommits.stop(connection);
            loop.submit(() -> bots.forEach(CrashBot::stopPlaying)).sync();
            TimeUnit.MILLISECONDS.sleep(LATE_SAVES.toMillis());
            assertBagsStored(connection, playing(loop, bots));
            assertThat(loop.submit(() ->
                                    bots.stream().filter(CrashBot::waitsForMail).count())
                            .get())
                    .as("mails still without an answer")
                    .isZero();
        }

        final Instant killedAt = Instant.now();
        killGame(connection);
        final Map<Integer, Holder> stored = holders(connection);
        // On the event loop, which may still hand the bots what the server sent before its end.
        final List<String> contradictions = loop.submit(() -> {
                    bots.forEach(CrashBot::stopPlaying);
                    return journal.contradictions(stored, killedAt, LOSS_ALLOWANCE);
                })
                .get();
        final Map<String, Long> moves = loop.submit(journal::moves).get();
        final Map<String, Long> freightTold = loop.submit(() -> bots.stream()
                        .collect(Collectors.groupingBy(
                                bot -> receiverOf(bot.account()), Collectors.summingLong(CrashBot::freightTold))))
                .get();
        assertFreightStored(connection, freightBefore, freightTold);
        assertThat(loop.submit(() -> bots.stream()
                                .mapToInt(CrashBot::mailsWithoutAnswer)
                                .sum())
                        .get())
                .as("mails neither sent nor refused")
                .isZero();
        final Map<SaleKind, Integer> sold = loop.submit(() -> {
                    final Map<SaleKind, Integer> sum = new EnumMap<>(SaleKind.class);
                    bots.forEach(bot -> bot.purchases().forEach((kind, lines) -> sum.merge(kind, lines, Integer::sum)));
                    return sum;
                })
                .get();
        sold.forEach((kind, lines) -> sales.merge(kind, lines, Integer::sum));
        log.info("Round {}: {}, sold in stores {}, traders {}", round.name(), moves, sold, traders);
        Files.write(
                evidence.resolve("journal-" + round.name() + ".txt"),
                loop.submit(journal::lines).get());
        assertItemLaws(connection);
        assertThat(contradictions).as("moves that are not explained").isEmpty();
        if (round.lateCommits()) {
            assertOnlyLostCommits(round.name());
        } else {
            assertNoErrors(round.name());
            assertThat(moves.keySet())
                    .as("every way an item can go was taken")
                    .contains(
                            "BAG to BAG",
                            "BAG to GROUND",
                            "GROUND to BAG",
                            "BAG to PET",
                            "PET to BAG",
                            "GROUND to PET",
                            "BAG to WAREHOUSE",
                            "WAREHOUSE to BAG",
                            "BAG to CLAN_WAREHOUSE",
                            "CLAN_WAREHOUSE to BAG",
                            "BAG to MAIL",
                            "MAIL to BAG");
            assertThat(sold).as("lines sold in private stores").isNotEmpty();
            assertThat(freightTold.values()).as("freight sent").anyMatch(count -> count > 0);
        }
    }

    /** Some bots open a store and log out with it, and their characters go on selling. */
    private void leaveAsTraders(EventLoop loop, List<CrashBot> bots) throws Exception {
        // The owners of the pets stay, or nobody might use one.
        final List<CrashBot> leaving = new ArrayList<>(bots.stream()
                .filter(bot -> names.indexOf(bot.account()) >= SeededItems.PET_OWNERS)
                .toList());
        while (leaving.size() > TRADERS) {
            leaving.remove(random.nextInt(leaving.size()));
        }
        traders = leaving.stream().map(CrashBot::account).collect(Collectors.toSet());
        // The first by name comes back in this round, the second is there for the next one.
        final String kept = traders.stream().sorted().skip(1).findFirst().orElseThrow();
        loop.submit(() -> leaving.forEach(bot -> bot.leaveAsTrader(bot.account().equals(kept))))
                .sync();
        final Instant deadline = Instant.now().plus(LEAVE_TIMEOUT);
        while (!leaving.stream().allMatch(bot -> bot.stopped().isDone())) {
            assertThat(Instant.now())
                    .as("%s log out with their stores", traders)
                    .isBefore(deadline);
            TimeUnit.MILLISECONDS.sleep(100);
        }
    }

    /** The owner of a trader takes the character back, whatever the server is doing with it at the moment. */
    private void comeBack(EventLoop loop, List<CrashBot> bots, String owner, Journal journal, Round round)
            throws Exception {
        final CrashBot bot = join(loop, owner);
        bots.add(bot);
        final List<CrashBot> present = playing(loop, bots);
        loop.submit(() -> {
                    present.forEach(other -> other.meet(present));
                    bot.play(present, journal, round);
                })
                .sync();
    }

    /** Its last sale is neither answered nor visible to a load, and the load has to wait for it. */
    private void comeBackDuringALateSale(
            Connection connection, EventLoop loop, List<CrashBot> bots, String owner, Journal journal, Round round)
            throws Exception {
        LateCommits.delaySaleOf(connection, owner);
        final Instant deadline = Instant.now().plus(LATE_SALE_TIMEOUT);
        while (!LateCommits.isSaleLate(connection)) {
            assertThat(Instant.now()).as("nobody buys from %s", owner).isBefore(deadline);
            TimeUnit.MILLISECONDS.sleep(20);
        }
        comeBack(loop, bots, owner, journal, round);
    }

    /** A trader the server has put back, unless others had bought it empty before the kill. */
    private static String keptTrader(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT min(name) FROM game.characters JOIN game.character_offline_trades ON character_id = id
                    """)) {
            row.next();
            assertThat(row.getString(1)).as("a trader the server has put back").isNotNull();
            return row.getString(1);
        }
    }

    private static List<CrashBot> playing(EventLoop loop, List<CrashBot> bots) throws Exception {
        return loop.submit(() ->
                        bots.stream().filter(bot -> !bot.hasLeftAsTrader()).toList())
                .get();
    }

    private CrashBot join(EventLoop loop, String name) throws Exception {
        final CrashBot bot = new CrashBot(loop, name, clanOf(names.indexOf(name)), random.split(), items);
        bot.enter(protocol(servers.loginPort(), servers.serverId())).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        return bot;
    }

    private List<CrashBot> enter(Connection connection, EventLoop loop, List<String> names) throws Exception {
        final List<CrashBot> bots = new ArrayList<>();
        for (String name : names) {
            bots.add(join(loop, name));
        }
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());

        assertBagsStored(connection, bots);
        final List<Integer> onTheGround = storedOnTheGround(connection);
        for (CrashBot bot : bots) {
            assertThat(bot.ground().values())
                    .as("the ground %s sees", bot.account())
                    .extracting(GroundItem::templateId)
                    .containsExactlyInAnyOrderElementsOf(onTheGround);
        }
        return bots;
    }

    private static void assertBagsStored(Connection connection, List<CrashBot> bots) throws SQLException {
        final Map<String, Map<Integer, Long>> stored = storedCounts(connection, "INVENTORY", "PAPERDOLL");
        for (CrashBot bot : bots) {
            assertThat(counts(bot.bag())).as("the bag of %s", bot.account()).isEqualTo(stored.get(bot.account()));
        }
    }

    /** What a client was told is sent is gone in no crash; there may be more, which it was not told any more. */
    private static void assertFreightStored(Connection connection, Map<String, Long> before, Map<String, Long> told)
            throws SQLException {
        final Map<String, Long> stored = storedFreight(connection);
        log.info("Freight before {}, told {}, stored {}", before, told, stored);
        told.forEach((receiver, count) -> assertThat(stored.getOrDefault(receiver, 0L))
                .as("the freight of %s", receiver)
                .isGreaterThanOrEqualTo(before.getOrDefault(receiver, 0L) + count));
    }

    private static Map<String, Long> storedFreight(Connection connection) throws SQLException {
        return storedCounts(connection, "FREIGHT").entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey, owned -> owned.getValue().get(SeededItems.FREIGHT)));
    }

    private static void assertMailShown(Connection connection, List<CrashBot> bots) throws Exception {
        final Map<String, List<Integer>> stored = new HashMap<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(
                        "SELECT receiver_name, subject FROM game.mails WHERE attachments = 'ATTACHED'")) {
            while (row.next()) {
                stored.computeIfAbsent(row.getString(1), _ -> new ArrayList<>()).add(Integer.valueOf(row.getString(2)));
            }
        }
        assertThat(stored).as("mails with items").isNotEmpty();
        for (CrashBot bot : bots) {
            bot.askForReceived();
        }
        for (CrashBot bot : bots) {
            final Instant deadline = Instant.now().plus(DIALOG_TIMEOUT);
            while (bot.received() == null && Instant.now().isBefore(deadline)) {
                TimeUnit.MILLISECONDS.sleep(50);
            }
            assertThat(bot.received())
                    .as("the mailbox of %s", bot.account())
                    .extracting(Letter::templateId)
                    .containsExactlyInAnyOrderElementsOf(stored.getOrDefault(bot.account(), List.of()));
        }
    }

    private void assertFreightShown(Connection connection, EventLoop loop) throws Exception {
        final P267Protocol protocol = protocol(servers.loginPort(), servers.serverId());
        final List<TownClient> receivers = new ArrayList<>();
        for (String name : names) {
            final TownClient receiver = new TownClient(loop, name, null, 1);
            receiver.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            receivers.add(receiver);
        }
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());
        assertShelvesShown(
                connection, receivers, Window.FREIGHT_WITHDRAW, "FREIGHT", receiver -> receiverOf(receiver.account()));
    }

    private static <T extends TownClient> void assertShelvesShown(
            Connection connection, List<T> clients, Window window, String location, Function<T, String> owner)
            throws Exception {
        final List<List<Runnable>> visits =
                clients.stream().map(client -> client.open(window)).toList();
        for (int step = 0; step < visits.getFirst().size(); step++) {
            for (List<Runnable> visit : visits) {
                visit.get(step).run();
            }
            TimeUnit.MILLISECONDS.sleep(DIALOG_PAUSE.toMillis());
        }
        final Map<String, Map<Integer, Long>> stored = storedCounts(connection, location);
        assertThat(stored).as(location).isNotEmpty();
        for (T client : clients) {
            final Map<Integer, Long> expected = stored.getOrDefault(owner.apply(client), Map.of());
            final Instant deadline = Instant.now().plus(DIALOG_TIMEOUT);
            while (!counts(client.shelf()).equals(expected) && Instant.now().isBefore(deadline)) {
                TimeUnit.MILLISECONDS.sleep(50);
            }
            assertThat(counts(client.shelf()))
                    .as("the %s of %s", location, client.account())
                    .isEqualTo(expected);
        }
    }

    private static Map<Integer, Long> counts(Map<Integer, HeldItem> items) {
        final Map<Integer, Long> counts = new TreeMap<>();
        items.values().forEach(item -> counts.merge(item.templateId(), item.count(), Long::sum));
        return counts;
    }

    private void killGame(Connection connection) throws Exception {
        servers.killGame();
        // A backend may still be at the last commit it was sent.
        while (count(connection, """
                SELECT count(*) FROM pg_stat_activity WHERE application_name = 'game'
                """) > 0) {
            TimeUnit.MILLISECONDS.sleep(50);
        }
    }

    private ItemLaws assertItemLaws(Connection connection) throws SQLException, IOException {
        commits.drain(connection);
        final ItemLaws laws = items.laws();
        commits.forEach(laws::accept);
        log.info("{} commits checked, {} items removed by starts", laws.checked(), laws.removedByStarts());
        assertThat(laws.violation()).as("the item laws").isEmpty();
        return laws;
    }

    private Map<Integer, Holder> holders(Connection connection) throws SQLException {
        final Map<Integer, Holder> holders = new HashMap<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT i.item_template_id, i.location, coalesce(c.name, clan.name)
                    FROM game.items i
                    LEFT JOIN game.characters c ON c.id = i.owner_id
                    LEFT JOIN game.clans clan ON clan.id = i.owner_id
                    """)) {
            while (row.next()) {
                final int templateId = row.getInt(1);
                if (items.wholeTemplates().contains(templateId)) {
                    holders.put(templateId, holder(row.getString(2), row.getString(3)));
                }
            }
        }
        return holders;
    }

    private static Holder holder(String location, String owner) {
        return switch (location) {
            case "VOID" -> Holder.GROUND;
            case "PET", "PET_EQUIP" -> new Holder(Place.PET, owner);
            case "INVENTORY", "PAPERDOLL" -> new Holder(Place.BAG, owner);
            case "WAREHOUSE" -> new Holder(Place.WAREHOUSE, owner);
            case "CLANWH" -> new Holder(Place.CLAN_WAREHOUSE, owner);
            case "MAIL" -> Holder.MAIL;
            default -> throw new IllegalStateException("No bot puts an item into " + location);
        };
    }

    /** By owner, a character or a clan, then by template. */
    private static Map<String, Map<Integer, Long>> storedCounts(Connection connection, String... locations)
            throws SQLException {
        final Map<String, Map<Integer, Long>> counts = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement("""
            SELECT coalesce(c.name, clan.name), i.item_template_id, sum(i.count)
            FROM game.items i
            LEFT JOIN game.characters c ON c.id = i.owner_id
            LEFT JOIN game.clans clan ON clan.id = i.owner_id
            WHERE i.location = ANY (?)
            GROUP BY 1, 2
            """)) {
            statement.setArray(1, connection.createArrayOf("text", locations));
            try (ResultSet row = statement.executeQuery()) {
                while (row.next()) {
                    counts.computeIfAbsent(row.getString(1), _ -> new TreeMap<>())
                            .put(row.getInt(2), row.getLong(3));
                }
            }
        }
        return counts;
    }

    /** Without adena, which a paid mail changes too. */
    private static Map<String, Map<Integer, Long>> storedGoods(Connection connection) throws SQLException {
        final Map<String, Map<Integer, Long>> goods = storedCounts(connection, "INVENTORY");
        goods.values().forEach(counts -> counts.remove(SeededItems.ADENA));
        return goods;
    }

    private int restoredTraders(String phase) throws IOException {
        final String log = Files.readString(evidence.resolve("game-" + phase + ".log"), StandardCharsets.ISO_8859_1);
        return RESTORED.matcher(log)
                .results()
                .mapToInt(loaded -> Integer.parseInt(loaded.group(1)))
                .sum();
    }

    private static List<Integer> storedOnTheGround(Connection connection) throws SQLException {
        final List<Integer> templates = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet row =
                        statement.executeQuery("SELECT item_template_id FROM game.items WHERE location = 'VOID'")) {
            while (row.next()) {
                templates.add(row.getInt(1));
            }
        }
        return templates;
    }

    private void assertNoErrors(String phase) throws IOException {
        assertThat(errors(phase)).as("errors of the game server in %s", phase).isEmpty();
    }

    /** A save that inserts a row the lost commit has written already did not wait for that commit. */
    private void assertOnlyLostCommits(String phase) throws IOException {
        final Map<Boolean, List<String>> errors = errors(phase).stream()
                .collect(Collectors.partitioningBy(
                        line -> LOST_COMMIT.matcher(line).matches()));
        log.info("{} late commits", errors.get(true).size());
        assertThat(errors.get(true)).as("late commits in %s", phase).isNotEmpty();
        assertThat(errors.get(false))
                .as("errors of the game server in %s", phase)
                .allMatch(line -> Stream.of(FAILED_SAVE, FAILED_MAIL, LOST_CONNECTION)
                        .anyMatch(expected -> expected.matcher(line).matches()));
        assertThat(failedWithTheirConnectionIntact(errors.get(false)))
                .as("mails that failed with their connection intact in %s", phase)
                .isEmpty();
        assertThat(evidence.resolve("game-" + phase + ".log"))
                .content(StandardCharsets.ISO_8859_1)
                .contains(LOST_ANSWER)
                .doesNotContain("DuplicateKeyException");
    }

    /** Spring reports the broken connection right before, on the same thread. */
    private static List<String> failedWithTheirConnectionIntact(List<String> errors) {
        final Map<String, String> lastOfThread = new HashMap<>();
        final List<String> intact = new ArrayList<>();
        for (String line : errors) {
            final Matcher thread = THREAD.matcher(line);
            assertThat(thread.find()).as("the thread of %s", line).isTrue();
            final String before = lastOfThread.put(thread.group(1), line);
            if (FAILED_MAIL.matcher(line).matches()
                    && (before == null || !LOST_CONNECTION.matcher(before).matches())) {
                intact.add(line);
            }
        }
        return intact;
    }

    private static Set<String> valueTransactions(Connection connection) throws SQLException {
        final Set<String> types = new HashSet<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("SELECT DISTINCT type FROM game.value_transactions")) {
            while (row.next()) {
                types.add(row.getString(1));
            }
        }
        return types;
    }

    private List<String> errors(String phase) throws IOException {
        try (Stream<String> lines =
                Files.lines(evidence.resolve("game-" + phase + ".log"), StandardCharsets.ISO_8859_1)) {
            return lines.filter(line -> ERROR_LINE.matcher(line).matches()).toList();
        }
    }

    private static P267Protocol protocol(int loginPort, int serverId) {
        return new P267Protocol(C621Settings.builder()
                .login(new InetSocketAddress("127.0.0.1", loginPort))
                .serverId(serverId)
                .connectTimeout(Duration.ofSeconds(5))
                .build());
    }

    private static long count(Connection connection, String query) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(query)) {
            row.next();
            return row.getLong(1);
        }
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}

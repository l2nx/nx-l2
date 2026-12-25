/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.engine.core.loop.LongPassLine;
import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.app.integration.client.GroundItem;
import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.LearnClient.Lesson;
import app.l2nx.load.app.integration.crash.LearnClient.PaidSkill;
import app.l2nx.load.app.integration.crash.TownClient.Window;
import app.l2nx.load.app.integration.crash.model.Duty;
import app.l2nx.load.app.integration.crash.model.HeldCastle;
import app.l2nx.load.app.integration.crash.model.HeldHarvest;
import app.l2nx.load.app.integration.crash.model.Holder;
import app.l2nx.load.app.integration.crash.model.Holder.Place;
import app.l2nx.load.app.integration.crash.model.Letter;
import app.l2nx.load.app.integration.crash.model.PaidLines;
import app.l2nx.load.app.integration.crash.model.PlayedClasses;
import app.l2nx.load.app.integration.crash.model.Round;
import app.l2nx.load.app.integration.crash.model.SaleKind;
import app.l2nx.load.app.integration.crash.model.SkillLevel;
import app.l2nx.load.app.integration.crash.model.SmithBench;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import app.l2nx.load.app.integration.crash.model.Told;
import app.l2nx.load.app.integration.crash.model.UnaskedLoss;
import app.l2nx.load.app.integration.crash.model.Workbench;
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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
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
    /** The server is killed while the database works on a commit, and the next one starts at once. */
    private static final Round OPEN_COMMIT =
            Round.builder().name("open-commit").goodsOnlySold(true).build();

    private static final Round GROUND_NOT_SAVED = Round.builder()
            .name("ground-not-saved")
            .goodsOnlySold(true)
            .petsDie(true)
            .visitors(true)
            .comeBacks(true)
            .smith(true)
            .linkedOneByOne(true)
            .build();

    private static final Round LATE_COMMITS = Round.builder()
            .name("late-commits")
            .lateCommits(true)
            .goodsOnlySold(true)
            .linkedOneByOne(true)
            .tradersRestored(true)
            .build();

    private static final Round GROUND_SAVED = Round.builder()
            .name("ground-saved")
            .groundSaved(true)
            .refusedValue(true)
            .visitors(true)
            .comeBacks(true)
            .linkedOneByOne(true)
            .tradersRestored(true)
            .build();

    /** The database goes down three times while everybody plays, and the server goes on. */
    private static final Round DATABASE_CRASHES =
            Round.builder().name("database-crashes").goodsOnlySold(true).build();

    // In the parts the come-backs of the rounds with either ground are rounds of their own: they follow one another and
    // take long.
    private static final Round COME_BACKS_GROUND_NOT_SAVED = Round.builder()
            .name("come-backs-ground-not-saved")
            .goodsOnlySold(true)
            .comeBacks(true)
            .build();

    private static final Round COME_BACKS_GROUND_SAVED = Round.builder()
            .name("come-backs-ground-saved")
            .groundSaved(true)
            .comeBacks(true)
            .build();

    // A part of its own too: the rounds with either ground have no time left in theirs.
    private static final Round SMITH =
            Round.builder().name("smith").goodsOnlySold(true).smith(true).build();

    /** Bids at the auctions of items, and a kill in the middle of them. */
    private static final Round CASTLE_BIDS =
            Round.builder().name("castle-bids").goodsOnlySold(true).build();

    /** The auctions end, and the server is killed during the commit of an end. */
    private static final Round CASTLE_ENDS =
            Round.builder().name("castle-ends").goodsOnlySold(true).build();

    /**
     * A lord deals with the chamberlain of its castle, a grower with its manor, a customer with the item mall, a leader has
     * a clan grow, somebody gets a cursed weapon, and somebody asks for the badges for a war that is over. The kill comes in the middle of it.
     */
    private static final Round CASTLE_LORD =
            Round.builder().name("castle-lord").goodsOnlySold(true).build();

    /** A siege begins, a gate falls and a headquarters stands, and the server is killed. */
    private static final Round SIEGE_BEGINS =
            Round.builder().name("siege-begins").goodsOnlySold(true).build();

    /** The siege goes on, and the server is killed right after the castle has got another owner. */
    private static final Round SIEGE_CHANGES =
            Round.builder().name("siege-changes").goodsOnlySold(true).build();

    /** The siege is over, and the server is killed during the commit of its end. */
    private static final Round SIEGE_ENDS =
            Round.builder().name("siege-ends").goodsOnlySold(true).build();

    private static final List<Round> SIEGE = List.of(SIEGE_BEGINS, SIEGE_CHANGES, SIEGE_ENDS);

    /** A territory war begins, and the server is killed during the commit of its first save, which may be lost with it. */
    private static final Round WAR_BEGINS =
            Round.builder().name("war-begins").goodsOnlySold(true).build();

    /** The war goes on, and the server is killed after a gate and a catapult have fallen and an outpost stands. */
    private static final Round WAR_GOES_ON =
            Round.builder().name("war-goes-on").goodsOnlySold(true).build();

    /** The war is over, and the server is killed during the commit of its end. */
    private static final Round WAR_ENDS =
            Round.builder().name("war-ends").goodsOnlySold(true).build();

    private static final List<Round> WAR = List.of(WAR_BEGINS, WAR_GOES_ON, WAR_ENDS);

    /** Before a round that wants traders put back: they open their stores, and the server is killed. */
    private static final Round FORT_BEGINS =
            Round.builder().name("fort-begins").goodsOnlySold(true).build();
    /** The fortress is won, and the server is killed during that commit. */
    private static final Round FORT_WON =
            Round.builder().name("fort-won").goodsOnlySold(true).build();
    /** The war of the flags runs out of time, and the server is killed during that commit. */
    private static final Round FLAG_WAR_ENDS =
            Round.builder().name("flag-war-ends").goodsOnlySold(true).build();

    private static final List<Round> FORT = List.of(FORT_BEGINS, FORT_WON, FLAG_WAR_ENDS);
    private static final Round TRADERS_LEAVE =
            Round.builder().name("traders-leave").goodsOnlySold(true).build();

    private static final Round LAST =
            Round.builder().name("last").groundSaved(true).build();

    /** A third before the owners of the restored traders come back, a third before one of the new ones does, and a third. */
    private static final Duration PLAY = Duration.ofSeconds(90);
    /** A dwarf, and never the owner of a pet. */
    private static final int CRAFTER = BOTS - 1;

    private static final int CRAFTER_LEVEL = 40;
    private static final long CRAFTER_EXP = 15_422_929;
    private static final int FEWEST_REWARDS = 3;
    /** The one it adds and the one it replaces come first. */
    private static final int FEWEST_CLASS_CHANGES = 8;

    private static final int FEWEST_ENCHANTS = 10;
    private static final int FEWEST_SMITH_DEEDS = 40;

    private static final int FEWEST_CLASS_LESSONS = 10;
    private static final Duration BETWEEN_LESSONS = Duration.ofSeconds(5);
    /** A lesson is told before the server gives up a save, and the clan has some left for the late ones. */
    private static final Duration BETWEEN_HURRIED_LESSONS = Duration.ofSeconds(1);

    private static final int FEWEST_CLAN_LESSONS = 3;

    private static final String SKILLS = """
        SELECT skill_id, skill_level FROM game.character_skills
        JOIN game.characters ON id = character_id WHERE name = '%s'\
        """;
    private static final String CLAN_SKILLS = """
        SELECT skill_id, skill_level FROM game.clan_skills JOIN game.clans clan ON clan.id = clan_id
        JOIN game.characters leader ON leader.id = leader_character_id WHERE leader.name = '%s'\
        """;
    /** Odd, so one of two gets one more. */
    private static final long ADENA_TO_SHARE = 1_001;

    private static final Duration LIFE_OF_AN_INVITATION = Duration.ofSeconds(15);

    private static final Duration INVITATION = Duration.ofSeconds(3);

    /** The advisory lock the test holds while the last save of a bot has to wait at its commit. */
    private static final int HELD_LOGOUT = 910;

    /** The same while a mail has to wait. */
    private static final int HELD_MAIL = 911;

    /** Longer than a login takes from the list of characters on. */
    private static final Duration COMMIT_HELD = Duration.ofSeconds(3);

    private static final int FEWEST_DEATHS = 5;
    private static final int FEWEST_HUNTS = 10;

    /** Who logs out with a store in each round; one comes back before the kill. */
    private static final int TRADERS = 3;

    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);
    /**
     * For an owner who comes back while saves fail: a login waits for the last save of its character, and that is tried
     * again within five seconds. Room for four tries at the longest pause, each as long as the server waits for the
     * database.
     */
    private static final Duration LOGIN_LIMIT =
            LateCommits.PATIENCE.plus(Duration.ofSeconds(5)).multipliedBy(4);
    /** Until the server has sent a character all of its items. */
    private static final Duration SETTLE = Duration.ofSeconds(3);

    private static final int MAX_REFUSALS = 5;
    private static final Duration MAIL_LIST_PAUSE = Duration.ofMillis(250);

    /** Many times longer than anything the bots work towards takes. */
    private static final Duration EVENT_TIMEOUT = Duration.ofSeconds(120);

    /** Long enough to come back, empty the pet and raise it; a day in the game. */
    private static final Duration PET_CORPSE = Duration.ofSeconds(60);
    /** The server refuses to call a pet again sooner. */
    private static final Duration PET_PAUSE = Duration.ofSeconds(2);

    /** Longer than a trade takes. */
    private static final Duration TRADE_PAUSE = Duration.ofSeconds(2);

    private static final Duration DIALOG_PAUSE = Duration.ofMillis(500);
    /** The server takes 2.5 s to seat an owner. */
    private static final Duration WHILE_SITTING_DOWN = Duration.ofSeconds(1);

    private static final Duration UNTIL_SEATED = Duration.ofSeconds(4);

    private static final Duration DIALOG_TIMEOUT = Duration.ofSeconds(10);

    private static final Duration SAVE_WINDOW = Duration.ofSeconds(2);
    /** A move is saved at once or with the next window, and the client is told before that. */
    private static final Duration LOSS_ALLOWANCE = SAVE_WINDOW.plusSeconds(5);
    /** A save whose answer was lost ends late, is tried again and is followed by what waited for it. */
    private static final Duration LATE_SAVES = Duration.ofSeconds(15);

    private static final Pattern ERROR_LINE = Pattern.compile("^\\S+ +ERROR .*");
    /** The owner check of a loop throws an exception of its own, not an {@link AssertionError}. */
    private static final Pattern BROKEN_ASSERTION =
            Pattern.compile(".*(java\\.lang\\.AssertionError|Ownership violation of loop).*");

    private static final int LINES_OF_A_PLACE = 12;

    private static final int DATABASE_CRASHES_OF_THE_ROUND = 3;
    /**
     * With those that follow while the server has noticed none: a round without a noticed crash says nothing about a database that is
     * away. Each takes a minute of the timeout of the test.
     */
    private static final int MOST_DATABASE_CRASHES = 6;

    private static final String DATABASE_IS_BACK = "The database answers again";

    private static final String PORT_IS_OPEN = ": Started HighFiveApplication in ";
    /** Everybody comes at once here to a server that has just started, and the first of all costs up to 60. */
    private static final double MAX_CPU_MILLIS_OF_A_PASS = 100;

    private static final int LAST_DEEDS_AT_THE_CASTLE = 3;
    private static final Duration CASTLE_PLAY = Duration.ofSeconds(45);
    private static final Pattern RESTORED = Pattern.compile("Loaded (\\d+) offline traders");
    private static final Pattern FAILED_SAVE =
            Pattern.compile(".*(Save of .* failed and was rolled back|Could not save .* on logout; it stays loaded).*");
    private static final Pattern ROLLED_BACK_SAVE = Pattern.compile(".* Save of character .* was rolled back.*");
    private static final String REFUSING_CONSTRAINT = "refused_by_the_crash_test";
    /** Each value of the line, or another refusal in the same save would go unseen. */
    private static final Pattern REFUSED_VALUE = Pattern.compile(
            ".*The database refuses values; [^\\[]*\\[(Refusal\\[owner=[^,]+, table=[^,]+, key=[^,]+, constraint="
                    + REFUSING_CONSTRAINT + ", values=enchantLevel=" + SeededItems.REFUSED_ENCHANT_LEVEL
                    + "](, )?)+]");

    private static final Pattern ROW_IS_GONE = Pattern.compile(".* has no row .* to update.*");
    private static final Pattern LOG_LINE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}T.*");
    private static final Pattern THREAD = Pattern.compile("\\[game-server] \\[([^]]+)]");
    private static final String LOST_ANSWER = " has an unknown outcome";
    /** A mail waits for the mailbox of a late one until the server gives up; it is sure not to have committed. */
    private static final Pattern FAILED_MAIL =
            Pattern.compile(".*Value transaction MAIL_\\w+ \\S+ failed and was rolled back.*");
    /** Spring's own line about a transaction whose connection broke before its commit. */
    private static final Pattern LOST_CONNECTION =
            Pattern.compile(".*Application exception overridden by rollback exception.*");

    /** Said once, whatever connection was lost: the server asks for the database before it saves again. */
    private static final Pattern DATABASE_AWAY =
            Pattern.compile(".*The database does not answer\\. The game goes on.*");

    /** Spring's own line about the same save. */
    private static final Pattern LOST_COMMIT = Pattern.compile(".*Commit exception overridden by rollback exception.*");

    private final long seed = Long.getLong("l2nx.crash.seed", 1);
    private final boolean assertions = !"false".equals(System.getProperty("l2nx.crash.assertions"));

    private final SplittableRandom random = new SplittableRandom(seed);
    private final PostgreSQLContainer database = new PostgreSQLContainer(PostgresDatabase.IMAGE)
            .withCommand("postgres", "-c", "fsync=off", "-c", "wal_level=logical");
    private final List<String> names =
            IntStream.range(0, BOTS).mapToObj(index -> "crash" + index).toList();
    private Path evidence;
    private SeededItems items;
    private final ShopGoods shopGoods = new ShopGoods();
    private ShopScenes shops;
    private AuctionScenes auctions;
    private HallScenes halls;
    private LordScenes castle;
    private MallScenes mall;
    private ClanScenes growing;
    private CertificateScenes certifying;
    private DeletionScenes deleting;
    private ErrandScenes errands;
    private RegistrationScenes registering;
    private NoviceScenes beginning;
    private SupplyScenes supplies;
    private GiftScenes gifts;
    private AirshipScenes airships;
    private int charactersDeleted;
    /** Of the commits seen so far. */
    private LeaseLaws chargedFunctions;

    /** Each kind at least once. */
    private boolean errandsDone;

    private int kindsOfSupplies;
    /** A part of a line and a whole one. */
    private boolean giftsTaken;

    private int airshipsPaid;
    private int airshipsPutAway;

    private CurseScenes cursing;
    private SiegeScenes siege;
    private WarScenes territories;
    private FortScenes fortress;
    /** When the last one who came back turned to the game server, the first time if it came more than once. */
    private long cameBackAt;

    /** Turns of {@link DeathScenes} that came to their end, each with a death. */
    private int wholeDeaths;
    /** Not in every round. */
    private boolean premiumGiven;
    /** By what the bots asked for, over all rounds. */
    private final HiddenDeposits hiddenDeposits = new HiddenDeposits();

    /** The most points of the PC cafe anybody had. */
    private long cafePoints;

    /** Of the commits seen so far. */
    private int siegesEnded;

    private int castlesTaken;
    private int warsEnded;
    private int fortSiegesEnded;
    private int flagWarsEnded;
    private int skillsOfCertificates;
    private int cancelledCertificates;

    private SkillPrices classPrices;
    private ClassTrees classTrees;
    private SkillPrices clanPrices;
    private LocalServers servers;
    private DatabaseCrash crashes;
    private CommitStream commits;
    /** Of the round that is played, or was the last one. */
    private Journal journal;

    private String journalRound;
    /** Whose character the server has to put back into the world at its next start. */
    private Set<String> traders = Set.of();

    /** The one of them with more goods than the others buy. */
    private String keptTrader;

    @BeforeEach
    void prepare() throws Exception {
        evidence =
                Files.createTempDirectory(Files.createDirectories(Path.of("build", "crash-run")), "seed-" + seed + "-");
        commits = new CommitStream(evidence.resolve("commits.txt"));
        final Path gameDistribution = Path.of(System.getProperty("l2nx.load.test.game-distribution"));
        items = SeededItems.read(gameDistribution, BOTS);
        classPrices = SkillPrices.ofTheClass(gameDistribution);
        classTrees = ClassTrees.read(gameDistribution);
        clanPrices = SkillPrices.ofTheClan(gameDistribution);
        shopGoods.write(gameDistribution);
        AuctionScenes.write(gameDistribution);
        HallScenes.write(gameDistribution);
        LordScenes.write(gameDistribution);
        ErrandScenes.write(gameDistribution);
        RegistrationScenes.write(gameDistribution);
        NoviceScenes.write(gameDistribution);
        AirshipScenes.write(gameDistribution);
        database.start();
        servers = new LocalServers(database, database.getDatabaseName(), evidence);
        servers.enableItemLog();
        servers.delayTasks(seed);
        if (assertions) {
            servers.enableGameAssertions();
        }
        // All bots stand in one spot and lay down what they like.
        servers.configureGame(
                "General.ini",
                Map.of(
                        "AutoDestroyDroppedItemAfter", "0",
                        "MaxDroppedItemsPerPlayer", "0",
                        "MaxDroppedItemsPerRegion", "0"));
        servers.configureGame("General.ini", LordScenes.hoursOfTheManor());
        MallScenes.configure(servers);
        DeletionScenes.configure(servers);
        SupplyScenes.configure(servers);
        ClanScenes.configure(gameDistribution, servers);
        CurseScenes.configure(gameDistribution, servers);
        servers.setGame("l2nx.flood-protection.transaction", 0);
        servers.setGame("l2nx.flood-protection.item-auction", 0);
        servers.setGame("l2nx.flood-protection.drop-item", 0);
        servers.setGame("l2nx.flood-protection.follow-link", 0);
        servers.setGame("l2nx.flood-protection.player-action", 0);
        // All bots stand in one spot.
        servers.setGame("l2nx.trade.private-store-distance.from-player", 0);
        servers.setGame("l2nx.trade.private-store-distance.from-npc", 0);
        // Who dies with karma always loses one thing.
        servers.setGame("l2nx.rates.murderer-loss.most", 1);
        servers.setGame("l2nx.rates.murderer-loss.chance", 100);
        servers.setGame("l2nx.rates.murderer-loss.carried", 100);
        servers.setGame("l2nx.rates.murderer-loss.worn", 100);
        servers.setGame("l2nx.rates.murderer-loss.weapon", 100);
        servers.addNpcs(LootScenes.MONSTER_FILE, LootScenes.MONSTER_DATA);
        // Who has premium gets points for each second, and nothing else more than the others.
        servers.configureGame(
                "Custom/PremiumSystem.ini",
                Map.ofEntries(
                        Map.entry("EnablePremiumSystem", "True"),
                        Map.entry("PcCafeEnabled", "True"),
                        Map.entry("PcCafeRewardTime", String.valueOf(CafeLaws.PERIOD_SECONDS * 1_000)),
                        Map.entry("AcquisitionPointsRetailLikePoints", String.valueOf(CafeLaws.POINTS)),
                        Map.entry("DoublingAcquisitionPoints", "False"),
                        Map.entry("PremiumRateXp", "1"),
                        Map.entry("PremiumRateSp", "1"),
                        Map.entry("PremiumRateDropAmount", "1"),
                        Map.entry("PremiumRateSpoilAmount", "1"),
                        Map.entry("PremiumRateDropChanceByItemId", "57,1"),
                        Map.entry("PremiumRateDropAmountByItemId", "57,1")));
        servers.askNothingBefore("premium_add1");
        servers.configureGame(
                "Custom/OfflineTrade.ini",
                Map.of("OfflineTradeEnable", "True", "OfflineCraftEnable", "True", "RestoreOffliners", "True"));
        servers.configureGame("Player.ini", Map.of("AltWeightLimit", "10", "AltMembersCanWithdrawFromClanWH", "True"));
        servers.setGame("l2nx.teleport.protection.after-entry", "0s");
        servers.shortenPetCorpses(SeededItems.PET_NPC_FILE, PET_CORPSE);
    }

    @AfterEach
    void stop() throws Exception {
        servers.close();
        database.stop();
    }

    // Each limit is about twice what the test takes in CI, the first start and the last look included.

    @Test
    @Tag("crash-ground-not-saved")
    @Timeout(value = 14, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem_whenTheGroundIsNotSaved() throws Exception {
        killAfterEach(List.of(withoutOtherParts(GROUND_NOT_SAVED)));
    }

    @Test
    @Tag("crash-come-backs-ground-not-saved")
    @Timeout(value = 14, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem_whenBotsComeBackAndTheGroundIsNotSaved() throws Exception {
        killAfterEach(List.of(COME_BACKS_GROUND_NOT_SAVED));
    }

    @Test
    @Tag("crash-smith")
    @Timeout(value = 13, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem_whenWeaponsAreAugmentedAndASkillIsEnchanted() throws Exception {
        killAfterEach(List.of(SMITH));
    }

    @Test
    @Tag("crash-castle")
    @Timeout(value = 14, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem_whenAuctionsEnd() throws Exception {
        killAfterEach(List.of(CASTLE_BIDS, CASTLE_ENDS));
    }

    @Test
    @Tag("crash-castle-lord")
    @Timeout(value = 12, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem_whenACastleAndItsManorArePaidFor() throws Exception {
        killAfterEach(List.of(CASTLE_LORD));
    }

    @Test
    @Tag("crash-castle-siege")
    @Timeout(value = 14, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherEndNorRewardASiegeTwice_whenItGoesOnAfterARestart() throws Exception {
        killAfterEach(SIEGE);
    }

    @Test
    @Tag("crash-territory-war")
    @Timeout(value = 14, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherBeginNorEndATerritoryWarTwice_whenItGoesOnAfterARestart() throws Exception {
        killAfterEach(WAR);
    }

    @Test
    @Tag("crash-fort-siege")
    @Timeout(value = 14, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherBeginNorEndASiegeTwice_ofAFortressOrAHall() throws Exception {
        killAfterEach(FORT);
    }

    @Test
    @Tag("crash-late-commits")
    @Timeout(value = 13, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem_whenCommitsAreLate() throws Exception {
        killAfterEach(List.of(LATE_COMMITS));
    }

    @Test
    @Tag("crash-open-commit")
    @Timeout(value = 6, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem_whenACommitIsOpen() throws Exception {
        killAfterEach(List.of(OPEN_COMMIT));
    }

    @Test
    @Tag("crash-database")
    @Timeout(value = 12, unit = TimeUnit.MINUTES)
    void crashOfTheDatabase_shouldNeitherLoseNorDoubleAnItem() throws Exception {
        killAfterEach(List.of(DATABASE_CRASHES));
    }

    @Test
    @Tag("crash-ground-saved")
    @Timeout(value = 13, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem_whenTheGroundIsSaved() throws Exception {
        killAfterEach(List.of(withoutOtherParts(GROUND_SAVED)));
    }

    @Test
    @Tag("crash-come-backs-ground-saved")
    @Timeout(value = 14, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem_whenBotsComeBackAndTheGroundIsSaved() throws Exception {
        killAfterEach(List.of(COME_BACKS_GROUND_SAVED));
    }

    private static boolean isSiege(Round round) {
        return SIEGE.contains(round) || WAR.contains(round) || FORT.contains(round);
    }

    private static Round withoutOtherParts(Round round) {
        return round.toBuilder().comeBacks(false).smith(false).build();
    }

    /**
     * All that the parts have, on one database, which has then outlived every kill before the last. A saved ground comes last: a round that does
     * not save it would leave those items in the database, not the game.
     */
    @Test
    @Tag("crash-all")
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    void kill_shouldNeitherLoseNorDoubleAnItem_inOneRoundAfterAnother() throws Exception {
        killAfterEach(List.of(GROUND_NOT_SAVED, LATE_COMMITS, OPEN_COMMIT, GROUND_SAVED));
    }

    private void killAfterEach(List<Round> rounds) throws Exception {
        log.info(
                "{}: seed {}, assertions {}, evidence in {}",
                rounds.stream().map(Round::name).toList(),
                seed,
                assertions,
                evidence.toAbsolutePath());
        crashes = new DatabaseCrash(database);
        try (Connection connection = crashes.connection();
                MultiThreadIoEventLoopGroup group =
                        new MultiThreadIoEventLoopGroup(1, protocol(1, 1).ioHandlerFactory())) {
            final EventLoop loop = group.next();
            seed(connection, loop);
            // By the seed, for each order has faults of its own; odd ones, as the seed without a run by hand is the
            // first.
            if (seed % 2 == 1 && rounds.stream().anyMatch(CrashRunTest::isSiege)) {
                servers.slowDownMassWork();
            }

            try {
                playAndLook(connection, loop, rounds);
            } catch (Exception | AssertionError e) {
                // A failed run is judged by its commits, and by what the bots asked for and saw.
                for (Evidence part : List.<Evidence>of(
                        () -> commits.drain(connection),
                        () -> writeJournal(loop),
                        () -> keepItemLog(e),
                        this::keepAccountingLog)) {
                    try {
                        part.keep();
                    } catch (Exception unwritten) {
                        e.addSuppressed(unwritten);
                    }
                }
                throw e;
            }
        } catch (Exception | AssertionError e) {
            // Beside the reason, never instead of it: a server that did not come up has no lines to judge.
            try {
                assertNoPassTooMuch();
            } catch (AssertionError | IOException found) {
                e.addSuppressed(found);
            }
            // A broken assertion of the server may be why, and it names the place.
            try {
                assertNoBrokenAssertion();
            } catch (AssertionError broken) {
                broken.addSuppressed(e);
                throw broken;
            } catch (IOException unread) {
                e.addSuppressed(unread);
            }
            throw e;
        }
        assertNoBrokenAssertion();
        assertNoPassTooMuch();
    }

    /** With everybody gone the server has in memory what lies on the ground and what the clans keep, no item more. */
    private void awaitNoItemLeftBehind(Connection connection) throws Exception {
        await(
                "only the items of the ground and the clans in memory",
                () -> count(connection, "SELECT count(*) FROM game.items WHERE location IN ('VOID', 'CLANWH')")
                        == servers.gameGauge("l2nx_items_live"));
    }

    private void playAndLook(Connection connection, EventLoop loop, List<Round> rounds) throws Exception {
        LateCommits.install(connection);
        shops.install();
        auctions.install();
        halls.install(AuctionScenes.HELD_END);
        siege.install();
        territories.install();
        fortress.install();
        DeathScenes.install(connection);
        LootScenes.install(connection);
        execute(connection, """
            CREATE CONSTRAINT TRIGGER held_logout AFTER UPDATE ON game.characters
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                WHEN (NEW.name IN ('%s') AND NEW.online_status = 'OFFLINE' AND OLD.online_status <> 'OFFLINE')
                EXECUTE FUNCTION crash_test.wait_for_the_test('%d')\
            """.formatted(String.join("', '", names), HELD_LOGOUT));
        execute(connection, """
            CREATE CONSTRAINT TRIGGER held_mail AFTER INSERT ON game.mails
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                EXECUTE FUNCTION crash_test.wait_for_the_test('%d')\
            """.formatted(HELD_MAIL));
        for (Round round : rounds) {
            if (round.tradersRestored() && traders.isEmpty()) {
                leaveTraders(connection, loop);
            }
            if (round == CASTLE_ENDS) {
                auctions.letThemEnd(servers.longestStart());
                halls.letThemEnd(AuctionScenes.untilTheHeldEnd(servers.longestStart()));
            }
            if (round == CASTLE_LORD) {
                castle.letGatesBeSold();
            }
            if (round == SIEGE_BEGINS) {
                siege.letItBegin();
            } else if (round == SIEGE_ENDS) {
                siege.letItEnd();
            } else if (round == WAR_BEGINS) {
                territories.letItBegin();
            } else if (round == WAR_ENDS) {
                territories.letItEnd(servers.longestStart());
            } else if (round == FORT_BEGINS) {
                fortress.letThemBegin();
            } else if (round == FORT_WON) {
                fortress.holdTheEndOfTheSiege();
            } else if (round == FLAG_WAR_ENDS) {
                fortress.letTheWarEnd();
            }
            startGame(connection, round);
            if (round == OPEN_COMMIT) {
                startDuringAnOpenCommit(connection, loop);
            } else if (round == DATABASE_CRASHES) {
                playWhileTheDatabaseCrashes(connection, loop);
            } else if (round == CASTLE_BIDS || round == CASTLE_ENDS) {
                playAuctions(connection, loop, round);
            } else if (round == CASTLE_LORD) {
                playLord(connection, loop);
            } else if (SIEGE.contains(round)) {
                playSiege(connection, round);
            } else if (WAR.contains(round)) {
                playWar(connection, round);
            } else if (FORT.contains(round)) {
                playFort(connection, round);
            } else {
                playAndKill(connection, loop, round);
            }
        }
        if (rounds.contains(CASTLE_ENDS)) {
            halls.letTheLeasesFallDue();
        }
        if (rounds.contains(CASTLE_LORD)) {
            castle.letGatesBeSold();
            castle.letThePeriodEnd();
            mall.takeCoins(servers);
        }
        startGame(connection, LAST);
        final List<CrashBot> bots = enter(connection, loop, names);
        putSomethingAway(connection, loop, bots);
        assertThat(storedCounts(connection, "WAREHOUSE").keySet())
                .as("WAREHOUSE")
                .containsAnyElementsOf(names);
        assertThat(storedCounts(connection, "CLANWH")).as("CLANWH").isNotEmpty();
        assertShelvesShown(connection, bots, Window.WITHDRAW, "WAREHOUSE", CrashBot::account);
        assertShelvesShown(
                connection, bots, Window.CLAN_WITHDRAW, "CLANWH", bot -> clanOf(names.indexOf(bot.account())));
        sendAMailNobodyTakes(connection, loop, bots);
        assertMailShown(connection, bots);
        final LearnClient learner = enterLearner(connection, loop);
        learnTwice(connection, loop, learner, null);
        await("refusals of what it has", () -> isRefusedWhatItHas(loop, learner));
        if (rounds.stream().anyMatch(round -> round.visitors() || round.lateCommits())) {
            final List<SkillLevel> learned = levels(storedSkills(connection, SKILLS));
            assertThat(classPrices.items(learned)).as("books paid for skills").isNotEmpty();
            assertThat(reinforcedOrders(connection)).as("orders reinforced").isPositive();
        }
        leave(learner);
        shops.enter(protocol(servers.loginPort(), servers.serverId()));
        shops.assertStockShown();
        shops.leave();
        if (rounds.contains(CASTLE_ENDS)) {
            auctions.assertEnded(protocol(servers.loginPort(), servers.serverId()));
            halls.assertSold();
        }
        if (rounds.contains(SIEGE_ENDS)) {
            siege.assertOver();
        }
        if (rounds.contains(WAR_ENDS)) {
            territories.assertOver();
        }
        if (rounds.contains(FLAG_WAR_ENDS)) {
            fortress.assertOver();
        }
        if (rounds.contains(CASTLE_LORD)) {
            // The server went down with an airship that is paid for.
            final CaptainClient captain =
                    airships.enter(protocol(servers.loginPort(), servers.serverId()), CaptainClient.Stage.IN_THE_AIR);
            await("an airship in the air that cost nothing", captain::isAtItsGoal);
            leave(captain);
            castle.enter(protocol(servers.loginPort(), servers.serverId()));
            final MallClient customer = mall.enter(protocol(servers.loginPort(), servers.serverId()));
            final ClanClient leader = growing.enter(protocol(servers.loginPort(), servers.serverId()));
            final CertificateClient adept = certifying.enter(protocol(servers.loginPort(), servers.serverId()));
            final ErrandClient dwarf = errands.enter(protocol(servers.loginPort(), servers.serverId()));
            final List<RegistrationClient> registrants =
                    registering.enter(protocol(servers.loginPort(), servers.serverId()));
            await("both clans are registered", registering::areRegistered);
            final NoviceClient novice = beginning.enter(protocol(servers.loginPort(), servers.serverId()));
            await("a novice has its coupons", () -> beginning.stored() == NoviceLaws.COUPONS_OF_A_NOVICE);
            leave(novice);
            for (RegistrationClient registrant : registrants) {
                leave(registrant);
            }
            final SupplyClient supplied = supplies.enter(protocol(servers.loginPort(), servers.serverId()));
            final GiftClient gifted = gifts.enter(protocol(servers.loginPort(), servers.serverId()));
            deleting.playTheRest(protocol(servers.loginPort(), servers.serverId()));
            // While the customer still buys: what it buys, premium or for coins, is up to the seed.
            await("coins the item mall has taken", mall::hasTakenCoins);
            for (DialogClient<?> client :
                    List.of(castle.lord(), castle.grower(), customer, leader, adept, dwarf, supplied, gifted)) {
                await(
                        "deeds of " + client.account() + " after the last restart",
                        () -> deeds(loop, client, client::told) >= LAST_DEEDS_AT_THE_CASTLE);
                leave(client);
            }
            cursing.enter(protocol(servers.loginPort(), servers.serverId()));
            cursing.turn();
            for (GameClient client : cursing.clients()) {
                leave(client);
            }
            final BadgeClient fighter = enterFighter(loop);
            askForTheBadges(loop, fighter);
            leave(fighter);
            await(
                    "the airship nobody is on board of is put away",
                    () -> !airships.stored().paid());
            final CaptainClient payer =
                    airships.enter(protocol(servers.loginPort(), servers.serverId()), CaptainClient.Stage.SUMMONED);
            await("another airship", payer::isAtItsGoal);
            leave(payer);
            await(
                    "no points left once the badges are given",
                    () -> count(connection, "SELECT count(*) FROM game.character_territory_points") == 0);
        }
        final SubclassClient changing = enterChanging(connection, loop);
        final EnchantClient enchanting = enterEnchanting(connection, loop);
        await("a changed class after the last restart", () -> deeds(loop, changing, changing::told) >= 1);
        await("an enchant or a henna after the last restart", () -> deeds(loop, enchanting, enchanting::told) >= 1);
        leave(changing);
        loop.submit(enchanting::stopPlaying).sync();
        await(
                "the end of the last enchant",
                () -> loop.submit(enchanting::isAtRest).get());
        leave(enchanting);
        if (rounds.stream().anyMatch(Round::smith)) {
            final SmithClient smith = enterSmith(connection, loop);
            await("a deed of the smith after the last restart", () -> deeds(loop, smith, smith::told) >= 1);
            leave(smith);
        }
        awaitInTheGame(connection, names);
        bots.forEach(CrashBot::assertNotBroken);
        for (CrashBot bot : bots) {
            leave(bot);
        }
        awaitOutOfTheGame(connection, names);
        awaitNoItemLeftBehind(connection);
        assertFreightShown(connection, loop, rounds);
        final ItemLaws laws = assertItemLaws(connection);
        if (rounds.contains(SIEGE_ENDS)) {
            assertThat(siegesEnded).as("ends of one siege over all servers").isOne();
            assertThat(castlesTaken).as("changes of the owner in it").isOne();
        }
        if (rounds.contains(CASTLE_LORD)) {
            assertThat(skillsOfCertificates).as("certificates given for skills").isPositive();
            assertThat(cancelledCertificates)
                    .as("cancellations of certificates")
                    .isPositive();
            assertThat(errandsDone).as("a teleport, a transfer and a coupon").isTrue();
            assertThat(giftsTaken)
                    .as("dimensional items taken, and a line to the end")
                    .isTrue();
            assertThat(airshipsPaid)
                    .as("airships paid for: the first one, and the one after it was put away")
                    .isEqualTo(2);
            assertThat(airshipsPutAway).as("airships put away").isOne();
            assertThat(kindsOfSupplies).as("stones, weapons, boxes and potions").isEqualTo(4);
            assertThat(charactersDeleted)
                    .as("characters deleted, one of them over a kill")
                    .isEqualTo(DeletionScenes.DOOMED.size());
        }
        if (rounds.contains(WAR_ENDS)) {
            assertThat(warsEnded).as("ends of one war over all servers").isOne();
        }
        if (rounds.contains(FLAG_WAR_ENDS)) {
            assertThat(fortSiegesEnded)
                    .as("ends of one fortress siege over all servers")
                    .isOne();
            assertThat(flagWarsEnded)
                    .as("ends of one war of the flags over all servers")
                    .isOne();
        }
        log.info("The most points of the PC cafe anybody had are {}", cafePoints);
        assertThat(!premiumGiven || cafePoints > 0)
                .as("points of the PC cafe for the premium")
                .isTrue();
        log.info(
                "{} warehouse fees without a growth of a shelf",
                laws.paidLines().stream()
                        .mapToInt(PaidLines::feesWithoutAGrowth)
                        .sum());
        assertThat(hiddenDeposits.unexplained(laws.paidLines()))
                .as("commits with a warehouse fee no deposit explains")
                .isEmpty();
        // Not after a start: the server charges at once, and saves that a moment later.
        assertThat(chargedFunctions.payments()).as("functions paid for").containsOnlyKeys(LeaseScenes.LEADERS.keySet());
        assertThat(chargedFunctions.unpaid()).as("functions nobody pays for").isEmpty();
        assertNoErrors(LAST.name());
    }

    private GameClient newcomer(EventLoop loop, String account, String character) {
        return new GameClient(
                loop,
                account,
                account,
                CreateCharacter.builder()
                        .name(character)
                        .race(isCrafter(account) ? 4 : 0)
                        .classId(isCrafter(account) ? 53 : 0)
                        .build(),
                0);
    }

    /** All at once, each with an account of its own: one after another took a minute and more of every round. */
    private static void comeAndLeave(P267Protocol protocol, List<GameClient> clients) throws Exception {
        final List<CompletableFuture<Void>> entries =
                clients.stream().map(client -> client.enter(protocol)).toList();
        for (CompletableFuture<Void> entry : entries) {
            entry.get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        }
        clients.forEach(GameClient::leave);
        for (GameClient client : clients) {
            client.stopped().get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        }
    }

    private void seed(Connection connection, EventLoop loop) throws Exception {
        execute(connection, "CREATE SCHEMA login");
        execute(connection, "CREATE SCHEMA game");
        servers.startLogin("login", "load,load-seed");
        servers.startGame("seed", "load,load-seed");
        final P267Protocol protocol = protocol(servers.loginPort(), servers.serverId());
        final List<String> others = new ArrayList<>(List.of(
                GameMaster.NAME,
                QuestClient.NAME,
                LearnClient.NAME,
                SubclassClient.NAME,
                EnchantClient.NAME,
                SmithClient.NAME,
                LordClient.NAME,
                GrowerClient.NAME,
                BadgeClient.NAME,
                MallClient.NAME,
                ClanClient.NAME,
                CertificateClient.NAME,
                ErrandClient.NAME,
                NoviceClient.NAME,
                SupplyClient.NAME,
                GiftClient.NAME,
                CaptainClient.NAME));
        others.addAll(ShopClient.NAMES);
        others.addAll(DeathScenes.NAMES);
        others.addAll(LootScenes.NAMES);
        others.addAll(AuctionScenes.NAMES);
        others.addAll(HallScenes.NAMES);
        others.addAll(CurseScenes.NAMES);
        others.addAll(SiegeScenes.NAMES);
        others.addAll(WarScenes.NAMES);
        others.addAll(FortScenes.NAMES);
        others.addAll(DeletionScenes.NAMES);
        others.addAll(LeaseScenes.NAMES);
        others.addAll(RegistrationScenes.NAMES);
        final List<GameClient> first = new ArrayList<>();
        names.forEach(name -> first.add(newcomer(loop, name, name)));
        others.forEach(name -> first.add(newcomer(loop, name, name)));
        comeAndLeave(protocol, first);
        // The login server refuses an account that is still in the game for all it knows.
        awaitOutOfTheGame(connection, names);
        comeAndLeave(
                protocol,
                names.stream()
                        .map(name -> newcomer(loop, name, receiverOf(name)))
                        .toList());
        killGame(connection);

        commits.open(connection);
        connection.setAutoCommit(false);
        items.store(connection, names);
        SeededItems.storeTeeth(connection, QuestClient.NAME);
        // In a village: nothing there attacks, and everybody is within reach of everybody.
        execute(connection, "UPDATE game.characters SET access_level = 0, " + TownClient.PLACE);
        execute(
                connection,
                "UPDATE game.characters SET access_level = %d WHERE name = '%s'"
                        .formatted(GameMaster.ACCESS_LEVEL, GameMaster.NAME));
        storeCrafter(connection);
        execute(
                connection,
                "UPDATE game.characters SET character_level = 5, exp = 2884 WHERE name = '%s'"
                        .formatted(QuestClient.NAME));
        storeClans(connection);
        DeathScenes.storeClans(connection);
        CommitStream.mark(connection, StreamMark.SEEDED);
        connection.commit();
        // Apart from the rest: the item laws do not look at templates that come later.
        storeLearner(connection);
        CommitStream.mark(connection, StreamMark.LEARNER_STORED);
        connection.commit();
        shops = new ShopScenes(loop, connection, random.split(), shopGoods);
        shops.store();
        CommitStream.mark(connection, StreamMark.SHOPPERS_STORED);
        connection.commit();
        storeClasses(connection);
        CommitStream.mark(connection, StreamMark.CLASSES_STORED);
        connection.commit();
        // A warrior may wear two hennas.
        execute(
                connection,
                "UPDATE game.characters SET class_id = 1, base_class_id = 1, character_level = 20, exp = 835862 WHERE name = '%s'"
                        .formatted(EnchantClient.NAME));
        SeededItems.storeEnchantables(connection, EnchantClient.NAME);
        CommitStream.mark(connection, StreamMark.ENCHANTER_STORED);
        connection.commit();
        storeSmith(connection);
        CommitStream.mark(connection, StreamMark.SMITH_STORED);
        connection.commit();
        auctions = new AuctionScenes(loop, connection, random.split());
        auctions.store();
        CommitStream.mark(connection, StreamMark.BIDDERS_STORED);
        connection.commit();
        halls = new HallScenes(loop, connection, random.split());
        halls.store();
        CommitStream.mark(connection, StreamMark.HALL_BIDDERS_STORED);
        connection.commit();
        castle = new LordScenes(loop, connection, random.split());
        castle.store();
        CommitStream.mark(connection, StreamMark.LORD_STORED);
        connection.commit();
        BadgeClient.store(connection);
        connection.commit();
        mall = new MallScenes(loop, connection, random.split());
        mall.store();
        CommitStream.mark(connection, StreamMark.CUSTOMER_STORED);
        connection.commit();
        growing = new ClanScenes(loop, connection, random.split());
        growing.store();
        CommitStream.mark(connection, StreamMark.LEADER_STORED);
        connection.commit();
        deleting = new DeletionScenes(loop, connection, database.createConnection(""));
        deleting.store();
        connection.commit();
        certifying = new CertificateScenes(loop, connection, random.split());
        certifying.store();
        CommitStream.mark(connection, StreamMark.CERTIFIED_STORED);
        connection.commit();
        cursing = new CurseScenes(loop, connection, random.split());
        cursing.store();
        CommitStream.mark(connection, StreamMark.CURSED_STORED);
        connection.commit();
        siege = new SiegeScenes(loop, connection, random.split());
        siege.store();
        connection.commit();
        territories = new WarScenes(loop, connection, random.split());
        territories.store();
        connection.commit();
        errands = new ErrandScenes(loop, connection, random.split());
        errands.store();
        CommitStream.mark(connection, StreamMark.ERRANDS_STORED);
        connection.commit();
        gifts = new GiftScenes(loop, connection, random.split());
        gifts.store();
        CommitStream.mark(connection, StreamMark.GIFTS_STORED);
        connection.commit();
        airships = new AirshipScenes(loop, connection);
        airships.store();
        CommitStream.mark(connection, StreamMark.CAPTAIN_STORED);
        connection.commit();
        supplies = new SupplyScenes(loop, connection, random.split());
        supplies.store();
        CommitStream.mark(connection, StreamMark.SUPPLIES_STORED);
        connection.commit();
        beginning = new NoviceScenes(loop, connection);
        registering = new RegistrationScenes(loop, connection);
        registering.store();
        CommitStream.mark(connection, StreamMark.REGISTRANTS_STORED);
        connection.commit();
        new LeaseScenes(connection).store();
        connection.commit();
        fortress = new FortScenes(loop, connection);
        fortress.store();
        connection.commit();
        assertBotsAloneHaveTheirs(connection);
        connection.setAutoCommit(true);
    }

    /** The bots follow each of these by its template: one more of a scene would look like a move nobody has asked for. */
    private void assertBotsAloneHaveTheirs(Connection connection) throws SQLException {
        final String templates =
                items.wholeTemplates().stream().map(String::valueOf).collect(Collectors.joining(", "));
        final List<String> shared = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT i.item_template_id, string_agg(coalesce(c.name, i.location), ', ')
                    FROM game.items i LEFT JOIN game.characters c ON c.id = i.owner_id
                    WHERE i.item_template_id IN (%s) GROUP BY 1 HAVING count(*) > 1
                    """.formatted(templates))) {
            while (row.next()) {
                shared.add("item " + row.getInt(1) + " of " + row.getString(2));
            }
        }
        assertThat(shared).as("things of the bots that somebody else has too").isEmpty();
    }

    private boolean isCrafter(String name) {
        return name.equals(names.get(CRAFTER));
    }

    /** Of a level with MP for many crafts, the skill and the recipe. */
    private void storeCrafter(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            WITH crafter AS (
                UPDATE game.characters SET character_level = ?, exp = ?, max_mp = 1000, current_mp = 1000 WHERE name = ?
                RETURNING id),
            skill AS (
                INSERT INTO game.character_skills (character_id, class_index, skill_id, skill_level)
                SELECT id, 0, 172, 1 FROM crafter)
            INSERT INTO game.character_recipes (character_id, class_index, recipe_id, dwarven)
            SELECT id, 0, ?, true FROM crafter
            """)) {
            statement.setInt(1, CRAFTER_LEVEL);
            statement.setLong(2, CRAFTER_EXP);
            statement.setString(3, names.get(CRAFTER));
            statement.setInt(4, SeededItems.ARROWS.id());
            assertThat(statement.executeUpdate()).isEqualTo(1);
        }
    }

    /** Of the second class change, with what every skill of its class and of its clan costs, and none of them learned. */
    private void storeLearner(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            WITH learner AS (
                UPDATE game.characters SET class_id = 2, base_class_id = 2, character_level = 76, exp = 931275828, sp = ?
                WHERE name = ?
                RETURNING id),
            -- A save locks its aggregates in the order of these keys. With the clan last, a save that waits for the player
            -- leaves the clan free, and a clan saved apart from the player goes through and is seen.
            candidate AS (SELECT uuidv7() AS id FROM generate_series(1, 1000)),
            last_locked AS (
                SELECT id FROM candidate
                ORDER BY (('x' || left(replace(id::text, '-', ''), 16))::bit(64)
                    # ('x' || right(replace(id::text, '-', ''), 16))::bit(64))::bigint DESC
                LIMIT 1),
            clan AS (
                INSERT INTO game.clans (id, name, clan_level, reputation_score, leader_character_id)
                SELECT last_locked.id, 'crashlearnclan', 11, ?, learner.id FROM learner, last_locked
                RETURNING id)
            INSERT INTO game.clan_rank_privileges (clan_id, power_grade, privilege_mask)
            SELECT id, grade, ? FROM clan, generate_series(1, 9) AS grade
            """)) {
            statement.setLong(1, classPrices.points());
            statement.setString(2, LearnClient.NAME);
            statement.setLong(
                    3, clanPrices.points() + LearningLaws.REINFORCEMENT * LearnClient.ORDERS_OF_KNIGHTS.size());
            statement.setInt(4, ALL_CLAN_PRIVILEGES);
            statement.executeUpdate();
        }
        execute(connection, """
            UPDATE game.characters SET clan_id = clan.id, power_grade = 1
            FROM game.clans clan WHERE clan.leader_character_id = characters.id AND characters.name = '%s'\
            """.formatted(LearnClient.NAME));
        for (int order : LearnClient.ORDERS_OF_KNIGHTS) {
            execute(connection, """
                INSERT INTO game.clan_subpledges (clan_id, pledge_type, name)
                SELECT id, %d, 'crashorder%d' FROM game.clans WHERE name = 'crashlearnclan'\
                """.formatted(order, order));
        }
        final Map<Integer, Long> pieces = new HashMap<>(classPrices.items());
        clanPrices.items().forEach((template, count) -> pieces.merge(template, count, Long::sum));
        SeededItems.store(connection, LearnClient.NAME, pieces);
    }

    /**
     * A noble Duelist with room for one more subclass. A cardinal among them, whom no trainer of fighters teaches: only a
     * replacement ends it, and has to take what it was given.
     */
    private static void storeClasses(Connection connection) throws SQLException {
        execute(connection, """
            WITH changing AS (
                UPDATE game.characters
                SET class_id = 88, base_class_id = 88, character_level = 76, exp = 931275828, noble = true
                WHERE name = '%s'
                RETURNING id),
            no_shortcuts AS (DELETE FROM game.character_shortcuts USING changing WHERE character_id = id),
            no_skills AS (DELETE FROM game.character_skills USING changing WHERE character_id = id),
            noted AS (
                INSERT INTO game.character_script_values (character_id, script, name, value)
                SELECT id, 'SkillTransfer', '%s', 1 FROM changing)
            INSERT INTO game.character_subclasses (character_id, class_index, class_id, exp, class_level)
            SELECT id, class_index, class_id, 931275828, 76
            FROM changing, (VALUES (1, %d), (2, 5)) AS subclass (class_index, class_id)
            """.formatted(SubclassClient.NAME, SubclassLaws.POMANDER_GIVEN, SubclassLaws.CARDINAL));
        SeededItems.store(connection, SubclassClient.NAME, Map.of(SubclassLaws.POMANDER, 1L));
    }

    /** A Duelist, with a skill it may enchant. */
    private static void storeSmith(Connection connection) throws SQLException {
        execute(connection, """
            WITH smith AS (
                UPDATE game.characters
                SET class_id = 88, base_class_id = 88, character_level = 76, exp = 931275828, sp = 2000000000
                WHERE name = '%s'
                RETURNING id)
            INSERT INTO game.character_skills (character_id, class_index, skill_id, skill_level)
            SELECT id, 0, %d, %d FROM smith
            """.formatted(SmithClient.NAME, SmithLaws.SKILL, SmithLaws.PLAIN_LEVEL));
        SeededItems.storeForTheSmith(connection, SmithClient.NAME);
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
                UPDATE game.characters SET clan_id = clan.id, power_grade = 5
                FROM clan WHERE name = ANY (?)
                """)) {
                statement.setString(1, clanOf(clan));
                statement.setString(2, members.getFirst());
                statement.setInt(3, ALL_CLAN_PRIVILEGES);
                statement.setArray(4, connection.createArrayOf("text", members.toArray()));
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

    private interface Evidence {
        void keep() throws Exception;
    }

    private interface Leaving {
        void leave() throws Exception;
    }

    private void keepAccountingLog() throws IOException {
        if (Files.exists(servers.accountingLog())) {
            Files.copy(servers.accountingLog(), evidence.resolve("accounting.txt"));
        }
    }

    /** Next to the rest of the evidence; what it says of an item that was lost goes into the failure. */
    private void keepItemLog(Throwable failure) throws IOException {
        if (!Files.exists(servers.itemLog())) {
            return;
        }
        final Path kept = Files.copy(servers.itemLog(), evidence.resolve("items.txt"));
        // The item laws may have failed too, and then the loss is only suppressed below them.
        for (Throwable cause : Stream.concat(Stream.of(failure), Stream.of(failure.getSuppressed()))
                .flatMap(thrown -> Stream.iterate(thrown, Objects::nonNull, Throwable::getCause))
                .toList()) {
            if (cause instanceof UnaskedLoss loss) {
                final String item = "item " + loss.getObjectId() + ":";
                try (Stream<String> lines = Files.lines(kept, StandardCharsets.ISO_8859_1)) {
                    failure.addSuppressed(new AssertionError("The server says:\n"
                            + lines.filter(line -> line.contains(item)).collect(Collectors.joining("\n"))));
                }
            }
        }
    }

    private void writeJournal(EventLoop loop) throws Exception {
        if (journal != null) {
            Files.write(
                    evidence.resolve("journal-" + journalRound + ".txt"),
                    loop.submit(journal::lines).get());
        }
    }

    private static void leave(GameClient client) throws Exception {
        client.leave();
        client.stopped().get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    private void startGame(Connection connection, Round round) throws Exception {
        servers.configureGame("General.ini", Map.of("SaveDroppedItem", round.groundSaved() ? "True" : "False"));
        servers.configureGame("Player.ini", Map.of("MaximumSlotsForDwarf", "200"));
        servers.setGame("l2nx.loot.auto.monsters", !round.groundSaved());
        CommitStream.mark(connection, StreamMark.STARTING);
        if (round.groundSaved()) {
            CommitStream.mark(connection, StreamMark.GROUND_SAVED);
        }
        if (round.goodsOnlySold()) {
            CommitStream.mark(connection, StreamMark.GOODS_ONLY_SOLD);
        }
        final int left = (int) count(connection, "SELECT count(*) FROM game.character_offline_trades");
        // They have walked about, and in the round with late answers nobody goes back.
        // Not the captain: where the server has stored it is what its next entry shows.
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name <> '%s'".formatted(TownClient.PLACE, CaptainClient.NAME));
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name = '%s'".formatted(QuestClient.PLACE, QuestClient.NAME));
        SeededItems.fillBag(connection, QuestClient.NAME, QuestClient.SLOTS);
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name = '%s'".formatted(LearnClient.PLACE, LearnClient.NAME));
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name IN ('%s')"
                        .formatted(ShopClient.PLACE, String.join("', '", ShopClient.NAMES)));
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name = '%s'".formatted(SubclassClient.PLACE, SubclassClient.NAME));
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name IN ('%s')"
                        .formatted(
                                AuctionScenes.PLACE,
                                Stream.of(
                                                AuctionScenes.NAMES,
                                                HallScenes.NAMES,
                                                List.of(MallClient.NAME, ClanClient.NAME))
                                        .flatMap(List::stream)
                                        .collect(Collectors.joining("', '"))));
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name = '%s'".formatted(LordScenes.PLACE, LordClient.NAME));
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name = '%s'"
                        .formatted(LordScenes.PLACE_OF_THE_GROWER, GrowerClient.NAME));
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name = '%s'".formatted(BadgeClient.PLACE, BadgeClient.NAME));
        certifying.place();
        errands.place();
        registering.place();
        beginning.place();
        cursing.place();
        siege.place();
        territories.place();
        fortress.place();
        DeathScenes.store(connection);
        LootScenes.store(connection, round.groundSaved());
        CommitStream.mark(connection, StreamMark.MORTALS_STORED);
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name = '%s'".formatted(EnchantClient.PLACE, EnchantClient.NAME));
        execute(
                connection,
                "UPDATE game.characters SET %s WHERE name = '%s'".formatted(SmithClient.PLACE, SmithClient.NAME));
        launchGame(round, round.name());
        assertThat(restoredTraders(round.name()))
                .as("traders the server put back in %s", round.name())
                .isEqualTo(left);
        CommitStream.mark(connection, StreamMark.STARTED);
        assertItemLaws(connection);
    }

    private void launchGame(Round round, String phase) throws Exception {
        final List<String> options = new ArrayList<>();
        options.add("--l2nx.persistence.write-behind-interval=" + SAVE_WINDOW.toSeconds() + "s");
        options.add("--l2nx.mail.send-interval=0s");
        if (round.linkedOneByOne()) {
            options.add("--l2nx.persistence.linked-share=0ms");
        }
        // Bots walk up to each other, and a client the server has elsewhere is refused every trade.
        options.add("--logging.level.app.l2nx.highfive.movement.ReportedPlaces=DEBUG");
        // What the server drops without a word to the client, for a bot that waits in vain.
        options.add("--logging.level.app.l2nx.engine.core.session=DEBUG");
        options.add("--logging.level.app.l2nx.highfive.character.command=DEBUG");
        if (round.lateCommits()) {
            options.add("--spring.datasource.hikari.data-source-properties.socketTimeout="
                    + LateCommits.PATIENCE.toSeconds());
        }
        // The server gives the same object ids again after each start.
        Files.deleteIfExists(servers.itemLog());
        servers.startGame(phase, "load", options.toArray(String[]::new));
    }

    private void playAuctions(Connection connection, EventLoop loop, Round round) throws Exception {
        final P267Protocol protocol = protocol(servers.loginPort(), servers.serverId());
        try {
            halls.enter(protocol);
            if (round == CASTLE_BIDS) {
                halls.play();
                auctions.playBids(protocol);
            } else {
                halls.bidForTheEnd();
                auctions.playEnds(protocol);
            }
        } catch (AssertionError e) {
            assertItemLawsBefore(connection, e);
            throw e;
        }
        auctions.assertNotBroken();
        halls.assertNotBroken();
        final long killedAtNanos = System.nanoTime();
        if (round == CASTLE_ENDS) {
            servers.killGame();
            auctions.letTheEndCommit();
            await("the sales of the halls that were open", halls::areSold);
        } else {
            killGame(connection);
            for (HallBidClient client : halls.clients()) {
                assertOneToldIsStored(loop, client, halls.stored(client.account()), killedAtNanos);
            }
        }
        for (AuctionClient client : auctions.clients()) {
            assertOneToldIsStored(loop, client, auctions.stored(client.account()), killedAtNanos);
        }
        assertLawsAndNoErrors(connection, round);
    }

    private void playLord(Connection connection, EventLoop loop) throws Exception {
        final CaptainClient captain =
                airships.enter(protocol(servers.loginPort(), servers.serverId()), CaptainClient.Stage.IN_THE_AIR);
        castle.enter(protocol(servers.loginPort(), servers.serverId()));
        final MallClient customer = mall.enter(protocol(servers.loginPort(), servers.serverId()));
        final ClanClient leader = growing.enter(protocol(servers.loginPort(), servers.serverId()));
        final CertificateClient adept = certifying.enter(protocol(servers.loginPort(), servers.serverId()));
        final ErrandClient dwarf = errands.enter(protocol(servers.loginPort(), servers.serverId()));
        final List<RegistrationClient> registrants =
                registering.enter(protocol(servers.loginPort(), servers.serverId()));
        final NoviceClient novice = beginning.enter(protocol(servers.loginPort(), servers.serverId()));
        final SupplyClient supplied = supplies.enter(protocol(servers.loginPort(), servers.serverId()));
        final GiftClient gifted = gifts.enter(protocol(servers.loginPort(), servers.serverId()));
        final BadgeClient fighter = enterFighter(loop);
        cursing.enter(protocol(servers.loginPort(), servers.serverId()));
        cursing.play(CASTLE_PLAY);
        askForTheBadges(loop, fighter);
        deleting.play(protocol(servers.loginPort(), servers.serverId()));
        // Whether they are stored before the kill is up to the seed; the fighter asks again after it.
        TimeUnit.MILLISECONDS.sleep(random.nextLong(LOSS_ALLOWANCE.toMillis()));
        await("an airship in the air", captain::isAtItsGoal);
        castle.assertNotBroken();
        cursing.assertNotBroken();
        for (TownClient client : List.of(fighter, customer, leader, adept, dwarf, supplied, gifted, captain)) {
            assertStillThere(client);
        }
        final long killedAtNanos = System.nanoTime();
        servers.killGame();
        deleting.letGo();
        awaitNoBackend(connection);
        deleting.assertHalfDone();
        final HeldCastle stored = castle.stored();
        final HeldHarvest harvest = castle.storedHarvest();
        assertOneToldIsStored(loop, castle.grower(), harvest, killedAtNanos);
        assertOneToldIsStored(loop, customer, mall.stored(), killedAtNanos);
        assertOneToldIsStored(loop, leader, growing.stored(), killedAtNanos);
        assertOneToldIsStored(loop, adept, certifying.stored(), killedAtNanos);
        assertOneToldIsStored(loop, dwarf, errands.stored(), killedAtNanos);
        assertOneToldIsStored(loop, novice, beginning.stored(), killedAtNanos);
        assertOneToldIsStored(loop, supplied, supplies.stored(), killedAtNanos);
        assertOneToldIsStored(loop, gifted, gifts.stored(), killedAtNanos);
        assertOneToldIsStored(loop, captain, airships.stored(), killedAtNanos);
        for (RegistrationClient registrant : registrants) {
            assertOneToldIsStored(loop, registrant, registering.stored(registrant.account()), killedAtNanos);
        }
        // Nobody tells the lord of the seeds that are sold.
        final long income = harvest.seeds() * ManorLaws.SEED_PRICE;
        assertOneToldIsStored(
                loop,
                castle.lord(),
                stored.toBuilder().treasury(stored.treasury() - income).build(),
                killedAtNanos);
        assertThat(stored.gates()).as("gates the lord has paid for").isNotEmpty();
        assertThat(stored.functions()).as("functions the lord has paid for").isNotEmpty();
        assertThat(stored.oaths()).as("Blood Oaths of the lord").isPositive();
        assertLawsAndNoErrors(connection, CASTLE_LORD);
    }

    private static void assertStillThere(TownClient client) throws Exception {
        if (client.stopped().isDone()) {
            client.stopped().get();
            throw new AssertionError(client.account() + " was thrown out");
        }
    }

    private void playSiege(Connection connection, Round round) throws Exception {
        final P267Protocol protocol = protocol(servers.loginPort(), servers.serverId());
        if (round == SIEGE_BEGINS) {
            siege.playTheBeginning(protocol, servers);
        } else if (round == SIEGE_CHANGES) {
            siege.playTheChange(protocol, servers);
        } else {
            siege.playTheEnd(protocol);
        }
        siege.assertNotBroken();
        if (round == SIEGE_ENDS) {
            servers.killGame();
            siege.letTheEndCommit();
        } else {
            killGame(connection);
        }
        assertLawsAndNoErrors(connection, round);
    }

    private void playFort(Connection connection, Round round) throws Exception {
        if (round == FORT_BEGINS) {
            fortress.playTheBeginning(protocol(servers.loginPort(), servers.serverId()), servers);
            killGame(connection);
        } else if (round == FORT_WON) {
            fortress.playTheVictory(protocol(servers.loginPort(), servers.serverId()), servers);
            servers.killGame();
            fortress.letTheVictoryCommit();
        } else {
            fortress.awaitTheHeldEnd();
            servers.killGame();
            fortress.letTheEndOfTheWarCommit();
        }
        assertLawsAndNoErrors(connection, round);
    }

    private void playWar(Connection connection, Round round) throws Exception {
        if (round == WAR_ENDS) {
            territories.playTheEnd();
            servers.killGame();
            territories.letTheEndCommit();
        } else if (round == WAR_BEGINS) {
            territories.playTheBeginning();
            servers.killGame();
            territories.storeOrLoseTheBeginning();
        } else {
            territories.playTheFighting(protocol(servers.loginPort(), servers.serverId()));
            killGame(connection);
        }
        assertLawsAndNoErrors(connection, round);
    }

    private BadgeClient enterFighter(EventLoop loop) throws Exception {
        final BadgeClient fighter = new BadgeClient(loop, random.split());
        fighter.enter(protocol(servers.loginPort(), servers.serverId()))
                .get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        return fighter;
    }

    private static void askForTheBadges(EventLoop loop, BadgeClient fighter) throws Exception {
        loop.submit(fighter::play).sync();
        await(
                "an answer about the badges",
                () -> loop.submit(fighter::isAnswered).get());
    }

    private void assertLawsAndNoErrors(Connection connection, Round round) throws Exception {
        assertItemLaws(connection);
        assertNoRowIsGone(round.name());
        assertNoErrors(round.name());
    }

    /**
     * A mail with an item is open at its commit when the server is killed. The next server starts at once and must have what
     * that commits: it would load the item for the sender, and the receiver has it too. A mail, because it changes no row of
     * a character: a start waits for those anyway, when it marks everybody as offline.
     */
    private void startDuringAnOpenCommit(Connection connection, EventLoop loop) throws Exception {
        final List<CrashBot> bots = enter(
                connection,
                loop,
                names.stream()
                        .filter(name -> !traders.contains(name)
                                && names.indexOf(name) >= SeededItems.PET_OWNERS
                                && !isCrafter(name))
                        .toList());
        final Duties duties = new Duties(Set.of());
        final Journal journal = new Journal(InstantSource.system(), holders(connection), duties::moved);
        this.journal = journal;
        journalRound = OPEN_COMMIT.name();
        loop.submit(() -> bots.forEach(bot -> {
                    bot.play(bots, journal, duties, OPEN_COMMIT);
                    bot.rest();
                }))
                .sync();
        awaitIdle(loop, bots);
        final CrashBot sender = withAnItem(bots);
        final CrashBot receiver =
                bots.stream().filter(bot -> bot != sender).findFirst().orElseThrow();

        LateCommits.holdMails(connection);
        sendMail(loop, sender, receiver, journal, () -> LateCommits.heldCommits(connection) == 1);
        final int mailed = loop.submit(sender::mailed).get();
        servers.killGame();
        assertThat(LateCommits.heldCommits(connection))
                .as("commits the database works on after the kill")
                .isEqualTo(1);
        loop.submit(() -> bots.forEach(CrashBot::stopPlaying)).sync();
        writeJournal(loop);

        // Nothing touches the rows before the server does: whoever waits for them would hide a start that does not.
        CommitStream.mark(connection, StreamMark.STARTING);
        final String next = "after-" + OPEN_COMMIT.name();
        launchGame(OPEN_COMMIT, next);
        final CrashBot senderBack = join(loop, sender.account());
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());
        assertThat(wholeItems(senderBack))
                .as("what %s has after it sent item %d", sender.account(), mailed)
                .doesNotContain(mailed);
        assertThat(evidence.resolve("game-" + next + ".log"))
                .content(StandardCharsets.ISO_8859_1)
                .contains("Waiting for 1 transactions of an earlier run to end");
        LateCommits.holdNoMails(connection);
        CommitStream.mark(connection, StreamMark.STARTED);
        assertBagsStored(connection, List.of(senderBack));

        final CrashBot receiverBack = join(loop, receiver.account());
        receive(loop, receiverBack, mailed, new Journal(InstantSource.system(), holders(connection)));
        // Their last saves write what the server has in memory.
        leave(senderBack);
        leave(receiverBack);
        awaitOutOfTheGame(connection, List.of(sender.account(), receiver.account()));
        assertThat(holders(connection).get(mailed))
                .as("who has item %d in the database", mailed)
                .isEqualTo(new Holder(Holder.Place.BAG, receiver.account()));
        killGame(connection);
        assertItemLaws(connection);
        assertNoErrors(OPEN_COMMIT.name());
        assertNoErrors(next);
    }

    /** The server that starts next has traders to put back. */
    private void leaveTraders(Connection connection, EventLoop loop) throws Exception {
        startGame(connection, TRADERS_LEAVE);
        final List<CrashBot> bots = enter(connection, loop, names);
        final Duties duties = new Duties(Set.of());
        final Journal journal = new Journal(InstantSource.system(), holders(connection), duties::moved);
        this.journal = journal;
        journalRound = TRADERS_LEAVE.name();
        loop.submit(() -> bots.forEach(bot -> bot.play(bots, journal, duties, TRADERS_LEAVE)))
                .sync();
        leaveAsTraders(connection, loop, bots);
        loop.submit(() -> bots.forEach(CrashBot::stopPlaying)).sync();
        bots.forEach(CrashBot::assertNotBroken);
        killGame(connection);
        writeJournal(loop);
        assertItemLaws(connection);
        assertNoErrors(TRADERS_LEAVE.name());
    }

    private void playAndKill(Connection connection, EventLoop loop, Round round) throws Exception {
        final Set<String> restored = traders;
        assertThat(restored.isEmpty()).as("no traders to put back").isNotEqualTo(round.tradersRestored());
        final List<CrashBot> bots = new ArrayList<>(enter(
                connection,
                loop,
                names.stream().filter(name -> !restored.contains(name)).toList()));
        final QuestClient quester = new QuestClient(loop, random.split());
        quester.enter(protocol(servers.loginPort(), servers.serverId()))
                .get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        loop.submit(quester::play).sync();
        givePremiumAgainAndAgain(loop, bots.getFirst());
        // None in the round with late commits: they would go on while its last saves are waited for.
        final SubclassClient changing = round.visitors() ? enterChanging(connection, loop) : null;
        final EnchantClient enchanting = round.visitors() ? enterEnchanting(connection, loop) : null;
        final SmithClient smith = round.smith() ? enterSmith(connection, loop) : null;
        final List<LearnClient> learners = new ArrayList<>();
        if (round.visitors()) {
            learners.add(enterLearner(connection, loop));
            learnTwice(connection, loop, learners.getFirst(), BETWEEN_LESSONS);
            shops.enter(protocol(servers.loginPort(), servers.serverId()));
            shops.play();
        }
        final DeathScenes deaths = round.visitors() ? enterDeaths(connection, loop) : null;
        final LootScenes hunts = round.visitors() ? enterHunts(connection, loop, round.groundSaved()) : null;
        if (round.petsDie()) {
            // Before the duties begin: what happens here must happen once more in play.
            leaveDeadPets(connection, loop, bots);
        }
        final Duties duties = new Duties(round.visitors() ? EnumSet.allOf(Duty.class) : Set.of());
        final Journal journal = new Journal(InstantSource.system(), holders(connection), duties::moved);
        this.journal = journal;
        journalRound = round.name();
        final Map<String, Long> freightBefore = storedFreight(connection);
        final long foodBefore = storedFood(connection);
        if (round.lateCommits()) {
            receiveBeforeTheSenderIsTold(connection, loop, bots, journal);
        }
        loop.submit(() -> bots.forEach(bot -> bot.play(bots, journal, duties, round)))
                .sync();
        if (round.lateCommits()) {
            comeBackWhileSavesFail(connection, loop, bots, journal, duties, round);
            LateCommits.start(connection);
            loop.submit(() -> duties.require(EnumSet.of(Duty.CRAFT_FOR_ONESELF, Duty.EXCHANGE_WITH_NPC)))
                    .sync();
            learners.addAll(comeBackDuringALateLesson(connection, loop));
        }
        if (round.visitors()) {
            standUpWithoutAStore(loop, bots);
        }
        if (round.refusedValue()) {
            tradeWhatTheDatabaseRefuses(connection, loop, bots, journal, duties, round);
        }
        final Set<String> awaited = new HashSet<>(restored);
        if (!restored.isEmpty()) {
            final Map<String, Map<Integer, Long>> asRestored = storedGoods(connection);
            loop.submit(() -> duties.setTradersFirst(true)).sync();
            if (round.lateCommits()) {
                comeBackDuringALateSale(connection, loop, bots, journal, duties, round);
                awaited.remove(keptTrader);
            } else {
                await("somebody buys from " + restored, () -> {
                    final Map<String, Map<Integer, Long>> now = storedGoods(connection);
                    return restored.stream()
                            .anyMatch(name -> !asRestored.get(name).equals(now.get(name)));
                });
            }
            if (restored.contains(names.get(CRAFTER))) {
                await(
                        "somebody orders in the restored workshop",
                        () -> loop.submit(() -> bots.stream()
                                        .anyMatch(bot -> bot.purchases().containsKey(SaleKind.IN_A_WORKSHOP)))
                                .get());
            }
            loop.submit(() -> duties.setTradersFirst(false)).sync();
        }
        TimeUnit.MILLISECONDS.sleep(PLAY.toMillis() / 3);
        if (playing(loop, bots).stream().anyMatch(bot -> isCrafter(bot.account()))) {
            // It leaves now, and may not be back in this round.
            await(
                    "the crafter has made something",
                    () -> !loop.submit(duties::left).get().contains(Duty.CRAFT_FOR_ONESELF));
        }
        leaveAsTraders(connection, loop, bots);
        for (String owner : awaited) {
            comeBack(loop, bots, owner, journal, duties, round);
        }
        TimeUnit.MILLISECONDS.sleep(PLAY.toMillis() / 3);
        final String returning = traders.stream()
                .filter(name -> !name.equals(keptTrader) && !isCrafter(name))
                .sorted()
                .findFirst()
                .orElseThrow();
        comeBack(loop, bots, returning, journal, duties, round);
        traders = traders.stream().filter(name -> !name.equals(returning)).collect(Collectors.toSet());
        if (round.comeBacks()) {
            leaveAndComeBackAfterMoves(connection, loop, bots, journal, duties, round);
            if (!round.goodsOnlySold()) {
                // Adena on the ground belongs to nobody, and those rounds look at what everybody is worth.
                leaveWhileInvited(connection, loop, bots, journal, duties, round);
            }
        }
        TimeUnit.MILLISECONDS.sleep(PLAY.toMillis() / 3 + random.nextLong(SAVE_WINDOW.toMillis()));
        try {
            await(
                    "what has to happen in " + round.name(),
                    () -> {
                        bots.forEach(CrashBot::assertNotBroken);
                        return loop.submit(duties::left).get();
                    },
                    List::isEmpty);
            await("rewards of a quest with a full bag", () -> {
                if (quester.stopped().isDone()) {
                    quester.stopped().get();
                    throw new AssertionError(QuestClient.NAME + " was thrown out");
                }
                return loop.submit(quester::rewards).get() >= FEWEST_REWARDS;
            });
            await(
                    "changed classes of " + SubclassClient.NAME,
                    () -> changing == null || deeds(loop, changing, changing::told) >= FEWEST_CLASS_CHANGES);
            await(
                    "enchants and hennas of " + EnchantClient.NAME,
                    () -> enchanting == null || deeds(loop, enchanting, enchanting::told) >= FEWEST_ENCHANTS);
            if (enchanting != null) {
                await(
                        "enchants of " + EnchantClient.NAME,
                        () -> loop.submit(enchanting::enchants).get() > 0);
            }
            await(
                    "augmentations and enchants of " + SmithClient.NAME,
                    () -> smith == null || deeds(loop, smith, smith::told) >= FEWEST_SMITH_DEEDS);
            await("lessons of " + LearnClient.NAME, () -> {
                if (learners.isEmpty()) {
                    return true;
                }
                if (!isRefusedWhatItHas(loop, learners.getLast())) {
                    return false;
                }
                final List<Lesson> lessons = lessons(loop, learners);
                final long ofClan = lessons.stream().filter(Lesson::ofClan).count();
                return ofClan >= FEWEST_CLAN_LESSONS && lessons.size() - ofClan >= FEWEST_CLASS_LESSONS;
            });
            if (deaths != null) {
                await("deaths", () -> {
                    deaths.assertNotBroken();
                    return deaths.turns() >= FEWEST_DEATHS;
                });
                await("hunts", () -> {
                    hunts.assertNotBroken();
                    return hunts.turns() >= FEWEST_HUNTS && hunts.swept() > 0;
                });
            }
        } catch (AssertionError e) {
            assertItemLawsBefore(connection, e);
            throw e;
        }
        assertThat(playing(loop, bots))
                .as("a bot the server threw out")
                .noneMatch(bot -> bot.stopped().isDone());
        if (round.lateCommits()) {
            await("what has to commit late", () -> LateCommits.neverLate(connection), List::isEmpty);
            // A start would delete what a late commit brought back, and nobody would miss what it took from a bag.
            LateCommits.stop(connection);
            loop.submit(() -> {
                        bots.forEach(CrashBot::stopPlaying);
                        learners.getLast().stopLearning();
                    })
                    .sync();
            TimeUnit.MILLISECONDS.sleep(LATE_SAVES.toMillis());
            // Before the bags, where an extra row looks like an item the client has lost.
            assertItemLaws(connection);
            assertBagsStored(connection, playing(loop, bots));
            assertThat(loop.submit(() ->
                                    bots.stream().filter(CrashBot::waitsForMail).count())
                            .get())
                    .as("mails still without an answer")
                    .isZero();
        }

        bots.forEach(CrashBot::assertNotBroken);
        if (round.visitors()) {
            shops.assertNotBroken();
            deaths.assertNotBroken();
            hunts.assertNotBroken();
            deaths.stop();
            hunts.stop();
        }
        final Instant killedAt = Instant.now();
        final long killedAtNanos = System.nanoTime();
        killGame(connection);
        if (deaths != null) {
            deaths.awaitEnd();
            hunts.awaitEnd();
            wholeDeaths += deaths.turns();
        }
        final Map<Integer, Holder> stored = holders(connection);
        // On the event loop, which may still hand the bots what the server sent before its end.
        final List<String> contradictions = loop.submit(() -> {
                    bots.forEach(CrashBot::stopPlaying);
                    final Duration within = round.lateCommits() ? LATE_SAVES : SAVE_WINDOW.multipliedBy(2);
                    hiddenDeposits.add(journal.deposits(within), within);
                    return journal.contradictions(stored, killedAt, LOSS_ALLOWANCE);
                })
                .get();
        final Map<String, Long> moves = loop.submit(journal::moves).get();
        final Map<String, Long> freightTold = loop.submit(() -> bots.stream()
                        .collect(Collectors.groupingBy(
                                bot -> receiverOf(bot.account()), Collectors.summingLong(CrashBot::freightTold))))
                .get();
        assertFreightStored(connection, freightBefore, freightTold);
        final long eaten = loop.submit(
                        () -> bots.stream().mapToLong(CrashBot::eaten).sum())
                .get();
        // The kill may give back what was eaten last. The law for each commit lets a few pieces go, this lets none.
        assertThat(storedFood(connection))
                .as("the food of the pets, of which they ate %d", eaten)
                .isBetween(foodBefore - eaten, foodBefore);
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
        log.info("Round {}: {}, sold in stores {}, traders {}", round.name(), moves, sold, traders);
        writeJournal(loop);
        assertItemLaws(connection);
        assertLessonsStored(connection, lessons(loop, learners), killedAtNanos);
        if (deaths != null) {
            deaths.assertNoHangingWait(LOSS_ALLOWANCE);
            hunts.assertNoHangingWait(LOSS_ALLOWANCE);
            hunts.assertNothingDoubled(connection);
        }
        shops.assertLastPiecesStored();
        if (round.visitors()) {
            shops.assertDealsStored(killedAtNanos, LOSS_ALLOWANCE);
        }
        if (changing != null) {
            assertClassesStored(
                    connection,
                    loop.submit(changing::told).get(),
                    loop.submit(changing::asked).get(),
                    killedAtNanos);
        }
        if (enchanting != null) {
            log.info(
                    "{} made {} enchants",
                    EnchantClient.NAME,
                    loop.submit(enchanting::enchants).get());
            assertOneToldIsStored(
                    EnchantClient.NAME,
                    storedWorkbench(connection),
                    loop.submit(enchanting::told).get(),
                    loop.submit(enchanting::asked).get(),
                    killedAtNanos);
        }
        if (smith != null) {
            assertOneToldIsStored(
                    SmithClient.NAME,
                    storedSmithBench(connection),
                    loop.submit(smith::told).get(),
                    loop.submit(smith::asked).get(),
                    killedAtNanos);
        }
        assertThat(contradictions).as("moves that are not explained").isEmpty();
        assertNoRowIsGone(round.name());
        if (round.lateCommits()) {
            assertOnlyLostCommits(round.name());
        } else if (round.refusedValue()) {
            assertOnlyRefusedValues(round.name());
        } else {
            assertNoErrors(round.name());
        }
    }

    /**
     * The server keeps its memory over a crash of the database, so what it believes to be stored has to be there. Whether it is shows only
     * once everybody rests: until then a move is told before its save.
     */
    private void playWhileTheDatabaseCrashes(Connection connection, EventLoop loop) throws Exception {
        final List<CrashBot> bots = enter(connection, loop, names);
        final Journal journal = new Journal(InstantSource.system(), holders(connection), (_, _) -> {});
        this.journal = journal;
        journalRound = DATABASE_CRASHES.name();
        final Duties none = new Duties(Set.of());
        crashes.keepCommitsInMemory();
        int crash = 0;
        while (crash < DATABASE_CRASHES_OF_THE_ROUND || (crash < MOST_DATABASE_CRASHES && noticedCrashes() == 0)) {
            crash++;
            loop.submit(() -> bots.forEach(bot -> bot.play(bots, journal, none, DATABASE_CRASHES)))
                    .sync();
            TimeUnit.MILLISECONDS.sleep(PLAY.toMillis() / 6 + random.nextLong(SAVE_WINDOW.toMillis()));
            if (crash == DATABASE_CRASHES_OF_THE_ROUND) {
                saveWhatNobodyTouchesAgain(connection, loop, bots);
            }
            crashes.crash();
            // Only a save that loses its connection tells the server of a crash. With none under way its pool
            // replaces the connections without a word, and for the server nothing was away.
            await(
                    "the server knows that the database is back",
                    () -> linesOfTheGame(line -> line.contains(DATABASE_IS_BACK)) >= noticedCrashes());
            TimeUnit.MILLISECONDS.sleep(PLAY.toMillis() / 6);
            loop.submit(() -> bots.forEach(CrashBot::stopPlaying)).sync();
            TimeUnit.MILLISECONDS.sleep(LATE_SAVES.toMillis());

            bots.forEach(CrashBot::assertNotBroken);
            assertThat(playing(loop, bots)).as("who is still in the game").hasSameSizeAs(bots);
            assertItemLaws(connection);
            assertBagsStored(connection, bots);
            log.info(
                    "Crash {} of the database, the server has noticed {} so far: {}",
                    crash,
                    noticedCrashes(),
                    loop.submit(journal::moves).get());
        }
        final Instant killedAt = Instant.now();
        killGame(connection);
        final Map<Integer, Holder> stored = holders(connection);
        final List<String> contradictions = loop.submit(() -> {
                    hiddenDeposits.add(journal.deposits(LATE_SAVES), LATE_SAVES);
                    return journal.contradictions(stored, killedAt, LOSS_ALLOWANCE);
                })
                .get();
        writeJournal(loop);
        assertItemLaws(connection);
        assertThat(contradictions).as("moves that are not explained").isEmpty();
        assertNoRowIsGone(DATABASE_CRASHES.name());
        assertThat(noticedCrashes())
                .withFailMessage(
                        "The server has noticed none of %d crashes of the database, so the round has proven nothing"
                                + " about a database that is away",
                        crash)
                .isPositive();
    }

    /**
     * A lost save shows by itself once its rows are saved again, as their version is not the one the server knows. Here nothing saves them
     * again.
     */
    private static void saveWhatNobodyTouchesAgain(Connection connection, EventLoop loop, List<CrashBot> bots)
            throws Exception {
        // The server lets nobody destroy who keeps a store or trades, and a bot that only stops stays in the
        // middle of that.
        loop.submit(() -> bots.forEach(CrashBot::rest)).sync();
        awaitIdle(loop, bots);
        loop.submit(() -> bots.forEach(bot -> {
                    bot.stopPlaying();
                    // Or it would rest through a crash that follows.
                    bot.wakeUp();
                }))
                .sync();
        TimeUnit.MILLISECONDS.sleep(LATE_SAVES.toMillis());
        final Map<String, Long> before = storedPetFood(connection, bots);
        final Map<String, Long> after = before.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, food -> Math.max(food.getValue() - 1, 0)));
        loop.submit(() -> bots.forEach(CrashBot::destroyOnePetFood)).sync();
        await(
                "the food that everybody destroyed is stored as gone",
                () -> storedPetFood(connection, bots),
                stored -> stored.equals(after) && stored.equals(shownPetFood(loop, bots)));
        log.info("Everybody with pet food has destroyed a piece of it: {} before, {} stored now", before, after);
    }

    private static Map<String, Long> shownPetFood(EventLoop loop, List<CrashBot> bots) {
        return loop.submit(() -> bots.stream().collect(Collectors.toMap(CrashBot::account, CrashBot::petFood)))
                .syncUninterruptibly()
                .getNow();
    }

    private static Map<String, Long> storedPetFood(Connection connection, List<CrashBot> bots) throws SQLException {
        final Map<String, Map<Integer, Long>> stored = storedCounts(connection, "INVENTORY");
        return bots.stream()
                .collect(Collectors.toMap(
                        CrashBot::account, bot -> stored.get(bot.account()).getOrDefault(SeededItems.PET_FOOD, 0L)));
    }

    private long noticedCrashes() throws IOException {
        return linesOfTheGame(DATABASE_AWAY.asMatchPredicate());
    }

    private long linesOfTheGame(Predicate<String> said) throws IOException {
        try (Stream<String> lines = Files.lines(
                evidence.resolve("game-" + DATABASE_CRASHES.name() + ".log"), StandardCharsets.ISO_8859_1)) {
            return lines.filter(said).count();
        }
    }

    /** What the server does wrong may be why something does not happen, and the laws name it. */
    private void assertItemLawsBefore(Connection connection, AssertionError missing) throws Exception {
        try {
            assertItemLaws(connection);
        } catch (Exception | AssertionError broken) {
            broken.addSuppressed(missing);
            throw broken;
        }
    }

    private LootScenes enterHunts(Connection connection, EventLoop loop, boolean isGroundSaved) throws Exception {
        final LootScenes hunts = new LootScenes(
                loop,
                database.createConnection(""),
                random.split(),
                () -> protocol(servers.loginPort(), servers.serverId()),
                isGroundSaved);
        try {
            hunts.enter();
        } catch (AssertionError e) {
            assertItemLawsBefore(connection, e);
            throw e;
        }
        hunts.play();
        return hunts;
    }

    private DeathScenes enterDeaths(Connection connection, EventLoop loop) throws Exception {
        final DeathScenes deaths = new DeathScenes(
                loop,
                database.createConnection(""),
                random.split(),
                () -> protocol(servers.loginPort(), servers.serverId()));
        try {
            deaths.enter();
            deaths.dieDuringASave();
        } catch (AssertionError e) {
            assertItemLawsBefore(connection, e);
            throw e;
        }
        deaths.play();
        return deaths;
    }

    private EnchantClient enterEnchanting(Connection connection, EventLoop loop) throws Exception {
        final Workbench stored = storedWorkbench(connection);
        final EnchantClient enchanting = new EnchantClient(loop, random.split());
        enchanting
                .enter(protocol(servers.loginPort(), servers.serverId()))
                .get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        log.info("{} has {}", EnchantClient.NAME, stored);
        loop.submit(() -> enchanting.play(stored)).sync();
        return enchanting;
    }

    private static Workbench storedWorkbench(Connection connection) throws SQLException {
        final Map<Integer, Long> pieces = new HashMap<>();
        final List<Integer> levels = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT item_template_id, count, enchant_level FROM game.items
                    JOIN game.characters owner ON owner_id = owner.id
                    WHERE owner.name = '%s'\
                    """.formatted(EnchantClient.NAME))) {
            while (row.next()) {
                if (row.getInt(1) == EnchantLaws.NECKLACE) {
                    levels.add(row.getInt(3));
                } else {
                    pieces.merge(row.getInt(1), row.getLong(2), Long::sum);
                }
            }
        }
        return Workbench.builder()
                .scrolls(pieces.getOrDefault(EnchantLaws.SCROLL, 0L))
                .blessedScrolls(pieces.getOrDefault(EnchantLaws.BLESSED_SCROLL, 0L))
                .levels(levels)
                .crystals(pieces.getOrDefault(EnchantLaws.CRYSTAL, 0L))
                .hennas((int) count(connection, """
                    SELECT count(*) FROM game.character_hennas JOIN game.characters ON character_id = id
                    WHERE name = '%s'\
                    """.formatted(EnchantClient.NAME)))
                .dyes(pieces.getOrDefault(HennaLaws.DYE, 0L))
                .adena(pieces.getOrDefault(SeededItems.ADENA, 0L))
                .build();
    }

    /** The laws see a deed that is lost as a whole no more than one that never was. */
    private static <T> void assertOneToldIsStored(EventLoop loop, DialogClient<T> client, T stored, long killedAtNanos)
            throws Exception {
        assertOneToldIsStored(
                client.account(),
                stored,
                loop.submit(client::told).get(),
                loop.submit(client::asked).get(),
                killedAtNanos);
    }

    private static <T> void assertOneToldIsStored(
            String name, T stored, List<Told<T>> told, List<T> asked, long killedAtNanos) {
        log.info(
                "{} did {} deeds and has {}",
                name,
                told.size() - 1,
                told.getLast().has());
        final List<T> possible = new ArrayList<>(asked);
        int newestThatIsSafe = 0;
        for (int i = 0; i < told.size(); i++) {
            if (killedAtNanos - told.get(i).at() > LOSS_ALLOWANCE.toNanos()) {
                newestThatIsSafe = i;
            }
        }
        told.subList(newestThatIsSafe, told.size()).forEach(state -> possible.add(state.has()));
        assertThat(stored)
                .as("one of the states told since %s before the kill, or one asked for last", LOSS_ALLOWANCE)
                .isIn(possible);
    }

    private SmithClient enterSmith(Connection connection, EventLoop loop) throws Exception {
        final SmithBench stored = storedSmithBench(connection);
        final SmithClient smith = new SmithClient(loop, random.split());
        smith.enter(protocol(servers.loginPort(), servers.serverId())).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        log.info("{} has {}", SmithClient.NAME, stored);
        loop.submit(() -> smith.play(stored)).sync();
        return smith;
    }

    private static SmithBench storedSmithBench(Connection connection) throws SQLException {
        final Map<Integer, Long> pieces = new HashMap<>();
        int augmented = 0;
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT item_template_id, count, augmentation_id IS NOT NULL FROM game.items item
                    JOIN game.characters owner ON owner_id = owner.id
                    LEFT JOIN game.item_augmentations ON item_id = item.id
                    WHERE owner.name = '%s'\
                    """.formatted(SmithClient.NAME))) {
            while (row.next()) {
                pieces.merge(row.getInt(1), row.getLong(2), Long::sum);
                if (row.getBoolean(3)) {
                    augmented++;
                }
            }
        }
        return SmithBench.builder()
                .augmented(augmented)
                .lifeStones(pieces.getOrDefault(SmithLaws.LIFE_STONE, 0L))
                .gemstones(pieces.getOrDefault(SmithLaws.GEMSTONE, 0L))
                .skillLevel((int) count(connection, """
                    SELECT skill_level FROM game.character_skills JOIN game.characters ON character_id = id
                    WHERE name = '%s' AND skill_id = %d\
                    """.formatted(SmithClient.NAME, SmithLaws.SKILL)))
                .books(pieces.getOrDefault(SmithLaws.BOOK, 0L))
                .untrainBooks(pieces.getOrDefault(SmithLaws.UNTRAIN_BOOK, 0L))
                .sp(count(connection, "SELECT sp FROM game.characters WHERE name = '%s'".formatted(SmithClient.NAME)))
                .adena(pieces.getOrDefault(SeededItems.ADENA, 0L))
                .build();
    }

    private SubclassClient enterChanging(Connection connection, EventLoop loop) throws Exception {
        final PlayedClasses classes = storedClasses(connection);
        final SubclassClient changing = new SubclassClient(loop, random.split());
        changing.enter(protocol(servers.loginPort(), servers.serverId()))
                .get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        log.info("{} has {}", SubclassClient.NAME, classes);
        loop.submit(() -> changing.play(classes)).sync();
        return changing;
    }

    /** @param told the states of the client, the first of them the one it came with */
    private static long deeds(EventLoop loop, TownClient client, Callable<? extends List<?>> told) throws Exception {
        if (client.stopped().isDone()) {
            client.stopped().get();
            throw new AssertionError(client.account() + " was thrown out");
        }
        return loop.submit(told).get().size() - 1;
    }

    private static PlayedClasses storedClasses(Connection connection) throws SQLException {
        final Map<Integer, Integer> subclasses = new HashMap<>();
        int baseClassId = 0;
        int playing = 0;
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT base_class_id, class_index, subclass.class_id, subclass.class_id = characters.class_id
                    FROM game.characters JOIN game.character_subclasses subclass ON character_id = id
                    WHERE name = '%s'\
                    """.formatted(SubclassClient.NAME))) {
            while (row.next()) {
                baseClassId = row.getInt(1);
                subclasses.put(row.getInt(2), row.getInt(3));
                if (row.getBoolean(4)) {
                    playing = row.getInt(2);
                }
            }
        }
        return new PlayedClasses(baseClassId, subclasses, playing);
    }

    private static void assertClassesStored(
            Connection connection, List<SubclassClient.Told> told, Optional<PlayedClasses> asked, long killedAtNanos)
            throws SQLException {
        log.info(
                "{} did {}",
                SubclassClient.NAME,
                told.stream()
                        .filter(state -> state.deed() != null)
                        .collect(Collectors.groupingBy(SubclassClient.Told::deed, Collectors.counting())));
        assertOneToldIsStored(
                SubclassClient.NAME,
                storedClasses(connection),
                told.stream()
                        .map(state -> new Told<>(state.classes(), state.at()))
                        .toList(),
                asked.stream().toList(),
                killedAtNanos);
    }

    /** What is stored is what the client is told it has: nothing that was paid for is gone after the restart. */
    private LearnClient enterLearner(Connection connection, EventLoop loop) throws Exception {
        final LearnClient learner = new LearnClient(loop, random.split(), classPrices);
        learner.enter(protocol(servers.loginPort(), servers.serverId()))
                .get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        // Read anew each time: a skill that comes with the level is told at once and saved later.
        await(
                "all stored skills are told",
                () -> {
                    final Map<Integer, Integer> skills = storedSkills(connection, SKILLS);
                    final Map<Integer, Integer> clanSkills = storedSkills(connection, CLAN_SKILLS);
                    final Map<Integer, Integer> told =
                            loop.submit(learner::skills).get();
                    final Map<Integer, Integer> toldOfClan =
                            loop.submit(learner::clanSkills).get();
                    skills.entrySet().removeAll(told.entrySet());
                    clanSkills.entrySet().removeAll(toldOfClan.entrySet());
                    return skills.isEmpty() && clanSkills.isEmpty()
                            ? ""
                            : "missing %s of %s, of the clan %s of %s".formatted(skills, told, clanSkills, toldOfClan);
                },
                String::isEmpty);
        log.info(
                "{} has {} skills and its clan {}",
                LearnClient.NAME,
                storedSkills(connection, SKILLS).size(),
                storedSkills(connection, CLAN_SKILLS).size());
        return learner;
    }

    /**
     * The commit of a lesson for a book lasts so long that two more saves fail, and a lesson for the clan joins them: the
     * player and the clan have to be tried again together. It leaves meanwhile and is back at once: the load has to wait
     * for the last save, or a lesson is gone.
     *
     * @return the one who has left and the one who learns on
     */
    private List<LearnClient> comeBackDuringALateLesson(Connection connection, EventLoop loop) throws Exception {
        final LearnClient leaving = enterLearner(connection, loop);
        LateCommits.delayBookOf(connection, LearnClient.NAME);
        loop.submit(leaving::holdBackForTheClan).sync();
        learnTwice(connection, loop, leaving, BETWEEN_HURRIED_LESSONS);
        final long late = awaitLate("a late lesson for a book", () -> LateCommits.isBookLate(connection));
        // Asked for only now: in the commit of the book it would have nothing to be saved with.
        loop.submit(leaving::learnForTheClan).sync();
        await(
                "a lesson for the clan while the one for a book is late",
                () -> loop.submit(leaving::hasLearnedForTheClan).get());
        assertThat(Duration.ofNanos(System.nanoTime() - late))
                .as("from the late lesson to the one for the clan, which has to be saved in vain once at least")
                .isLessThan(LateCommits.PATIENCE.multipliedBy(2));
        leave(leaving);
        final long leftAt = System.nanoTime();
        final LearnClient back = enterLearner(connection, loop);
        assertThat(Duration.ofNanos(System.nanoTime() - leftAt))
                .as("the login of %s", LearnClient.NAME)
                .isLessThan(LOGIN_LIMIT);
        final Map<Integer, Integer> skills = loop.submit(back::skills).get();
        final Map<Integer, Integer> clanSkills = loop.submit(back::clanSkills).get();
        assertThat(lessons(loop, List.of(leaving)))
                .as("lessons told before it left, now %s and of the clan %s", skills, clanSkills)
                .allMatch(lesson -> (lesson.ofClan() ? clanSkills : skills)
                                .getOrDefault(lesson.skill().skillId(), 0)
                        >= lesson.skill().level());
        LateCommits.startLessons(connection);
        learnTwice(connection, loop, back, BETWEEN_HURRIED_LESSONS);
        return List.of(leaving, back);
    }

    private static List<Lesson> lessons(EventLoop loop, List<LearnClient> learners) throws Exception {
        return loop.submit(() -> learners.stream()
                        .flatMap(client -> client.lessons().stream())
                        .toList())
                .get();
    }

    /** Asks for a skill of each kind it has paid for, as far as there is one. */
    private void learnTwice(Connection connection, EventLoop loop, LearnClient learner, Duration longestPause)
            throws Exception {
        final List<PaidSkill> paid = new ArrayList<>();
        levels(storedSkills(connection, SKILLS)).stream()
                .filter(skill -> classPrices.points(List.of(skill)) > 0)
                .findFirst()
                .ifPresent(skill -> paid.add(new PaidSkill(skill, false)));
        levels(storedSkills(connection, CLAN_SKILLS)).stream()
                .findFirst()
                .ifPresent(skill -> paid.add(new PaidSkill(skill, true)));
        log.info("{} asks once more for {}", LearnClient.NAME, paid);
        loop.submit(() -> learner.play(paid, longestPause)).sync();
    }

    private static boolean isRefusedWhatItHas(EventLoop loop, LearnClient learner) throws Exception {
        if (learner.stopped().isDone()) {
            learner.stopped().get();
            throw new AssertionError(LearnClient.NAME + " was thrown out");
        }
        return loop.submit(learner::isRefusedWhatItHas).get();
    }

    private static int reinforcedOrders(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("SELECT count(*) FROM game.clan_subpledges WHERE reinforced")) {
            row.next();
            return row.getInt(1);
        }
    }

    private static List<SkillLevel> levels(Map<Integer, Integer> skills) {
        return skills.entrySet().stream()
                .map(skill -> new SkillLevel(skill.getKey(), skill.getValue()))
                .toList();
    }

    private static Map<Integer, Integer> storedSkills(Connection connection, String query) throws SQLException {
        final Map<Integer, Integer> levels = new HashMap<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(query.formatted(LearnClient.NAME))) {
            while (row.next()) {
                levels.put(row.getInt(1), row.getInt(2));
            }
        }
        return levels;
    }

    /** The laws see a skill and its price that are lost together no more than one that never was. */
    private void assertLessonsStored(Connection connection, List<Lesson> lessons, long killedAtNanos)
            throws SQLException {
        final long ofClan = lessons.stream().filter(Lesson::ofClan).count();
        log.info("{} learned {} skills and {} for its clan", LearnClient.NAME, lessons.size() - ofClan, ofClan);
        final Map<Integer, Integer> skills = storedSkills(connection, SKILLS);
        final Map<Integer, Integer> clanSkills = storedSkills(connection, CLAN_SKILLS);
        assertThat(lessons)
                .filteredOn(lesson -> killedAtNanos - lesson.toldAt() > LOSS_ALLOWANCE.toNanos())
                .as("lessons told longer than %s before the kill", LOSS_ALLOWANCE)
                .allMatch(lesson -> (lesson.ofClan() ? clanSkills : skills)
                                .getOrDefault(lesson.skill().skillId(), 0)
                        >= lesson.skill().level());
    }

    /** Some bots open a store and log out with it, and their characters go on selling. */
    private void leaveAsTraders(Connection connection, EventLoop loop, List<CrashBot> bots) throws Exception {
        // The owners of the pets stay, or nobody might use one.
        final List<CrashBot> leaving = new ArrayList<>(playing(loop, bots).stream()
                .filter(bot -> names.indexOf(bot.account()) >= SeededItems.PET_OWNERS)
                .toList());
        // The crafter always goes when it is there: the next start has to put its workshop back.
        final Optional<CrashBot> crafter =
                leaving.stream().filter(bot -> isCrafter(bot.account())).findFirst();
        crafter.ifPresent(leaving::remove);
        while (leaving.size() > TRADERS - (crafter.isPresent() ? 1 : 0)) {
            leaving.remove(random.nextInt(leaving.size()));
        }
        crafter.ifPresent(leaving::add);
        traders = leaving.stream().map(CrashBot::account).collect(Collectors.toSet());
        // It is there for the next round, while the others may sell out and leave.
        keptTrader = loop.submit(() -> leaving.stream()
                        .filter(bot -> !isCrafter(bot.account()))
                        .max(Comparator.comparingLong(CrashBot::goodsInStock)))
                .get()
                .orElseThrow()
                .account();
        loop.submit(() -> leaving.forEach(bot -> bot.leaveAsTrader(bot.account().equals(keptTrader))))
                .sync();
        await(
                traders + " log out with their stores",
                () -> leaving.stream().allMatch(bot -> bot.stopped().isDone()));
        TimeUnit.MILLISECONDS.sleep(SAVE_WINDOW.multipliedBy(2).toMillis());
        // The server logs a character out for good when its store did not open, or has sold out already.
        await(traders + " go on selling, or have sold in their stores", () -> {
            final Set<String> selling = offlineTraders(connection);
            final Map<String, Map<Integer, Long>> stored = storedGoods(connection);
            return selling.contains(keptTrader)
                    && leaving.stream()
                            .allMatch(bot -> selling.contains(bot.account())
                                    || !stored.get(bot.account()).equals(goods(bot.bagWithStore())));
        });
    }

    private static Map<Integer, Long> goods(Map<Integer, HeldItem> bag) {
        final Map<Integer, Long> goods = new HashMap<>(counts(bag));
        goods.remove(SeededItems.ADENA);
        return goods;
    }

    private static Set<String> offlineTraders(Connection connection) throws SQLException {
        final Set<String> names = new HashSet<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT c.name FROM game.character_offline_trades t JOIN game.characters c ON c.id = t.character_id
                    """)) {
            while (row.next()) {
                names.add(row.getString(1));
            }
        }
        return names;
    }

    /** The owner of a trader takes the character back, whatever the server is doing with it at the moment. */
    private CrashBot comeBack(
            EventLoop loop, List<CrashBot> bots, String owner, Journal journal, Duties duties, Round round)
            throws Exception {
        final long startedAt = System.nanoTime();
        final CrashBot bot = joinAgainAndAgain(loop, owner);
        final Duration login = Duration.ofNanos(System.nanoTime() - startedAt);
        log.info("{} is back after {}", owner, login);
        if (round.lateCommits()) {
            assertThat(login).as("the login of %s", owner).isLessThan(LOGIN_LIMIT);
        }
        playAgain(loop, bots, bot, journal, duties, round);
        return bot;
    }

    /** The server waits ten seconds for the last save of a character and then ends the connection: a player comes again. */
    private CrashBot joinAgainAndAgain(EventLoop loop, String name) throws Exception {
        cameBackAt = 0;
        while (true) {
            final CrashBot bot = newBot(loop, name);
            final CompletableFuture<?> entry = bot.enter(protocol(servers.loginPort(), servers.serverId()));
            CompletableFuture.anyOf(entry, bot.stopped().handle((_, _) -> null))
                    .get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            if (cameBackAt == 0) {
                cameBackAt = bot.gameEnteredAt();
            }
            if (entry.isDone()) {
                return bot;
            }
            log.info("{} was not let in and comes again", name);
        }
    }

    private static void playAgain(
            EventLoop loop, List<CrashBot> bots, CrashBot bot, Journal journal, Duties duties, Round round)
            throws Exception {
        bots.add(bot);
        final List<CrashBot> present = playing(loop, bots);
        loop.submit(() -> {
                    present.forEach(other -> other.meet(present));
                    bot.play(present, journal, duties, round);
                })
                .sync();
    }

    /**
     * The save of an exchange fails three times in a row, before other commits are late and with all bots at rest. What has
     * to happen in time is checked, so a run in which it did not is red. One of the two leaves and is back at once. The group of the failing save grows by two bots, and
     * while it fails the second time each of them exchanges with somebody else: all of that has to commit together.
     */
    private void comeBackWhileSavesFail(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        final List<CrashBot> all = playing(loop, bots);
        loop.submit(() -> all.forEach(CrashBot::rest)).sync();
        awaitIdle(loop, all);
        // A save locks its characters in the order of their keys. The late one holds the first key here, so another
        // save
        // of the group stops there and leaves the members free: what is saved apart from the group goes through and is
        // seen.
        final CrashBot partner = byLockKey(connection, all).getFirst();
        final CrashBot leaving = all.stream()
                .filter(bot -> bot != partner
                        && names.indexOf(bot.account()) >= SeededItems.PET_OWNERS
                        && !wholeItems(bot).isEmpty())
                .findFirst()
                .orElseThrow();
        final List<CrashBot> others =
                all.stream().filter(bot -> bot != partner && bot != leaving).toList();
        // Of what they have now, for the late save holds the rows of what it hands over: who passes that on waits for
        // it.
        final Map<CrashBot, Deque<Integer>> ownItems = new HashMap<>();
        all.forEach(bot -> ownItems.put(bot, new ArrayDeque<>(wholeItems(bot))));
        final CrashBot firstMember = others.get(0);
        final CrashBot secondMember = others.get(1);

        final UUID characterId = characterId(connection, leaving.account());
        final long failedBefore = failedSaves(round.name(), characterId);
        awaitInTheGame(connection, List.of(leaving.account()));
        final long offlineBefore = savesOutOfTheGame(connection, characterId);
        LateCommits.delayExchangeOf(connection, leaving.account());
        requestTrade(loop, leaving, partner, ownItems);
        final long notYetLate =
                awaitLate("a late exchange of " + leaving.account(), () -> LateCommits.isExchangeLate(connection));
        awaitExchange(loop, leaving, partner);
        loop.submit(leaving::leaveNow).sync();
        exchange(loop, partner, firstMember, ownItems);
        exchange(loop, firstMember, secondMember, ownItems);
        assertThat(LateCommits.isSaveWaiting(connection))
                .as("the save was tried again before its group had grown")
                .isFalse();
        await("the save of the group is tried again", () -> LateCommits.isSaveWaiting(connection));
        final long waitingSince = System.nanoTime();
        requestTrade(loop, firstMember, others.get(2), ownItems);
        requestTrade(loop, secondMember, others.get(3), ownItems);
        for (CrashBot member : List.of(firstMember, secondMember, others.get(2), others.get(3))) {
            await(
                    member.account() + " has exchanged",
                    () -> loop.submit(member::missingExchange).get(),
                    String::isEmpty);
        }
        assertThat(Duration.ofNanos(System.nanoTime() - waitingSince))
                .as("two exchanges while the save of their group is tried")
                .isLessThan(LateCommits.PATIENCE);

        await(leaving.account() + " has left", () -> leaving.stopped().isDone());
        final CrashBot back = comeBack(loop, bots, leaving.account(), journal, duties, round);
        assertThat(Duration.ofNanos(cameBackAt - notYetLate))
                .as("from the late exchange to the login of %s, which has to come before it commits", back.account())
                .isBetween(Duration.ZERO, LateCommits.EXCHANGE_COMMIT);
        assertItemLaws(connection);
        assertThat(failedSaves(round.name(), characterId) - failedBefore)
                .as("saves of %s that failed before it was back", back.account())
                .isGreaterThanOrEqualTo(3);
        assertThat(savesOutOfTheGame(connection, characterId))
                .as("saves that say %s is not in the game", back.account())
                .isGreaterThan(offlineBefore);
        loop.submit(() -> all.forEach(CrashBot::wakeUp)).sync();
    }

    /** Each offers an item of its own that it has not offered yet, as long as it has one. */
    private static void requestTrade(
            EventLoop loop, CrashBot asking, CrashBot asked, Map<CrashBot, Deque<Integer>> ownItems) throws Exception {
        for (CrashBot bot : List.of(asking, asked)) {
            final Integer item = ownItems.get(bot).poll();
            loop.submit(() -> bot.offerOnly(item == null ? 0 : item)).sync();
        }
        requestTrade(loop, asking, asked);
    }

    private static void exchange(
            EventLoop loop, CrashBot asking, CrashBot asked, Map<CrashBot, Deque<Integer>> ownItems) throws Exception {
        requestTrade(loop, asking, asked, ownItems);
        awaitExchange(loop, asking, asked);
    }

    private static void requestTrade(EventLoop loop, CrashBot asking, CrashBot asked) throws Exception {
        loop.submit(() -> {
                    asking.awaitExchange();
                    asked.awaitExchange();
                    asking.requestTradeWith(asked);
                })
                .sync();
    }

    /** Bots at rest go through with every trade; one that has not begun after a while is asked for again. */
    private static void exchange(EventLoop loop, CrashBot asking, CrashBot asked) throws Exception {
        requestTrade(loop, asking, asked);
        awaitExchange(loop, asking, asked);
    }

    private static void awaitExchange(EventLoop loop, CrashBot asking, CrashBot asked) throws Exception {
        awaitExchange(
                loop,
                asking,
                asked,
                () -> loop.submit(() -> asking.hasExchanged() && asked.hasExchanged())
                        .get());
    }

    private static void awaitExchange(EventLoop loop, CrashBot asking, CrashBot asked, Callable<Boolean> done)
            throws Exception {
        final AtomicLong askedAt = new AtomicLong(System.nanoTime());
        await(
                asking.account() + " and " + asked.account() + " have exchanged",
                () -> {
                    asking.assertNotBroken();
                    asked.assertNotBroken();
                    if (done.call()) {
                        return "";
                    }
                    if (System.nanoTime() - askedAt.get() > TRADE_PAUSE.toNanos()
                            && loop.submit(() -> asking.canTrade() && asked.canTrade())
                                    .get()) {
                        requestTrade(loop, asking, asked);
                        askedAt.set(System.nanoTime());
                    }
                    return loop.submit(() -> asking.missingExchange() + " and " + asked.missingExchange())
                            .get();
                },
                String::isEmpty);
    }

    private static void awaitIdle(EventLoop loop, List<CrashBot> bots) throws Exception {
        await(
                "the bots come to rest",
                () -> {
                    bots.forEach(CrashBot::assertNotBroken);
                    return loop.submit(() -> bots.stream()
                                    .filter(bot -> !bot.isIdle())
                                    .map(CrashBot::unfinished)
                                    .toList())
                            .get();
                },
                List::isEmpty);
    }

    /**
     * An item with a value the database refuses goes from hand to hand. Only that value is not saved: who had it, who has it
     * and who trades with them have in the database what they have in the bag. The owner can leave and come back, and once
     * the database takes the value the next save writes it.
     */
    private void tradeWhatTheDatabaseRefuses(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        LootScenes.awaitNoHeldSave(connection);
        execute(
                connection,
                "ALTER TABLE game.items ADD CONSTRAINT %s CHECK (enchant_level <> %d)"
                        .formatted(REFUSING_CONSTRAINT, SeededItems.REFUSED_ENCHANT_LEVEL));
        final List<CrashBot> traders = atRestWithAnItem(loop, bots, 3);
        final CrashBot leaving = traders.get(1);
        final int lost = tradeRefused(connection, loop, traders, round);
        loop.submit(leaving::leaveNow).sync();
        await(leaving.account() + " has left", () -> leaving.stopped().isDone());
        final CrashBot back = returnWithBag(connection, loop, leaving, () -> {});
        assertThat(back.bag().values().stream()
                        .filter(item -> item.templateId() == lost)
                        .map(HeldItem::enchantLevel))
                .as("the level %s has back with item %d", back.account(), lost)
                .containsExactly(storedEnchantLevel(connection, lost));
        playAgain(loop, bots, back, journal, duties, round);
        loop.submit(() -> List.of(traders.get(0), traders.get(2)).forEach(CrashBot::wakeUp))
                .sync();

        final List<CrashBot> again = atRestWithAnItem(loop, bots, 3);
        final int weapon = tradeRefused(connection, loop, again, round);
        assertThat(storedEnchantLevel(connection, weapon))
                .as("the stored enchant level of item %d", weapon)
                .isNotEqualTo(SeededItems.REFUSED_ENCHANT_LEVEL);
        CommitStream.mark(connection, StreamMark.REFUSED_VALUE_TAKEN);
        LootScenes.awaitNoHeldSave(connection);
        execute(connection, "ALTER TABLE game.items DROP CONSTRAINT " + REFUSING_CONSTRAINT);
        await(
                "the refused value is saved",
                () -> storedEnchantLevel(connection, weapon) == SeededItems.REFUSED_ENCHANT_LEVEL);
        assertItemLaws(connection);
        loop.submit(() -> again.forEach(CrashBot::wakeUp)).sync();
    }

    /** @return the template of the weapon, which the second one has now */
    private int tradeRefused(Connection connection, EventLoop loop, List<CrashBot> traders, Round round)
            throws Exception {
        final CrashBot giver = traders.get(0);
        final CrashBot owner = traders.get(1);
        final CrashBot third = traders.get(2);
        final Path serverLog = evidence.resolve("game-" + round.name() + ".log");
        final int refusedBefore = refusals(serverLog);
        final int weapon = enchantForRefusal(loop, giver);
        loop.submit(() -> giver.offerNext(weapon)).sync();
        exchange(loop, giver, owner);
        assertThat(has(owner, weapon))
                .as("%s has got the weapon", owner.account())
                .isTrue();
        exchange(loop, third, giver);
        await(
                "the last save of " + giver.account() + ", " + owner.account() + " and " + third.account(),
                () -> unsaved(connection, traders),
                List::isEmpty);
        await("the database has refused the value", () -> refusals(serverLog) > refusedBefore);
        assertItemLaws(connection);
        return weapon;
    }

    private static int refusals(Path serverLog) throws IOException {
        try (Stream<String> lines = Files.lines(serverLog, StandardCharsets.ISO_8859_1)) {
            return (int)
                    lines.filter(line -> REFUSED_VALUE.matcher(line).matches()).count();
        }
    }

    private static int storedEnchantLevel(Connection connection, int templateId) throws SQLException {
        return (int) count(connection, "SELECT enchant_level FROM game.items WHERE item_template_id = " + templateId);
    }

    /**
     * A store that is closed while its owner still sits down, and one that has sold out. Seated the owner could not use an
     * item, and the server would not say so.
     */
    private void standUpWithoutAStore(EventLoop loop, List<CrashBot> bots) throws Exception {
        final List<CrashBot> partners = atRestWithAnItem(loop, bots, 2);
        // Nobody else may buy the piece before the owner sits.
        final List<CrashBot> all = playing(loop, bots);
        loop.submit(() -> all.forEach(CrashBot::rest)).sync();
        awaitIdle(loop, all);
        final CrashBot owner = partners.getFirst();
        final CrashBot buyer = partners.getLast();
        openStore(loop, owner);
        TimeUnit.MILLISECONDS.sleep(WHILE_SITTING_DOWN.toMillis());
        loop.submit(owner::endStore).sync();
        awaitIdle(loop, List.of(owner));
        putBack(loop, owner, takeIntoHand(loop, owner));

        final Map<Integer, Long> before = counts(owner.bag());
        final int goods = openStore(loop, owner);
        TimeUnit.MILLISECONDS.sleep(UNTIL_SEATED.toMillis());
        await(owner.account() + " has sold out to " + buyer.account(), () -> {
            if (counts(owner.bag()).getOrDefault(goods, 0L) < before.get(goods)) {
                return true;
            }
            loop.submit(() -> {
                        if (buyer.isIdle()) {
                            buyer.buyFrom(owner);
                        }
                    })
                    .sync();
            TimeUnit.MILLISECONDS.sleep(DIALOG_PAUSE.toMillis());
            return false;
        });
        loop.submit(owner::forgetStore).sync();
        awaitIdle(loop, partners);
        putBack(loop, owner, takeIntoHand(loop, owner));
        loop.submit(() -> all.forEach(CrashBot::wakeUp)).sync();
    }

    /** @return the template of what it sells */
    private static int openStore(EventLoop loop, CrashBot owner) throws Exception {
        final int goods = loop.submit(owner::sellOnePiece).get();
        await(
                "the store of " + owner.account() + " is open",
                () -> loop.submit(owner::isSeated).get());
        return goods;
    }

    /** With the first click, for a bot at rest nothing may keep it from that. */
    private HeldItem takeIntoHand(EventLoop loop, CrashBot bot) throws Exception {
        final HeldItem weapon = bot.bag().values().stream()
                .filter(item -> items.wholeTemplates().contains(item.templateId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError(bot.account() + " has no weapon"));
        loop.submit(() -> {
                    bot.forgetMessages();
                    bot.use(weapon);
                })
                .sync();
        final Instant deadline = Instant.now().plus(DIALOG_TIMEOUT);
        while (!isInHand(bot, weapon) && Instant.now().isBefore(deadline)) {
            TimeUnit.MILLISECONDS.sleep(50);
        }
        final String said = loop.submit(bot::stateAndMessages).get();
        assertThat(isInHand(bot, weapon))
                .as("%s has %s in its hand, %s", bot.account(), weapon, said)
                .isTrue();
        return weapon;
    }

    private static boolean isInHand(CrashBot bot, HeldItem weapon) {
        final HeldItem held = bot.bag().get(weapon.objectId());
        return held != null && held.equipped();
    }

    private static void putBack(EventLoop loop, CrashBot bot, HeldItem weapon) throws Exception {
        loop.submit(() -> bot.use(weapon)).sync();
        await(bot.account() + " has put the weapon back", () -> {
            final HeldItem held = bot.bag().get(weapon.objectId());
            return held != null && !held.equipped();
        });
    }

    /** Each time lengthens the premium and must not add to the points for a period. */
    private void givePremiumAgainAndAgain(EventLoop loop, CrashBot bot) throws Exception {
        final GameMaster gameMaster = new GameMaster(loop);
        gameMaster
                .enter(protocol(servers.loginPort(), servers.serverId()))
                .get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        for (int i = 0; i < 3; i++) {
            gameMaster.givePremium(bot.account());
        }
        premiumGiven = true;
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());
        leave(gameMaster);
    }

    /** @return the template of a weapon in the bag of the bot, enchanted to what the database refuses */
    private int enchantForRefusal(EventLoop loop, CrashBot bot) throws Exception {
        final HeldItem equipped = takeIntoHand(loop, bot);
        final GameMaster gameMaster = new GameMaster(loop);
        gameMaster
                .enter(protocol(servers.loginPort(), servers.serverId()))
                .get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());
        gameMaster.enchantWeapon(bot.objectId(), SeededItems.REFUSED_ENCHANT_LEVEL);
        await(
                "the weapon of " + bot.account() + " is enchanted",
                () -> bot.bag().get(equipped.objectId()).enchantLevel() == SeededItems.REFUSED_ENCHANT_LEVEL);
        leave(gameMaster);
        putBack(loop, bot, equipped);
        return equipped.templateId();
    }

    /** Whose rows are not what its client sees. */
    private static List<String> unsaved(Connection connection, List<CrashBot> bots) throws SQLException {
        final Map<String, Map<Integer, Long>> stored = storedCounts(connection, "INVENTORY", "PAPERDOLL");
        return bots.stream()
                .filter(bot -> !counts(bot.bag()).equals(stored.get(bot.account())))
                .map(CrashBot::account)
                .toList();
    }

    /** The order in which {@code AggregateWriter} locks them. */
    private static List<CrashBot> byLockKey(Connection connection, List<CrashBot> bots) throws SQLException {
        final Map<CrashBot, Long> keys = new HashMap<>();
        for (CrashBot bot : bots) {
            final UUID id = characterId(connection, bot.account());
            keys.put(bot, id.getMostSignificantBits() ^ id.getLeastSignificantBits());
        }
        return bots.stream().sorted(Comparator.comparing(keys::get)).toList();
    }

    private static UUID characterId(Connection connection, String name) throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT id FROM game.characters WHERE name = ?")) {
            statement.setString(1, name);
            try (ResultSet row = statement.executeQuery()) {
                row.next();
                return row.getObject(1, UUID.class);
            }
        }
    }

    private long failedSaves(String phase, UUID characterId) throws IOException {
        try (Stream<String> lines =
                Files.lines(evidence.resolve("game-" + phase + ".log"), StandardCharsets.ISO_8859_1)) {
            return lines.filter(
                            line -> ROLLED_BACK_SAVE.matcher(line).matches() && line.contains(characterId.toString()))
                    .count();
        }
    }

    /** @return the last moment it was not late yet, by {@link System#nanoTime} */
    private static long awaitLate(String event, Callable<Boolean> late) throws Exception {
        final AtomicLong notYetLate = new AtomicLong(System.nanoTime());
        await(event, () -> {
            final long asked = System.nanoTime();
            final boolean isLate = late.call();
            if (!isLate) {
                notYetLate.set(asked);
            }
            return isLate;
        });
        return notYetLate.get();
    }

    /** Its last sale is neither answered nor visible to a load, and the load has to wait for it. */
    private void comeBackDuringALateSale(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        LateCommits.delaySaleOf(connection, keptTrader);
        final long notYetLate = awaitLate("a late sale of " + keptTrader, () -> LateCommits.isSaleLate(connection));
        final CrashBot bot = comeBack(loop, bots, keptTrader, journal, duties, round);
        assertThat(Duration.ofNanos(bot.gameEnteredAt() - notYetLate))
                .as("from the late sale to the login of its owner, which has to come before the sale commits")
                .isBetween(Duration.ZERO, LateCommits.COMMIT);
    }

    /** What the bots do until it has happened; only a server or a bot that does not work runs into the timeout. */
    static void await(String event, Callable<Boolean> happened) throws Exception {
        await(event, happened, Boolean::booleanValue);
    }

    static <T> void await(String event, Callable<T> state, Predicate<T> happened) throws Exception {
        final Instant deadline = Instant.now().plus(EVENT_TIMEOUT);
        for (T now = state.call(); !happened.test(now); now = state.call()) {
            assertThat(Instant.now()).as("%s, still %s", event, now).isBefore(deadline);
            TimeUnit.MILLISECONDS.sleep(20);
        }
    }

    private static List<CrashBot> playing(EventLoop loop, List<CrashBot> bots) throws Exception {
        bots.forEach(CrashBot::assertNotBroken);
        return loop.submit(() -> bots.stream().filter(bot -> !bot.hasLeft()).toList())
                .get();
    }

    private CrashBot newBot(EventLoop loop, String name) {
        return new CrashBot(loop, name, clanOf(names.indexOf(name)), random.split(), items, isCrafter(name));
    }

    private CrashBot join(EventLoop loop, String name) throws Exception {
        return join(loop, name, () -> {});
    }

    private CrashBot join(EventLoop loop, String name, Runnable whenChoosingCharacter) throws Exception {
        final CrashBot bot = newBot(loop, name);
        bot.whenChoosingCharacter(whenChoosingCharacter);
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
            assertThat(counts(bot.bag()))
                    .as("the bag of %s, expected as the database has it", bot.account())
                    .isEqualTo(stored.get(bot.account()));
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

    private static long storedFood(Connection connection) throws SQLException {
        return storedCounts(connection, "INVENTORY", "PET", "PET_EQUIP", "VOID").values().stream()
                .mapToLong(owned -> owned.getOrDefault(SeededItems.PET_FOOD, 0L))
                .sum();
    }

    private static Map<String, Long> storedFreight(Connection connection) throws SQLException {
        return storedCounts(connection, "FREIGHT").entrySet().stream()
                .filter(owned -> owned.getValue().containsKey(SeededItems.FREIGHT))
                .collect(Collectors.toMap(
                        Map.Entry::getKey, owned -> owned.getValue().get(SeededItems.FREIGHT)));
    }

    /** The bots may have emptied every warehouse before the last kill. */
    private void putSomethingAway(Connection connection, EventLoop loop, List<CrashBot> bots) throws Exception {
        final Journal journal = new Journal(InstantSource.system(), holders(connection));
        for (Window window : List.of(Window.DEPOSIT, Window.CLAN_DEPOSIT)) {
            final CrashBot bot = withAnItem(bots);
            final Holder shelf = window == Window.DEPOSIT
                    ? new Holder(Place.WAREHOUSE, bot.account())
                    : new Holder(Place.CLAN_WAREHOUSE, clanOf(names.indexOf(bot.account())));
            for (Runnable step : bot.open(window)) {
                loop.submit(step).sync();
                TimeUnit.MILLISECONDS.sleep(DIALOG_PAUSE.toMillis());
            }
            await(
                    "the warehouse opens for " + bot.account(),
                    () -> loop.submit(() -> bot.isOpenForDeposit(window)).get());
            assertThat(loop.submit(() -> bot.putAway(shelf, journal)).get())
                    .as("%s puts something away", bot.account())
                    .isTrue();
            await(
                    "the last deposit of " + bot.account(),
                    () -> !loop.submit(bot::waitsForDeposit).get());
        }
        TimeUnit.MILLISECONDS.sleep(SAVE_WINDOW.multipliedBy(2).toMillis());
    }

    private CrashBot withAnItem(List<CrashBot> bots) {
        return bots.stream()
                .filter(bot -> bot.bag().values().stream()
                        .anyMatch(item -> items.wholeTemplates().contains(item.templateId())))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no bot has an item to give away"));
    }

    /**
     * Two pets die with items and their owners log out. One owner is back before the body goes, empties the pet, has it
     * raised and calls it again; the other one comes when the body is gone. Both end with what they had before, the second
     * one without the collar.
     */
    private void leaveDeadPets(Connection connection, EventLoop loop, List<CrashBot> bots) throws Exception {
        final Journal journal = new Journal(InstantSource.system(), holders(connection));
        final GameMaster gameMaster = new GameMaster(loop);
        gameMaster
                .enter(protocol(servers.loginPort(), servers.serverId()))
                .get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final List<CrashBot> owners = List.of(bots.get(0), bots.get(1));
        final List<Map<Integer, Long>> before =
                owners.stream().map(owner -> counts(owner.bag())).toList();
        CommitStream.mark(connection, StreamMark.COLLAR_GOES);
        final List<Integer> bodies = new ArrayList<>();
        for (CrashBot owner : owners) {
            callPet(loop, owner);
            loop.submit(() -> owner.loadPet(journal)).sync();
            await(
                    "the pet of " + owner.account() + " carries two items",
                    () -> owner.petBag().size() == 2);
            bodies.add(owner.petObjectId());
        }
        for (CrashBot owner : owners) {
            gameMaster.kill(owner.petObjectId());
            await("the pet of " + owner.account() + " is dead", owner::isPetDead);
        }
        final Map<Integer, Long> carried = counts(owners.getFirst().petBag());
        // Both at once: the body has to go while the second owner is away.
        for (CrashBot owner : owners) {
            leave(owner);
        }

        final CrashBot early = join(loop, owners.getFirst().account());
        await(early.account() + " sees what the dead pet carries", () -> counts(early.petBag()), carried::equals);
        unloadPet(loop, early, journal);
        gameMaster.resurrect(early.petObjectId());
        sendPetBack(loop, early);
        callPet(loop, early);
        assertThat(early.petBag())
                .as("what the emptied pet of %s carries", early.account())
                .isEmpty();

        await("the body of the other pet is gone", () -> gameMaster.isGone(bodies.getLast()));
        final CrashBot late = join(loop, owners.getLast().account());
        // The collar went with the body, and no other one calls a pet: what the pet carried is in the bag at once.
        before.getLast().remove(SeededItems.PET_COLLAR);
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());

        final List<CrashBot> back = List.of(early, late);
        for (int index = 0; index < back.size(); index++) {
            final CrashBot owner = back.get(index);
            assertThat(counts(owner.bag()))
                    .as("the bag of %s after the pet died", owner.account())
                    .isEqualTo(before.get(index));
            bots.set(index, owner);
        }
        leave(gameMaster);
        TimeUnit.MILLISECONDS.sleep(SAVE_WINDOW.multipliedBy(2).toMillis());
        assertItemLaws(connection);
        assertBagsStored(connection, back);
        assertThat(storedCounts(connection, "PET", "PET_EQUIP"))
                .as("what is stored for the pets")
                .isEmpty();
    }

    private static void callPet(EventLoop loop, CrashBot owner) throws Exception {
        await("the pet of " + owner.account() + " comes", () -> {
            loop.submit(owner::callPet).sync();
            TimeUnit.MILLISECONDS.sleep(PET_PAUSE.toMillis());
            return owner.isPetSummoned();
        });
        // Until the server has sent what it carries.
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());
    }

    private static void sendPetBack(EventLoop loop, CrashBot owner) throws Exception {
        await("the pet of " + owner.account() + " is sent back", () -> {
            loop.submit(owner::sendPetBack).sync();
            TimeUnit.MILLISECONDS.sleep(PET_PAUSE.toMillis());
            return !owner.isPetSummoned();
        });
    }

    private static void unloadPet(EventLoop loop, CrashBot owner, Journal journal) throws Exception {
        await("the pet of " + owner.account() + " is empty", () -> {
            loop.submit(() -> owner.unloadPet(journal)).sync();
            TimeUnit.MILLISECONDS.sleep(DIALOG_PAUSE.toMillis());
            return owner.petBag().isEmpty();
        });
    }

    /** Who leaves in the moment an item has moved is back at once, with exactly the bag its client saw last. */
    private void leaveAndComeBackAfterMoves(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        for (Consumer<CrashBot> moment :
                List.<Consumer<CrashBot>>of(CrashBot::leaveOnceItGave, CrashBot::leaveOnceItGot)) {
            // Chance may keep things from one for minutes.
            final List<CrashBot> asked = pick(loop, bots, 3);
            loop.submit(() -> asked.forEach(moment)).sync();
            await(
                    "one of three has left after a move",
                    () -> asked.stream().anyMatch(bot -> bot.stopped().isDone()));
            final List<CrashBot> gone = loop.submit(() ->
                            asked.stream().filter(bot -> !bot.stayAfterAll()).toList())
                    .get();
            for (CrashBot leaving : gone) {
                await(
                        leaving.account() + " has left",
                        () -> leaving.stopped().isDone()
                                ? ""
                                : loop.submit(leaving::unfinished).get(),
                        String::isEmpty);
                playAgain(loop, bots, returnWithBag(connection, loop, leaving, () -> {}), journal, duties, round);
            }
        }

        final List<CrashBot> partners = atRest(loop, bots);
        loop.submit(() -> partners.forEach(CrashBot::leaveAfterExchange)).sync();
        exchange(
                loop,
                partners,
                () -> partners.stream().allMatch(bot -> bot.stopped().isDone()));
        for (CrashBot leaving : partners) {
            playAgain(loop, bots, returnWithBag(connection, loop, leaving, () -> {}), journal, duties, round);
        }

        final List<CrashBot> traders = atRest(loop, bots);
        final CrashBot buyer = traders.getFirst();
        final CrashBot seller = traders.getLast();
        loop.submit(buyer::leaveAfterPurchase).sync();
        await(buyer.account() + " has left after a purchase from " + seller.account(), () -> {
            loop.submit(() -> {
                        if (seller.isIdle()) {
                            seller.sellPartOfAStack();
                        } else if (buyer.isIdle() && !buyer.hasLeft()) {
                            buyer.buyFrom(seller);
                        }
                    })
                    .sync();
            TimeUnit.MILLISECONDS.sleep(DIALOG_PAUSE.toMillis());
            return buyer.stopped().isDone();
        });
        playAgain(loop, bots, returnWithBag(connection, loop, buyer, () -> {}), journal, duties, round);
        loop.submit(seller::wakeUp).sync();

        final CrashBot depositor = atRest(loop, bots, 1).getFirst();
        await(
                depositor.account() + " has left after a deposit for its clan",
                () -> {
                    loop.submit(() -> {
                                if (depositor.isIdle() && !depositor.hasLeft()) {
                                    depositor.putPartOfAStackAwayAndLeave();
                                }
                            })
                            .sync();
                    TimeUnit.MILLISECONDS.sleep(DIALOG_PAUSE.toMillis());
                    return depositor.stopped().isDone()
                            ? ""
                            : loop.submit(depositor::unfinished).get();
                },
                String::isEmpty);
        playAgain(loop, bots, returnWithBag(connection, loop, depositor, () -> {}), journal, duties, round);

        comeBackDuringTheLastSave(connection, loop, bots, journal, duties, round);
        comeBackDuringTheOwnMail(connection, loop, bots, journal, duties, round);
        beReplacedAfterExchange(connection, loop, bots, journal, duties, round);
        comeBackToAPet(connection, loop, bots, journal, duties, round);
        untilAccepted("the sender", () -> sendMailToOneWhoLeaves(connection, loop, bots, journal, duties, round));
        untilAccepted("the sender", () -> sendMailToOneWhoEnters(connection, loop, bots, journal, duties, round));
        followFreight(connection, loop, bots, journal, duties, round);
    }

    /**
     * Who leaves takes the invitation along, whether they made it or got it, and the other one is free at once. Then two
     * share adena that somebody dropped who is gone, and one of them leaves in the moment of the next pick up.
     */
    private void leaveWhileInvited(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        // Nobody else may pick the adena up.
        final List<CrashBot> all = playing(loop, bots);
        loop.submit(() -> all.forEach(CrashBot::rest)).sync();
        final List<CrashBot> picked = atRest(loop, bots, 4);
        awaitIdle(loop, all);
        final CrashBot inviting = picked.get(0);
        final CrashBot invited = picked.get(1);
        final CrashBot staying = picked.get(2);
        final CrashBot partner = picked.get(3);
        // In play they have asked each other for exchanges, and the server counts all requests together.
        await(
                "they may ask each other again",
                () -> loop.submit(() -> picked.stream().allMatch(CrashBot::mayAskAnybody))
                        .get());

        Instant invitedAt = Instant.now();
        invite(loop, inviting, staying);
        loop.submit(inviting::leaveNow).sync();
        await(inviting.account() + " has left", () -> inviting.stopped().isDone());
        invite(loop, partner, staying);
        assertNotOverByItself(invitedAt);
        loop.submit(() -> staying.answerInvitation(false)).sync();

        invitedAt = Instant.now();
        invite(loop, staying, invited);
        final Set<Integer> othersAdena = partner.adenaOnTheGround();
        loop.submit(() -> {
                    invited.dropAdena(ADENA_TO_SHARE);
                    invited.leaveNow();
                })
                .sync();
        await(invited.account() + " has left", () -> invited.stopped().isDone());
        invite(loop, staying, partner);
        assertNotOverByItself(invitedAt);
        loop.submit(() -> partner.answerInvitation(true)).sync();
        await(
                "%s and %s are in a party".formatted(staying.account(), partner.account()),
                () -> loop.submit(() -> staying.isInParty() && partner.isInParty())
                        .get());

        final int dropped = awaitAdena(invited, partner, othersAdena);
        final long ofStaying = staying.adena();
        final long ofPartner = partner.adena();
        loop.submit(() -> partner.click(dropped)).sync();
        await(
                "both have their share",
                () -> staying.adena() + partner.adena() == ofStaying + ofPartner + ADENA_TO_SHARE);
        assertShare(staying, ofStaying);
        assertShare(partner, ofPartner);
        await(
                "the last save of " + staying.account() + " and " + partner.account(),
                () -> unsaved(connection, List.of(staying, partner)),
                List::isEmpty);
        assertItemLaws(connection);

        final Set<Integer> before = partner.adenaOnTheGround();
        final long left = staying.adena() - ADENA_TO_SHARE;
        loop.submit(() -> staying.dropAdena(ADENA_TO_SHARE)).sync();
        final int droppedAgain = awaitAdena(staying, partner, before);
        await(staying.account() + " has dropped its adena", () -> staying.adena() == left);
        final long ofLeaving = partner.adena();
        loop.submit(() -> {
                    partner.click(droppedAgain);
                    partner.leaveNow();
                })
                .sync();
        await(partner.account() + " has left", () -> partner.stopped().isDone());
        await(
                "%s is alone".formatted(staying.account()),
                () -> !loop.submit(staying::isInParty).get());
        final CrashBot back = join(loop, partner.account());
        // The bag comes after the first frame.
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());
        log.info("{} left before the pick up: {}", back.account(), back.adena() == ofLeaving);
        // The pick up came before the logout or not at all.
        if (back.adena() == ofLeaving) {
            assertThat(staying.adena()).as("the adena of %s", staying.account()).isEqualTo(left);
        } else {
            assertThat(back.adena() + staying.adena())
                    .as("the adena of both after the pick up")
                    .isEqualTo(ofLeaving + left + ADENA_TO_SHARE);
            assertShare(back, ofLeaving);
        }
        playAgain(loop, bots, back, journal, duties, round);
        comeBack(loop, bots, inviting.account(), journal, duties, round);
        comeBack(loop, bots, invited.account(), journal, duties, round);
        assertItemLaws(connection);
        loop.submit(() -> all.forEach(CrashBot::wakeUp)).sync();
    }

    /** Else the invitation could have outlived who left, and nobody would see it. */
    private static void assertNotOverByItself(Instant invitedAt) {
        assertThat(Duration.between(invitedAt, Instant.now()))
                .as("from an invitation to the next one")
                .isLessThan(LIFE_OF_AN_INVITATION);
    }

    private static void assertShare(CrashBot member, long before) {
        assertThat(member.adena() - before)
                .as("the share of %s", member.account())
                .isBetween(ADENA_TO_SHARE / 2, ADENA_TO_SHARE / 2 + 1);
    }

    /** @return the object id of the pile that was not there before */
    private static int awaitAdena(CrashBot dropping, CrashBot seeing, Set<Integer> before) throws Exception {
        final Set<Integer> piles = new HashSet<>();
        await(
                "the adena of %s on the ground".formatted(dropping.account()),
                () -> {
                    piles.addAll(seeing.adenaOnTheGround());
                    piles.removeAll(before);
                    return piles.isEmpty() ? dropping.stateAndMessages() : "";
                },
                String::isEmpty);
        return piles.iterator().next();
    }

    /** The server answers a refusal with a message only. */
    private static void invite(EventLoop loop, CrashBot inviting, CrashBot invited) throws Exception {
        loop.submit(() -> inviting.invite(invited)).sync();
        final Instant deadline = Instant.now().plus(INVITATION);
        while (!loop.submit(invited::isInvited).get() && Instant.now().isBefore(deadline)) {
            TimeUnit.MILLISECONDS.sleep(50);
        }
        final String said = loop.submit(inviting::stateAndMessages).get();
        assertThat(loop.submit(invited::isInvited).get())
                .as("%s is invited, %s", invited.account(), said)
                .isTrue();
    }

    /** Its last save waits at the commit. */
    private void comeBackDuringTheLastSave(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        final List<CrashBot> partners = atRest(loop, bots);
        final CrashBot leaving = partners.getFirst();
        final CrashBot back = comeBackDuring(connection, loop, leaving, HELD_LOGOUT, () -> {
            loop.submit(leaving::leaveAfterExchange).sync();
            exchange(loop, partners, () -> leaving.stopped().isDone());
        });
        assertSameBag(connection, leaving, back);
        playAgain(loop, bots, back, journal, duties, round);
        loop.submit(partners.getLast()::wakeUp).sync();
    }

    /** The mail waits at its commit: its sender has gone without an answer, and the item is the receiver's all the same. */
    private void comeBackDuringTheOwnMail(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        final List<CrashBot> partners = atRestWithAnItem(loop, bots, 2);
        final CrashBot sender = partners.getFirst();
        final CrashBot receiver = partners.getLast();
        final CrashBot back = comeBackDuring(connection, loop, sender, HELD_MAIL, () -> {
            sendMail(loop, sender, receiver, journal, () -> LateCommits.heldCommits(connection) > 0);
            loop.submit(sender::leaveWithoutAnAnswer).sync();
            await(sender.account() + " has left", () -> sender.stopped().isDone());
        });
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());
        final Map<Integer, Long> expected = counts(sender.bag());
        final Map<Integer, Long> actual = counts(back.bag());
        expected.remove(sender.mailed());
        // The fee, and payments for other mails.
        expected.remove(SeededItems.ADENA);
        actual.remove(SeededItems.ADENA);
        assertThat(actual)
                .as("the bag of %s after it sent item %d and logged in again", back.account(), sender.mailed())
                .isEqualTo(expected);
        receive(loop, receiver, sender.mailed(), journal);
        // Only now: it could take the mail back.
        playAgain(loop, bots, back, journal, duties, round);
        loop.submit(receiver::wakeUp).sync();
    }

    /** Until the commit with this lock is through, nobody may read what the character has. */
    private CrashBot comeBackDuring(Connection connection, EventLoop loop, CrashBot leaving, int lock, Leaving leave)
            throws Exception {
        final CrashBot back = newBot(loop, leaving.account());
        final CompletableFuture<Void> inTheGame;
        LateCommits.hold(connection, lock);
        try {
            leave.leave();
            await("a save waits at its commit", () -> LateCommits.heldCommits(connection) > 0);
            inTheGame = back.enter(protocol(servers.loginPort(), servers.serverId()));
            await(back.account() + " turns to the game server", () -> back.gameEnteredAt() > 0);
            TimeUnit.MILLISECONDS.sleep(COMMIT_HELD.toMillis());
            assertThat(inTheGame)
                    .as("the login of %s before what it had is saved", back.account())
                    .isNotDone();
        } finally {
            LateCommits.letGo(connection, lock);
        }
        inTheGame.get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        return back;
    }

    /** The pet goes with its owner in the moment it has got something, and carries the same when it is called again. */
    private void comeBackToAPet(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        final CrashBot owner = ownerWithAnItem(loop, bots, journal);
        loop.submit(() -> owner.loadPet(journal)).sync();
        await(
                "the pet of " + owner.account() + " carries two things",
                () -> owner.petBag().size() == 2);
        final Map<Integer, Long> carried = loop.submit(() -> {
                    final Map<Integer, Long> seen = counts(owner.petBag());
                    owner.leaveNow();
                    return seen;
                })
                .get();
        await(owner.account() + " has left", () -> owner.stopped().isDone());

        final CrashBot back = returnWithBag(connection, loop, owner, () -> {});
        callPet(loop, back);
        assertThat(counts(back.petBag()))
                .as("what the pet of %s carries after the login", back.account())
                .isEqualTo(carried);
        playAgain(loop, bots, back, journal, duties, round);
    }

    /** At rest beside its empty pet. Until it was called, nobody sees what a pet carries, and that may be all its owner has. */
    private CrashBot ownerWithAnItem(EventLoop loop, List<CrashBot> bots, Journal journal) throws Exception {
        final AtomicReference<CrashBot> found = new AtomicReference<>();
        await("an owner of a pet has an item to give it", () -> {
            final List<CrashBot> owners = new ArrayList<>(playing(loop, bots).stream()
                    .filter(bot -> has(bot, SeededItems.PET_COLLAR))
                    .toList());
            Collections.shuffle(owners, random);
            for (CrashBot owner : owners) {
                loop.submit(owner::rest).sync();
                awaitIdle(loop, List.of(owner));
                callPet(loop, owner);
                // Food as well: the pet would eat of it meanwhile.
                unloadPet(loop, owner, journal);
                if (!wholeItems(owner).isEmpty()) {
                    found.set(owner);
                    return true;
                }
                loop.submit(owner::wakeUp).sync();
            }
            return false;
        });
        return found.get();
    }

    /** The login server refuses the second client and has the first one thrown out; the second one tries until it is in. */
    private void beReplacedAfterExchange(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        final List<CrashBot> partners = atRest(loop, bots);
        final CrashBot first = partners.getFirst();
        loop.submit(first::awaitExchange).sync();
        exchange(loop, partners, () -> loop.submit(first::hasExchanged).get());
        loop.submit(first::isReplaced).sync();
        final AtomicReference<CrashBot> second = new AtomicReference<>();
        await("a second client plays " + first.account(), () -> {
            try {
                second.set(join(loop, first.account()));
                return true;
            } catch (ExecutionException refused) {
                return false;
            }
        });
        await(
                "the first client of " + first.account() + " is out",
                () -> first.stopped().isDone());
        assertSameBag(connection, first, second.get());
        playAgain(loop, bots, second.get(), journal, duties, round);
        loop.submit(partners.getLast()::wakeUp).sync();
    }

    private boolean sendMailToOneWhoLeaves(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        final List<CrashBot> partners = atRestWithAnItem(loop, bots, 2);
        final CrashBot sender = partners.getFirst();
        final CrashBot receiver = partners.getLast();
        loop.submit(() -> {
                    sender.mailTo(receiver, journal);
                    receiver.leaveNow();
                })
                .sync();
        await(receiver.account() + " has left", () -> receiver.stopped().isDone());
        return receiveAndPlay(
                loop, bots, sender, returnWithBag(connection, loop, receiver, () -> {}), journal, duties, round);
    }

    private boolean sendMailToOneWhoEnters(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        final List<CrashBot> partners = atRestWithAnItem(loop, bots, 2);
        final CrashBot sender = partners.getFirst();
        final CrashBot receiver = partners.getLast();
        loop.submit(receiver::leaveNow).sync();
        await(receiver.account() + " has left", () -> receiver.stopped().isDone());
        final CrashBot back = returnWithBag(connection, loop, receiver, () -> sender.mailTo(receiver, journal));
        return receiveAndPlay(loop, bots, sender, back, journal, duties, round);
    }

    /** The server refuses the mail of one who is being saved, as well as its items to one who is. */
    private static void untilAccepted(String who, Callable<Boolean> mail) throws Exception {
        int refused = 0;
        while (!mail.call()) {
            refused++;
            log.info("{} was busy, {} in a row", who, refused);
            assertThat(refused).as("refusals in a row for %s", who).isLessThan(MAX_REFUSALS);
            TimeUnit.MILLISECONDS.sleep(DIALOG_PAUSE.toMillis());
        }
    }

    /** @return whether the mail was sent */
    private boolean receiveAndPlay(
            EventLoop loop,
            List<CrashBot> bots,
            CrashBot sender,
            CrashBot receiver,
            Journal journal,
            Duties duties,
            Round round)
            throws Exception {
        await(
                "an answer to the mail of " + sender.account(),
                () -> !loop.submit(sender::waitsForMail).get());
        final int answer = loop.submit(sender::mailAnswer).get();
        assertThat(answer)
                .as("the answer to the mail of %s", sender.account())
                .isIn(CrashBot.MAIL_ACCEPTED, MailClient.SENDER_BUSY);
        final boolean accepted = answer == CrashBot.MAIL_ACCEPTED;
        if (accepted) {
            receive(loop, receiver, loop.submit(sender::mailed).get(), journal);
        }
        playAgain(loop, bots, receiver, journal, duties, round);
        loop.submit(sender::wakeUp).sync();
        return accepted;
    }

    /** The sender goes over to the other character of its account, which must find the freight. */
    private void followFreight(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal, Duties duties, Round round)
            throws Exception {
        final CrashBot sender = atRest(loop, bots, 1).getFirst();
        final long toldBefore = loop.submit(sender::freightTold).get();
        await(sender.account() + " sends freight", () -> {
            if (loop.submit(sender::freightTold).get() > toldBefore) {
                return true;
            }
            loop.submit(() -> {
                        if (sender.isIdle()) {
                            sender.sendFreight();
                        }
                    })
                    .sync();
            TimeUnit.MILLISECONDS.sleep(DIALOG_PAUSE.toMillis());
            return false;
        });
        awaitInTheGame(connection, List.of(sender.account()));
        loop.submit(sender::leaveNow).sync();
        await(sender.account() + " has left", () -> sender.stopped().isDone());
        final TownClient receiver = new TownClient(loop, sender.account(), null, 1);
        receiver.enter(protocol(servers.loginPort(), servers.serverId()))
                .get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());
        assertShelvesShown(
                connection,
                List.of(receiver),
                Window.FREIGHT_WITHDRAW,
                "FREIGHT",
                client -> receiverOf(client.account()));
        awaitOutOfTheGame(connection, List.of(sender.account()));
        leave(receiver);
        playAgain(loop, bots, returnWithBag(connection, loop, sender, () -> {}), journal, duties, round);
    }

    /** @param whenChoosingCharacter run while the server loads the character */
    private CrashBot returnWithBag(Connection connection, EventLoop loop, CrashBot left, Runnable whenChoosingCharacter)
            throws Exception {
        left.assertNotBroken();
        final CrashBot back = join(loop, left.account(), whenChoosingCharacter);
        assertSameBag(connection, left, back);
        return back;
    }

    /** Only the payment for a mail comes to somebody who is away. */
    private static void assertSameBag(Connection connection, CrashBot before, CrashBot after) throws Exception {
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());
        final Map<Integer, Long> expected = counts(before.bag());
        Map<Integer, Long> actual;
        List<Long> payments;
        do {
            actual = counts(after.bag());
            payments = sumsOfLastPayments(connection, after.account());
        } while (!actual.equals(counts(after.bag())));
        final long more = actual.getOrDefault(SeededItems.ADENA, 0L) - expected.getOrDefault(SeededItems.ADENA, 0L);
        if (more > 0) {
            assertThat(payments)
                    .as("adena %s got for its mails while it was away", after.account())
                    .contains(more);
            expected.merge(SeededItems.ADENA, more, Long::sum);
        }
        assertThat(actual)
                .as("the bag of %s after the login, expected as its client saw it before", after.account())
                .isEqualTo(expected);
    }

    /** What it got for its last mail, for the last two, and so on. */
    private static List<Long> sumsOfLastPayments(Connection connection, String sender) throws SQLException {
        final List<Long> sums = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
            SELECT sum(cod_adena) OVER (ORDER BY settled_at DESC, id)
            FROM game.mails WHERE sender_name = ? AND attachments = 'RECEIVED' AND cod_adena IS NOT NULL
            """)) {
            statement.setString(1, sender);
            try (ResultSet row = statement.executeQuery()) {
                while (row.next()) {
                    sums.add(row.getLong(1));
                }
            }
        }
        return sums;
    }

    private static void exchange(EventLoop loop, List<CrashBot> partners, Callable<Boolean> done) throws Exception {
        requestTrade(loop, partners.getFirst(), partners.getLast());
        awaitExchange(loop, partners.getFirst(), partners.getLast(), done);
    }

    private List<CrashBot> atRest(EventLoop loop, List<CrashBot> bots) throws Exception {
        return atRest(loop, bots, 2);
    }

    private List<CrashBot> atRest(EventLoop loop, List<CrashBot> bots, int count) throws Exception {
        final List<CrashBot> picked = pick(loop, bots, count);
        loop.submit(() -> picked.forEach(CrashBot::rest)).sync();
        awaitIdle(loop, picked);
        return picked;
    }

    /** The first of them has an item to give away: a bot that is picked by chance may have none left. */
    private List<CrashBot> atRestWithAnItem(EventLoop loop, List<CrashBot> bots, int count) throws Exception {
        final List<CrashBot> all = mayLeave(loop, bots);
        loop.submit(() -> all.forEach(CrashBot::rest)).sync();
        awaitIdle(loop, all);
        Collections.shuffle(all, random);
        final CrashBot first = withAnItem(all);
        all.remove(first);
        all.addFirst(first);
        final List<CrashBot> picked = List.copyOf(all.subList(0, count));
        final List<CrashBot> others = List.copyOf(all.subList(count, all.size()));
        loop.submit(() -> others.forEach(CrashBot::wakeUp)).sync();
        return picked;
    }

    private List<CrashBot> pick(EventLoop loop, List<CrashBot> bots, int count) throws Exception {
        final List<CrashBot> picked = mayLeave(loop, bots);
        while (picked.size() > count) {
            picked.remove(random.nextInt(picked.size()));
        }
        assertThat(picked).as("bots that may leave").hasSize(count);
        return picked;
    }

    /** Not the owners of pets, who have a scene of their own, nor the crafter. */
    private List<CrashBot> mayLeave(EventLoop loop, List<CrashBot> bots) throws Exception {
        return new ArrayList<>(playing(loop, bots).stream()
                .filter(bot -> names.indexOf(bot.account()) >= SeededItems.PET_OWNERS && !isCrafter(bot.account()))
                .toList());
    }

    /** For the server both hold the item then, until it learns that the mail was sent; the saves of the round follow. */
    private void receiveBeforeTheSenderIsTold(
            Connection connection, EventLoop loop, List<CrashBot> bots, Journal journal) throws Exception {
        final CrashBot sender = withAnItem(bots);
        final CrashBot receiver =
                bots.stream().filter(bot -> bot != sender).findFirst().orElseThrow();
        LateCommits.delayMailOf(connection, sender.account());
        sendMail(loop, sender, receiver, journal, () -> LateCommits.isMailLate(connection));
        final int mailed = loop.submit(sender::mailed).get();
        receive(loop, receiver, mailed, journal);
        assertThat(loop.submit(sender::waitsForMail).get())
                .as("%s took the item before %s was told that the mail was sent", receiver.account(), sender.account())
                .isTrue();
        await(
                "an answer to the late mail",
                () -> !loop.submit(sender::waitsForMail).get());
        // The bag may follow the answer, and the sender would begin with an item it no longer has.
        await(
                sender.account() + " no longer sees the item it sent",
                () -> sender.bag().values().stream().noneMatch(item -> item.templateId() == mailed));
    }

    /** The bot does not play. */
    private static void receive(EventLoop loop, CrashBot receiver, int mailed, Journal journal) throws Exception {
        await("a mail with item " + mailed + " for " + receiver.account(), () -> {
            loop.submit(receiver::askForReceived).sync();
            TimeUnit.MILLISECONDS.sleep(MAIL_LIST_PAUSE.toMillis());
            return letterOf(receiver, mailed).isPresent();
        });
        final Letter letter = letterOf(receiver, mailed).orElseThrow();
        untilAccepted(receiver.account(), () -> {
            loop.submit(() -> receiver.takeItemsOf(letter, journal)).sync();
            await(
                    receiver.account() + " has the item of the mail, or is busy",
                    () -> has(receiver, mailed)
                            || loop.submit(receiver::isRefusedAsBusy).get());
            return has(receiver, mailed);
        });
    }

    /** Templates of its items that do not stack. */
    private List<Integer> wholeItems(CrashBot bot) {
        return bot.bag().values().stream()
                .map(HeldItem::templateId)
                .filter(items.wholeTemplates()::contains)
                .toList();
    }

    private static boolean has(CrashBot bot, int templateId) {
        return bot.bag().values().stream().anyMatch(item -> item.templateId() == templateId);
    }

    private static Optional<Letter> letterOf(CrashBot receiver, int templateId) {
        final List<Letter> letters = receiver.received();
        return letters == null
                ? Optional.empty()
                : letters.stream()
                        .filter(letter -> letter.templateId() == templateId)
                        .findFirst();
    }

    /** The bots may have emptied every mailbox before the last kill. */
    private void sendAMailNobodyTakes(Connection connection, EventLoop loop, List<CrashBot> bots) throws Exception {
        final CrashBot sender = withAnItem(bots);
        final CrashBot receiver =
                bots.stream().filter(bot -> bot != sender).findFirst().orElseThrow();
        final Journal journal = new Journal(InstantSource.system(), holders(connection));
        sendMail(
                loop,
                sender,
                receiver,
                journal,
                () -> loop.submit(sender::mailAnswer).get().equals(CrashBot.MAIL_ACCEPTED));
    }

    /**
     * Of two bots that do not play. Sent once more while the sender is being saved, when the server refuses it.
     *
     * @param underWay whether the server has taken the mail
     */
    private static void sendMail(
            EventLoop loop, CrashBot sender, CrashBot receiver, Journal journal, Callable<Boolean> underWay)
            throws Exception {
        untilAccepted(sender.account(), () -> {
            loop.submit(() -> sender.mailTo(receiver, journal)).sync();
            final Callable<Boolean> refused =
                    () -> loop.submit(sender::mailAnswer).get() == MailClient.SENDER_BUSY;
            await(
                    "the mail of " + sender.account() + " is under way",
                    () -> underWay.call() || refused.call()
                            ? ""
                            : "the last answer is "
                                    + loop.submit(sender::mailAnswer).get(),
                    String::isEmpty);
            return !refused.call();
        });
    }

    private static void assertMailShown(Connection connection, List<CrashBot> bots) throws Exception {
        final String accounts = bots.stream().map(CrashBot::account).collect(Collectors.joining("', '"));
        final Map<String, List<Integer>> stored = new HashMap<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT receiver_name, subject FROM game.mails
                    WHERE attachments = 'ATTACHED' AND receiver_name IN ('%s')
                    """.formatted(accounts))) {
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

    /** Whether the bots play long enough for one of them to have done so. */
    private static boolean sendsFreight(Round round) {
        return !round.lateCommits()
                && !isSiege(round)
                && !Set.of(OPEN_COMMIT, CASTLE_BIDS, CASTLE_ENDS, CASTLE_LORD).contains(round);
    }

    private void assertFreightShown(Connection connection, EventLoop loop, List<Round> rounds) throws Exception {
        final P267Protocol protocol = protocol(servers.loginPort(), servers.serverId());
        final List<TownClient> receivers = new ArrayList<>();
        for (String name : names) {
            final TownClient receiver = new TownClient(loop, name, null, 1);
            receiver.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            receivers.add(receiver);
        }
        TimeUnit.MILLISECONDS.sleep(SETTLE.toMillis());
        if (rounds.stream().anyMatch(CrashRunTest::sendsFreight)) {
            assertThat(storedFreight(connection)).as("FREIGHT").isNotEmpty();
        }
        assertShelvesShown(
                connection, receivers, Window.FREIGHT_WITHDRAW, "FREIGHT", receiver -> receiverOf(receiver.account()));
    }

    private <T extends TownClient> void assertShelvesShown(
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
        awaitNoBackend(connection);
    }

    /** One may still be at the last commit it was sent. */
    private void awaitNoBackend(Connection connection) throws Exception {
        while (count(connection, """
            SELECT count(*) FROM pg_stat_activity WHERE application_name = 'game'
            """) > 0) {
            TimeUnit.MILLISECONDS.sleep(50);
        }
    }

    /** A save says so, which may take a save window after the login. */
    private static void awaitInTheGame(Connection connection, List<String> characters) throws Exception {
        awaitOnlineStatus(connection, characters, "ONLINE");
    }

    /** Nobody enters these characters meanwhile, so what their last save says stays. */
    private static void awaitOutOfTheGame(Connection connection, List<String> characters) throws Exception {
        awaitOnlineStatus(connection, characters, "OFFLINE");
    }

    private static void awaitOnlineStatus(Connection connection, List<String> characters, String status)
            throws Exception {
        await(
                "stored as " + status,
                () -> {
                    final List<String> others = new ArrayList<>();
                    try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT name FROM game.characters WHERE name = ANY (?) AND online_status <> ?")) {
                        statement.setArray(1, connection.createArrayOf("text", characters.toArray()));
                        statement.setString(2, status);
                        try (ResultSet rows = statement.executeQuery()) {
                            while (rows.next()) {
                                others.add(rows.getString(1));
                            }
                        }
                    }
                    return others;
                },
                List::isEmpty);
    }

    /** From the stream, for the next login may overwrite the row before anybody reads it. */
    private long savesOutOfTheGame(Connection connection, UUID characterId) throws Exception {
        commits.drain(connection);
        final AtomicLong saves = new AtomicLong();
        commits.forEach(commit -> commit.changes().stream()
                .filter(change -> change.table().equals("game.characters")
                        && characterId.toString().equals(change.columns().get("id"))
                        && "OFFLINE".equals(change.columns().get("online_status")))
                .forEach(_ -> saves.incrementAndGet()));
        return saves.get();
    }

    private ItemLaws assertItemLaws(Connection connection) throws SQLException, IOException {
        commits.drain(connection);
        final ItemLaws laws = items.laws();
        final LearningLaws learning = new LearningLaws(LearnClient.NAME, classPrices, clanPrices);
        final ShopLaws shopping = new ShopLaws(Set.copyOf(ShopClient.NAMES), shopGoods);
        final SubclassLaws classes = new SubclassLaws(SubclassClient.NAME, classTrees);
        final LootLaws loot = new LootLaws(LootScenes.TEMPLATES);
        final DeathLaws dying = new DeathLaws(DeathScenes.VICTIM, DeathScenes.THING);
        final ReputationLaws war = new ReputationLaws(DeathScenes.CLANS);
        final EnchantLaws enchants = new EnchantLaws(EnchantClient.NAME);
        final HennaLaws hennas = new HennaLaws(EnchantClient.NAME);
        final SmithLaws forging = new SmithLaws(SmithClient.NAME);
        final CafeLaws cafe = new CafeLaws();
        final AuctionLaws bidding = new AuctionLaws(Set.copyOf(AuctionScenes.NAMES), AuctionScenes.PRIZES);
        final HallLaws sale = new HallLaws(Set.copyOf(HallScenes.NAMES), HallScenes.HALLS, HallScenes.LEASE);
        final LordLaws ruling = new LordLaws(LordScenes.NAMES, LordScenes.CASTLE);
        final BadgeLaws badges = new BadgeLaws();
        final MallLaws buying = new MallLaws();
        final ClanLaws growth = new ClanLaws();
        final CertificateLaws certificates = new CertificateLaws();
        final DeletionLaws deletions = new DeletionLaws(DeletionScenes.DOOMED);
        final LeaseLaws leases = new LeaseLaws(LeaseScenes.LEADERS);
        final ErrandLaws running = new ErrandLaws();
        final RegistrationLaws registration = new RegistrationLaws(
                RegistrationScenes.OF_THE_FORTRESS,
                RegistrationScenes.FORT,
                RegistrationScenes.OF_THE_HALL,
                RegistrationScenes.HALL);
        final NoviceLaws novices = new NoviceLaws();
        final SupplyLaws using = new SupplyLaws();
        final GiftLaws giving = new GiftLaws();
        final AirshipLaws flying = new AirshipLaws();
        final CurseLaws curse = new CurseLaws();
        final SiegeLaws besieging = new SiegeLaws(SiegeClient.CASTLE);
        final TerritoryLaws fighting = new TerritoryLaws();
        final FortSiegeLaws storming = new FortSiegeLaws(FortScenes.FORT);
        final FlagWarLaws flags = new FlagWarLaws(FortScenes.HALL);
        commits.forEach(commit -> {
            dying.accept(commit);
            war.accept(commit);
            loot.accept(commit);
            laws.accept(certificates.accept(curse.accept(growth.accept(buying.accept(badges.accept(ruling.accept(
                    sale.accept(bidding.accept(forging.accept(hennas.accept(shopping.accept(deletions.accept(
                            leases.accept(running.accept(registration.accept(using.accept(commit)))))))))))))))));
            learning.accept(commit);
            classes.accept(commit);
            enchants.accept(commit);
            cafe.accept(commit);
            besieging.accept(commit);
            fighting.accept(commit);
            storming.accept(commit);
            flags.accept(commit);
            novices.accept(commit);
            giving.accept(commit);
            flying.accept(commit);
        });
        log.info("{} commits checked, {} items removed by starts", laws.checked(), laws.removedByStarts());
        assertThat(laws.violation()).as("the item laws").isEmpty();
        assertThat(learning.hasBegun())
                .as("the laws of learning know the beginning")
                .isTrue();
        assertThat(learning.violation()).as("the laws of learning").isEmpty();
        assertThat(shopping.hasBegun())
                .as("the laws of the shop know the beginning")
                .isTrue();
        assertThat(shopping.violation()).as("the laws of the shop").isEmpty();
        assertThat(classes.hasBegun())
                .as("the laws of the classes know the beginning")
                .isTrue();
        assertThat(classes.violation()).as("the laws of the classes").isEmpty();
        assertThat(dying.violation()).as("the laws of a death").isEmpty();
        assertThat(loot.violation()).as("the laws of loot").isEmpty();
        assertThat(dying.deaths()).as("deaths the laws have seen").isGreaterThanOrEqualTo(wholeDeaths);
        log.info("{} deaths and {} resurrections stored", dying.deaths(), dying.resurrections());
        assertThat(enchants.hasBegun())
                .as("the laws of enchanting know the beginning")
                .isTrue();
        assertThat(enchants.violation()).as("the laws of enchanting").isEmpty();
        assertThat(hennas.hasBegun())
                .as("the laws of hennas know the beginning")
                .isTrue();
        assertThat(hennas.violation()).as("the laws of hennas").isEmpty();
        assertThat(war.violation()).as("the points of two clans at war").isEmpty();
        assertThat(wholeDeaths == 0 || war.moves() > 0)
                .as("points have moved between the clans at war")
                .isTrue();
        log.info("{} commits have moved points between the clans at war", war.moves());
        assertThat(cafe.violation()).as("the points of the PC cafe").isEmpty();
        cafePoints = cafe.most();
        assertThat(forging.hasBegun())
                .as("the laws of the smith know the beginning")
                .isTrue();
        assertThat(forging.violation()).as("the laws of the smith").isEmpty();
        assertThat(bidding.hasBegun())
                .as("the laws of the auctions know the beginning")
                .isTrue();
        assertThat(bidding.violation()).as("the laws of the auctions").isEmpty();
        assertThat(sale.hasBegun())
                .as("the laws of the hall know the beginning")
                .isTrue();
        assertThat(sale.violation()).as("the laws of the hall").isEmpty();
        log.info("{} auctions of items have ended, {} halls are sold", bidding.ended(), sale.sold());
        assertThat(ruling.hasBegun())
                .as("the laws of the lord know the beginning")
                .isTrue();
        assertThat(ruling.violation()).as("the laws of the lord").isEmpty();
        log.info(
                "{} gates and functions of the castle are paid for, {} commits have exchanged Blood Alliances, {} periods of its"
                        + " manor have begun",
                ruling.purchases(),
                ruling.exchanges(),
                ruling.periods());
        assertThat(badges.hasBegun())
                .as("the laws of the badges know the beginning")
                .isTrue();
        assertThat(badges.violation()).as("the laws of the badges").isEmpty();
        log.info("The badges for the war were given in {} commits", badges.payments());
        assertThat(buying.hasBegun())
                .as("the laws of the item mall know the beginning")
                .isTrue();
        assertThat(buying.violation()).as("the laws of the item mall").isEmpty();
        log.info("{} purchases in the item mall, {} days of premium", buying.purchases(), buying.days());
        assertThat(growth.hasBegun())
                .as("the laws of a growing clan know the beginning")
                .isTrue();
        assertThat(growth.violation()).as("the laws of a growing clan").isEmpty();
        log.info("A clan has grown {} levels", growth.growths());
        assertThat(deletions.violation()).as("the laws of a deletion").isEmpty();
        charactersDeleted = deletions.deleted();
        log.info("{} characters are deleted", charactersDeleted);
        assertThat(registration.hasBegun())
                .as("the laws of registrations know the beginning")
                .isTrue();
        assertThat(registration.violation()).as("the laws of registrations").isEmpty();
        log.info("Registered for a siege: {}", registration.registered());
        assertThat(giving.hasBegun())
                .as("the laws of dimensional items know the beginning")
                .isTrue();
        assertThat(giving.violation()).as("the laws of dimensional items").isEmpty();
        giftsTaken = giving.deliveries() > 0 && giving.emptied() > 0;
        log.info("Dimensional items taken in {} commits, {} lines to the end", giving.deliveries(), giving.emptied());
        assertThat(flying.hasBegun())
                .as("the laws of an airship know the beginning")
                .isTrue();
        assertThat(flying.violation()).as("the laws of an airship").isEmpty();
        airshipsPaid = flying.summons();
        airshipsPutAway = flying.putAway();
        log.info("{} airships paid for, {} put away", airshipsPaid, airshipsPutAway);
        assertThat(using.hasBegun())
                .as("the laws of supplies know the beginning")
                .isTrue();
        assertThat(using.violation()).as("the laws of supplies").isEmpty();
        kindsOfSupplies = using.deeds().size();
        log.info("Used up: {}", using.deeds());
        assertThat(novices.violation()).as("the laws of a novice").isEmpty();
        log.info("A novice has its coupons: {}", novices.areGiven());
        assertThat(running.hasBegun())
                .as("the laws of errands know the beginning")
                .isTrue();
        assertThat(running.violation()).as("the laws of errands").isEmpty();
        errandsDone = running.journeys() > 0 && running.transfers() > 0 && running.exchanges() > 0;
        log.info(
                "A dwarf was transferred {} times, commits: {} with a teleport, {} with a coupon",
                running.transfers(),
                running.journeys(),
                running.exchanges());
        assertThat(leases.violation()).as("the laws of functions").isEmpty();
        chargedFunctions = leases;
        log.info("Commits that paid for the functions of a hall and a fortress: {}", leases.payments());
        assertThat(certificates.hasBegun())
                .as("the laws of certificates know the beginning")
                .isTrue();
        assertThat(certificates.violation()).as("the laws of certificates").isEmpty();
        skillsOfCertificates = certificates.skills();
        cancelledCertificates = certificates.cancellations();
        log.info("{} certificates given for skills, {} cancellations", skillsOfCertificates, cancelledCertificates);
        assertThat(curse.hasBegun())
                .as("the laws of a cursed weapon know the beginning")
                .isTrue();
        assertThat(curse.violation()).as("the laws of a cursed weapon").isEmpty();
        log.info("A cursed weapon was stored with its holder {} times", curse.curses());
        assertThat(besieging.violation()).as("the laws of a siege").isEmpty();
        siegesEnded = besieging.ends();
        castlesTaken = besieging.newOwners();
        log.info("{} sieges have ended, {} castles were taken in one", siegesEnded, castlesTaken);
        assertThat(fighting.violation()).as("the laws of a territory war").isEmpty();
        warsEnded = fighting.ends();
        log.info("{} territory wars have ended", warsEnded);
        assertThat(storming.violation()).as("the laws of a fortress siege").isEmpty();
        fortSiegesEnded = storming.ends();
        assertThat(flags.violation()).as("the laws of a war of the flags").isEmpty();
        flagWarsEnded = flags.ends();
        log.info("{} sieges of a fortress and {} wars of the flags have ended", fortSiegesEnded, flagWarsEnded);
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

    /** Every error is about the one value, down to the cause of a save that failed. */
    private void assertOnlyRefusedValues(String phase) throws IOException {
        final List<String> others = new ArrayList<>();
        String error = null;
        boolean explained = true;
        for (String line :
                Files.readAllLines(evidence.resolve("game-" + phase + ".log"), StandardCharsets.ISO_8859_1)) {
            if (LOG_LINE.matcher(line).matches()) {
                if (!explained) {
                    others.add(error);
                }
                error = line;
                explained = !ERROR_LINE.matcher(line).matches()
                        || REFUSED_VALUE.matcher(line).matches();
            } else {
                explained |=
                        FAILED_SAVE.matcher(error == null ? "" : error).matches() && line.contains(REFUSING_CONSTRAINT);
            }
        }
        if (!explained) {
            others.add(error);
        }
        assertThat(others).as("errors of the game server in %s", phase).isEmpty();
    }

    /** The next save repairs it, but somebody has deleted a row of an aggregate and its memory does not know: no failure explains that. */
    private void assertNoRowIsGone(String phase) throws IOException {
        try (Stream<String> lines =
                Files.lines(evidence.resolve("game-" + phase + ".log"), StandardCharsets.ISO_8859_1)) {
            assertThat(lines.filter(line -> ROW_IS_GONE.matcher(line).matches()))
                    .as("saves of %s that updated a row that was gone", phase)
                    .isEmpty();
        }
    }

    private void assertNoErrors(String phase) throws IOException {
        assertThat(errors(phase)).as("errors of the game server in %s", phase).isEmpty();
        // It is tried again and goes through, but no two saves write one row when nothing fails.
        try (Stream<String> lines =
                Files.lines(evidence.resolve("game-" + phase + ".log"), StandardCharsets.ISO_8859_1)) {
            assertThat(lines.filter(line -> line.contains("lost a row to another save")))
                    .as("saves of %s that wrote a row another save had written", phase)
                    .isEmpty();
        }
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
                .allMatch(line -> Stream.of(FAILED_SAVE, FAILED_MAIL, LOST_CONNECTION, DATABASE_AWAY)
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

    /** In every log of the game server, at any level and also below an error that is allowed. */
    private void assertNoBrokenAssertion() throws IOException {
        final List<String> broken = new ArrayList<>();
        try (Stream<Path> logs = Files.list(evidence)) {
            for (Path file : logs.filter(log -> log.getFileName().toString().startsWith("game-"))
                    .sorted()
                    .toList()) {
                final List<String> lines = Files.readAllLines(file, StandardCharsets.ISO_8859_1);
                for (int line = 0; line < lines.size(); line++) {
                    if (BROKEN_ASSERTION.matcher(lines.get(line)).matches()) {
                        broken.add(file.getFileName() + ":" + (line + 1) + "\n"
                                + String.join(
                                        "\n", lines.subList(line, Math.min(line + LINES_OF_A_PLACE, lines.size()))));
                    }
                }
            }
        }
        assertThat(broken).as("broken assertions of the game server").isEmpty();
    }

    /**
     * By the time on the CPU: how long a pass takes depends on what else this machine does. That none takes 50 ms by the
     * clock is seen on a quiet machine only, with real clients.
     */
    private void assertNoPassTooMuch() throws IOException {
        final List<String> tooMuch = new ArrayList<>();
        try (Stream<Path> logs = Files.list(evidence)) {
            for (Path file : logs.filter(log -> log.getFileName().toString().startsWith("game-"))
                    .sorted()
                    .toList()) {
                final List<String> lines = Files.readAllLines(file, StandardCharsets.ISO_8859_1);
                final List<String> open = lines.stream()
                        .dropWhile(line -> !line.contains(PORT_IS_OPEN))
                        .toList();
                assertThat(open)
                        .as("what %s says once the port is open", file.getFileName())
                        .isNotEmpty();
                open.stream()
                        .filter(line -> LongPassLine.cpuMillis(line).orElse(0) > MAX_CPU_MILLIS_OF_A_PASS)
                        .forEach(line -> tooMuch.add(file.getFileName() + ": " + line));
            }
        }
        assertThat(tooMuch)
                .as(
                        "passes of the world with more than %s ms of work while players may be in the game",
                        MAX_CPU_MILLIS_OF_A_PASS)
                .isEmpty();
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

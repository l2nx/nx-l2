/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.load.app.integration.client.BagClient;
import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.app.integration.client.GroundItem;
import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.bot.intent.AdminCommand;
import app.l2nx.load.bot.intent.AdminTeleport;
import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.protocol.c621.C621Settings;
import app.l2nx.load.protocol.p267.P267Protocol;
import app.l2nx.load.protocol.p557.P557Protocol;
import io.netty.channel.EventLoop;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * A player of protocol 557 and one of High Five on the real servers, with one bag of potions between them. Client and
 * server share the layouts of the packets, so this proves what the server does, not that a real client reads it.
 */
@Tag("servers")
@Tag("servers-fields")
@Execution(ExecutionMode.SAME_THREAD)
@EnabledIfSystemProperty(named = "l2nx.load.test.game-distribution", matches = ".+")
@ResourceLock("spring-boot-logging")
class P557BagTest {
    private static final Duration PATIENCE = Duration.ofSeconds(30);

    private static final int SWORD = 2_369;
    private static final int SHIRT = 1_146;
    private static final int POTION = 1_060;
    private static final int SCROLL = 736;
    private static final int S_GRADE_WEAPON = 6_364;
    private static final int S_GRADE_SCROLL = 959;
    private static final int FIRE_STONE = 9_546;
    private static final int ADENA = 57;
    private static final int WARRIOR = 1;
    private static final int CREATE_ITEM = 172;
    private static final int ARROW_RECIPE = 1;
    private static final int ARROW_RECIPE_ITEM = 1_666;
    private static final int STEM = 1_864;
    private static final int STEMS = 4;
    private static final int IRON_ORE = 1_869;
    private static final int ORES = 2;
    private static final int ARROW = 17;
    private static final int ARROWS = 500;
    private static final long PRICE = 100;
    private static final int USE_ITEM = 0x19;
    private static final int OPEN_WORKSHOP = 0xBB;
    private static final int SYMBOL_MAKER = 31_049;
    private static final int STRENGTH_DYE = 4_445;
    private static final int STRENGTH_HENNA = 1;
    private static final int HENNA_FEE = 37_000;

    private final PostgreSQLContainer database = new PostgreSQLContainer(PostgresDatabase.IMAGE);
    private LocalServers servers;

    @BeforeEach
    void start() throws Exception {
        database.start();
        try (Connection connection = database.createConnection("");
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA login");
            statement.execute("CREATE SCHEMA game");
        }
        final Path logs = Files.createTempDirectory(Files.createDirectories(Path.of("build", "p557-bag")), "run");
        servers = new LocalServers(database, database.getDatabaseName(), logs);
        servers.enableGameAssertions();
        servers.configureGame("Player.ini", Map.of("EnchantChanceElementStone", "100"));
        // Two stand beside each other in the middle of a village.
        servers.setGame("l2nx.trade.private-store-distance.from-player", 0);
        servers.setGame("l2nx.trade.private-store-distance.from-npc", 0);
        // The seed profile creates accounts and lets everybody use the commands of a game master.
        servers.startLogin("login", "load,load-seed");
        servers.startGame("game", "load,load-seed");
    }

    @AfterEach
    void stop() throws Exception {
        servers.close();
        database.stop();
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.MINUTES)
    void bag_shouldFollowEveryChange_andBeTheSameAfterALogin() throws Exception {
        final P557Protocol protocol = new P557Protocol(settings());
        try (MultiThreadIoEventLoopGroup group = new MultiThreadIoEventLoopGroup(1, protocol.ioHandlerFactory());
                BagClient player = new BagClient(group.next(), "newcomer", true)) {
            player.enter(protocol);
            until(player, "the first bag", player::isInGame);

            wear(player, SWORD);
            final GameClient neighbour = neighbour(group.next(), player);
            exchangePotions(player, neighbour);

            player.command("create_item " + SCROLL + " 3");
            until(
                    player,
                    "scrolls by the command of a game master",
                    () -> count(player.bag().values(), SCROLL) == 3);

            enchant(player);
            craft(player);
            orderFrom(neighbour, player);
            drawAHenna(player);

            player.destroy(held(player, SHIRT).objectId(), 1);
            until(player, "the shirt destroyed", () -> count(player.bag().values(), SHIRT) == 0);

            final Map<Integer, HeldItem> before = Map.copyOf(player.bag());
            final Map<Integer, Integer> attributes = Map.copyOf(player.attributes());
            player.leave();
            await("the player gone").atMost(PATIENCE).until(player::hasLeft);
            try (BagClient back = new BagClient(group.next(), "newcomer", false)) {
                back.enter(protocol);
                until(back, "the bag after the login", back::isInGame);

                assertThat(back.bag()).isEqualTo(before);
                assertThat(back.attributes()).isEqualTo(attributes);
                until(back, "the henna after the login", () -> back.hennas().equals(List.of(STRENGTH_HENNA)));
            }
        }
    }

    private static void wear(BagClient player, int template) {
        final HeldItem worn = held(player, template);
        assertThat(worn.equipped()).as("a new character wears it").isTrue();

        player.use(worn.objectId());
        until(player, "taken off", () -> !held(player, template).equipped());
        player.use(worn.objectId());
        until(player, "worn again", () -> held(player, template).equipped());
    }

    private static void exchangePotions(BagClient player, GameClient neighbour) {
        neighbour.send(new AdminCommand("create_item " + POTION + " 10"));
        until(player, "potions of the neighbour", () -> count(neighbour.bag().values(), POTION) == 10);

        neighbour.drop(held(neighbour.bag().values(), POTION).objectId(), 10);
        until(player, "the potions on the ground", () -> lying(player.ground().values()) != null);
        final int dropped = lying(player.ground().values()).objectId();
        player.click(dropped);
        until(player, "picked up", () -> count(player.bag().values(), POTION) == 10);
        until(player, "nothing left there", () -> !player.ground().containsKey(dropped));

        player.use(held(player, POTION).objectId());
        until(player, "one drunk", () -> count(player.bag().values(), POTION) == 9);

        player.drop(held(player, POTION).objectId(), 4);
        until(player, "a part dropped", () -> count(player.bag().values(), POTION) == 5);
        until(
                player,
                "seen by the neighbour",
                () -> neighbour.ground().values().stream()
                        .anyMatch(item -> (item.templateId() == POTION) && (item.objectId() != dropped)));
    }

    /** The server refuses an enchant within half a second of the last one, or of the scroll put in. */
    private static void rest() {
        await("the rest between two enchants").pollDelay(Duration.ofMillis(700)).until(() -> true);
    }

    /** The first three levels of a weapon never fail, and {@link #start} lets no stone fail. */
    private static void enchant(BagClient player) {
        player.command("create_item " + S_GRADE_WEAPON + " 1");
        player.command("create_item " + S_GRADE_SCROLL + " 2");
        player.command("create_item " + FIRE_STONE + " 5");
        until(player, "a weapon, a scroll and stones", () -> count(player.bag().values(), FIRE_STONE) == 5);
        final int weapon = held(player, S_GRADE_WEAPON).objectId();

        player.use(held(player, S_GRADE_SCROLL).objectId());
        until(player, "the window of the scroll", player::isScrollWindowOpen);
        player.putIntoTheScrollWindow(weapon);
        until(player, "the weapon in it", () -> player.itemToEnchant() == weapon);
        player.enchant(weapon);
        until(player, "enchanted", () -> held(player, S_GRADE_WEAPON).enchantLevel() == 1);

        rest();
        player.putIntoTheScrollWindow(weapon);
        player.enchant(weapon);
        until(
                player,
                "enchanted again in the same window",
                () -> held(player, S_GRADE_WEAPON).enchantLevel() == 2);
        until(player, "the scrolls gone", () -> count(player.bag().values(), S_GRADE_SCROLL) == 0);

        player.command("create_item " + S_GRADE_SCROLL + " 1");
        until(player, "a new scroll", () -> count(player.bag().values(), S_GRADE_SCROLL) == 1);
        final int scroll = held(player, S_GRADE_SCROLL).objectId();
        player.putScroll(scroll);
        until(player, "the new scroll in the window", () -> player.scrollInTheWindow() == scroll);
        rest();
        player.putIntoTheScrollWindow(weapon);
        player.enchant(weapon);
        until(player, "enchanted with it", () -> held(player, S_GRADE_WEAPON).enchantLevel() == 3);

        player.use(held(player, FIRE_STONE).objectId());
        until(player, "the window of the stone", () -> player.itemsForTheStone().contains(weapon));
        player.addAttribute(weapon, 3);
        until(player, "three stones gone", () -> count(player.bag().values(), FIRE_STONE) == 2);
        // The first stone gives 20, each other 5.
        until(player, "the attribute", () -> player.attributes().getOrDefault(weapon, 0) == 30);
    }

    /** Several pieces at once, of which each takes its own materials and MP. */
    private static void craft(BagClient player) {
        player.click(player.objectId());
        until(player, "itself as the target", () -> player.target() == player.objectId());
        player.command("set_level 40");
        player.command("heal");
        player.command("setskill " + CREATE_ITEM + " 1");
        player.command("create_item " + ARROW_RECIPE_ITEM + " 1");
        player.command("create_item " + STEM + " " + 5 * STEMS);
        player.command("create_item " + IRON_ORE + " " + 5 * ORES);
        until(player, "the materials", () -> count(player.bag().values(), IRON_ORE) == 5 * ORES);
        player.use(held(player, ARROW_RECIPE_ITEM).objectId());
        until(player, "the recipe learned", () -> count(player.bag().values(), ARROW_RECIPE_ITEM) == 0);

        // The sixth has no materials.
        player.craft(ARROW_RECIPE, 6);

        until(player, "five pieces", () -> count(player.bag().values(), ARROW) == 5 * ARROWS);
        assertThat(count(player.bag().values(), STEM)).isZero();
        assertThat(count(player.bag().values(), IRON_ORE)).isZero();
    }

    /** The neighbour keeps a workshop with a client of High Five. */
    private static void orderFrom(GameClient neighbour, BagClient player) {
        neighbour.click(neighbour.objectId());
        neighbour.send(new AdminCommand("set_level 40"));
        neighbour.send(new AdminCommand("heal"));
        neighbour.send(new AdminCommand("setskill " + CREATE_ITEM + " 1"));
        neighbour.send(new AdminCommand("create_item " + ARROW_RECIPE_ITEM + " 1"));
        until(player, "a recipe for the neighbour", () -> count(neighbour.bag().values(), ARROW_RECIPE_ITEM) == 1);
        neighbour.write(out -> out.writeByte(USE_ITEM)
                .writeIntLE(held(neighbour.bag().values(), ARROW_RECIPE_ITEM).objectId())
                .writeIntLE(0));
        until(player, "its recipe learned", () -> count(neighbour.bag().values(), ARROW_RECIPE_ITEM) == 0);
        neighbour.write(out -> out.writeByte(OPEN_WORKSHOP)
                .writeIntLE(1)
                .writeIntLE(ARROW_RECIPE)
                .writeLongLE(PRICE));
        until(player, "the sign of its workshop", () -> player.workshop() == neighbour.objectId());
        player.command("create_item " + STEM + " " + 3 * STEMS);
        player.command("create_item " + IRON_ORE + " " + 3 * ORES);
        player.command("create_item " + ADENA + " 1000");
        until(
                player,
                "materials for three",
                () -> count(player.bag().values(), IRON_ORE) == 3 * ORES
                        && count(player.bag().values(), ADENA) >= 1_000);
        final long adena = count(player.bag().values(), ADENA);
        final long income = count(neighbour.bag().values(), ADENA);

        player.order(neighbour.objectId(), ARROW_RECIPE, PRICE, 3);

        until(player, "three pieces more", () -> count(player.bag().values(), ARROW) == 8 * ARROWS);
        assertThat(count(player.bag().values(), ADENA)).isEqualTo(adena - 3 * PRICE);
        until(player, "paid", () -> count(neighbour.bag().values(), ADENA) == income + 3 * PRICE);
    }

    /** A symbol maker beside the player; a warrior of level 40 may wear the henna. */
    private static void drawAHenna(BagClient player) {
        player.click(player.objectId());
        until(player, "itself as the target", () -> player.target() == player.objectId());
        player.command("setclass " + WARRIOR);
        player.command("set_level 40");
        player.command("create_item " + STRENGTH_DYE + " 10");
        player.command("create_item " + ADENA + " 50000");
        player.command("spawn " + SYMBOL_MAKER);
        until(
                player,
                "dyes and adena",
                () -> count(player.bag().values(), STRENGTH_DYE) == 10
                        && count(player.bag().values(), ADENA) >= 50_000);
        until(player, "the symbol maker", () -> player.npc(SYMBOL_MAKER) != null);
        final long adena = count(player.bag().values(), ADENA);

        // The first click selects, the next one talks; one that comes too soon after the last is dropped.
        await("its page").atMost(PATIENCE).pollInterval(Duration.ofMillis(500)).until(() -> {
            player.click(player.npc(SYMBOL_MAKER));
            return player.talkingNpc() == player.npc(SYMBOL_MAKER);
        });
        player.follow("Script SymbolMaker Draw");
        until(player, "the hennas it draws", player::isHennaOffered);
        player.drawHenna(STRENGTH_HENNA);
        until(player, "the henna", () -> player.hennas().equals(List.of(STRENGTH_HENNA)));
        until(
                player,
                "its price",
                () -> count(player.bag().values(), STRENGTH_DYE) == 0
                        && count(player.bag().values(), ADENA) == adena - HENNA_FEE);
    }

    /** Stands where the player does: new characters begin at different places of the village. */
    private GameClient neighbour(EventLoop loop, BagClient player) throws Exception {
        final GameClient neighbour = new GameClient(
                loop,
                "neighbour",
                "neighbour",
                CreateCharacter.builder().name("neighbour").build(),
                0);
        neighbour.enter(new P267Protocol(settings())).get(PATIENCE.toSeconds(), TimeUnit.SECONDS);
        neighbour.send(new AdminTeleport(player.position()));
        until(player, "the neighbour beside", () -> isBeside(neighbour, player));
        return neighbour;
    }

    private static boolean isBeside(GameClient neighbour, BagClient player) {
        return (Math.abs(neighbour.position().x() - player.position().x()) < 50)
                && (Math.abs(neighbour.position().y() - player.position().y()) < 50);
    }

    private static void until(BagClient player, String what, BooleanSupplier reached) {
        await(what).atMost(PATIENCE).until(() -> {
            player.assertPlaying();
            return reached.getAsBoolean();
        });
    }

    private static HeldItem held(BagClient player, int template) {
        return held(player.bag().values(), template);
    }

    private static HeldItem held(Collection<HeldItem> bag, int template) {
        return bag.stream()
                .filter(item -> item.templateId() == template)
                .findFirst()
                .orElseThrow(() -> new AssertionError("no item " + template + " in " + bag));
    }

    private static long count(Collection<HeldItem> bag, int template) {
        return bag.stream()
                .filter(item -> item.templateId() == template)
                .mapToLong(HeldItem::count)
                .sum();
    }

    private static GroundItem lying(Collection<GroundItem> ground) {
        return ground.stream()
                .filter(item -> item.templateId() == POTION)
                .findFirst()
                .orElse(null);
    }

    private C621Settings settings() {
        return C621Settings.builder()
                .login(new InetSocketAddress("127.0.0.1", servers.loginPort()))
                .serverId(servers.serverId())
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.boot.integration.recording.RecordedFight;
import app.l2nx.highfive.boot.integration.recording.RelationScenes;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.ConfigReload;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.AccessRight;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SpawnData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.PlayerWorldEntry;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.event.WorldEvent;
import app.l2nx.highfive.handler.ActionClickHandler;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.html.DialogAction.TalkToScript;
import app.l2nx.highfive.html.DialogLinks;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.SoulCrystal;
import app.l2nx.highfive.item.SoulCrystals;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.ListenerRegisterType;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.network.UnconnectedClients;
import app.l2nx.highfive.network.protocol.text.TextFiles;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.reload.Reload;
import app.l2nx.highfive.reload.Reloads;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.ClanPlace;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValues;
import app.l2nx.highfive.script.model.ScriptValueName;
import app.l2nx.highfive.script.model.ScriptValues;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.shop.BuyListData;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.util.ReflectionTestUtils;

/** What scripts, their stored values and the files of the server do on a started one. */
abstract class ScriptScenes extends HighFiveServerTest {
    /** The client of a player in a scene has no loading screen to come back from. */
    private static void stand(Player player, Location place) {
        player.teleToLocation(place, 0, 0);
        player.onTeleported();
    }

    private static final Duration SECOND = Duration.ofSeconds(1);

    private void begin(String event) {
        assertThat(context.getBean(EventStarts.class).begin(event))
                .as("why it does not begin")
                .isNull();
    }

    /** Of the largest size: as many players as one takes, each with a servitor. */
    @Nested
    @Order(3)
    class EventsOfTheArena {
        private static final Game TEAM_VS_TEAM = new Game("TvT", 70_010, Duration.ofMinutes(10));
        private static final Game DEATHMATCH = new Game("Deathmatch", 70_011, Duration.ofMinutes(1));
        private static final int SERVITOR = 14_111;
        private static final long PRIZE = 100_000;
        private static final Location MIDDLE = new Location(149_491, 46_722, -3_416);
        private static final Location AFTERWARDS = new Location(83_425, 148_585, -3_406);
        private static final Duration UNTIL_THE_ARENA_HAS_CLOSED = Duration.ofSeconds(25);
        private static final List<String> PLAYERS =
                IntStream.range(0, 24).mapToObj(number -> "fighter" + number).toList();

        private record Game(String name, int manager, Duration signUp) {}

        /** The first goes its whole way, the second is cancelled. */
        @Test
        void twoMatchesWithSides_shouldBePlayed_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(passes -> play(fight -> {
                playAMatch(fight, passes);
                cancelAMatch(fight, passes);
            }));
        }

        @Test
        void matchWithoutSides_shouldBePlayed_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(passes -> play(fight -> {
                enterTheArena(fight, passes, DEATHMATCH);
                fight.play(Duration.ofSeconds(17));
                watch(fight, passes, "the fight begins", Duration.ofSeconds(3), () -> {});
                fight.play(Duration.ofSeconds(177));
                watch(fight, passes, "the fight ends", Duration.ofSeconds(3), () -> {});
                watch(fight, passes, "the way home", UNTIL_THE_ARENA_HAS_CLOSED, () -> {});
                requireEverybodyInGiran(fight);
            }));
        }

        private void play(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stageForMeasuring(context, StatScenario::player, 7, fight -> {
                fight.act(() -> PLAYERS.forEach(name -> comeToGiran(fight, name)));
                try {
                    scene.accept(fight);
                } finally {
                    fight.act(() -> {
                        Stream.of(TEAM_VS_TEAM, DEATHMATCH)
                                .forEach(game ->
                                        context.getBean(EventStarts.class).cancel(game.name));
                        players(fight).forEach(player -> {
                            InstanceManager.getInstance().destroyInstance(player.getInstanceId());
                            forget(player);
                        });
                    });
                }
            }));
        }

        private static void comeToGiran(RecordedFight fight, String name) {
            final Player player = fight.player(name, PlayerClass.WARLORD, 85, 0);
            final Servitor servitor = new Servitor(NpcData.getInstance().getTemplate(SERVITOR), player);
            player.setPet(servitor);
            fight.place("servitor of " + name, servitor, 0);
            player.teleToLocation(AFTERWARDS, 100);
            player.onTeleported();
        }

        private void playAMatch(RecordedFight fight, PassWatch passes) {
            enterTheArena(fight, passes, TEAM_VS_TEAM);
            fight.require("there are two sides", () -> ofSide(fight, Team.BLUE).count() == 12);
            fight.require(
                    "each of them in a command channel",
                    () -> players(fight)
                            .allMatch(player ->
                                    player.getParty().getCommandChannel().getMemberCount() == 12));
            fight.play(Duration.ofSeconds(57));
            watch(fight, passes, "the fight begins", Duration.ofSeconds(3), () -> {});
            goToTheMiddle(fight);
            final List<Player> blue = new ArrayList<>();
            final List<Player> red = new ArrayList<>();
            fight.act(() -> {
                ofSide(fight, Team.BLUE).forEach(blue::add);
                ofSide(fight, Team.RED).forEach(red::add);
            });
            final Player dead = red.getFirst();
            watch(fight, passes, "a death", Duration.ofSeconds(12), () -> dead.doDie(blue.getFirst()));
            fight.require("the dead is up again in the own base", () -> !dead.isDead() && !isInTheMiddle(dead));
            goToTheMiddle(fight);
            fight.play(Duration.ofSeconds(1_185));
            watch(fight, passes, "the fight ends", Duration.ofSeconds(3), () -> {});
            fight.require(
                    "those who have won are paid, and nobody else",
                    () -> players(fight).allMatch(player -> player.getAdena() == (blue.contains(player) ? PRIZE : 0)));
            watch(fight, passes, "the way home", UNTIL_THE_ARENA_HAS_CLOSED, () -> {});
            requireEverybodyInGiran(fight);
        }

        private void cancelAMatch(RecordedFight fight, PassWatch passes) {
            enterTheArena(fight, passes, TEAM_VS_TEAM);
            watch(
                    fight,
                    passes,
                    "the match is cancelled",
                    UNTIL_THE_ARENA_HAS_CLOSED,
                    () -> context.getBean(EventStarts.class).cancel(TEAM_VS_TEAM.name));
            requireEverybodyInGiran(fight);
        }

        private void enterTheArena(RecordedFight fight, PassWatch passes, Game game) {
            watch(fight, passes, "the sign-up", SECOND, () -> begin(game.name));
            fight.act(() -> players(fight)
                    .forEach(player -> click(game.name, "Participate", World.getNpc(game.manager), player)));
            fight.play(game.signUp.minusSeconds(2));
            watch(fight, passes, "the arena fills", Duration.ofSeconds(3), () -> {});
            fight.require("everybody is in the arena", () -> players(fight).allMatch(Player::isInInstance));
            fight.require(
                    "and it is the same for all",
                    () -> players(fight)
                                    .mapToInt(Player::getInstanceId)
                                    .distinct()
                                    .count()
                            == 1);
        }

        /** Who stays in a base does nothing and is put out after a while. */
        private static void goToTheMiddle(RecordedFight fight) {
            fight.act(() -> players(fight).forEach(player -> {
                player.setXYZ(MIDDLE);
                player.revalidateZone(true);
            }));
        }

        private static boolean isInTheMiddle(Player player) {
            return player.isInsideRadius2D(MIDDLE, 1_000);
        }

        private static void requireEverybodyInGiran(RecordedFight fight) {
            fight.require(
                    "everybody is in Giran",
                    () -> players(fight)
                            .allMatch(player -> !player.isInInstance() && player.isInsideRadius2D(AFTERWARDS, 1_000)));
            fight.require("without a side", () -> players(fight).allMatch(player -> Teams.of(player) == Team.NONE));
            fight.require("and on no event", () -> players(fight).noneMatch(EventPlayers::isRegistered));
        }

        private static Stream<Player> ofSide(RecordedFight fight, Team side) {
            return players(fight).filter(player -> Teams.of(player) == side);
        }

        private static Stream<Player> players(RecordedFight fight) {
            return PLAYERS.stream().map(fight::creature);
        }

        private static void watch(RecordedFight fight, PassWatch passes, String stage, Duration time, Runnable piece) {
            passes.play(
                    fight,
                    stage,
                    time,
                    piece,
                    () -> players(fight).filter(Player::isTeleporting).forEach(Player::onTeleported));
        }
    }

    /** They come and go in portions, however many they are. */
    @Nested
    @Order(3)
    class EventsOfTheOpenWorld {
        private static final int ELPY = 900_100;
        private static final int SNOWDEN = 900_101;
        private static final int CHEST = 900_102;
        private static final int SHAPE_OF_A_RABBIT = 105;
        private static final int START = 900_103;
        private static final int FINISH = 900_104;
        private static final Location PLACE_OF_START = new Location(18_429, 145_861, -3_090);
        /** In one place, where each of them is seen by all: the time the scene takes grows with their square. */
        private static final int RACERS = 80;

        private static final Duration UNTIL_ALL_HAVE_HAD_THEIR_TURN = Duration.ofSeconds(10);

        @Test
        void elpies_shouldComeAndGo_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(passes -> play("Elpies", fight -> {
                watch(fight, passes, "the elpies come", UNTIL_ALL_HAVE_HAD_THEIR_TURN, () -> begin("Elpies"));
                fight.require("they are a hundred", () -> World.getNpcs(ELPY).size() == 100);
                fight.play(Duration.ofSeconds(109));
                watch(fight, passes, "the elpies go", UNTIL_ALL_HAVE_HAD_THEIR_TURN, () -> {});
                fight.require("all are gone", () -> World.getNpcs(ELPY).isEmpty());
            }));
        }

        @Test
        void rabbits_shouldSearchForTenMinutes_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(passes -> play("Rabbits", fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARLORD, 0));
                watch(fight, passes, "the chests come", UNTIL_ALL_HAVE_HAD_THEIR_TURN, () -> begin("Rabbits"));
                fight.require(
                        "they are hidden",
                        () -> World.getNpcs(CHEST).stream()
                                        .filter(Npc::isInvisible)
                                        .count()
                                == 76);
                fight.act(() -> click("Rabbits", "transform", World.getNpc(SNOWDEN), hero(fight)));
                fight.require("the player is a rabbit", () -> Shapes.idOf(hero(fight)) == SHAPE_OF_A_RABBIT);
                fight.play(Duration.ofSeconds(589));
                watch(fight, passes, "the chests go", UNTIL_ALL_HAVE_HAD_THEIR_TURN, () -> {});
                fight.require(
                        "all are gone",
                        () -> World.getNpcs(CHEST).isEmpty()
                                && World.getNpcs(SNOWDEN).isEmpty());
                fight.require("the player is no rabbit any more", () -> !Shapes.isTransformed(hero(fight)));
            }));
        }

        @Test
        void race_shouldTakeManyRacers_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(passes -> play("Race", fight -> {
                fight.act(() -> IntStream.range(0, RACERS).forEach(number -> comeToTheStart(fight, number)));
                fight.play(UNTIL_ALL_HAVE_HAD_THEIR_TURN);
                watch(fight, passes, "the sign-up", SECOND, () -> begin("Race"));
                fight.act(() -> racers(fight).forEach(racer -> click("Race", "signup", World.getNpc(START), racer)));
                fight.play(Duration.ofSeconds(298));
                watch(fight, passes, "the race starts", UNTIL_ALL_HAVE_HAD_THEIR_TURN, () -> {});
                fight.require("every racer has the shape", () -> racers(fight).allMatch(Shapes::isTransformed));
                watch(
                        fight,
                        passes,
                        "the race is won",
                        UNTIL_ALL_HAVE_HAD_THEIR_TURN,
                        () -> click("Race", "finish", World.getNpc(FINISH), racer(fight, 0)));
                fight.require(
                        "everybody is themselves again", () -> racers(fight).noneMatch(Shapes::isTransformed));
                fight.require(
                        "and at the start",
                        () -> racers(fight).allMatch(racer -> racer.isInsideRadius2D(PLACE_OF_START, 1_000)));
            }));
        }

        private static void comeToTheStart(RecordedFight fight, int number) {
            final Player racer = fight.player("racer" + number, PlayerClass.WARLORD, 0);
            racer.teleToLocation(
                    PLACE_OF_START.getX() - 250 + ((number % 25) * 20),
                    PLACE_OF_START.getY() - 200 + ((number / 25) * 20),
                    PLACE_OF_START.getZ());
            racer.onTeleported();
        }

        private static Stream<Player> racers(RecordedFight fight) {
            return IntStream.range(0, RACERS).mapToObj(number -> racer(fight, number));
        }

        private static Player racer(RecordedFight fight, int number) {
            return fight.creature("racer" + number);
        }

        private void play(String event, Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stageForMeasuring(context, StatScenario::player, 7, fight -> {
                try {
                    scene.accept(fight);
                } finally {
                    fight.act(() -> context.getBean(EventStarts.class).cancel(event));
                    fight.play(SECOND);
                }
            }));
        }

        private static void watch(RecordedFight fight, PassWatch passes, String stage, Duration time, Runnable piece) {
            passes.play(
                    fight,
                    stage,
                    time,
                    piece,
                    () -> World.getPlayers().stream()
                            .filter(Player::isTeleporting)
                            .forEach(Player::onTeleported));
        }
    }

    /** A reload refuses what the start only warns of, so the files of the datapack must have nothing of the kind. */
    @Nested
    @Order(3)
    class FileReloads {
        static Stream<Arguments> kinds() {
            return Stream.of(
                    Arguments.of("access", (Supplier<Reload<?>>) AdminData::getInstance),
                    Arguments.of("buylist", (Supplier<Reload<?>>) BuyListData::getInstance),
                    Arguments.of("config", (Supplier<Reload<?>>) ConfigReload::new),
                    Arguments.of("html", (Supplier<Reload<?>>)
                            () -> HtmCache.getInstance().all()),
                    Arguments.of("localisations", (Supplier<Reload<?>>) TextFiles::getInstance),
                    Arguments.of("multisell", (Supplier<Reload<?>>) MultisellData::getInstance));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("kinds")
        void request_shouldTakeTheFilesOfTheDatapack(String kind, Supplier<Reload<?>> reload) {
            final CompletableFuture<String> outcome = new CompletableFuture<>();
            onLoop(() -> {
                Reloads.getInstance().request(kind, reload.get(), () -> outcome.complete("done"), outcome::complete);
                return null;
            });

            assertThat(outcome).succeedsWithin(Duration.ofMinutes(1)).isEqualTo("done");
        }

        /** The pages stay filled with what the settings were when they were loaded. */
        @Test
        void config_shouldFillThePagesAgain_thatNameASetting() {
            final String command = "admin_reload config";
            final Player master = mock(Player.class);
            when(master.getName()).thenReturn("master");
            try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.OLYMPIAD, "match.buffs=3")) {
                onLoop(() -> {
                    HtmCache.getInstance().settingsChanged();
                    return null;
                });
                assertThat(buffsPage()).contains("Select 3 buffs");

                onLoop(() -> {
                    ValueDeed.run(
                            master,
                            command,
                            () -> AdminCommandHandler.getInstance()
                                    .getHandler("admin_reload")
                                    .onCommand(command, master));
                    return null;
                });

                await().atMost(Duration.ofMinutes(1)).until(() -> buffsPage().contains("Select 5 buffs"));
            }
        }

        private static String buffsPage() {
            return onLoop(() -> HtmCache.getInstance().getHtm(null, "data/html/olympiad/olympiad_buffs.htm"));
        }
    }

    /** The way of a Human Mystic in the School of Wizardry, where the helper and the master stand side by side and the Gremlins around them. */
    @Nested
    @Order(3)
    class FirstStepsOfANewcomer {
        private static final Location IN_THE_SCHOOL = new Location(-90_700, 248_200, -3_560);
        private static final Location BESIDE_THE_HELPER = new Location(-90_980, 248_060, -3_560);
        private static final int HELPER = 30_019;
        private static final int GALLINT = 30_017;
        private static final int GREMLIN = 18_342;
        private static final int BLUE_GEMSTONE = 6_353;
        private static final int RECOMMENDATION = 1_068;
        private static final int SPIRITSHOT = 5_790;
        private static final int WIND_STRIKE = 1_177;
        private static final Duration HALF_A_MINUTE = Duration.ofSeconds(30);

        private static final String MOUSE = "01000000";
        private static final String SIT_OR_STAND = "56 00000000 00000000 00";
        private static final String MOVED = "01000000";
        private static final String VIEW_TURNED = "02000000";
        private static final String VIEW_SET_BACK = "08000000";

        private static final Pattern MARK = Pattern.compile(" novice gets a7([0-9a-f]{2})000000");
        private static final Pattern VOICE = Pattern.compile(
                " novice gets 9e[0-9a-f]{8}" + hex("tutorial_voice_") + "((?:[3-6][0-9a-f]00){3,4})0000");

        @Test
        void newcomer_shouldComeFromTheFirstPageToThePayment_hearingEverythingOnce() {
            final List<String> told = onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                enter(fight);
                lookAround(fight);
                beSentToTheGremlins(fight);
                beWounded(fight);
                slayTheGremlin(fight);
                rest(fight);
                pickTheGemstoneUp(fight);
                beRecommended(fight);
                comeBack(fight);
                bePaid(fight);

                fight.act(() -> assertThat(QuestLog.namesOf(novice(fight))).isEmpty());
            }));

            assertThat(all(MARK, told)).map(mark -> Integer.parseInt(mark, 16)).containsExactly(10, 3, 5, 12);
            assertThat(all(VOICE, told))
                    .map(voice -> voice.replaceAll("(..)00", "$1"))
                    .map(voice -> new String(HexFormat.of().parseHex(voice), StandardCharsets.US_ASCII))
                    .containsExactly(
                            "001b", "003", "004", "005", "007", "009b", "017", "011", "018", "013", "027", "010b",
                            "027");
        }

        private static void enter(RecordedFight fight) {
            fight.act(() -> {
                final Player novice = fight.player("novice", PlayerClass.MAGE, 1, 0);
                Skills.add(novice, SkillSource.LEARNED, SkillData.getInstance().getSkill(WIND_STRIKE, 1));
                stand(novice, IN_THE_SCHOOL);
                fight.name("helper", World.getNpc(HELPER));
                fight.name("gallint", World.getNpc(GALLINT));
            });
            fight.record();
            fight.act(() -> novice(fight).onPlayerEnter());
            fight.play(Duration.ofSeconds(6));
            fight.require(
                    "the first page",
                    () -> fight.read("novice", "you are taking your first step to becoming a Human Mystic"));
        }

        /** What the client reports of itself: it has moved, its view was turned and set back. */
        private static void lookAround(RecordedFight fight) {
            fight.send("novice", "85" + text("tutorial_close_2"));
            fight.require("the lesson of moving", () -> fight.read("novice", "[Movement ]"));

            fight.send("novice", "0f" + place(BESIDE_THE_HELPER) + place(IN_THE_SCHOOL) + MOUSE);
            report(fight, MOVED);
            fight.require("the lesson of looking around", () -> fight.read("novice", "[Changing Point-Of-View]"));
            report(fight, VIEW_TURNED);
            fight.require("the lesson of looking ahead", () -> fight.read("novice", "[Initializing Point-Of-View]"));
            report(fight, VIEW_SET_BACK);
            fight.require("the way to the helper", () -> fight.read("novice", "[Conversation with a Newbie Helper]"));
            fight.playUntil(() -> !novice(fight).isMoving());
            fight.require("the newcomer is there", () -> novice(fight).isInsideRadius2D(BESIDE_THE_HELPER, 20));
        }

        private static void beSentToTheGremlins(RecordedFight fight) {
            clickAt(fight, "helper", "Are you ready for a mission?");
            fight.play(HALF_A_MINUTE);
        }

        private static void beWounded(RecordedFight fight) {
            fight.act(() -> {
                final Player novice = novice(fight);
                final Monster gremlin = World.getNpcs(GREMLIN).stream()
                        .map(Monster.class::cast)
                        .min(Comparator.comparingDouble(novice::calculateDistance3D))
                        .orElseThrow();
                // So little that the next blow brings the lesson.
                Health.setHp(novice, novice.getMaxHp() * 0.3);
                novice.setTarget(gremlin);
                gremlin.addDamageHate(novice, 0, 100);
                gremlin.getAI().setIntentionAttack(novice);
            });
            fight.playUntil(() -> fight.read("novice", "tutorial_voice_017"));
        }

        /** Until it lands: a blow of the Gremlin may break the cast off. */
        private static void slayTheGremlin(RecordedFight fight) {
            final Creature[] gremlin = new Creature[1];
            fight.act(() -> gremlin[0] = (Creature) novice(fight).getTarget());
            final boolean[] slain = new boolean[1];
            for (int cast = 0; (cast < 10) && !slain[0]; cast++) {
                fight.act(() -> Health.fillHpMp(novice(fight)));
                fight.send("novice", "39 %08x 00000000 00".formatted(Integer.reverseBytes(WIND_STRIKE)));
                fight.play(Duration.ofSeconds(6));
                fight.act(() -> slain[0] = gremlin[0].isDead());
            }
            fight.require("it is slain", () -> slain[0]);
        }

        private static void rest(RecordedFight fight) {
            fight.send("novice", SIT_OR_STAND);
            fight.play(Duration.ofSeconds(3));
            fight.require("the advice to rest", () -> fight.read("novice", "Recovering HP & MP"));
            fight.send("novice", SIT_OR_STAND);
            fight.play(Duration.ofSeconds(3));
        }

        private static void pickTheGemstoneUp(RecordedFight fight) {
            press(fight, 3);
            fight.require("the lesson of picking up", () -> fight.read("novice", "[Picking Up Items]"));
            final int[] gemstone = new int[1];
            fight.act(() -> gemstone[0] = World.getVisibleObjects().stream()
                    .filter(GroundItem.class::isInstance)
                    .filter(item -> item.getId() == BLUE_GEMSTONE)
                    .findFirst()
                    .orElseThrow()
                    .getObjectId());
            fight.send("novice", "1f %08x".formatted(Integer.reverseBytes(gemstone[0])) + place(0, 0, 0) + "00");
            fight.playUntil(() -> count(fight, BLUE_GEMSTONE) == 1);
            fight.play(Duration.ofSeconds(1));
        }

        private static void beRecommended(RecordedFight fight) {
            clickAt(fight, "helper", "You got a blue gem!");
            fight.require("the recommendation", () -> count(fight, RECOMMENDATION) == 1);
            fight.require("for the gemstone", () -> count(fight, BLUE_GEMSTONE) == 0);
            fight.require("with shots", () -> count(fight, SPIRITSHOT) == 100);
            fight.play(HALF_A_MINUTE);
        }

        /** Only what is stored goes with the character. */
        private static void comeBack(RecordedFight fight) {
            fight.act(() -> {
                fight.reenter("novice", left -> {
                    final ScriptValues stored = ScriptValues.KEY.get(left);
                    final Supplier<Player> load = StatScenario.saved(left);
                    return () -> {
                        final Player loaded = load.get();
                        ScriptValues.KEY.attach(loaded, stored);
                        return loaded;
                    };
                });
                stand(novice(fight), IN_THE_SCHOOL);
                novice(fight).onPlayerEnter();
            });
            fight.play(Duration.ofSeconds(1));
            press(fight, 12);
            fight.require("the lesson of the map", () -> fight.read("novice", "[View Map]"));
        }

        private static void bePaid(RecordedFight fight) {
            clickAt(fight, "gallint", "Have you brought a letter of Recommendation");
            final long[] before = new long[1];
            fight.act(() -> before[0] = novice(fight).getStat().getSp());
            fight.send("novice", "23" + text("Script Q00255_Tutorial 31"));
            fight.play(Duration.ofSeconds(1));
            fight.require("the thanks", () -> fight.read("novice", "You have learned the basic operations"));
            fight.require("for the recommendation", () -> count(fight, RECOMMENDATION) == 0);
            fight.require("more shots", () -> count(fight, SPIRITSHOT) == 300);
            fight.require("and SP", () -> novice(fight).getStat().getSp() > before[0]);
            // He reminds of nothing, a minute later either.
            fight.play(Duration.ofSeconds(61));
        }

        /** The first click chooses the NPC, the second one goes there and talks. */
        private static void clickAt(RecordedFight fight, String npc, String answer) {
            for (int i = 0; i < 2; i++) {
                fight.send("novice", "1f <" + npc + ">" + place(0, 0, 0) + "00");
                fight.play(Duration.ofSeconds(1));
            }
            fight.playUntil(() -> fight.read("novice", answer));
        }

        private static void report(RecordedFight fight, String event) {
            fight.send("novice", "88" + event);
            fight.play(Duration.ofSeconds(1));
        }

        private static void press(RecordedFight fight, int mark) {
            fight.send("novice", "87 %08x".formatted(Integer.reverseBytes(mark)));
            fight.play(Duration.ofSeconds(1));
        }

        private static Player novice(RecordedFight fight) {
            return fight.creature("novice");
        }

        private static long count(RecordedFight fight, int item) {
            return novice(fight).getInventory().getInventoryItemCount(item, -1);
        }

        private static String place(Location at) {
            return place(at.getX(), at.getY(), at.getZ());
        }

        private static String place(int x, int y, int z) {
            return "%08x%08x%08x".formatted(Integer.reverseBytes(x), Integer.reverseBytes(y), Integer.reverseBytes(z));
        }

        private static String text(String words) {
            return hex(words) + "0000";
        }

        private static String hex(String words) {
            return HexFormat.of().formatHex(words.getBytes(StandardCharsets.UTF_16LE));
        }

        private static List<String> all(Pattern packet, List<String> lines) {
            return lines.stream()
                    .flatMap(line -> packet.matcher(line).results())
                    .map(found -> found.group(1))
                    .toList();
        }
    }

    /** A castle has changed hands, and the server went down before every former owner had lost its circlet. */
    @Nested
    @Order(3)
    class LeftoverCirclets {
        private static final int CIRCLET_OF_GLUDIO = 6_838;
        private static final int CIRCLET_OF_RUNE = 8_182;

        @Autowired
        UnconnectedClients clients;

        @ParameterizedTest(name = "castle of the clan: {0}")
        @CsvSource({"0, 0", "1, 1"})
        void enter_shouldLeaveOnlyTheCircletOfTheOwnCastle(int castle, int ofGludio) {
            onLoop(() -> RecordedFight.stageAlive(
                    context,
                    StatScenario::player,
                    7,
                    fight -> fight.act(() -> {
                        final Player player = HighFiveApplicationTest.FirstEntry.playerOf(
                                clients.ofEachProtocol().getFirst());
                        final Clan clan = new Clan(player.getObjectId(), EntityIds.next(), "Keepers");
                        clan.setCastleId(castle);
                        clan.setLeader(new ClanMember(clan, player));
                        player.setClan(clan);
                        fight.give(player, CIRCLET_OF_GLUDIO, 1);
                        fight.give(player, CIRCLET_OF_RUNE, 1);

                        PlayerWorldEntry.enter(player, List.of());

                        assertThat(player.hasEnteredWorld()).isTrue();
                        assertThat(count(player, CIRCLET_OF_GLUDIO)).isEqualTo(ofGludio);
                        assertThat(count(player, CIRCLET_OF_RUNE)).isZero();
                        player.leaveWorld();
                    })));
        }

        private static long count(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }
    }

    /** Sumiel stands in two rooms of the Monastery of Silence, and the server itself has put his nine furnaces around each of them. */
    @Nested
    @Order(3)
    class FurnacesOfTheMonastery {
        private static final int SUMIEL = 32_758;
        private static final int FURNACE = 18_913;
        private static final int TREASURE_CHEST = 18_911;
        private static final int UNLIT_TORCHLIGHT = 15_540;
        private static final int TORCHLIGHT = 15_485;
        private static final int LIT = 1;
        private static final int ROOM = 1_000;

        @ParameterizedTest(name = "the room of x {0}")
        @ValueSource(ints = {110_805, 114_956})
        void chest_shouldCome_toWhoLightsTheFurnacesInTheOrderTheyWereShown(int x) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 80, 0);
                    stand(hero, sumiel(x).getLocation());
                    fight.give(hero, UNLIT_TORCHLIGHT, 1);
                    click("Minigame", "restart", sumiel(x), hero);
                    assertThat(furnaces(x)).hasSize(9);
                });

                // All of them light up first, then one every three seconds.
                fight.play(Duration.ofSeconds(6));
                final List<Npc> order = new ArrayList<>();
                for (int i = 0; i < 9; i++) {
                    fight.act(() -> order.add(theOneThatBurns(x)));
                    fight.play(Duration.ofSeconds(3));
                }
                fight.record();
                fight.play(Duration.ofSeconds(2));
                for (Npc furnace : order) {
                    fight.require(
                            "no chest before the last one",
                            () -> World.getNpcs(TREASURE_CHEST).isEmpty());
                    fight.act(() -> light(hero(fight), furnace));
                    fight.playUntil(Duration.ofSeconds(4), () -> furnace.getDisplayEffect() == LIT);
                    fight.play(Duration.ofSeconds(5));
                }

                fight.require("he says so", () -> fight.heard("hero", NpcStringId.OH_YOU_VE_SUCCEEDED));
                fight.require("the chest", () -> World.getNpcs(TREASURE_CHEST).size() == 1);
                fight.require("the next one may play", () -> sumiel(x).getTarget() == null);
                fight.play(Duration.ofMinutes(3));
                fight.require("it has gone", () -> World.getNpcs(TREASURE_CHEST).isEmpty());
            }));
        }

        /** The player walks there: Sumiel would lose sight of one who is teleported, and with that the game is over. */
        private static void light(Player hero, Npc furnace) {
            hero.setXYZ(furnace.getLocation());
            hero.setTarget(furnace);
            final Item torch = hero.getInventory().getItemByItemId(TORCHLIGHT);
            assertThat(ItemHandler.getInstance().getHandler(torch.getEtcItem()).onItemUse(hero, torch, false))
                    .isTrue();
        }

        private static Npc theOneThatBurns(int x) {
            final List<Npc> burning = furnaces(x).stream()
                    .filter(furnace -> furnace.getDisplayEffect() == LIT)
                    .toList();
            assertThat(burning).hasSize(1);
            return burning.getFirst();
        }

        private static List<Npc> furnaces(int x) {
            return World.getNpcs(FURNACE).stream()
                    .filter(furnace -> furnace.isInsideRadius2D(sumiel(x), ROOM))
                    .toList();
        }

        private static Npc sumiel(int x) {
            return World.getNpcs(SUMIEL).stream()
                    .filter(npc -> npc.getX() == x)
                    .findFirst()
                    .orElseThrow();
        }
    }

    /** The guide knows for good whom it has given its gifts, whatever else becomes of the scripts. */
    @Nested
    @Order(3)
    class GiftsOfTheNewbieGuide {
        private static final String SCRIPT = "NewbieGuide";
        private static final int GUIDE = 31_076;
        private static final int GUIDE_OF_TALKING_ISLAND = 30_598;
        private static final int SOULSHOT = 5_789;

        private static final String LETTERS_OF_LOVE = "Q00001_LettersOfLove";
        private static final int DARIN = 30_048;
        private static final int ROXXY = 30_006;
        private static final int BAULRO = 30_033;

        @ParameterizedTest(name = "the gift {3} for a {0} of level {1}")
        @CsvSource({"FIGHTER, 10, -1000;1, 7832, 5", "WARRIOR, 25, -1000;2, 7833, 1"})
        void coupons_shouldBeGivenOnce(PlayerClass playerClass, int level, String link, int coupon, long count) {
            withANovice(playerClass, level, novice -> {
                for (int i = 0; i < 2; i++) {
                    click(SCRIPT, link, new Npc(NpcData.getInstance().getTemplate(GUIDE)), novice);
                }

                assertThat(count(novice, coupon)).isEqualTo(count);
            });
        }

        @Test
        void shots_shouldComeWithTheFirstRewardOnly() {
            withANovice(PlayerClass.FIGHTER, 10, novice -> {
                final Class<?> guide = newScript(SCRIPT).getClass();
                final Boolean first = ReflectionTestUtils.invokeMethod(guide, "takesTheFirstShots", novice);
                final Boolean second = ReflectionTestUtils.invokeMethod(guide, "takesTheFirstShots", novice);

                assertThat(first).isTrue();
                assertThat(second).isFalse();
            });
        }

        /** The quest tells the guide of the errand, and the click on the guide asks the script. */
        @Test
        void newcomer_shouldBeWelcomedOnce_andPaidForTheErrandOfAQuest() {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player novice = fight.player("novice", PlayerClass.FIGHTER, 2, 0);
                    stand(novice, World.getNpc(GUIDE_OF_TALKING_ISLAND).getLocation());
                });
                fight.record();

                talkToTheGuide(fight);
                fight.require("he sends to Darin", () -> fight.read("novice", "For your first mission, go help"));
                fight.require("with shots", () -> count(novice(fight), SOULSHOT) == 200);

                fight.act(() -> {
                    final Player novice = novice(fight);
                    click(LETTERS_OF_LOVE, "30048-06.htm", World.getNpc(DARIN), novice);
                    IntStream.of(ROXXY, DARIN, BAULRO, DARIN)
                            .forEach(npc -> talk(LETTERS_OF_LOVE, World.getNpc(npc), novice));
                    assertThat(novice.getLevel())
                            .as("the quest has made him older")
                            .isEqualTo(5);
                });
                final long[] held = new long[1];
                fight.act(() -> held[0] = count(novice(fight), Inventory.ADENA_ID));

                talkToTheGuide(fight);

                fight.require(
                        "he tells of the coupon", () -> fight.read("novice", "Congratulations on reaching level 6!"));
                fight.act(() -> assertThat(count(novice(fight), Inventory.ADENA_ID) - held[0])
                        .isEqualTo(Items.rewardItem(Inventory.ADENA_ID, 695).getCount()));
                fight.require("no second welcome", () -> count(novice(fight), SOULSHOT) == 200);
            }));
        }

        private static void talkToTheGuide(RecordedFight fight) {
            fight.act(() -> {
                final Npc guide = World.getNpc(GUIDE_OF_TALKING_ISLAND);
                novice(fight).setTarget(guide);
                ActionClickHandler.getInstance().getHandler(InstanceType.Npc).onAction(novice(fight), guide, true);
            });
            fight.play(Duration.ofSeconds(1));
        }

        private static Player novice(RecordedFight fight) {
            return fight.creature("novice");
        }

        private static long count(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }

        private void withANovice(PlayerClass playerClass, int level, Consumer<Player> play) {
            onLoop(() -> RecordedFight.stageAlive(
                    context,
                    StatScenario::player,
                    7,
                    fight -> fight.act(() -> play.accept(fight.player("novice", playerClass, level, 0)))));
        }
    }

    @Nested
    class MenusOfNpcs {
        private static final Pattern PAGE_OF_AN_NPC = Pattern.compile("(\\d{4,6})\\b.*\\.html?");

        @Autowired
        Scripts scripts;

        /** The menu of an NPC may lead to a quest of another one. */
        @Test
        void everyTalkAPageOfAnNpcLeadsTo_shouldBeKnownToTheScript() throws Exception {
            final Map<String, Set<Integer>> npcsByScript = new HashMap<>();
            try (Stream<Path> pages = Files.walk(Path.of("data"))) {
                for (Path page : pages.toList()) {
                    final Matcher name =
                            PAGE_OF_AN_NPC.matcher(page.getFileName().toString());
                    if (!name.matches()) {
                        continue;
                    }
                    HighFiveApplicationTest.Start.SCRIPT_LINK
                            .matcher(Files.readString(page))
                            .results()
                            .map(link -> DialogLinks.parse(link.group(1).trim()))
                            .filter(TalkToScript.class::isInstance)
                            .map(TalkToScript.class::cast)
                            .forEach(talk -> npcsByScript
                                    .computeIfAbsent(talk.script(), _ -> new TreeSet<>())
                                    .add(Integer.parseInt(name.group(1))));
                }
            }

            final CompletableFuture<Map<String, Set<Integer>>> silent = new CompletableFuture<>();
            WorldPartition.loop().execute(() -> {
                npcsByScript.keySet().removeIf(script -> !scripts.owns(script));
                npcsByScript.forEach((script, npcs) -> npcs.removeAll(scripts.npcsOf(script)));
                npcsByScript.values().removeIf(Set::isEmpty);
                silent.complete(npcsByScript);
            });
            assertThat(silent.get(1, TimeUnit.MINUTES)).isEmpty();
        }
    }

    /** Every event that changes what players are to each other; the scene itself ends with the check of what they were told. */
    @Nested
    @Order(3)
    class RelationsAfterAnEvent {
        static Set<String> events() {
            return RelationScenes.all().keySet();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("events")
        void clients_shouldKnowWhatOthersAreToThem(String event) {
            onLoop(() -> RecordedFight.stage(
                    context, StatScenario::player, 1, RelationScenes.all().get(event)));
        }
    }

    /**
     * Thomas D. Turkey has caught him, and who beats the turkey four times in a row gets him back. There are 81 ways to answer four times
     * with scissors, rock or paper, and a player for each of them, so one of them does, whatever Thomas chooses. The event runs by the
     * clock of the scene, with the helpers and trees of its configuration.
     */
    @Nested
    @Order(3)
    class RescueOfSanta {
        private static final String SCRIPT = "SavingSanta";
        private static final Duration OF_THE_EVENT = Duration.ofMinutes(5);
        private static final Location BESIDE_THOMAS = new Location(118_035, -126_003, -2_585);
        private static final int HELPER = 31_863;
        private static final int THOMAS = 13_183;
        private static final int SLED = 105;
        private static final int SANTA = 104;
        private static final int SAVING_SANTAS_HAT = 20_100;
        private static final int GIFT = 20_101;
        private static final int BETTER_GIFT = 20_102;
        private static final int SCISSORS = 21_014;
        private static final int CHOICE_OF_A_PLAYER = 23_019;
        private static final int WINS = 23_022;
        private static final int ROUNDS = 4;
        private static final int CHOICES = 3;

        @Test
        void santa_shouldVisitHisRescuer_afterTheFourthWin() {
            final List<Date> period = onLoop(() -> List.of(event().getStartDate(), event().getEndDate()));
            try {
                onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                    final List<Player> players = new ArrayList<>();
                    fight.act(() -> {
                        for (int i = 0; i < Math.powExact(CHOICES, ROUNDS); i++) {
                            players.add(fight.player("player" + i, PlayerClass.WARRIOR, 0));
                        }
                        beginNow();
                    });
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> players.forEach(player -> buyTheHat(fight, player)));

                    // Thomas has come after a second, begins a choice 19 seconds later and then every 17.
                    fight.play(Duration.ofSeconds(15));
                    for (int round = 1; round < ROUNDS; round++) {
                        final int wins = round;
                        play(fight, players, round);
                        fight.act(() -> assertThat(players)
                                .filteredOn(player -> winsOf(player) == wins)
                                .as("who has won " + wins)
                                .hasSize(Math.powExact(CHOICES, ROUNDS - wins)));
                        fight.play(Duration.ofSeconds(9));
                    }
                    play(fight, players, ROUNDS);
                    fight.require("Thomas has gone", () -> World.getNpcs(THOMAS).isEmpty());
                    fight.require("the sled", () -> World.getNpcs(SLED).size() == 1);
                    final List<Player> rescuers = new ArrayList<>();
                    fight.act(() -> players.stream()
                            .filter(player -> gifts(player) == 1)
                            .forEach(rescuers::add));
                    assertThat(rescuers).as("who has a gift for the rescue").hasSize(1);

                    visit(fight, rescuers.getFirst());
                    fight.play(OF_THE_EVENT);
                    fight.require(
                            "the event is over", () -> World.getNpcs(HELPER).isEmpty());
                }));
            } finally {
                onLoop(() -> {
                    setPeriod(period.getFirst(), period.getLast());
                    return null;
                });
            }
        }

        private void buyTheHat(RecordedFight fight, Player player) {
            fight.give(player, Inventory.ADENA_ID, 50_000);
            click(SCRIPT, "buySavingHat", World.getNpc(HELPER), player);
            player.getInventory().equipItem(player.getInventory().getItemByItemId(SAVING_SANTAS_HAT));
            stand(player, BESIDE_THOMAS);
        }

        /** From four seconds before his choice, by the skills of the hat, until he has answered. */
        private static void play(RecordedFight fight, List<Player> players, int round) {
            fight.act(() -> {
                int ofAll = 0;
                for (Player player : players) {
                    final int choice = (ofAll++ / Math.powExact(CHOICES, round - 1)) % CHOICES;
                    player.setTarget(World.getNpc(THOMAS));
                    assertThat(player.useMagic(player.getKnownSkill(SCISSORS + choice), false, false))
                            .isTrue();
                }
            });
            fight.play(Duration.ofSeconds(3));
            fight.act(() -> assertThat(players).allMatch(player -> player.isAffectedBySkill(CHOICE_OF_A_PLAYER)));
            fight.play(Duration.ofSeconds(5));
        }

        /** Santa looks every two minutes for who is in a fight. */
        private static void visit(RecordedFight fight, Player rescuer) {
            fight.play(Duration.ofSeconds(110));
            fight.act(() -> {
                final Monster monster = fight.monster("monster", 0);
                monster.teleToLocation(rescuer.getLocation(), 0, 0);
                rescuer.doAttack(monster);
            });
            fight.play(Duration.ofSeconds(10));
            // The store answers when it has the time, whatever the clock of the scene says.
            final boolean[] comes = new boolean[1];
            await().pollInSameThread().pollInterval(Duration.ofMillis(10)).until(() -> {
                fight.play(Duration.ofMillis(50));
                fight.act(() -> comes[0] = World.getNpcs(SANTA).size() == 1);
                return comes[0];
            });
            fight.play(Duration.ofSeconds(21));
            fight.require("one more for the fight", () -> gifts(rescuer) == 2);
            fight.play(Duration.ofSeconds(10));
            fight.require("Santa has gone", () -> World.getNpcs(SANTA).isEmpty());
        }

        private static int winsOf(Player player) {
            final BuffInfo wins = player.getEffectList().getBuffInfoBySkillId(WINS);
            return wins == null ? 0 : wins.getSkill().getLevel();
        }

        private static long gifts(Player player) {
            return IntStream.of(GIFT, BETTER_GIFT)
                    .mapToLong(item -> player.getInventory().getInventoryItemCount(item, -1))
                    .sum();
        }

        private void beginNow() {
            final Instant now = Instant.ofEpochMilli(ClockBridge.wallMillis());
            setPeriod(Date.from(now), Date.from(now.plus(OF_THE_EVENT)));
            atTheStart().run();
        }

        private void setPeriod(Date begin, Date end) {
            ReflectionTestUtils.setField(event(), "startDate", begin);
            ReflectionTestUtils.setField(event(), "endDate", end);
        }

        private WorldEvent event() {
            return (WorldEvent) ReflectionTestUtils.getField(atTheStart(), "arg$1");
        }

        /** The only thing the script does when the server has started is to let its event look at the date. */
        private Runnable atTheStart() {
            final List<?> starts = (List<?>) ReflectionTestUtils.getField(registration(SCRIPT), "starts");
            return (Runnable) starts.getFirst();
        }
    }

    @Nested
    @Order(3)
    class RightsOfCommands {
        /** Commands of the chat with a dot, which ask for the same rights. */
        private static final Set<String> VOICED =
                Set.of("admin_banchat", "admin_chatban", "admin_unbanchat", "admin_chatunban");

        /** A command without rights is left to the master, and rights without a command look as if they gave something. */
        @Test
        void rights_shouldNameEveryCommandAndNoOther() {
            final List<Set<String>> commands = onLoop(() -> {
                final Map<?, ?> handlers =
                        (Map<?, ?>) ReflectionTestUtils.getField(AdminCommandHandler.getInstance(), "datatable");
                return List.of(
                        handlers.keySet().stream().map(String.class::cast).collect(Collectors.toSet()),
                        AdminData.getInstance().getAdminCommandAccessRights().stream()
                                .map(AccessRight::getCommand)
                                .filter(command -> !VOICED.contains(command))
                                .collect(Collectors.toSet()));
            });

            assertThat(commands.getLast()).isEqualTo(commands.getFirst());
        }
    }

    @Nested
    class SoulCrystalsForScripts {
        @Test
        void soulCrystals_shouldBeThoseOfTheDatapack() {
            final SoulCrystals crystals = new SoulCrystals();

            assertThat(crystals.all()).contains(new SoulCrystal(0, 4629, 4630));
            assertThat(crystals.monstersWithASoul()).contains(20_583, 29_006);
            assertThat(crystals.soulsOf(20_583).keySet()).contains(0);
            assertThat(crystals.soulsOf(1)).isEmpty();
        }
    }

    @Nested
    @Order(3)
    class ScriptZones {
        /** A script that waits for an unknown zone is told nothing, and what it does there never happens. */
        @Test
        @SuppressWarnings("unchecked")
        void everyZoneThatAScriptWaitsFor_shouldBeInTheDatapack() {
            final List<String> unknown = onLoop(() -> Stream.of("scripts", "quests")
                    .map(kind -> (Map<String, Quest>) ReflectionTestUtils.getField(ScriptManager.getInstance(), kind))
                    .flatMap(kind -> kind.values().stream())
                    .flatMap(script -> script.getRegisteredIds(ListenerRegisterType.ZONE).stream()
                            .filter(id -> ZoneManager.getInstance().getZoneById(id) == null)
                            .map(id -> script.getName() + ": " + id))
                    .sorted()
                    .toList());

            assertThat(unknown).isEmpty();
        }

        /** It would get null at the moment a player needs the zone. */
        @Test
        void everyZoneThatAScriptAsksFor_shouldBeInTheDatapack() throws IOException {
            final Resource[] classes = new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:app/l2nx/highfive/scripts/**/*.class");
            final Set<Object> asked = new HashSet<>();
            for (Resource script : classes) {
                ClassFile.of().parse(script.getContentAsByteArray()).methods().stream()
                        .flatMap(method -> method.code().stream())
                        .forEach(code -> collectZones(code, asked));
            }

            assertThat(asked).as("a check of the check").hasSizeGreaterThan(5);
            assertThat(onLoop(() -> asked.stream()
                            .filter(zone -> (zone instanceof String name)
                                    ? ZoneManager.getInstance().getZoneByName(name) == null
                                    : ZoneManager.getInstance().getZoneById((Integer) zone) == null)
                            .toList()))
                    .isEmpty();
        }

        /** Only a number or a name that stands in the call itself. */
        private static void collectZones(CodeModel code, Set<Object> into) {
            Object argument = null;
            for (CodeElement element : code) {
                if ((element instanceof InvokeInstruction call)
                        && call.owner().asInternalName().endsWith("/ZoneManager")
                        && call.name().stringValue().startsWith("getZoneBy")
                        && (argument != null)) {
                    into.add(argument);
                }
                // The class of the zone may follow its number.
                final boolean isClass = (element instanceof ConstantInstruction constant)
                        && (constant.constantValue() instanceof ClassDesc);
                if ((element instanceof Instruction) && !isClass) {
                    argument = (element instanceof ConstantInstruction constant) ? constant.constantValue() : null;
                }
            }
        }
    }

    @Nested
    @Order(3)
    class SpawnFiles {
        private static final int UNKNOWN = 99_999;

        @Test
        void spawnOfAnUnknownNpc_shouldBeRefused() {
            onLoop(() -> {
                assertThatThrownBy(() -> isSpawned(UNKNOWN)).hasStackTraceContaining("there is no NPC 99999");
                return null;
            });
        }

        private static Boolean isSpawned(int npcId) {
            return ReflectionTestUtils.invokeMethod(SpawnData.getInstance(), "checkTemplate", npcId);
        }
    }

    /** Only a bean has the transaction its annotation asks for. */
    @Nested
    @Order(2)
    class TransactionOfARepository {
        @Autowired
        CharacterRepository characters;

        @Autowired
        JdbcClient jdbc;

        @Test
        void updateClanPlaces_shouldChangeNobody_whenOnePlaceIsRefused() {
            final UUID clanId = EntityIds.next();
            final UUID leader = insertCharacter(jdbc);
            final UUID member = insertCharacter(jdbc);
            jdbc.sql("INSERT INTO clans (id, name, leader_character_id) VALUES (?, ?, ?)")
                    .params(clanId, "k" + clanId.toString().replace("-", "").substring(17), leader)
                    .update();
            jdbc.sql("UPDATE characters SET clan_id = ? WHERE id IN (?, ?)")
                    .params(clanId, leader, member)
                    .update();
            final ClanPlace moved = ClanPlace.builder()
                    .characterId(leader)
                    .clanId(clanId)
                    .pledgeType(100)
                    .build();
            final ClanPlace refused = moved.toBuilder()
                    .characterId(member)
                    .apprenticeId(EntityIds.next())
                    .build();

            assertThatThrownBy(() -> characters.updateClanPlaces(List.of(moved, refused)))
                    .isInstanceOf(DataIntegrityViolationException.class);

            assertThat(jdbc.sql("SELECT pledge_type FROM characters WHERE clan_id = ?")
                            .param(clanId)
                            .query(Integer.class)
                            .list())
                    .containsExactly(0, 0);
        }
    }

    /** What a game master gives or takes is written down with what was there before and after. */
    @Nested
    @Order(3)
    class ValuesOfGameMasters {
        private static final int SWORD = 52;
        private static final String END = "end of the scene";
        private static final Pattern ITEM = Pattern.compile("\\{(\\d+)}");
        /** One of each slot, in the order the client shows them. */
        private static final List<Integer> CLOTHES =
                List.of(41, 21, 28, 48, 35, 1, 102, 112, 112, 116, 116, 118, 21_580, 614, 13_526);

        /** What comes before, the command, whom the line must name and what it must say. A number in braces is an item. */
        private static final String SCENES = """
                                                           | admin_create_item 57 10          | master | item 57 #
                                                           | admin_create_item 52 1 4         | master | : - -> 1 +4
                                                           | admin_create_coin adena 10       | master | item 57 #
                                                           | admin_give_item_target 57 10     | other  | item 57 #
                admin_give_item_target 57 10               | admin_delete_item {57} 4         | other  | : 10 -> 6
                admin_give_item_target 57 10               | admin_delete_item  {57} 4        | other  | : 10 -> 6
                admin_give_item_target 1060 5              | admin_use_item {1060}            | other  | : 5 -> 4
                admin_create_item 57 10                    | admin_destroy_items              | master | : 10 -> -
                admin_create_item 57 10                    | admin_destroy_all_items          | master | : 10 -> -
                admin_create_item 57 10                    | admin_destroyitems               | master | : 10 -> -
                admin_create_item 57 10                    | admin_destroyallitems            | master | : 10 -> -
                                                           | admin_augment 1 131073                | other  | augmented 131073
                                                           | admin_seteh 5                    | other  | item 41 #
                                                           | admin_setec 5                    | other  | item 21 #
                                                           | admin_seteg 5                    | other  | item 48 #
                                                           | admin_setel 5                    | other  | item 28 #
                                                           | admin_seteb 5                    | other  | item 35 #
                                                           | admin_setew 5                    | other  | item 1 #
                                                           | admin_setes 5                    | other  | item 102 #
                                                           | admin_setle 5                    | other  | item 112 #
                                                           | admin_setre 5                    | other  | item 112 #
                                                           | admin_setlf 5                    | other  | item 116 #
                                                           | admin_setrf 5                    | other  | item 116 #
                                                           | admin_seten 5                    | other  | item 118 #
                                                           | admin_setun 5                    | other  | item 21580 #
                                                           | admin_setba 5                    | other  | item 614 #
                                                           | admin_setbe 5                    | other  | item 13526 #
                                                           | admin_setlh fire 20              | other  | elements [0, 20]
                                                           | admin_setlc fire 20              | other  | elements [0, 20]
                                                           | admin_setll fire 20              | other  | elements [0, 20]
                                                           | admin_setlg fire 20              | other  | elements [0, 20]
                                                           | admin_setlb fire 20              | other  | elements [0, 20]
                                                           | admin_setlw fire 20              | other  | elements [0, 20]
                                                           | admin_setls fire 20              | other  | elements [0, 20]
                admin_setkarma 11                          | admin_nokarma                    | other  | karma: 11 -> 0
                                                           | admin_setkarma 11                | other  | karma: 0 -> 11
                                                           | admin_setpk 3                    | other  | PK kills: 0 -> 3
                                                           | admin_setpvp 3                   | other  | PvP kills: 0 -> 3
                                                           | admin_setfame 9                  | other  | fame: 0 -> 9
                                                           | admin_rec 5                      | other  | recommendations: 0 -> 5
                                                           | admin_setclass 2                 | other  | class: WARRIOR -> GLADIATOR
                                                           | admin_setnoble                   | other  | noble:
                                                           | admin_remove_clan_penalty join other | -      | other may join a clan again
                                                           | admin_sethero                    | other  | hero:
                                                           | admin_add_exp_sp 0 5             | other  | sp:
                                                           | admin_remove_exp_sp 1 0          | other  | exp:
                                                           | admin_add_level 1                | other  | level: 40 -> 41
                                                           | admin_set_level 1                | other  | level: 40 -> 1
                                                           | admin_add_game_points 100        | other  | mall points: 0 -> 100
                                                           | admin_set_game_points 7          | other  | mall points: 0 -> 7
                admin_set_game_points 7                    | admin_subtract_game_points 3     | other  | mall points: 7 -> 4
                                                           | admin_pccafepoints set 3         | other  | PC cafe points: 0 -> 3
                                                           | admin_pccafepoints increase 3    | other  | PC cafe points: 0 -> 3
                admin_pccafepoints set 3                   | admin_pccafepoints decrease 1    | other  | PC cafe points: 3 -> 2
                                                           | admin_pccafepoints rewardOnline 5 | -      | 5 PC cafe points each, to
                                                           | admin_pccafepoints rewardOnline 5 100 | -      | other
                                                           | admin_add_skill 3 1              | other  | LEARNED skill 3: - -> 1
                admin_add_skill 3 1                        | admin_remove_skill 3             | other  | LEARNED skill 3: 1 -> -
                admin_add_skill 3 1                        | admin_remove_all_skills          | other  | LEARNED skill 3: 1 -> -
                admin_add_skill 3 1                        | admin_get_skills                 | master | LEARNED skill 3: - -> 1
                admin_add_skill 3 1; admin_get_skills      | admin_reset_skills               | master | LEARNED skill 3: 1 -> -
                                                           | admin_setskill 3 1               | master | GAME_MASTER skill 3: - -> 1
                                                           | admin_give_all_skills            | other  | LEARNED skill
                                                           | admin_give_all_skills_fs         | other  | LEARNED skill
                admin_setconfig RateSp 2                   | admin_setconfig RateSp 1         | -      | RateSp of the server: 2.0 -> 1.0
                                                           | admin_set_vitality 1000          | other  | vitality:
                                                           | admin_changelvl 10               | other  | access level: 0 -> 10
                                                           | admin_changelvl other 10         | -      | access level: 0 -> 10
                                                           | admin_buff 2586                  | other  | vitality:
                                                           | admin_kill_menu                  | other  | exp:
                admin_give_item_target 736 5               | admin_use_item {736}             | -      | works later, when its cast ends
                                                           | admin_set_vitality_level 2       | other  | vitality:
                                                           | admin_full_vitality              | other  | vitality:
                admin_full_vitality                        | admin_empty_vitality             | other  | vitality:
                admin_kill other                           | admin_res                        | other  | exp:
                                                           | admin_kill other                 | other  | exp:
                                                           | admin_kill_monster               | other  | exp:
                                                           | admin_kill 500                   | -      | killed of the players and their pets: [other]
                                                           | admin_add_game_points 0          | other  | nothing changed
                                                           | admin_give_item_target 99999999  | -      | nothing changed
                """;

        /** Of what the tests of the handlers play: it asks for a clan, a residence, a pet or the database. */
        private static final String PLAYED_ELSEWHERE = """
                switch_gm_buffs
                reload
                gm
                add_clan_skill clan_changeleader clan_force_pending clanhalldel clanhallset cw_add
                cw_remove endolympiad give_all_clan_skills give_clan_skills give_item_to_all givehero
                pledge premium_add1 premium_add2 premium_add3 premium_remove removecastle removefort
                setcastle setcharquest setfort summon_setlvl
                """;

        /** Why a command is not written down. A new one is marked, or gets its reason here. */
        private static final String WITHOUT_VALUES = """
                only shows a page or a list:
                    add_exp_sp_to_character admin admin1 admin2 admin3 admin4 admin5 admin6 admin7 announces
                    char_manage character_info character_list charquestmenu checkolympiad
                    chsiege_listAttackers chsiege_siegablehall clan_info clan_show_pending clanhall commands
                    config_server count_game_points current_player cw_info cw_info_menu debug earthquake_menu
                    edit_character effect_menu enchant event_menu fcs fight_calculator fight_calculator_show
                    find_account find_character find_dualbox find_ip forge forge_values fortsiege gamepoints
                    geo_can_move geo_can_see geo_pos geo_spawn_pos geogrid geomap get_vitality getbuffs
                    getbuffs_ps gracia_seeds grandboss hellbound help html hwid hwinfo instance_spawns
                    instancezones itemcreate list_fortsiege_clans list_pools list_positions list_siege_clans
                    list_spawns listfence listinstances loadhtml mammon_find mammon_respawn manor npc_index
                    online partyinfo path_find premium_info premium_menu punishment quest_info region regions
                    reload_menu remove_skills scan search serverinfo show_characters show_moves
                    show_moves_other show_npcs show_pet_inv show_quests show_region show_regions show_skills
                    show_spawns show_teleport showdoors showregion showregions siege skill_add_list
                    skill_class skill_index skill_list skill_race social_menu spawn_debug_menu
                    spawn_debug_print spawn_debug_print_menu spawn_index spawn_misc spawnmisc speed_menu
                    strict_find_dualbox summon_info superhaste_menu territory_war territory_wards_list
                    top_spawn_count topspawncount tracert transform_menu view_petition view_petitions
                    viewblockedeffects viewskilleffects viewskilleffects_ps zone_check zone_visual
                    zone_visual_clear
                says or shows something to players:
                    announce announce_crit announce_screen atmosphere atmosphere_menu cam cam3 camex
                    earthquake effect gmchat gmchat_menu msg msgx play_sound play_sounds snoop social
                    targetsay
                is about the game master alone, and gives nothing that can be kept:
                    clanhallteleportself cw_goto diet gmlistoff gmliston gmon gmspeed godown goeast gofence
                    gonorth gosouth goto goup gowest hide instant_move invis invis_menu invisible invul
                    move_to ride_bike ride_horse ride_strider ride_wolf ride_wyvern silence speed superhaste
                    target tele teleport_to_character teleportto teleto tradeoff unride
                    unride_strider unride_wolf unride_wyvern vis visible walk
                changes how somebody looks or is called:
                    ave_abnormal ave_event ave_special bighead changename clearteams set_displayeffect
                    set_displayeffect_menu setcolor setinvis setsex settcolor setteam setteam_close settitle
                    shrinkhead transform untransform
                changes a state that passes:
                    areacancel fullfood heal para para_all para_all_menu para_menu removereuse res_monster
                    set_cp set_hp set_mp set_pvp_flag setinvul skill_test stopallbuffs stopbuff unpara
                    unpara_all unpara_all_menu unpara_menu unsummon
                moves somebody:
                    goto_char_menu move_defenders recall recall_char_menu recall_clan_menu recall_party_menu
                    sendhome setinstance teleport_character teleport_character_to_menu
                runs another command, which leaves the line:
                    ban_menu summon unban_menu
                opens a shop: what is bought there is not written down:
                    buy gmshop
                starts, stops or changes something of the world, whose own rules give the rewards:
                    add_attacker add_defender add_fortattacker addfence chsiege_addAttacker
                    chsiege_clearAttackers chsiege_endsSiege chsiege_forwardSiege chsiege_removeAttacker
                    chsiege_setSiegeDate chsiege_startSiege circlespawn clanhallclosedoors clanhallopendoors
                    clear_fortsiege_list clear_siege_list close closeall createinstance destroyinstance
                    endfortsiege endsiege event_bypass event_start event_start_menu event_stop event_stop_menu
                    event_trigger grandboss_abort grandboss_minions grandboss_respawn grandboss_skip
                    hellbound_setlevel kill_tiat open openall region_clear regionclear regions_clear
                    regionsclear removefence set_sodstate set_soistage setfencestate setsiegetime spawn
                    spawn_doors spawn_fortdoors spawn_monster spawn_once spawnat spawnday spawnnight
                    startfortsiege startsiege territory_war_end territory_war_start territory_war_time
                serves the server or its data:
                    accept_petition de dn ds dw ee en es ew force_peti forge_send ge geocell geodisableeast
                    geodisablenorth geodisablesouth geodisablewest geoedit geoenableeast geoenablenorth
                    geoenablesouth geoenablewest geomap_reload geosave geosaveall reject_petition repair
                    reset_petitions restore server_abort server_all server_gm_only server_list_age
                    server_list_type server_login server_max_player server_restart server_shutdown zone_build
                    zone_build_clear zone_build_delete zone_build_save zone_build_toggle
                sends somebody out of the game:
                    kick_menu character_disconnect kick kick_non_gm
                is always written to the other audit, gmaudit:
                    ban_acc ban_char ban_chat ban_hwid instancezone instancezone_clear jail punishment_add
                    punishment_remove unban_acc unban_char unban_chat unban_hwid unjail
                """;

        /** @return the lines of one command after another, the game master aims at the other player */
        private List<String> linesOf(List<String> commands) {
            final List<String> lines = new CopyOnWriteArrayList<>();
            final Logger channel = (Logger) LogManager.getLogger("gmvalues");
            final Appender appender = new AbstractAppender("values", null, null, true, Property.EMPTY_ARRAY) {
                @Override
                public void append(LogEvent event) {
                    lines.add(event.getMessage().getFormattedMessage());
                }
            };
            appender.start();
            channel.addAppender(appender);
            try {
                onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                    fight.act(() -> {
                        final Player master = fight.player("master", PlayerClass.WARRIOR, 1);
                        final Player other = fight.player("other", PlayerClass.WARRIOR, 2);
                        // Some commands name the player.
                        CharInfoTable.getInstance().addName(other);
                        try {
                            CLOTHES.forEach(template -> fight.equip(other, template));
                            for (String command : commands) {
                                master.setTarget(other);
                                run(master, withTheItemOf(other, command));
                            }
                        } finally {
                            CharInfoTable.getInstance().removeName(other.getObjectId());
                        }
                    });
                    // What a crowd gets comes in portions.
                    fight.play(Duration.ofSeconds(1));
                }));
                // The logger writes in the background, in the order of the lines.
                channel.info(END);
                await().until(() -> lines.contains(END));
            } finally {
                channel.removeAppender(appender);
                appender.stop();
            }
            return lines.subList(0, lines.indexOf(END));
        }

        private static String withTheItemOf(Player player, String command) {
            return ITEM.matcher(command)
                    .replaceAll(item -> Integer.toString(player.getInventory()
                            .getItemByItemId(Integer.parseInt(item.group(1)))
                            .getObjectId()));
        }

        private static void run(Player master, String command) {
            final IAdminCommandHandler handler =
                    AdminCommandHandler.getInstance().getHandler(command);
            ValueDeed.run(master, command, () -> handler.onCommand(command, master));
        }

        @ParameterizedTest(name = "{1}, after {0}")
        @CsvSource(delimiter = '|', textBlock = SCENES)
        void command_shouldNameWhomItHasChanged_andWhat(String before, String command, String receiver, String change) {
            final List<String> commands = new ArrayList<>(before == null ? List.of() : List.of(before.split("; ")));
            commands.add(command);
            final String name = command.split(" ")[0];

            assertThat(linesOf(commands))
                    .filteredOn(line -> line.split("\t")[2].split(" ")[0].equals(name))
                    .anySatisfy(line -> {
                        final String[] parts = line.split("\t");
                        assertThat(parts).hasSize(4);
                        assertThat(parts[0]).startsWith("master [");
                        assertThat(parts[1]).startsWith(receiver);
                        assertThat(parts[3]).contains(change);
                    });
        }

        @Test
        void everyMarkedCommand_shouldBePlayed() {
            final Set<String> played = Stream.concat(
                            SCENES.lines()
                                    .map(scene -> scene.split("\\|")[1].strip().split(" ")[0]),
                            words(PLAYED_ELSEWHERE))
                    .collect(Collectors.toSet());

            assertThat(played).containsExactlyInAnyOrderElementsOf(commands(true));
        }

        @Test
        void everyOtherCommand_shouldHaveAReason() {
            final String withoutTheReasons =
                    WITHOUT_VALUES.lines().filter(line -> !line.endsWith(":")).collect(Collectors.joining(" "));

            assertThat(words(withoutTheReasons)).containsExactlyInAnyOrderElementsOf(commands(false));
        }

        private static Stream<String> words(String text) {
            return Stream.of(text.strip().split("\\s+")).map("admin_"::concat);
        }

        private static Set<String> commands(boolean marked) {
            return onLoop(() -> {
                final Map<?, ?> handlers =
                        (Map<?, ?>) ReflectionTestUtils.getField(AdminCommandHandler.getInstance(), "datatable");
                return handlers.entrySet().stream()
                        .filter(entry -> marked
                                == ((IAdminCommandHandler) entry.getValue())
                                        .valueCommands()
                                        .contains((String) entry.getKey()))
                        .map(entry -> (String) entry.getKey())
                        .collect(Collectors.toSet());
            });
        }

        @Test
        void cursedWeapon_shouldBeInTheLines_whenItComesAndGoes() {
            final List<String> lines = linesOf(List.of("admin_cw_add 8190", "admin_cw_remove 8190"));

            assertThat(lines)
                    .anySatisfy(line -> assertThat(line)
                            .contains("\tother [", "\tadmin_cw_add 8190\t", "karma: 0 -> 9999999", "item 8190 #"))
                    .anySatisfy(line -> assertThat(line)
                            .contains("\tother [", "\tadmin_cw_remove 8190\t", "karma: 9999999 -> 0", "item 8190 #"));
        }

        @Test
        void quest_shouldBeInTheLine_whenItIsBegunAndMovedOn() {
            final List<String> lines = linesOf(List.of(
                    "admin_setcharquest other 257 state CREATE",
                    "admin_setcharquest other Q00257_TheGuardIsBusy cond 2",
                    "admin_setcharquest other Q00257_TheGuardIsBusy state DELETE"));

            assertThat(lines).hasSize(3).allMatch(line -> line.contains("Q00257_TheGuardIsBusy of other"));
            assertThat(lines.get(0)).endsWith("quest Q00257_TheGuardIsBusy of other, state: - -> Started");
            assertThat(lines.get(1)).endsWith("quest Q00257_TheGuardIsBusy of other, cond: 1 -> 2");
            assertThat(lines.get(2)).endsWith("quest Q00257_TheGuardIsBusy of other, state: Started -> -");
        }

        @Test
        void gift_shouldLeaveOneLine_forEverybodyWhoGotIt() {
            assertThat(linesOf(List.of("admin_give_item_to_all 57 5")))
                    .anySatisfy(line ->
                            assertThat(line).contains("item 57, 5 each, to ", " players, not or not all of it to ["));
        }
    }

    @Nested
    @Order(3)
    class ValuesOfScripts {
        /** Two scripts that share a name would overwrite what the other one has stored. */
        @ParameterizedTest(name = "{0}")
        @ValueSource(classes = {CharacterValue.class, ServerValue.class})
        void names_shouldBeThoseOfOneValueEach(Class<?> kind) {
            assertThat(names(kind)).hasSizeGreaterThan(10).doesNotHaveDuplicates();
        }

        /** The rows a new database begins with are named by hand: Hellbound is open by two of them. */
        @Test
        void storedValues_shouldAllBeOnesAScriptAsksFor() {
            final Set<ScriptValueName> stored = onLoop(() -> {
                final Object values = ReflectionTestUtils.getField(ServerValues.class, "current");
                return ((ScriptValues) ReflectionTestUtils.getField(values, "values"))
                        .byName()
                        .keySet();
            });

            assertThat(stored).contains(new ScriptValueName("HellboundEngine", "level"));
            assertThat(names(ServerValue.class)).containsAll(stored);
        }

        private static List<Object> names(Class<?> kind) {
            return onLoop(() -> new ClassFileImporter()
                    .importPackages("app.l2nx.highfive.scripts", "app.l2nx.highfive.hellbound").stream()
                            .filter(type -> type.getMethodCallsFromSelf().stream()
                                    .anyMatch(call -> call.getTargetOwner().isEquivalentTo(kind)
                                            && call.getName().equals("named")))
                            .flatMap(type -> Arrays.stream(type.reflect().getDeclaredFields()))
                            .filter(field -> field.accessFlags().contains(AccessFlag.STATIC))
                            .map(field -> ReflectionTestUtils.getField(field.getDeclaringClass(), field.getName()))
                            .flatMap(ValuesOfScripts::each)
                            .filter(kind::isInstance)
                            .map(value -> ReflectionTestUtils.getField(value, "name"))
                            .toList());
        }

        private static Stream<?> each(Object field) {
            return switch (field) {
                case Collection<?> several -> several.stream();
                case Map<?, ?> several -> several.values().stream();
                case null -> Stream.empty();
                default -> Stream.of(field);
            };
        }
    }
}

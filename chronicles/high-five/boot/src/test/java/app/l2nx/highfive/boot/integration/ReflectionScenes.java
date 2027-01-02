/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.boot.integration.recording.Ground;
import app.l2nx.highfive.boot.integration.recording.RecordedFight;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.FenceData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Fence;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.managers.DimensionalRiftManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcFirstTalk;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.sevensigns.DimensionalRift;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.highfive.sevensigns.RiftSettings;
import app.l2nx.highfive.siege.FortContracts.Answer;
import app.l2nx.highfive.teleport.EntryPlace;
import java.awt.Point;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

/** Runs through an instance of its own. */
abstract class ReflectionScenes extends HighFiveServerTest {
    /** Without this quest the island, with all that stands on it, sends a player away. */
    private static void admitToHellbound(Player player) {
        ScriptManager.getInstance()
                .getScript("Q00130_PathToHellbound")
                .newQuestState(player)
                .setState(State.COMPLETED);
    }

    /** The Tower of Naia: its lock and its rooms, and the challenge of the spores under it, which ends with Epidos. */
    @Nested
    @Order(3)
    class ChallengesOfTheTowerOfNaia {
        private static final int LOCK = 18_491;
        private static final int CONTROLLER = 18_492;
        private static final int FIRST_MANAGER = 18_494;
        private static final int ENTRANCE_OF_THE_ROOM = 18_250_001;
        private static final int EXIT_OF_THE_ROOM = 18_250_002;
        private static final Set<Integer> MONSTERS_OF_THE_ROOM = Set.of(22_393, 22_394);
        private static final int ELPY = 25_604;
        private static final int BASIC_SPORE = 25_613;
        private static final int SPORE_OF_FIRE = 25_605;
        private static final Set<Integer> SPORES_OF_THE_ELEMENTS = Set.of(SPORE_OF_FIRE, 25_606, 25_607, 25_608);
        private static final int EPIDOS_OF_FIRE = 25_610;
        private static final int CUBE = 32_376;
        private static final int DOOR_OF_THE_CORE = 18_250_025;
        private static final int POISON_OF_THE_CORE = 200_100;
        private static final Location BEFORE_THE_ROOM = new Location(-47_271, 246_098, -9_120);
        private static final Location IN_THE_ROOM = new Location(-46_200, 246_100, -9_120);
        private static final Location OUTSIDE = new Location(16_110, 243_841, 11_616);
        private static final Location IN_THE_CORE = new Location(-45_474, 247_450, -13_994);
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void party_shouldBreakTheLock_andClearARoom_beforeItsTimeIsOver() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Party party = new Party(player(fight, "hero"), PartyDistributionType.FINDERS_KEEPERS);
                    hero(fight).setParty(party);
                    player(fight, "mate").joinParty(party);
                    player(fight, "stranger");
                    bring(fight, World.getNpc(CONTROLLER).getLocation(), "hero", "mate");
                    ask(fight, CONTROLLER, "teleport", "hero");
                });
                try {
                    fight.require(
                            "the lock keeps the party out",
                            () -> isAt(fight, World.getNpc(CONTROLLER), "hero", "mate"));
                    fight.act(() -> {
                        final Npc lock = World.getNpc(LOCK);
                        lock.reduceCurrentHp(lock.getMaxHp() * 0.95, hero(fight), null);
                    });
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> ask(fight, CONTROLLER, "teleport", "hero"));
                    fight.require("a broken one lets all of it in", () -> isAt(fight, BEFORE_THE_ROOM, "hero", "mate"));
                    fight.require("and is gone", () -> World.getNpc(LOCK) == null);

                    fight.act(() -> {
                        bring(fight, IN_THE_ROOM, "hero", "mate", "stranger");
                        ask(fight, FIRST_MANAGER, "go", "stranger");
                    });
                    fight.require(
                            "the machine obeys only a party",
                            () -> ofTheRoom(fight).isEmpty());
                    fight.act(() -> ask(fight, FIRST_MANAGER, "go", "hero"));
                    fight.require("who is not of it is put out", () -> isAt(fight, OUTSIDE, "stranger"));
                    fight.require(
                            "both doors are closed", () -> !isOpen(ENTRANCE_OF_THE_ROOM) && !isOpen(EXIT_OF_THE_ROOM));
                    fight.require(
                            "six monsters keep the room", () -> ofTheRoom(fight).size() == 6);
                    fight.act(() -> strikeDown(fight, ofTheRoom(fight)));
                    fight.play(UNTIL_A_DEATH_IS_TOLD);
                    fight.require("with the last of them the way on is open", () -> isOpen(EXIT_OF_THE_ROOM));

                    fight.play(Duration.ofMinutes(5));
                    fight.act(() -> arrive(fight, "hero", "mate"));
                    fight.require(
                            "five minutes later who is still there is put out",
                            () -> isAt(fight, OUTSIDE, "hero", "mate"));
                    fight.require(
                            "and the room waits for the next party",
                            () -> isOpen(ENTRANCE_OF_THE_ROOM) && !isOpen(EXIT_OF_THE_ROOM));
                    fight.act(() -> {
                        bring(fight, IN_THE_ROOM, "hero", "mate");
                        ask(fight, FIRST_MANAGER, "go", "hero");
                    });
                    fight.require("which finds it full", () -> ofTheRoom(fight).size() == 6);
                    fight.play(Duration.ofMinutes(15));
                    fight.require("the lock is there again", () -> World.getNpc(LOCK) != null);
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        @Test
        void hero_shouldCallEpidos_andFindTheElpyAgainAnotherDay() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    player(fight, "hero");
                    bring(fight, IN_THE_CORE, "hero");
                });
                try {
                    fight.require("the way to the core is open", () -> isOpen(DOOR_OF_THE_CORE));
                    fight.act(() -> strikeDown(fight, around(fight, ELPY)));
                    fight.play(UNTIL_A_DEATH_IS_TOLD);
                    fight.require("the death of the elpy closes it", () -> !isOpen(DOOR_OF_THE_CORE));
                    fight.require("fills the core with poison", () -> isPoisoned());
                    fight.require(
                            "and with spores", () -> around(fight, BASIC_SPORE).size() == 10);
                    fight.act(() -> strikeDown(fight, around(fight, BASIC_SPORE)));

                    fight.play(UNTIL_A_DEATH_IS_TOLD);

                    // Fire alone: a spore of water, left alone, turns into fire after a minute.
                    // A death may bring wind or earth instead: there is more fire than chance can take away.
                    fight.act(() -> {
                        for (int i = 0; i < 20; i++) {
                            Quest.addSpawn(SPORE_OF_FIRE, IN_THE_CORE);
                        }
                    });
                    final boolean[] here = new boolean[1];
                    for (int second = 0; (second < 1_800) && !here[0]; second++) {
                        fight.play(Duration.ofSeconds(1));
                        fight.act(() -> {
                            strikeDown(fight, around(fight, SPORE_OF_FIRE));
                            here[0] = !around(fight, EPIDOS_OF_FIRE).isEmpty();
                        });
                    }
                    fight.require("the spores have become Epidos", () -> here[0]);
                    fight.require(
                            "all of them",
                            () -> near(fight, 3_000, SPORES_OF_THE_ELEMENTS).isEmpty());
                    fight.require("the poison is gone", () -> !isPoisoned());
                    fight.act(() -> strikeDown(fight, around(fight, EPIDOS_OF_FIRE)));
                    fight.play(UNTIL_A_DEATH_IS_TOLD);
                    fight.require(
                            "his death leaves the cube",
                            () -> around(fight, CUBE).size() == 1);
                    fight.require("and no elpy yet", () -> around(fight, ELPY).isEmpty());

                    fight.skip(Duration.ofHours(60));
                    fight.require(
                            "she comes back, in two days and a half at the latest",
                            () -> around(fight, ELPY).size() == 1);
                    fight.require("and the way is open", () -> isOpen(DOOR_OF_THE_CORE));
                    fight.act(() -> strikeDown(fight, around(fight, ELPY)));
                    fight.play(UNTIL_A_DEATH_IS_TOLD);
                    fight.require(
                            "for the next challenge",
                            () -> around(fight, BASIC_SPORE).size() == 10);
                } finally {
                    fight.act(() -> {
                        for (int left : List.of(BASIC_SPORE, CUBE)) {
                            around(fight, left).forEach(Npc::deleteMe);
                        }
                        forget(hero(fight));
                    });
                    fight.skip(Duration.ofHours(60));
                }
            }));
        }

        private static Player player(RecordedFight fight, String name) {
            final Player player = fight.player(name, PlayerClass.WARLORD, 85, 0);
            player.setInvul(true);
            admitToHellbound(player);
            return player;
        }

        private static void bring(RecordedFight fight, Location place, String... names) {
            for (String name : names) {
                fight.<Player>creature(name).teleToLocation(place, 0, 0);
            }
            arrive(fight, names);
        }

        private static void arrive(RecordedFight fight, String... names) {
            for (String name : names) {
                fight.<Player>creature(name).onTeleported();
            }
        }

        private void ask(RecordedFight fight, int npc, String link, String name) {
            click("TowerOfNaia", link, World.getNpc(npc), fight.creature(name));
            for (String each : List.of("hero", "mate", "stranger")) {
                arrive(fight, each);
            }
        }

        private static boolean isAt(RecordedFight fight, ILocational place, String... names) {
            return Stream.of(names)
                    .allMatch(name -> fight.<Player>creature(name).isInsideRadius3D(place, 300));
        }

        private static List<Npc> ofTheRoom(RecordedFight fight) {
            return near(fight, 1_500, MONSTERS_OF_THE_ROOM);
        }

        private static List<Npc> around(RecordedFight fight, int id) {
            return near(fight, 3_000, Set.of(id));
        }

        private static List<Npc> near(RecordedFight fight, int range, Set<Integer> ids) {
            return World.getVisibleObjectsInRange(hero(fight), Npc.class, range).stream()
                    .filter(npc -> !npc.isDead() && ids.contains(npc.getId()))
                    .filter(npc -> Math.abs(npc.getZ() - hero(fight).getZ()) < 400)
                    .toList();
        }

        private static void strikeDown(RecordedFight fight, List<Npc> npcs) {
            npcs.forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null));
        }

        private static boolean isOpen(int door) {
            return DoorData.getInstance().getDoor(door).isOpen();
        }

        private static boolean isPoisoned() {
            return ZoneManager.getInstance().getZoneById(POISON_OF_THE_CORE).isEnabled();
        }
    }

    @Nested
    @Order(3)
    class CloseOfAnInstance {
        /** More than a hundred NPCs, six doors, and some of its monsters come back after a minute. */
        private static final int DEVILS_ISLE = 44;

        private static final Location ON_THE_ISLE = new Location(81_036, -219_208, -3_520);

        /** #874: they leave in portions, and the instance after them. */
        @Test
        void close_shouldLeaveNothingOfTheInstance_inTheWorld() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final int[] id = new int[1];
                fight.act(() -> {
                    final Instance isle = InstanceManager.getInstance().createDynamicInstance(DEVILS_ISLE);
                    id[0] = isle.getId();
                    isle.spawnGroup("isle");
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(ON_THE_ISLE, id[0], 0);
                    hero.onTeleported();
                });
                fight.require("the place is full", () -> of(id[0], Npc.class) > 100);
                fight.require("and has its doors", () -> of(id[0], Door.class) == 6);
                fight.act(() -> {
                    final List<Npc> comingBack = InstanceManager.getInstance().getInstance(id[0]).getNpcs().stream()
                            .filter(npc -> npc.getSpawn().getRespawnDelay() > 0)
                            .toList();
                    assertThat(comingBack).as("a check of the check").isNotEmpty();
                    comingBack.forEach(npc -> npc.doDie(null));
                });
                fight.play(Duration.ofSeconds(20));

                fight.act(() -> InstanceManager.getInstance().destroyInstance(id[0]));
                fight.play(Duration.ofSeconds(90));

                fight.require("nothing of it is left", () -> of(id[0], WorldObject.class) == 0);
                fight.require(
                        "nor the instance", () -> InstanceManager.getInstance().getInstance(id[0]) == null);
                fight.require(
                        "and the player is outside",
                        () -> fight.<Player>creature("hero").getInstanceId() == 0);
            }));
        }

        private static long of(int instance, Class<? extends WorldObject> kind) {
            return World.getVisibleObjects().stream()
                    .filter(object -> kind.isInstance(object) && (object.getInstanceId() == instance))
                    .count();
        }
    }

    /** The dungeons that no other scene plays: each lets in who may enter, and holds somebody its script names. */
    @Nested
    @Order(3)
    class EntriesOfTheDungeons {
        private static final int PATHFINDER_TO_ZAKEN = 32_713;
        private static final int CANDLE = 32_705;
        private static final int CANDLES = 36;
        private static final int WARDEN_OF_GLUDIO = 36_403;
        private static final int GLUDIO = 1;
        private static final int PRISON_OF_GLUDIO = 13;
        private static final int[] FIRST_PRISONERS = {25_546, 25_549, 25_552};

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            // Without a link the player only talks. Without a quest nobody asks for one.
            "NornilsGardenQuest, 32190, enter, Q00236_SeedsOfChaos, 15, 12, 32239",
            "PailakaSongOfIceAndFire, 32497, enter, , , 43, 18610",
            "SSQDisciplesNecropolisPast, 32585, , Q00196_SevenSignsSealOfTheEmperor, 3, 112, 32718",
            "SSQElcadiasTent, 32862, , Q10292_SevenSignsGirlOfDoubt, 2, 158, 32784",
            "SSQHideoutOfTheDawn, 32593, 32593-01.html, , , 113, 32617",
            "SSQLibraryOfSages, 32596, , , , 156, 32785"
        })
        void dungeon_shouldLetThePlayerIn_toWhomItsScriptNames(
                String script, int doorman, String link, String quest, Integer step, int template, int inside) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 81, 0);
                    if (quest != null) {
                        final QuestState state =
                                ScriptManager.getInstance().getScript(quest).newQuestState(hero);
                        state.startQuest();
                        state.setCond(step);
                    }
                    final Npc npc = new Npc(NpcData.getInstance().getTemplate(doorman));
                    if (link == null) {
                        talk(script, npc, hero);
                    } else {
                        click(script, link, npc, hero);
                    }
                    hero.onTeleported();
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("the player is inside", () -> run[0].getTemplateId() == template);
                    fight.require(
                            "and is not alone",
                            () -> !run[0].getAliveNpcs(inside).isEmpty());
                } finally {
                    fight.act(() -> leaveNothing(fight, run[0]));
                }
            }));
        }

        /** As a game master, who needs no raid. */
        @ParameterizedTest(name = "{0}")
        @CsvSource({"enter60, 133, 29176", "enter60night, 114, 29022", "enter83, 135, 29181"})
        void zaken_shouldWaitAmongHisCandles(String link, int template, int zaken) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 83, 0);
                    hero.setAccessLevel(100);
                    click("CavernOfThePirateCaptain", link, World.getNpc(PATHFINDER_TO_ZAKEN), hero);
                    hero.onTeleported();
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("the cavern is open", () -> run[0].getTemplateId() == template);
                    fight.require(
                            "all candles stand",
                            () -> run[0].getAliveNpcs(CANDLE).size() == CANDLES);
                    fight.require(
                            "he is there", () -> run[0].getAliveNpcs(zaken).size() == 1);
                } finally {
                    fight.act(() -> leaveNothing(fight, run[0]));
                }
            }));
        }

        /** For the clan that holds the castle, once its fortresses have answered. */
        @Test
        void prisonOfACastle_shouldLetInThePartyOfItsClan() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Npc warden = World.getNpc(WARDEN_OF_GLUDIO);
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 80, 0);
                    final Player mate = fight.player("mate", PlayerClass.WARRIOR, 80, 0);
                    final Clan clan = PlayerScenes.Deaths.clanOf(hero, 1_002, 0);
                    when(clan.getCastleId()).thenReturn(GLUDIO);
                    when(clan.isMember(anyInt())).thenReturn(true);
                    mate.setClan(clan);
                    hero.setParty(new Party(hero, PartyDistributionType.FINDERS_KEEPERS));
                    mate.joinParty(hero.getParty());
                    for (Player player : List.of(hero, mate)) {
                        player.teleToLocation(warden.getLocation());
                        player.onTeleported();
                    }
                    talk("CastleDungeon", warden, hero);
                    assertThat(hero.getInstanceId())
                            .as("before the fortresses have answered")
                            .isZero();
                    letTheFortressesSay(Answer.REFUSED);
                    talk("CastleDungeon", warden, hero);
                    hero.onTeleported();
                    mate.onTeleported();
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("the prison is open", () -> run[0].getTemplateId() == PRISON_OF_GLUDIO);
                    fight.require(
                            "for the mate too",
                            () -> fight.<Player>creature("mate").getInstanceId() == run[0].getInstanceId());
                    fight.require(
                            "one of the first prisoners waits",
                            () -> run[0].getAliveNpcs(FIRST_PRISONERS).size() == 1);
                } finally {
                    fight.act(() -> {
                        letTheFortressesSay(Answer.NONE);
                        hero(fight).setClan(null);
                        fight.<Player>creature("mate").setClan(null);
                        leaveNothing(fight, run[0]);
                    });
                }
            }));
        }

        private static void letTheFortressesSay(Answer answer) {
            for (int fortress : new int[] {101, 102}) {
                FortManager.getInstance().getFortById(fortress).setFortState(answer.ordinal(), 0);
            }
        }

        private static void leaveNothing(RecordedFight fight, InstanceWorld run) {
            if (run != null) {
                InstanceManager.getInstance().destroyInstance(run.getInstanceId());
            }
            forget(hero(fight));
        }
    }

    /** Freya, all four stages, with a player who has logged in again on the way. */
    @Nested
    @Order(3)
    class FightWithFreya {
        private static final String SCRIPT = "IceQueensCastleBattle";
        private static final int JINIA_BEFORE_THE_CASTLE = 32_781;
        private static final int SIRRA = 32_762;
        private static final int DOOR = 23_140_101;
        private static final int FREYA_ON_THE_THRONE = 29_177;
        private static final int FREYA_AT_HER_SPELL = 29_178;
        private static final int JINIA_IN_THE_FIGHT = 18_850;
        private static final int KEGOR = 18_851;
        private static final String QUEST = "Q10286_ReunionWithSirra";
        private static final int LEVEL = 82;
        private static final Location MIDDLE_OF_THE_HALL = new Location(114_730, -114_805, -11_200);
        private static final int GLACIER = 18_853;
        /** Three parties of nine in one command channel. */
        private static final List<String> RAID = Stream.concat(
                        Stream.of("hero"), IntStream.range(1, 27).mapToObj(number -> "raider" + number))
                .toList();

        /** The hard one has a boss of its own, no part of the quest, and six minutes for Glakias. */
        private enum Mode {
            EASY("enterEasy", 139, 29_179, 18_855, 25_699),
            HARD("enterHardcore", 144, 29_180, 18_856, 25_700);

            private final String entry;
            private final int template;
            private final int freya;
            private final int knight;
            private final int glakias;

            Mode(String entry, int template, int freya, int knight, int glakias) {
                this.entry = entry;
                this.template = template;
                this.freya = freya;
                this.knight = knight;
                this.glakias = glakias;
            }
        }

        /** #682: the script has known only the players of the first entry. */
        @ParameterizedTest
        @EnumSource
        void freya_shouldFightThroughFourStages_andNotForgetWhoHasLoggedInAgain(Mode mode) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = {enter(fight, mode)};
                try {
                    fight.require("both are in", () -> run[0].getAllowed().size() == 2);
                    fight.act(() -> {
                        final Location place = mate(fight).getLocation();
                        fight.reenter("mate", StatScenario::saved);
                        mate(fight).teleToLocation(place, run[0].getInstanceId(), 0);
                        mate(fight).onTeleported();
                        for (Player player : List.of(hero(fight), mate(fight))) {
                            player.setInvul(true);
                            final QuestState quest =
                                    ScriptManager.getInstance().getScript(QUEST).newQuestState(player);
                            quest.setState(State.STARTED);
                            quest.setCond(5);
                        }
                        click(SCRIPT, "openDoor", run[0].getNpc(SIRRA), hero(fight));
                    });
                    fight.require("the door is open", () -> run[0].getDoor(DOOR).isOpen());
                    fight.require(
                            "the quest of the first goes on", () -> cond(hero(fight)) == (mode == Mode.EASY ? 6 : 5));
                    fight.require("so does that of the other", () -> cond(mate(fight)) == (mode == Mode.EASY ? 6 : 5));

                    fight.play(Duration.ofSeconds(62));
                    fight.require(
                            "the door is shut", () -> !run[0].getDoor(DOOR).isOpen());
                    fight.play(Duration.ofSeconds(60));
                    fight.require("Freya sits on her throne", () -> alive(run[0], FREYA_ON_THE_THRONE) == 1);
                    fight.require("her knights are there", () -> alive(run[0], mode.knight) > 0);
                    strike(fight, run[0], FREYA_ON_THE_THRONE, 1);
                    fight.play(Duration.ofSeconds(2));
                    fight.require("she leaves the throne", () -> alive(run[0], FREYA_ON_THE_THRONE) == 0);
                    fight.require("and her knights fall", () -> alive(run[0], mode.knight) == 0);

                    fight.play(Duration.ofSeconds(90));
                    fight.require("she is at her spell", () -> alive(run[0], FREYA_AT_HER_SPELL) == 1);
                    fight.require("ten knights and one", () -> alive(run[0], mode.knight) == 11);
                    strike(fight, run[0], mode.knight, 1);
                    fight.play(Duration.ofSeconds(15));
                    fight.require("Glakias comes", () -> alive(run[0], mode.glakias) == 1);
                    strike(fight, run[0], mode.glakias, 1);
                    fight.play(Duration.ofSeconds(95));
                    fight.require("she comes down herself", () -> alive(run[0], mode.freya) == 1);
                    fight.require("and is no longer at her spell", () -> alive(run[0], FREYA_AT_HER_SPELL) == 0);

                    fight.act(() -> List.of(hero(fight), mate(fight)).forEach(player -> player.setInvul(false)));
                    strike(fight, run[0], mode.freya, 0.81);
                    fight.play(Duration.ofSeconds(1));
                    fight.require(
                            "both are safe during the film",
                            () -> hero(fight).isInvul() && mate(fight).isInvul());
                    fight.play(Duration.ofSeconds(27));
                    fight.require(
                            "and no longer",
                            () -> !hero(fight).isInvul() && !mate(fight).isInvul());
                    fight.act(() -> List.of(hero(fight), mate(fight)).forEach(player -> player.setInvul(true)));
                    fight.require("Jinia has come", () -> alive(run[0], JINIA_IN_THE_FIGHT) == 1);
                    fight.require("and Kegor", () -> alive(run[0], KEGOR) == 1);

                    strike(fight, run[0], mode.freya, 1);
                    fight.play(Duration.ofSeconds(25));
                    fight.require("Jinia goes", () -> alive(run[0], JINIA_IN_THE_FIGHT) == 0);
                    fight.require("Kegor waits for a word", () -> alive(run[0], KEGOR) == 1);
                    fight.act(() -> click(SCRIPT, "killFreya", run[0].getNpc(KEGOR), hero(fight)));
                    fight.require("the quest is done here", () -> cond(hero(fight)) == (mode == Mode.EASY ? 7 : 5));
                    fight.require(
                            "this run is taken",
                            () -> List.of(hero(fight), mate(fight)).stream()
                                    .allMatch(player ->
                                            InstanceManager.getInstance().getInstanceTime(player, mode.template)
                                                    > ClockBridge.wallMillis()));
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        for (Player player : List.of(hero(fight), mate(fight))) {
                            InstanceManager.getInstance().deleteInstanceTime(player, mode.template);
                            forget(player);
                        }
                    });
                }
            }));
        }

        @Test
        void hardFreya_shouldWin_whenGlakiasLivesForSixMinutes() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Mode mode = Mode.HARD;
                final InstanceWorld[] run = {enter(fight, mode)};
                fight.act(() -> {
                    List.of(hero(fight), mate(fight)).forEach(player -> player.setInvul(true));
                    click(SCRIPT, "openDoor", run[0].getNpc(SIRRA), hero(fight));
                });
                try {
                    fight.play(Duration.ofSeconds(122));
                    strike(fight, run[0], FREYA_ON_THE_THRONE, 1);
                    fight.play(Duration.ofSeconds(92));
                    strike(fight, run[0], mode.knight, 1);
                    fight.play(Duration.ofSeconds(15));
                    fight.require("Glakias comes", () -> alive(run[0], mode.glakias) == 1);

                    fight.play(Duration.ofMinutes(6).plusSeconds(22));
                    fight.require("Freya never comes down", () -> alive(run[0], mode.freya) == 0);
                    fight.play(GameSettings.REFLECTION.get().closesAfter().plusSeconds(1));
                    fight.act(() -> List.of(hero(fight), mate(fight)).forEach(Player::onTeleported));
                    fight.require(
                            "the run is closed",
                            () -> InstanceManager.getInstance().getInstance(run[0].getInstanceId()) == null);
                    fight.require(
                            "both are out",
                            () -> (hero(fight).getInstanceId() == 0)
                                    && (mate(fight).getInstanceId() == 0));
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        List.of(hero(fight), mate(fight)).forEach(HighFiveServerTest::forget);
                    });
                }
            }));
        }

        @Test
        void raid_shouldFightThroughThreeActs_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(this::fightWithTwentySeven);
        }

        private void fightWithTwentySeven(PassWatch passes) {
            onLoop(() -> RecordedFight.stageForMeasuring(context, StatScenario::player, 7, fight -> {
                final Mode mode = Mode.HARD;
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> formTheChannel(fight));
                try {
                    passes.play(fight, RAID, "the entry", Duration.ofSeconds(3), () -> {
                        click(SCRIPT, mode.entry, World.getNpc(JINIA_BEFORE_THE_CASTLE), hero(fight));
                        run[0] = InstanceManager.getInstance().getWorld(hero(fight));
                    });
                    fight.require(
                            "all of them are in", () -> run[0].getAllowed().size() == RAID.size());
                    passes.play(
                            fight,
                            RAID,
                            "the door opens",
                            Duration.ofSeconds(1),
                            () -> click(SCRIPT, "openDoor", run[0].getNpc(SIRRA), hero(fight)));
                    fight.act(() -> RAID.forEach(name -> {
                        final Player player = fight.creature(name);
                        player.teleToLocation(MIDDLE_OF_THE_HALL, run[0].getInstanceId(), 0);
                        player.onTeleported();
                    }));
                    fight.skip(Duration.ofMinutes(1));
                    fight.skip(Duration.ofSeconds(53));
                    passes.play(fight, RAID, "the first act begins", Duration.ofSeconds(6), () -> {});
                    fight.require("her hall is full", () -> monsters(run[0], mode) == 12);
                    passes.play(
                            fight,
                            RAID,
                            "the first act ends",
                            Duration.ofSeconds(3),
                            () -> wound(fight, run[0], FREYA_ON_THE_THRONE, 0.99));
                    fight.require("and empty", () -> monsters(run[0], mode) == 0);

                    fight.skip(Duration.ofSeconds(21));
                    fight.skip(Duration.ofSeconds(59));
                    passes.play(fight, RAID, "the second act begins", Duration.ofSeconds(4), () -> {});
                    fight.require("her hall is full again", () -> monsters(run[0], mode) == 13);
                    passes.play(
                            fight,
                            RAID,
                            "Glakias comes",
                            Duration.ofSeconds(20),
                            () -> wound(fight, run[0], mode.knight, 1));
                    fight.require("he is there", () -> alive(run[0], mode.glakias) == 1);
                    passes.play(
                            fight,
                            RAID,
                            "the second act ends",
                            Duration.ofSeconds(4),
                            () -> wound(fight, run[0], mode.glakias, 1));

                    fight.skip(Duration.ofSeconds(59));
                    fight.skip(Duration.ofSeconds(21));
                    passes.play(fight, RAID, "the third act begins", Duration.ofSeconds(4), () -> {});
                    fight.require("she comes with all of hers", () -> monsters(run[0], mode) == 23);
                    fight.skip(Duration.ofSeconds(44));
                    passes.play(fight, RAID, "her blizzard", Duration.ofSeconds(15), () -> {});
                    passes.play(
                            fight,
                            RAID,
                            "the film of her helpers",
                            Duration.ofSeconds(30),
                            () -> wound(fight, run[0], mode.freya, 0.9));
                    fight.require("Kegor has come", () -> alive(run[0], KEGOR) == 1);
                    passes.play(
                            fight,
                            RAID,
                            "her death",
                            Duration.ofSeconds(20),
                            () -> wound(fight, run[0], mode.freya, 1));
                    fight.require("all of hers are dead", () -> monsters(run[0], mode) == 0);
                    fight.act(() -> click(SCRIPT, "killFreya", run[0].getNpc(KEGOR), hero(fight)));
                    fight.play(Duration.ofSeconds(58)
                            .plus(GameSettings.REFLECTION.get().closesAfter()));
                    passes.play(fight, RAID, "the run closes", Duration.ofSeconds(5), () -> {});
                    fight.require(
                            "everybody is out",
                            () -> RAID.stream()
                                    .allMatch(
                                            name -> fight.<Player>creature(name).getInstanceId() == 0));
                } finally {
                    fight.act(() -> {
                        if (run[0] != null) {
                            InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        }
                        RAID.forEach(name -> forget(fight.creature(name)));
                    });
                }
            }));
        }

        private static void formTheChannel(RecordedFight fight) {
            final Npc jinia = World.getNpc(JINIA_BEFORE_THE_CASTLE);
            Party party = null;
            for (String name : RAID) {
                final Player player = fight.player(name, PlayerClass.WARLORD, LEVEL, 0);
                player.setInvul(true);
                player.teleToLocation(jinia.getLocation(), 0, 0);
                player.onTeleported();
                if ((party == null) || (party.getMemberCount() == 9)) {
                    party = new Party(player, PartyDistributionType.FINDERS_KEEPERS);
                    player.setParty(party);
                    if (hero(fight) == player) {
                        new CommandChannel(player);
                    } else {
                        hero(fight).getParty().getCommandChannel().addParty(party);
                    }
                } else {
                    player.joinParty(party);
                }
            }
        }

        private static long monsters(InstanceWorld run, Mode mode) {
            return alive(run, mode.knight) + alive(run, GLACIER);
        }

        /** As a game master, who needs no command channel. */
        private InstanceWorld enter(RecordedFight fight, Mode mode) {
            final InstanceWorld[] run = new InstanceWorld[1];
            fight.act(() -> {
                final Npc jinia = World.getNpc(JINIA_BEFORE_THE_CASTLE);
                final Party party = new Party(
                        fight.player("hero", PlayerClass.WARRIOR, LEVEL, 0), PartyDistributionType.FINDERS_KEEPERS);
                hero(fight).setParty(party);
                fight.player("mate", PlayerClass.WARRIOR, LEVEL, 100).joinParty(party);
                for (Player player : List.of(hero(fight), mate(fight))) {
                    player.teleToLocation(jinia.getLocation(), 0, 0);
                    player.onTeleported();
                }
                hero(fight).setAccessLevel(100);
                click(SCRIPT, mode.entry, jinia, hero(fight));
                hero(fight).setAccessLevel(0);
                run[0] = InstanceManager.getInstance().getWorld(hero(fight));
            });
            fight.play(Duration.ofSeconds(1));
            fight.act(() -> List.of(hero(fight), mate(fight)).forEach(Player::onTeleported));
            return run[0];
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private static int cond(Player player) {
            return player.getQuestState(QUEST).getCond();
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static void strike(RecordedFight fight, InstanceWorld run, int id, double part) {
            fight.act(() -> wound(fight, run, id, part));
            fight.play(Duration.ofSeconds(8));
        }

        private static void wound(RecordedFight fight, InstanceWorld run, int id, double part) {
            run.getAliveNpcs(id).stream()
                    .filter(Npc::isSpawned)
                    .forEach(npc -> npc.reduceCurrentHp((npc.getMaxHp() * part) + 1, hero(fight), null));
        }
    }

    /** Who is caught by a guard is sent back to the last corner, as often as they come. */
    @Nested
    @Order(3)
    class GuardsOfTheDawn {
        private static final int LIGHT_OF_DAWN = 32_575;
        private static final int GUARD = 18_834;
        private static final int[] GUARDS = {GUARD, 18_835, 27_351};
        private static final int ALL_GUARDS = 60;
        private static final int IDENTITY_CARD = 13_822;
        private static final int SHAPE_OF_A_GUARD = 113;
        private static final int STEAL_THE_CONTRACT = 3;
        private static final Location FIRST_CORNER = new Location(-75_775, 213_415, -7_120);
        private static final Location ON_A_ROUTE = new Location(-75_190, 210_176, -7_418);
        private static final Location WHERE_IT_TURNS = new Location(-74_750, 210_174, -7_408);
        private static final Location AT_ITS_POST = new Location(-74_934, 213_446, -7_232);
        /** A monster attacks nobody in its first ten seconds. */
        private static final Duration UNTIL_IT_WATCHES = Duration.ofSeconds(12);

        @Test
        void guard_shouldCatchTheSameIntruderAgain() {
            inTheSanctum(fight -> {
                final Npc guard = guardOf(fight, AT_ITS_POST);
                fight.play(UNTIL_IT_WATCHES);
                for (int time = 1; time <= 3; time++) {
                    approach(fight, guard);
                    fight.play(Duration.ofSeconds(8));
                    fight.require("caught for the %d. time".formatted(time), () -> isAtTheCorner(fight));
                }
            });
        }

        @Test
        void guard_shouldGoOnItsRoute_whenItHasSentAnIntruderAway() {
            inTheSanctum(fight -> {
                final Npc guard = guardOf(fight, ON_A_ROUTE);
                fight.play(UNTIL_IT_WATCHES);
                // On its way it notices nobody, only where it turns.
                fight.playUntil(() -> guard.isInsideRadius2D(WHERE_IT_TURNS, 50));
                approach(fight, guard);
                fight.playUntil(() -> hero(fight).isTeleporting());
                fight.act(() -> hero(fight).onTeleported());
                fight.require("it has caught the intruder", () -> isAtTheCorner(fight));
                fight.playUntil(() -> guard.isInsideRadius2D(ON_A_ROUTE, 20));
                fight.playUntil(() -> guard.isInsideRadius2D(WHERE_IT_TURNS, 20));
                fight.playUntil(() -> guard.isInsideRadius2D(ON_A_ROUTE, 20));
                fight.require("it is on the watch again", () -> !guard.isCoreAIDisabled());
            });
        }

        private void inTheSanctum(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final int[] run = new int[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 80, 0);
                    disguise(fight, hero);
                    talk("SSQSanctumOfTheLordsOfDawn", World.getNpc(LIGHT_OF_DAWN), hero);
                    hero.onTeleported();
                    run[0] = hero.getInstanceId();
                });
                try {
                    fight.playUntil(() -> InstanceManager.getInstance()
                                    .getWorld(hero(fight))
                                    .getAliveNpcs(GUARDS)
                                    .size()
                            == ALL_GUARDS);
                    scene.accept(fight);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0]);
                        forget(hero(fight));
                    });
                }
            }));
        }

        /** The quest has come as far as the sanctum, and its player has the card and the shape of a guard. */
        private static void disguise(RecordedFight fight, Player player) {
            final QuestState quest = ScriptManager.getInstance()
                    .getScript("Q00195_SevenSignsSecretRitualOfThePriests")
                    .newQuestState(player);
            quest.startQuest();
            quest.setCond(STEAL_THE_CONTRACT);
            fight.give(player, IDENTITY_CARD, 1);
            TransformData.getInstance().transformPlayer(SHAPE_OF_A_GUARD, player);
        }

        private static Npc guardOf(RecordedFight fight, Location post) {
            final Npc[] found = new Npc[1];
            fight.act(() -> found[0] = InstanceManager.getInstance().getWorld(hero(fight)).getAliveNpcs(GUARD).stream()
                    .filter(guard -> (guard.getSpawn().getX() == post.getX())
                            && (guard.getSpawn().getY() == post.getY()))
                    .findFirst()
                    .orElseThrow());
            return found[0];
        }

        private static void approach(RecordedFight fight, Npc guard) {
            fight.act(() -> {
                hero(fight)
                        .teleToLocation(
                                new Location(guard.getX(), guard.getY() + 60, guard.getZ()), guard.getInstanceId(), 0);
                hero(fight).onTeleported();
            });
        }

        private static boolean isAtTheCorner(RecordedFight fight) {
            return hero(fight).isInsideRadius2D(FIRST_CORNER, 100);
        }
    }

    /** Seer Ugoros receives one guest at a time, who has a pass for him. */
    @Nested
    @Order(3)
    class GuestsOfUgoros {
        private static final int UGOROS = 18_863;
        private static final int BATRACOS = 32_740;
        private static final int ABYSS_WEED = 18_867;
        private static final int PASS = 15_496;
        private static final int HIGH_GRADE_SCALE = 15_497;
        private static final int MIDDLE_GRADE_SCALE = 15_498;
        private static final List<Point> WEED_PLACES =
                List.of(new Point(95_991, 84_950), new Point(96_084, 85_690), new Point(96_828, 86_134));
        private static final String SCRIPT = "SeerUgoros";
        private final List<Fence> fences = new ArrayList<>();
        private static final String QUEST = "Q00288_HandleWithCare";
        private static final Location HIS_ROOM = new Location(96_804, 85_604, -3_720);
        private static final Location AT_THE_DOOR = new Location(94_763, 83_562, -3_425);

        /** He eats the weed when nobody keeps him from it, and then his scales are worth less. */
        @ParameterizedTest(name = "the guest strikes the weed: {0}")
        @ValueSource(booleans = {true, false})
        void guest_shouldBringBackAScale_andTheNextOneFindHimAgain(boolean strikesTheWeed) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    beginAnew();
                    for (String name : List.of("hero", "next")) {
                        final Player guest = fight.player(name, PlayerClass.WARLORD, 82, 0);
                        guest.setInvul(true);
                        bring(guest, AT_THE_DOOR);
                        final QuestState quest =
                                ScriptManager.getInstance().getScript(QUEST).newQuestState(guest);
                        quest.setState(State.STARTED);
                        quest.setCond(1);
                    }
                    ask(hero(fight), "teleportInside");
                });
                try {
                    fight.require("without a pass nobody gets in", () -> !isInHisRoom(hero(fight)));
                    fight.act(() -> {
                        fight.give(hero(fight), PASS, 1);
                        ask(hero(fight), "teleportInside");
                    });
                    fight.require("with one he does", () -> isInHisRoom(hero(fight)));
                    fight.require("and the pass is gone", () -> count(hero(fight), PASS) == 0);
                    fight.act(() -> {
                        fight.give(next(fight), PASS, 1);
                        ask(next(fight), "teleportInside");
                    });
                    fight.require("the next one waits", () -> !isInHisRoom(next(fight)));
                    fight.require("and keeps the pass", () -> count(next(fight), PASS) == 1);

                    fight.act(() -> seer().reduceCurrentHp(seer().getMaxHp() / 2.0, hero(fight), null));
                    final double[] health = new double[1];
                    fight.act(() -> health[0] = seer().getCurrentHp());
                    final boolean[] gone = new boolean[1];
                    for (int step = 0; (step < 240) && !gone[0]; step++) {
                        fight.play(Duration.ofMillis(250));
                        fight.act(() -> gone[0] = hasGoneForTheWeed());
                    }
                    fight.require("he goes for the abyss weed", this::hasGoneForTheWeed);
                    if (strikesTheWeed) {
                        fight.act(() -> hunted().reduceCurrentHp(1, hero(fight), null));
                        // Not longer: he goes for the next weed at once, and may eat that one.
                        fight.play(Duration.ofMillis(200));
                    } else {
                        fight.act(() -> hunted().doDie(seer()));
                        fight.play(Duration.ofSeconds(4));
                        fight.require("it makes him stronger", () -> seer().getCurrentHp() > health[0]);
                    }
                    fight.act(() -> seer().doDie(hero(fight)));
                    fight.play(Duration.ofSeconds(8));
                    fight.require(
                            "the scale tells whether he has eaten",
                            () -> (count(hero(fight), HIGH_GRADE_SCALE) == (strikesTheWeed ? 1 : 0))
                                    && (count(hero(fight), MIDDLE_GRADE_SCALE) == (strikesTheWeed ? 0 : 1)));

                    fight.play(Duration.ofSeconds(50));
                    fight.act(() -> hero(fight).onTeleported());
                    fight.require("the guest is shown out", () -> hero(fight).isInsideRadius2D(AT_THE_DOOR, 300));
                    fight.play(Duration.ofSeconds(12));
                    fight.require("he is there again", () -> seer() != null);
                    fight.act(() -> ask(next(fight), "teleportInside"));
                    fight.require("for the next one", () -> isInHisRoom(next(fight)));
                    fight.act(() -> ask(next(fight), "teleport_back"));
                    fight.require("who may go at once", () -> next(fight).isInsideRadius2D(AT_THE_DOOR, 300));
                    fight.play(Duration.ofSeconds(4));
                } finally {
                    fight.act(() -> List.of(hero(fight), next(fight)).forEach(HighFiveServerTest::forget));
                }
            }));
        }

        @Test
        void seer_shouldRunToTheWeedAndEatIt_whenNobodyKeepsHimFromIt() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                try {
                    receive(fight, false);
                    final Creature[] weed = new Creature[1];
                    fight.act(() -> weed[0] = hunted());
                    // It grows again after some seconds.
                    final boolean[] eaten = new boolean[1];
                    for (int step = 0; (step < 120) && !eaten[0]; step++) {
                        fight.play(Duration.ofMillis(250));
                        fight.act(() -> eaten[0] = weed[0].isDead());
                    }
                    fight.require("he has got to it", () -> eaten[0]);
                    fight.play(Duration.ofSeconds(2));
                    fight.require("and it has healed him", () -> seer().getCurrentHp() > (seer().getMaxHp() * 0.6));
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        @Test
        void seer_shouldFightHisGuest_whenHeCannotGetToAnyWeed() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                try {
                    receive(fight, true);
                    // Each of the three takes him some seconds.
                    fight.play(Duration.ofSeconds(60));
                    fight.require("he has got to none", () -> seer().getCurrentHp() < (seer().getMaxHp() * 0.6));
                    for (int look = 0; look < 5; look++) {
                        fight.play(Duration.ofSeconds(4));
                        fight.require("he fights his guest", () -> hunted() == hero(fight));
                        fight.require("beside whom he stands", () -> seer().isInsideRadius2D(hero(fight), 150));
                    }
                } finally {
                    fight.act(() -> {
                        fences.forEach(fence -> {
                            FenceData.getInstance().removeFence(fence);
                            fence.decayMe();
                        });
                        forget(hero(fight));
                    });
                }
            }));
        }

        /** Until he goes for a weed, with half of his health. */
        private void receive(RecordedFight fight, boolean weedsAreFenced) {
            fight.act(() -> {
                beginAnew();
                final Player guest = fight.player("hero", PlayerClass.WARLORD, 82, 0);
                guest.setInvul(true);
                bring(guest, AT_THE_DOOR);
            });
            fight.playOn(new Ground(HIS_ROOM.getX(), HIS_ROOM.getY(), HIS_ROOM.getZ(), List.of()));
            fight.act(() -> {
                if (weedsAreFenced) {
                    WEED_PLACES.forEach(place -> fences.add(FenceData.getInstance()
                            .spawnFence(place.x, place.y, HIS_ROOM.getZ(), 600, 600, 1, 0, FenceState.CLOSED)));
                }
                fight.give(hero(fight), PASS, 1);
                ask(hero(fight), "teleportInside");
                // Not beside a weed.
                bring(hero(fight), HIS_ROOM);
                Health.setHp(seer(), seer().getMaxHp() / 2.0);
            });
            final boolean[] gone = new boolean[1];
            for (int step = 0; (step < 240) && !gone[0]; step++) {
                fight.play(Duration.ofMillis(250));
                fight.act(() -> gone[0] = hasGoneForTheWeed());
            }
            fight.require("he goes for the abyss weed", this::hasGoneForTheWeed);
            fight.require("which is not beside him", () -> !seer().isInsideRadius2D(hunted(), 200));
        }

        private void beginAnew() {
            final Quest old = ScriptManager.getInstance().getScript(SCRIPT);
            if (old == null) {
                // The server may have brought him before, and he walks about by its clock.
                World.getVisibleObjects().stream()
                        .filter(object -> (object instanceof Npc npc) && (npc.getId() == UGOROS))
                        .toList()
                        .forEach(object -> ((Npc) object).deleteMe());
                ReflectionTestUtils.invokeMethod(newScript(SCRIPT), "come");
                return;
            }
            // His timers of before run on the loop of the server, which waits, and keep new ones from starting.
            old.cancelQuestTimers("ugoros_respawn");
            old.cancelQuestTimers("ugoros_shout");
            old.onEvent(seer() == null ? "ugoros_respawn" : "ugoros_shout", null, null);
            seer().teleToLocation(HIS_ROOM);
        }

        private static void bring(Player player, Location place) {
            player.teleToLocation(place, 0, 0);
            player.onTeleported();
        }

        private void ask(Player player, String event) {
            final Npc batracos = World.getNpc(BATRACOS);
            final Quest old = ScriptManager.getInstance().getScript(SCRIPT);
            if (old == null) {
                context.getBean(Scripts.class).click(SCRIPT, event, player, batracos);
            } else {
                old.onEvent(event, batracos, player);
            }
            player.onTeleported();
        }

        private static Player next(RecordedFight fight) {
            return fight.creature("next");
        }

        /** {@code null} while he is dead. */
        private static Npc seer() {
            final Npc seer = World.getNpc(UGOROS);
            return (seer == null) || seer.isDead() ? null : seer;
        }

        private static Creature hunted() {
            return seer().asAttackable().getMostHated();
        }

        private boolean hasGoneForTheWeed() {
            return (hunted() instanceof Npc weed) && (weed.getId() == ABYSS_WEED) && !weed.isDead();
        }

        private static boolean isInHisRoom(Player player) {
            return player.isInsideRadius2D(HIS_ROOM, 1_500);
        }

        private static long count(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }
    }

    /** The four hideouts of the guild of Jinia: Rafforty lets in who has not heard her out yet. */
    @Nested
    @Order(3)
    class HideoutsOfJinia {
        private static final int RAFFORTY = 32_020;

        @ParameterizedTest(name = "hideout {0} of {1}")
        @CsvSource({
            "1, Q10284_AcquisitionOfDivineSword, 140, 2",
            "2, Q10285_MeetingSirra, 141, 6",
            "3, Q10286_ReunionWithSirra, 145, 4",
            "4, Q10287_StoryOfThoseLeft, 146, 4"
        })
        void rafforty_shouldLetIn_untilTheStepAfterTheTalk(int number, String quest, int template, int lastStep) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 82, 0);
                    hero.teleToLocation(World.getNpc(RAFFORTY).getLocation());
                    hero.onTeleported();
                });
                try {
                    assertThat(templateAfterTheTalk(fight, number))
                            .as("without the quest")
                            .isZero();
                    fight.act(() -> ScriptManager.getInstance()
                            .getScript(quest)
                            .newQuestState(hero(fight))
                            .startQuest());
                    assertThat(templateAfterTheTalk(fight, number))
                            .as("with its first step")
                            .isEqualTo(template);
                    fight.require(
                            "which has moved on",
                            () -> hero(fight).getQuestState(quest).getCond() == 2);
                    fight.act(() -> hero(fight).getQuestState(quest).setCond(lastStep));
                    assertThat(templateAfterTheTalk(fight, number))
                            .as("with the last")
                            .isEqualTo(template);
                    fight.act(() -> hero(fight).getQuestState(quest).setCond(lastStep + 1));
                    assertThat(templateAfterTheTalk(fight, number))
                            .as("after the talk")
                            .isZero();
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        /** The run is closed again, so that the next talk opens a new one. */
        private int templateAfterTheTalk(RecordedFight fight, int number) {
            final int[] template = new int[1];
            fight.act(() -> {
                click("JiniaGuildHideout", String.valueOf(number), World.getNpc(RAFFORTY), hero(fight));
                hero(fight).onTeleported();
                final InstanceWorld run = InstanceManager.getInstance().getPlayerWorld(hero(fight));
                if (run != null) {
                    template[0] = run.getTemplateId();
                    InstanceManager.getInstance().destroyInstance(run.getInstanceId());
                    hero(fight).onTeleported();
                }
            });
            return template[0];
        }
    }

    /** Whoever returns to a village has left the rift; before, the next jump pulled it back in and its party held it. */
    @Nested
    class LeavingTheDimensionalRift {
        private static final byte RECRUITS = 1;
        private static final byte FIRST_ROOM = 1;
        private static final Location GIRAN = new Location(83_400, 147_943, -3_404);
        private static final int JUMP_SECONDS = 10;
        private static final String LEAVE_PARTY = "44";

        @Test
        void jump_shouldLeaveWhereItIs_whoHasLeft() {
            stage(3, (fight, members) -> {
                final Player gone = members.getFirst();
                teleport(fight, gone);

                jump(fight, members);

                fight.act(() -> {
                    assertThat(gone.isInsideRadius2D(GIRAN, 500))
                            .as("who has left")
                            .isTrue();
                    assertThat(members.get(1).isInsideRadius2D(GIRAN, 500)).isFalse();
                    assertThat(gone.getParty().isInDimensionalRift())
                            .as("the others go on")
                            .isTrue();
                });
            });
        }

        @Test
        void jump_shouldLeaveWhereItIs_whoIsStillOnItsWayToTheVillage() {
            stage(3, (fight, members) -> {
                final Player gone = members.getFirst();
                fight.act(() -> gone.teleToLocation(GIRAN));

                jump(fight, members);

                fight.act(() -> assertThat(gone.isInsideRadius2D(GIRAN, 500)).isTrue());
            });
        }

        @Test
        void jump_shouldTakeAlong_whoStillLoadsTheRoomBefore() {
            stage(3, (fight, members) -> {
                final Player slow = members.getLast();
                playAJump(fight);
                arrive(fight, members.subList(0, 2));

                jump(fight, members);

                fight.act(() -> {
                    final DimensionalRift rift = slow.getParty().getDimensionalRift();
                    assertThat(members)
                            .allMatch(member -> member.isInsideRadius2D(rift.getRoomCoord(rift.getCurrentRoom()), 300));
                });
            });
        }

        @Test
        void leaveParty_shouldBeAllowed_onlyToWhoHasLeftTheRift() {
            stage(4, (fight, members) -> {
                // Not the leader, with whom the party ends.
                teleport(fight, members.getLast());

                fight.send("member3", LEAVE_PARTY);
                fight.send("member1", LEAVE_PARTY);
                fight.play(Duration.ofSeconds(1));

                fight.act(() ->
                        assertThat(members).extracting(Player::isInParty).containsExactly(true, true, true, false));
            });
        }

        @Test
        void rift_shouldEnd_whenTooFewAreLeftInside() {
            stage(2, (fight, members) -> {
                teleport(fight, members.getFirst());

                fight.act(() -> {
                    final Player last = members.getLast();
                    assertThat(last.getParty().isInDimensionalRift()).isFalse();
                    assertThat(DimensionalRiftManager.getInstance()
                                    .checkIfInPeaceZone(last.getX(), last.getY(), last.getZ()))
                            .as("in the waiting room")
                            .isTrue();
                });
            });
        }

        private void stage(int count, BiConsumer<RecordedFight, List<Player>> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                final List<Player> members = new ArrayList<>();
                final ChangedSetting<RiftSettings> settings = ChangedSetting.of(
                        GameSettings.RIFT,
                        "shortest-stay=" + JUMP_SECONDS + "s",
                        "longest-stay=" + JUMP_SECONDS + "s",
                        "monsters-after=1h");
                try {
                    fight.act(() -> {
                        for (int i = 0; i < count; i++) {
                            members.add(fight.player("member" + i, PlayerClass.WARRIOR, 1 + 40 * i));
                        }
                        final Party party = new Party(members.getFirst(), PartyDistributionType.FINDERS_KEEPERS);
                        members.getFirst().setParty(party);
                        members.stream().skip(1).forEach(member -> member.joinParty(party));
                        new DimensionalRift(party, RECRUITS, FIRST_ROOM);
                    });
                    arrive(fight, members);

                    scene.accept(fight, members);
                } finally {
                    fight.act(() -> members.stream()
                            .map(Player::getParty)
                            .filter(party -> party != null && party.isInDimensionalRift())
                            .findFirst()
                            .ifPresent(party -> party.getDimensionalRift().killRift()));
                    settings.close();
                }
            }));
        }

        private static void teleport(RecordedFight fight, Player member) {
            fight.act(() -> member.teleToLocation(GIRAN));
            arrive(fight, List.of(member));
        }

        /** The room of a boss holds them half as long again. */
        private static void playAJump(RecordedFight fight) {
            fight.play(Duration.ofSeconds(JUMP_SECONDS + JUMP_SECONDS / 2 + 1));
        }

        private static void jump(RecordedFight fight, List<Player> members) {
            playAJump(fight);
            arrive(fight, members);
        }

        /** The client says so when it has loaded the place. */
        private static void arrive(RecordedFight fight, List<Player> members) {
            fight.act(() -> members.stream().filter(Player::isTeleporting).forEach(Player::onTeleported));
        }
    }

    /** What the small dungeons take at once: who enters, and a party that goes from room to room. */
    @Nested
    @Order(3)
    class PassesOfTheSmallDungeons {
        private static final int LEVEL = 82;
        private static final List<String> PARTY =
                IntStream.range(0, 9).mapToObj(number -> "member" + number).toList();
        /** Until everybody stands there. */
        private static final Duration UNTIL_ALL_HAVE_COME = Duration.ofSeconds(3);

        private static final Duration UNTIL_ALL_ARE_THERE = Duration.ofSeconds(1);

        /** The guide who leads into the dungeon, and how many NPCs wait in it. */
        private record Entry(String script, int guide, String link, int npcs) {}

        private static final Entry CHAMBER_OF_THE_TOWER = new Entry("ChambersOfDelusion", 32_663, null, 9 + 69);
        private static final Entry SANCTUM = new Entry("SSQSanctumOfTheLordsOfDawn", 32_575, null, 5 + 60);
        private static final Entry ISLE = new Entry("PailakaDevilsLegacy", 32_498, "enter", 17 + 163);
        /** With the ten prisoners of Amaskari. */
        private static final Entry TOWN = new Entry("UrbanArea", 32_346, null, 11 + 41 + 10);

        @Test
        void party_shouldGoThroughTheTower_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(passes -> play(CHAMBER_OF_THE_TOWER, PARTY, passes, (fight, run) -> {
                final Location[] room = new Location[1];
                fight.act(() -> room[0] = first(fight).getLocation());
                passes.play(fight, PARTY, "another room", UNTIL_ALL_ARE_THERE, () -> ask(fight, run, "next_room"));
                fight.require(
                        "everybody is in another room",
                        () -> members(fight, PARTY)
                                .noneMatch(member -> member.isInsideRadius2D(room[0], 500)
                                        || !member.isInsideRadius2D(first(fight), 300)
                                        || (member.getInstanceId() != run.getInstanceId())));
                passes.play(fight, PARTY, "the way out", UNTIL_ALL_ARE_THERE, () -> ask(fight, run, "go_out"));
                fight.require(
                        "everybody is outside",
                        () -> members(fight, PARTY).allMatch(member -> member.getInstanceId() == 0));
            }));
        }

        @Test
        void player_shouldEnterTheSanctum_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(passes -> play(SANCTUM, List.of("member0"), passes, (_, _) -> {}));
        }

        @Test
        void player_shouldEnterTheDevilsIsle_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(passes -> play(ISLE, List.of("member0"), passes, (_, _) -> {}));
        }

        @Test
        void party_shouldEnterTheTownOfTheNatives_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(passes -> play(TOWN, PARTY, passes, (_, _) -> {}));
        }

        private void play(
                Entry entry, List<String> names, PassWatch passes, BiConsumer<RecordedFight, InstanceWorld> inside) {
            onLoop(() -> RecordedFight.stageForMeasuring(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> gather(fight, names, World.getNpc(entry.guide)));
                try {
                    passes.play(fight, PARTY, "the entry", UNTIL_ALL_HAVE_COME, () -> {
                        enter(entry, first(fight));
                        run[0] = InstanceManager.getInstance().getWorld(first(fight));
                    });
                    fight.require(
                            "everybody is in",
                            () -> members(fight, names)
                                    .allMatch(member -> member.getInstanceId() == run[0].getInstanceId()));
                    fight.require(
                            "and everybody who waits there",
                            () -> run[0].getAliveNpcs().size() == entry.npcs);
                    inside.accept(fight, run[0]);
                } finally {
                    fight.act(() -> {
                        if (run[0] != null) {
                            InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        }
                        members(fight, names).forEach(HighFiveServerTest::forget);
                    });
                }
            }));
        }

        private static void gather(RecordedFight fight, List<String> names, Npc guide) {
            for (String name : names) {
                final Player member = fight.player(name, PlayerClass.WARLORD, LEVEL, 0);
                member.setInvul(true);
                admitToHellbound(member);
                member.teleToLocation(guide.getLocation());
                member.onTeleported();
            }
            final Player first = first(fight);
            if (names.size() > 1) {
                first.setParty(new Party(first, PartyDistributionType.FINDERS_KEEPERS));
                members(fight, names).skip(1).forEach(member -> member.joinParty(first.getParty()));
            }
            GuardsOfTheDawn.disguise(fight, first);
            ScriptManager.getInstance()
                    .getScript("Q00129_PailakaDevilsLegacy")
                    .newQuestState(first)
                    .startQuest();
        }

        /** As a game master, whom nobody asks how much the natives trust the players. */
        private void enter(Entry entry, Player player) {
            final Npc guide = World.getNpc(entry.guide);
            player.setAccessLevel(100);
            if (entry.link == null) {
                talk(entry.script, guide, player);
            } else {
                click(entry.script, entry.link, guide, player);
            }
            player.setAccessLevel(0);
        }

        private void ask(RecordedFight fight, InstanceWorld run, String link) {
            click("ChambersOfDelusion", link, run.getNpc(32_693), first(fight));
        }

        private static Stream<Player> members(RecordedFight fight, List<String> names) {
            return names.stream().map(fight::creature);
        }

        private static Player first(RecordedFight fight) {
            return fight.creature("member0");
        }
    }

    /** Pailaka with the injured dragon, once in the life of a character: from the shaman to the reward. */
    @Nested
    @Order(3)
    class RescueOfTheInjuredDragon {
        private static final String QUEST = "Q00144_PailakaInjuredDragon";

        private static final int TEMPLATE = 45;
        private static final int SHAMAN = 32_499;
        private static final int SUPPORTER_AT_THE_ENTRANCE = 32_502;
        private static final int OFFICER = 32_509;
        private static final int SUPPORTER_WITH_THE_REWARD = 32_512;
        private static final int LATANA = 18_660;
        private static final int SPEAR = 13_052;
        private static final int ENHANCED_SPEAR = 13_053;
        private static final int COMPLETE_SPEAR = 13_054;
        private static final int FIRST_UPGRADE = 13_056;
        private static final int SECOND_UPGRADE = 13_057;
        private static final int SHIRT = 13_296;
        /** Recruits, footmen, warriors, officers, elite guards and their commanders: they carry the first upgrade. */
        private static final int[] FIRST_WALLS = {18_635, 18_636, 18_642, 18_646, 18_653, 18_654};
        /** Great magi, generals, head guards, the guards of the prophet and himself: the second one. */
        private static final int[] LAST_WALLS = {18_649, 18_650, 18_655, 18_657, 18_659};
        /** Behind the first wall, and where a player lands who walks past it. */
        private static final Location BEHIND_THE_FIRST_WALL = new Location(121_600, -45_700, -2_908);

        private static final Location BEFORE_THE_FIRST_WALL = new Location(123_167, -45_743, -3_023);

        @Test
        void player_shouldGrowTheSpear_defeatLatana_andBeRewardedOnce() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 75, 0);
                    hero.setInvul(true);
                    bring(hero, World.getNpc(SHAMAN).getLocation(), 0);
                    ScriptManager.getInstance().getScript(QUEST).newQuestState(hero);
                    follow("start", World.getNpc(SHAMAN), hero);
                    follow("3", World.getNpc(SHAMAN), hero);
                    hero.onTeleported();
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("he is in a Pailaka of his own", () -> run[0].getTemplateId() == TEMPLATE);
                    fight.act(() -> follow("2", run[0].getNpc(SUPPORTER_AT_THE_ENTRANCE), hero(fight)));
                    fight.require("the supporter gives him the spear", () -> count(fight, SPEAR) == 1);

                    fight.act(() -> walkPastTheFirstWall(hero(fight), run[0].getInstanceId()));
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> hero(fight).onTeleported());
                    fight.require(
                            "nobody walks past a wall that stands",
                            () -> hero(fight).isInsideRadius2D(BEFORE_THE_FIRST_WALL, 300));

                    strikeDown(fight, run[0], FIRST_WALLS);
                    fight.require("the walls have brought the first upgrade", () -> count(fight, FIRST_UPGRADE) == 1);
                    fight.act(() -> walkPastTheFirstWall(hero(fight), run[0].getInstanceId()));
                    fight.play(Duration.ofSeconds(1));
                    fight.require(
                            "past a fallen one he may go",
                            () -> hero(fight).isInsideRadius2D(BEHIND_THE_FIRST_WALL, 300));
                    fight.act(() -> follow("1", run[0].getNpc(OFFICER), hero(fight)));
                    fight.require(
                            "the officer enhances the spear",
                            () -> (count(fight, ENHANCED_SPEAR) == 1) && (count(fight, SPEAR) == 0));
                    strikeDown(fight, run[0], LAST_WALLS);
                    fight.require("the last walls have brought the second", () -> count(fight, SECOND_UPGRADE) == 1);
                    fight.act(() -> follow("1", run[0].getNpc(OFFICER), hero(fight)));
                    fight.require("the spear is complete", () -> count(fight, COMPLETE_SPEAR) == 1);

                    fight.act(() -> bring(hero(fight), new Location(105_600, -41_800, -1_800), run[0].getInstanceId()));
                    fight.play(Duration.ofSeconds(45));
                    fight.require(
                            "after the film Latana fights",
                            () -> !((Attackable) run[0].getNpc(LATANA)).isCoreAIDisabled());
                    fight.require(
                            "with him",
                            () -> hero(fight) == run[0].getNpc(LATANA).getTarget());
                    strikeDown(fight, run[0], LATANA);
                    fight.require(
                            "with her defeat somebody comes with the reward",
                            () -> alive(run[0], SUPPORTER_WITH_THE_REWARD) == 1);
                    fight.act(() -> {
                        follow("1", run[0].getNpc(SUPPORTER_WITH_THE_REWARD), hero(fight));
                        follow("1", run[0].getNpc(SUPPORTER_WITH_THE_REWARD), hero(fight));
                    });
                    fight.require("he is rewarded once", () -> count(fight, SHIRT) == 1);
                    fight.require("and the spear stays there", () -> count(fight, COMPLETE_SPEAR) == 0);
                    fight.play(GameSettings.REFLECTION.get().closesAfter().plusSeconds(1));
                    fight.act(() -> hero(fight).onTeleported());
                    fight.require(
                            "the run is closed",
                            () -> InstanceManager.getInstance().getInstance(run[0].getInstanceId()) == null);
                    fight.require(
                            "he is with the shaman again",
                            () -> (hero(fight).getInstanceId() == 0)
                                    && hero(fight).isInsideRadius2D(World.getNpc(SHAMAN), 300));
                    fight.act(() -> {
                        follow("start", World.getNpc(SHAMAN), hero(fight));
                        follow("3", World.getNpc(SHAMAN), hero(fight));
                    });
                    fight.require(
                            "who has done it does not enter again",
                            () -> hero(fight).getInstanceId() == 0);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        forget(hero(fight));
                    });
                }
            }));
        }

        private static void bring(Player player, Location place, int instance) {
            player.teleToLocation(place, instance, 0);
            player.onTeleported();
        }

        /** On foot: who is still loading a place enters no zone. */
        private static void walkPastTheFirstWall(Player player, int instance) {
            bring(player, BEFORE_THE_FIRST_WALL, instance);
            player.setXYZ(BEHIND_THE_FIRST_WALL);
            player.revalidateZone(true);
        }

        private static long count(RecordedFight fight, int item) {
            return hero(fight).getInventory().getInventoryItemCount(item, -1);
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static void strikeDown(RecordedFight fight, InstanceWorld run, int... ids) {
            fight.act(() -> run.getAliveNpcs(ids).stream()
                    .filter(Npc::isSpawned)
                    .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
            fight.play(Duration.ofSeconds(8));
        }

        private void follow(String link, Npc npc, Player player) {
            context.getBean(Scripts.class).click(QUEST, link, player, npc);
        }
    }

    /** Who saves the kindred of Fafurion from its tormentors gets the scale that the fight against Tears asks for. */
    @Nested
    @Order(3)
    class RescueOfTheKindredOfFafurion {
        private static final int DARK_WATER_DRAGON = 22_267;
        private static final int KINDRED = 18_482;
        private static final int WATER_DRAGON_SCALE = 9_691;
        /** The dragon with its shades, the kindred with its tormentors: none of them has a place in the world. */
        private static final Set<Integer> COMPANY = Set.of(DARK_WATER_DRAGON, 22_268, 22_269, KINDRED, 22_270, 22_271);

        @Test
        void kindred_shouldLeaveAScale_whenItLivesForTwoMinutes() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 82, 0);
                    hero.setInvul(true);
                    final Npc dragon = Quest.addSpawn(DARK_WATER_DRAGON, hero.getLocation());
                    dragon.reduceCurrentHp(dragon.getMaxHp() + 1, hero, null);
                });
                try {
                    fight.play(Duration.ofSeconds(8));
                    fight.act(() -> Objects.requireNonNull(World.getNearestVisibleObjectInRange(
                                    hero(fight), Npc.class, 1_000, npc -> npc.getId() == KINDRED))
                            .setInvul(true));
                    fight.require("not at once", () -> scales(hero(fight)) == 0);
                    fight.play(Duration.ofMinutes(2));
                    fight.require("the kindred has left its scale", () -> scales(hero(fight)) == 1);
                } finally {
                    fight.act(() -> sweep(hero(fight)));
                }
            }));
        }

        /** The scenes behind it stand in the same place. */
        private static void sweep(Player hero) {
            for (WorldObject left : List.copyOf(World.getVisibleObjects())) {
                if ((left instanceof Npc npc) && COMPANY.contains(npc.getId())) {
                    npc.deleteMe();
                } else if ((left instanceof GroundItem) && hero.isInsideRadius2D(left, 1_000)) {
                    left.decayMe();
                }
            }
        }

        /** In the bag or on the ground. */
        private static long scales(Player hero) {
            return hero.getInventory().getInventoryItemCount(WATER_DRAGON_SCALE, -1)
                    + World.getVisibleObjects().stream()
                            .filter(object ->
                                    (object instanceof GroundItem item) && (item.getId() == WATER_DRAGON_SCALE))
                            .count();
        }
    }

    /** The Labyrinth of the Abyss for level 39: its three rooms weaken the boss, and one run a day is allowed. */
    @Nested
    @Order(3)
    class RunOfALabyrinth {
        private static final int LUCAS = 30_071;
        private static final int BATHIS = 30_332;
        private static final int MATHIAS = 31_340;
        private static final String LEVEL_39 = "5";
        private static final int TEMPLATE = 74;
        /** The shaman looks like the others; with it their coming back ends. */
        private static final int FIRST_ROOM = 22_489;

        private static final int SECOND_ROOM = 22_490;
        private static final int SMALL_BOSS = 25_617;
        private static final int BOSS = 29_132;
        private static final int TELEPORTER = 32_496;
        /** What each room takes from the boss. */
        private static final int DEFENCE_GONE = 5_699;

        private static final int MAGIC_DEFENCE_GONE = 5_700;
        private static final int ATTACK_GONE = 5_701;

        private static final String HALL_23 = "0";
        private static final int BOSS_OF_23 = 18_554;
        private static final int HALL_OF_73 = 72;
        private static final int LABYRINTH_OF_78 = 78;
        private static final int BUFF_OF_THE_NEWBIE = 4_322;
        private static final int MIGHT = 1_068;
        private static final int TOO_FAR = 2_096;
        private static final int WRONG_LEVEL = 2_097;
        private static final int MAY_NOT_ENTER_YET = 2_100;
        private static final int NO_PARTY = 2_101;
        private static final int PARTY_TOO_BIG = 2_102;
        private static final int NO_LEADER = 2_185;

        @Test
        void party_shouldWeakenTheBossRoomByRoom_andBeRefusedOnTheSameDay() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    final Player mate = fight.player("mate", PlayerClass.WARRIOR, 100);
                    final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
                    hero.setParty(party);
                    mate.joinParty(party);
                    for (Player player : List.of(hero, mate)) {
                        player.setInvul(true);
                        player.teleToLocation(World.getNpc(LUCAS).getLocation());
                        player.onTeleported();
                    }
                    enter(fight);
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("both are in", () -> mate(fight).getInstanceId() == run[0].getInstanceId());
                    fight.require("in the labyrinth", () -> run[0].getTemplateId() == TEMPLATE);
                    final long[] ofTheFirstRoom = new long[1];
                    fight.act(() -> ofTheFirstRoom[0] = alive(run[0], FIRST_ROOM));
                    strikeDown(fight, run[0], FIRST_ROOM);
                    fight.require("the first room weakens the boss", () -> isUnder(run[0], DEFENCE_GONE));
                    fight.play(Duration.ofSeconds(40));
                    fight.require(
                            "with the shaman gone nobody comes back",
                            () -> (ofTheFirstRoom[0] > 1) && (alive(run[0], FIRST_ROOM) == 0));

                    strikeDown(fight, run[0], SECOND_ROOM);
                    fight.require("the second room weakens him too", () -> isUnder(run[0], MAGIC_DEFENCE_GONE));
                    fight.require("the run is not taken yet", () -> !isTaken(hero(fight)));
                    strikeDown(fight, run[0], SMALL_BOSS);
                    fight.require("so does the small boss", () -> isUnder(run[0], ATTACK_GONE));
                    fight.require(
                            "his death takes the run of the day from both",
                            () -> isTaken(hero(fight)) && isTaken(mate(fight)));
                    strikeDown(fight, run[0], BOSS);
                    fight.require("the boss is dead", () -> alive(run[0], BOSS) == 0);

                    fight.act(() -> {
                        talk("Kamaloka", run[0].getNpc(TELEPORTER), hero(fight));
                        hero(fight).onTeleported();
                        mate(fight).onTeleported();
                    });
                    fight.require(
                            "both are with the captain again",
                            () -> Stream.of(hero(fight), mate(fight))
                                    .allMatch(player -> (player.getInstanceId() == 0)
                                            && player.isInsideRadius2D(World.getNpc(LUCAS), 300)));
                    fight.play(Duration.ofMinutes(6));
                    fight.require(
                            "the run is closed",
                            () -> InstanceManager.getInstance().getInstance(run[0].getInstanceId()) == null);
                    fight.act(() -> enter(fight));
                    fight.require("no second one on this day", () -> hero(fight).getInstanceId() == 0);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        for (Player player : List.of(hero(fight), mate(fight))) {
                            InstanceManager.getInstance().deleteInstanceTime(player, TEMPLATE);
                            forget(player);
                        }
                    });
                }
            }));
        }

        /** The lock is that of the kind, whichever level was played: a player of level 78 fits three labyrinths and a hall. */
        @Test
        void runOfTheDay_shouldBeOneForAllLabyrinths_andLeaveTheHallsOpen() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> gather(fight, MATHIAS, 78, "hero", "mate"));
                try {
                    fight.act(() -> Reentries.lock(
                            mate(fight),
                            LABYRINTH_OF_78,
                            ClockBridge.wallMillis() + Duration.ofDays(1).toMillis()));
                    for (String labyrinth : List.of("16", "17", "18")) {
                        assertThat(fight.messagesTo("hero", () -> ask(fight, "hero", MATHIAS, labyrinth)))
                                .as("labyrinth " + labyrinth)
                                .containsExactly(MAY_NOT_ENTER_YET);
                    }
                    fight.act(() -> ask(fight, "hero", MATHIAS, "15"));
                    fight.require("a hall is another kind", () -> templateOf(hero(fight)) == HALL_OF_73);
                } finally {
                    fight.act(() -> leaveNothing(fight, "hero", "mate"));
                }
            }));
        }

        @Test
        void leader_shouldHearWhyNobodyEnters() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final String[] names = {"hero", "mate", "third", "fourth", "fifth", "sixth", "seventh"};
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 23, 0)
                        .teleToLocation(World.getNpc(BATHIS).getLocation()));
                try {
                    final List<Integer> alone = fight.messagesTo("hero", () -> ask(fight, "hero", BATHIS, HALL_23));
                    fight.act(() -> gather(fight, BATHIS, 23, "hero", "mate"));
                    final List<Integer> byTheMate = fight.messagesTo("mate", () -> ask(fight, "mate", BATHIS, HALL_23));
                    fight.act(() -> mate(fight)
                            .setXYZ(
                                    World.getNpc(BATHIS).getX() + 1_100,
                                    World.getNpc(BATHIS).getY(),
                                    World.getNpc(BATHIS).getZ()));
                    final List<Integer> tooFar = fight.messagesTo("hero", () -> ask(fight, "hero", BATHIS, HALL_23));
                    fight.act(() -> mate(fight)
                            .setXYZ(
                                    World.getNpc(BATHIS).getX(),
                                    World.getNpc(BATHIS).getY(),
                                    World.getNpc(BATHIS).getZ()));
                    final List<Integer> tooLow = fight.messagesTo("hero", () -> ask(fight, "hero", BATHIS, "2"));
                    fight.act(() -> gather(fight, BATHIS, 23, names));
                    final List<Integer> tooMany = fight.messagesTo("hero", () -> ask(fight, "hero", BATHIS, HALL_23));

                    assertThat(List.of(alone, byTheMate, tooFar, tooLow, tooMany))
                            .containsExactly(
                                    List.of(NO_PARTY),
                                    List.of(NO_LEADER),
                                    List.of(TOO_FAR),
                                    List.of(WRONG_LEVEL),
                                    List.of(PARTY_TOO_BIG));
                    fight.require(
                            "nobody has entered",
                            () -> Stream.of(names)
                                    .allMatch(name -> fight.creature(name).getInstanceId() == 0));
                } finally {
                    fight.act(() -> leaveNothing(fight, names));
                }
            }));
        }

        @Test
        void hall_shouldKeepOnlyTheBuffsOfTheNewbie_andCloseFiveMinutesAfterItsBoss() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    gather(fight, BATHIS, 23, "hero", "mate");
                    for (int buff : List.of(BUFF_OF_THE_NEWBIE, MIGHT)) {
                        SkillData.getInstance().getSkill(buff, 1).applyEffects(hero(fight), hero(fight));
                    }
                });
                fight.require("both work", () -> hero(fight).isAffectedBySkill(MIGHT));
                try {
                    fight.act(() -> {
                        ask(fight, "hero", BATHIS, HALL_23);
                        run[0] = InstanceManager.getInstance().getWorld(hero(fight));
                    });
                    fight.require(
                            "one stays",
                            () -> hero(fight).isAffectedBySkill(BUFF_OF_THE_NEWBIE)
                                    && !hero(fight).isAffectedBySkill(MIGHT));
                    fight.require(
                            "a hall has a boss and nothing else",
                            () -> run[0].getAliveNpcs().stream()
                                    .map(Npc::getId)
                                    .toList()
                                    .equals(List.of(BOSS_OF_23)));
                    strikeDown(fight, run[0], BOSS_OF_23);
                    fight.require(
                            "its death takes the run",
                            () -> InstanceManager.getInstance().getInstanceTime(mate(fight), run[0].getTemplateId())
                                    > ClockBridge.wallMillis());
                    fight.play(Duration.ofMinutes(4));
                    fight.require("it is still open", () -> hero(fight).getInstanceId() == run[0].getInstanceId());
                    fight.play(Duration.ofMinutes(1));
                    fight.act(() -> {
                        hero(fight).onTeleported();
                        mate(fight).onTeleported();
                    });
                    fight.require(
                            "five minutes later both are where the leader stood",
                            () -> Stream.of(hero(fight), mate(fight))
                                    .allMatch(player -> (player.getInstanceId() == 0)
                                            && player.isInsideRadius2D(World.getNpc(BATHIS), 300)));
                } finally {
                    fight.act(() -> leaveNothing(fight, "hero", "mate"));
                }
            }));
        }

        @Test
        void firstRoom_shouldFillAgain_whileItsShamanLives() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                final long[] all = new long[1];
                fight.act(() -> {
                    gather(fight, LUCAS, 39, "hero", "mate");
                    ask(fight, "hero", LUCAS, LEVEL_39);
                    run[0] = InstanceManager.getInstance().getWorld(hero(fight));
                    all[0] = alive(run[0], FIRST_ROOM);
                });
                try {
                    fight.act(() -> run[0].getAliveNpcs(FIRST_ROOM).stream()
                            .filter(npc -> npc.getSpawn().getRespawnDelay() > 0)
                            .findFirst()
                            .orElseThrow()
                            .doDie(hero(fight)));
                    fight.play(Duration.ofSeconds(10));
                    fight.require("one is gone", () -> alive(run[0], FIRST_ROOM) == (all[0] - 1));
                    fight.play(Duration.ofSeconds(30));
                    fight.require("and back", () -> alive(run[0], FIRST_ROOM) == all[0]);
                    fight.require("the boss is as strong as before", () -> !isUnder(run[0], DEFENCE_GONE));
                } finally {
                    fight.act(() -> leaveNothing(fight, "hero", "mate"));
                }
            }));
        }

        @ParameterizedTest(name = "level {2}")
        @CsvSource({
            "0, 30332, 23, 57, 18554", "1, 30332, 26, 58, 18555", "3, 30071, 33, 60, 18558",
            "4, 30071, 36, 61, 18559", "6, 30916, 43, 63, 18562", "7, 30916, 46, 64, 18564",
            "9, 30196, 53, 66, 18566", "10, 30196, 56, 67, 18568", "12, 31981, 63, 69, 18571",
            "13, 31981, 66, 70, 18573", "15, 31340, 73, 72, 18577", "2, 30332, 29, 73, 29129",
            "5, 30071, 39, 74, 29132", "8, 30916, 49, 75, 29135", "11, 30196, 59, 76, 29138",
            "14, 31981, 69, 77, 29141", "16, 31340, 78, 78, 29144", "17, 31340, 81, 79, 29147",
            "18, 31340, 83, 134, 25710"
        })
        void captain_shouldOpenEachOfTheirOwn_withItsBoss(
                String kamaloka, int captain, int level, int template, int boss) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> gather(fight, captain, level, "hero", "mate"));
                try {
                    fight.act(() -> ask(fight, "hero", captain, kamaloka));
                    fight.require("both are in", () -> templateOf(hero(fight)) == template);
                    fight.require("with the mate", () -> templateOf(mate(fight)) == template);
                    fight.require(
                            "the boss waits",
                            () -> alive(InstanceManager.getInstance().getWorld(hero(fight)), boss) == 1);
                } finally {
                    fight.act(() -> leaveNothing(fight, "hero", "mate"));
                }
            }));
        }

        /** The first of them leads; who is there already stays as it is. All stand with this captain. */
        private static void gather(RecordedFight fight, int captain, int level, String... names) {
            for (String name : names) {
                final Player known = fight.creature(name);
                final Player player = known != null ? known : fight.player(name, PlayerClass.WARRIOR, level, 0);
                player.setInvul(true);
                player.teleToLocation(World.getNpc(captain).getLocation());
                player.onTeleported();
                final Player leader = fight.creature(names[0]);
                if (leader.getParty() == null) {
                    leader.setParty(new Party(leader, PartyDistributionType.FINDERS_KEEPERS));
                }
                if (player.getParty() == null) {
                    player.joinParty(leader.getParty());
                }
            }
        }

        private void ask(RecordedFight fight, String who, int captain, String kamaloka) {
            final Player player = fight.creature(who);
            click("Kamaloka", kamaloka, World.getNpc(captain), player);
            if (player.isInParty()) {
                player.getParty().getMembers().forEach(Player::onTeleported);
            }
        }

        private static int templateOf(Player player) {
            final InstanceWorld run = InstanceManager.getInstance().getPlayerWorld(player);
            return run == null ? 0 : run.getTemplateId();
        }

        private static void leaveNothing(RecordedFight fight, String... names) {
            final InstanceWorld run = InstanceManager.getInstance().getPlayerWorld(hero(fight));
            if (run != null) {
                InstanceManager.getInstance().destroyInstance(run.getInstanceId());
            }
            for (String name : names) {
                if (fight.creature(name) != null) {
                    forget(fight.creature(name));
                }
            }
        }

        private void enter(RecordedFight fight) {
            click("Kamaloka", LEVEL_39, World.getNpc(LUCAS), hero(fight));
            hero(fight).onTeleported();
            mate(fight).onTeleported();
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private static boolean isTaken(Player player) {
            return InstanceManager.getInstance().getInstanceTime(player, TEMPLATE) > ClockBridge.wallMillis();
        }

        private static boolean isUnder(InstanceWorld run, int skill) {
            return run.getNpc(BOSS).isAffectedBySkill(skill);
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static void strikeDown(RecordedFight fight, InstanceWorld run, int id) {
            fight.act(() -> run.getAliveNpcs(id).stream()
                    .filter(Npc::isSpawned)
                    .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
            fight.play(Duration.ofSeconds(8));
        }
    }

    /** Nornil's Garden: the bridges and gates that its guardians hold, their keys, and the three words at the end. */
    @Nested
    @Order(3)
    class RunOfNornilsGarden {
        private static final int TEMPLATE = 11;
        private static final int GUARD_OUTSIDE = 32_330;
        private static final int WAY_OUT = 32_258;
        private static final int FIRST_GUARD = 18_362;
        private static final int GUARD_OF_RODENPICULA = 18_357;
        private static final Location OUTSIDE = new Location(-74_058, 52_040, -3_680);
        /** Guardian, its key, the skill of the key, the gate of the key. */
        private static final List<List<Integer>> KEYS = List.of(
                List.of(18_352, 9_703, 2_343, 16_200_002),
                List.of(18_353, 9_704, 2_344, 16_200_005),
                List.of(18_354, 9_705, 2_345, 16_200_009),
                List.of(18_355, 9_706, 2_346, 16_200_003),
                List.of(18_356, 9_707, 2_347, 16_200_007),
                List.of(GUARD_OF_RODENPICULA, 9_708, 2_348, 16_200_008),
                List.of(18_360, 9_710, 2_350, 16_200_006),
                List.of(18_361, 9_711, 2_351, 16_200_011),
                List.of(25_528, 9_712, 2_352, 16_200_012));

        private static final Map<Integer, Integer> BRIDGES =
                Map.of(18_356, 16_200_024, GUARD_OF_RODENPICULA, 16_200_025, 18_359, 16_200_023);
        private static final Map<Location, Integer> GATES_THAT_OPEN_THEMSELVES = Map.of(
                new Location(-109_700, 76_290, -12_625), 16_200_001,
                new Location(-107_400, 80_650, -12_915), 16_200_004,
                new Location(-110_850, 84_100, -12_975), 16_200_013);
        /** Gate, its door, how many letters its word has. */
        private static final List<List<Integer>> WORDS =
                List.of(List.of(32_260, 16_200_014, 3), List.of(32_261, 16_200_015, 3), List.of(32_262, 16_200_016, 4));

        @Test
        void party_shouldOpenEveryGate_andComeAgain() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = player(fight, "hero", PlayerClass.MALE_SOLDIER);
                    final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
                    hero.setParty(party);
                    player(fight, "mate", PlayerClass.FIGHTER).joinParty(party);
                    enter(fight);
                    assertThat(hero.getInstanceId())
                            .as("without the quest of a kamael")
                            .isZero();
                    ScriptManager.getInstance()
                            .getScript("Q00179_IntoTheLargeCavern")
                            .newQuestState(hero)
                            .startQuest();
                    enter(fight);
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require(
                            "both are in",
                            () -> run[0].getTemplateId() == TEMPLATE
                                    && mate(fight).getInstanceId() == run[0].getInstanceId());
                    final int[] guards = new int[1];
                    fight.act(() -> {
                        guards[0] = run[0].getAliveNpcs().size();
                        run[0].getAliveNpcs(FIRST_GUARD).stream()
                                .filter(guard -> guard.isInsideRadius2D(new Location(-109_702, 74_696, -12_528), 200))
                                .findFirst()
                                .orElseThrow()
                                .reduceCurrentHp(1, hero(fight), null);
                    });
                    fight.play(Duration.ofSeconds(2));
                    fight.require(
                            "the first guard calls four others",
                            () -> run[0].getAliveNpcs().size() == guards[0] + 4);

                    GATES_THAT_OPEN_THEMSELVES.forEach((place, gate) -> {
                        fight.require("the gate is closed", () -> !isOpen(run[0], gate));
                        fight.act(() -> walkTo(hero(fight), run[0], place));
                        fight.play(Duration.ofSeconds(1));
                        fight.require("gate " + gate + " opens before who comes", () -> isOpen(run[0], gate));
                    });
                    BRIDGES.forEach((guard, bridge) -> {
                        fight.require("the bridge is up", () -> !isOpen(run[0], bridge));
                        strikeDown(fight, run[0], guard);
                        fight.require("its guard has kept bridge " + bridge, () -> isOpen(run[0], bridge));
                    });
                    for (List<Integer> key : KEYS) {
                        if (!BRIDGES.containsKey(key.getFirst())) {
                            strikeDown(fight, run[0], key.getFirst());
                        }
                        fight.require("key " + key.get(1) + " lies there", () -> hasDropped(run[0], key.get(1)));
                        fight.require("its gate is closed", () -> !isOpen(run[0], key.getLast()));
                        fight.act(() -> unlock(fight, run[0], key.get(1), key.get(2), key.getLast()));
                        fight.play(Duration.ofSeconds(9));
                        fight.require("the key opens gate " + key.getLast(), () -> isOpen(run[0], key.getLast()));
                        fight.require("and is used up", () -> count(hero(fight), key.get(1)) == 0);
                    }
                    for (List<Integer> word : WORDS) {
                        final int door = word.get(1);
                        fight.act(() -> say(fight, run[0], word.getFirst(), word.getLast() - 1));
                        fight.require("a wrong word opens nothing", () -> !isOpen(run[0], door));
                        fight.act(() -> say(fight, run[0], word.getFirst(), word.getLast()));
                        fight.require("the right one opens door " + door, () -> isOpen(run[0], door));
                    }

                    fight.act(() -> {
                        for (Player player : List.of(hero(fight), mate(fight))) {
                            click("NornilsGarden", "exit", run[0].getNpc(WAY_OUT), player);
                            player.onTeleported();
                        }
                    });
                    fight.require("both are out", () -> isOutside(hero(fight)) && isOutside(mate(fight)));
                    fight.play(Duration.ofMinutes(5).plusSeconds(5));
                    fight.require(
                            "the empty garden is closed",
                            () -> InstanceManager.getInstance().getInstance(run[0].getInstanceId()) == null);
                    final InstanceWorld first = run[0];
                    fight.act(() -> {
                        enter(fight);
                        run[0] = InstanceManager.getInstance().getWorld(hero(fight));
                    });
                    fight.require(
                            "they may come again, to closed gates",
                            () -> (run[0].getInstanceId() != first.getInstanceId())
                                    && KEYS.stream().noneMatch(key -> isOpen(run[0], key.getLast())));
                } finally {
                    fight.act(() -> {
                        if (run[0] != null) {
                            InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        }
                        List.of(hero(fight), mate(fight)).forEach(HighFiveServerTest::forget);
                    });
                }
            }));
        }

        private static Player player(RecordedFight fight, String name, PlayerClass playerClass) {
            final Player player = fight.player(name, playerClass, 18, 0);
            player.setInvul(true);
            return player;
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private void enter(RecordedFight fight) {
            final Npc guard = World.getNpc(GUARD_OUTSIDE);
            for (Player player : List.of(hero(fight), mate(fight))) {
                player.teleToLocation(guard.getLocation(), 0, 0);
                player.onTeleported();
            }
            click("NornilsGarden", "enter_instance", guard, hero(fight));
            hero(fight).onTeleported();
            mate(fight).onTeleported();
        }

        /** The letters of the pages, from the first one to the last. */
        private void say(RecordedFight fight, InstanceWorld run, int gate, int letters) {
            final Npc npc = run.getNpc(gate);
            talk("NornilsGarden", npc, hero(fight));
            click("NornilsGarden", gate + "-02.html", npc, hero(fight));
            for (int letter = 1; letter <= letters; letter++) {
                click("NornilsGarden", String.valueOf(letter), npc, hero(fight));
            }
            click("NornilsGarden", "check", npc, hero(fight));
        }

        private static void unlock(RecordedFight fight, InstanceWorld run, int key, int skill, int gate) {
            final Door door = run.getDoor(gate);
            final Player hero = hero(fight);
            hero.teleToLocation(door.getLocation(), run.getInstanceId(), 0);
            hero.onTeleported();
            fight.give(hero, key, 1);
            hero.setTarget(door);
            hero.doCast(SkillData.getInstance().getSkill(skill, 1));
        }

        /** On foot: who is still loading a place enters no zone. */
        private static void walkTo(Player player, InstanceWorld run, Location place) {
            player.teleToLocation(
                    new Location(place.getX(), place.getY() + 1_000, place.getZ()), run.getInstanceId(), 0);
            player.onTeleported();
            player.setXYZ(place);
            player.revalidateZone(true);
        }

        private static void strikeDown(RecordedFight fight, InstanceWorld run, int guard) {
            fight.act(() -> run.getAliveNpcs(guard).forEach(npc -> npc.doDie(hero(fight))));
            fight.play(Duration.ofSeconds(8));
        }

        private static boolean hasDropped(InstanceWorld run, int item) {
            return World.getVisibleObjects().stream()
                    .anyMatch(object -> (object instanceof GroundItem dropped)
                            && (dropped.getId() == item)
                            && (dropped.getInstanceId() == run.getInstanceId()));
        }

        private static boolean isOutside(Player player) {
            return (player.getInstanceId() == 0) && player.isInsideRadius2D(OUTSIDE, 300);
        }

        private static boolean isOpen(InstanceWorld run, int door) {
            return run.getDoor(door).isOpen();
        }

        private static long count(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }
    }

    /** Rim Kamaloka of level 40, from the pathfinder to the reward and back to him. */
    @Nested
    @Order(3)
    class RunOfRimKamaloka {
        private static final int PATHFINDER = 32_484;
        private static final int REWARDER = 32_485;
        private static final String LEVEL_40 = "3";
        private static final int TEMPLATE = 49;
        private static final int KANABION = 22_461;
        private static final int DOPPLER = 22_462;
        private static final int ESSENCE = 13_002;

        @Test
        void player_shouldBeRewardedOnce_andWaitForTheNextDay() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(World.getNpc(PATHFINDER).getLocation());
                    hero.onTeleported();
                    ask(hero, World.getNpc(PATHFINDER), LEVEL_40);
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.require("he is in his own run", () -> run[0].getTemplateId() == TEMPLATE);
                    fight.play(Duration.ofSeconds(2));
                    fight.require("four Kanabions are there", () -> alive(run[0], KANABION) == 4);
                    fight.require("he may still leave and come back", () -> !isLocked(fight));
                    for (int second = 2; second < 1_190; second += 6) {
                        fight.act(() -> run[0].getAliveNpcs(Monster.class).stream()
                                .filter(Monster::isSpawned)
                                .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
                        fight.play(Duration.ofSeconds(6));
                    }
                    fight.require("the run is taken", () -> isLocked(fight));
                    fight.require("nobody rewards him before the end", () -> alive(run[0], REWARDER) == 0);
                    fight.play(Duration.ofSeconds(20));
                    fight.require(
                            "the monsters are gone",
                            () -> run[0].getAliveNpcs(Monster.class).isEmpty());
                    fight.act(() -> {
                        ask(hero(fight), run[0].getNpc(REWARDER), "Reward");
                        ask(hero(fight), run[0].getNpc(REWARDER), "Reward");
                    });
                    fight.require("he is rewarded once", () -> essences(fight) == 5);

                    fight.act(() -> ask(hero(fight), run[0].getNpc(REWARDER), "Exit"));
                    fight.require(
                            "he is back with the pathfinder",
                            () -> (hero(fight).getInstanceId() == 0)
                                    && hero(fight).isInsideRadius2D(World.getNpc(PATHFINDER), 200));
                    fight.act(() -> InstanceManager.getInstance().destroyInstance(run[0].getInstanceId()));
                    fight.act(() -> ask(hero(fight), World.getNpc(PATHFINDER), LEVEL_40));
                    fight.require("no second run on this day", () -> hero(fight).getInstanceId() == 0);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        InstanceManager.getInstance().deleteInstanceTime(hero(fight), TEMPLATE);
                    });
                }
            }));
        }

        /** The lock is that of the kind, whichever level was played: a player of level 40 fits three of them. */
        @Test
        void runOfTheDay_shouldBeOneForAllLevels_andForOnePlayer() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 40, 0);
                    hero.teleToLocation(World.getNpc(PATHFINDER).getLocation());
                    hero.onTeleported();
                    Reentries.lock(
                            hero,
                            TEMPLATE,
                            ClockBridge.wallMillis() + Duration.ofDays(1).toMillis());
                });
                try {
                    for (String level : List.of("2", LEVEL_40, "4")) {
                        assertThat(fight.messagesTo("hero", () -> ask(hero(fight), World.getNpc(PATHFINDER), level)))
                                .as("level " + level)
                                .containsExactly(2_100);
                    }
                    fight.act(() -> {
                        Reentries.unlock(hero(fight), TEMPLATE);
                        hero(fight).setParty(new Party(hero(fight), PartyDistributionType.FINDERS_KEEPERS));
                    });
                    assertThat(fight.messagesTo("hero", () -> ask(hero(fight), World.getNpc(PATHFINDER), "4")))
                            .as("with a party")
                            .containsExactly(2_102);
                    fight.act(() -> {
                        hero(fight).setParty(null);
                        ask(hero(fight), World.getNpc(PATHFINDER), "4");
                    });
                    fight.require(
                            "alone and unlocked he enters",
                            () -> InstanceManager.getInstance()
                                            .getPlayerWorld(hero(fight))
                                            .getTemplateId()
                                    == (TEMPLATE + 1));
                } finally {
                    fight.act(() -> {
                        final InstanceWorld run = InstanceManager.getInstance().getPlayerWorld(hero(fight));
                        if (run != null) {
                            InstanceManager.getInstance().destroyInstance(run.getInstanceId());
                        }
                        forget(hero(fight));
                    });
                }
            }));
        }

        @ParameterizedTest(name = "level {1}")
        @CsvSource({
            "0, 25, 46, 22452, 4", "1, 30, 47, 22455, 4", "2, 35, 48, 22458, 4", "3, 40, 49, 22461, 4",
                    "4, 45, 50, 22464, 4",
            "5, 50, 51, 22467, 4", "6, 55, 52, 22470, 4", "7, 60, 53, 22473, 4", "8, 65, 54, 22476, 4",
                    "9, 70, 55, 22479, 6",
            "10, 75, 56, 22482, 6"
        })
        void pathfinder_shouldOpenEachLevel_withItsKanabions(
                String link, int level, int template, int kanabion, int number) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    ask(fight.player("hero", PlayerClass.WARRIOR, level, 0), World.getNpc(PATHFINDER), link);
                    run[0] = InstanceManager.getInstance().getWorld(hero(fight));
                });
                try {
                    fight.require("the player is inside", () -> run[0].getTemplateId() == template);
                    fight.play(Duration.ofSeconds(2));
                    fight.require("the Kanabions wait", () -> alive(run[0], kanabion) == number);
                } finally {
                    fight.act(() -> {
                        if (run[0] != null) {
                            InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        }
                        forget(hero(fight));
                    });
                }
            }));
        }

        /** #681: five times in a hundred, so many of them are struck. */
        @Test
        void strongFirstBlow_shouldCallADoppler() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                final boolean[] called = new boolean[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    hero.setInvul(true);
                    ask(hero, World.getNpc(PATHFINDER), LEVEL_40);
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    for (int round = 0; (round < 30) && !called[0]; round++) {
                        fight.play(Duration.ofSeconds(2));
                        fight.act(() -> run[0].getAliveNpcs(KANABION).stream()
                                .filter(Npc::isSpawned)
                                .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() / 2.0, hero(fight), null)));
                        fight.play(Duration.ofSeconds(1));
                        fight.act(() -> {
                            called[0] = alive(run[0], DOPPLER) > 0;
                            // Nobody gets the credit, so their deaths call nobody.
                            run[0].getAliveNpcs(KANABION).forEach(npc -> npc.doDie(null));
                        });
                        fight.play(Duration.ofSeconds(35));
                    }
                    fight.require("a Doppler has come", () -> called[0]);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        InstanceManager.getInstance().deleteInstanceTime(hero(fight), TEMPLATE);
                    });
                }
            }));
        }

        private void ask(Player player, Npc npc, String event) {
            click("RimKamaloka", event, npc, player);
            player.onTeleported();
        }

        private static int alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).size();
        }

        private static boolean isLocked(RecordedFight fight) {
            return InstanceManager.getInstance().getInstanceTime(hero(fight), TEMPLATE) > ClockBridge.wallMillis();
        }

        private static long essences(RecordedFight fight) {
            return hero(fight).getInventory().getInventoryItemCount(ESSENCE, -1);
        }
    }

    /** The Crystal Caverns by the way of the Emerald Square, from the Oracle Guide to Darnel and Baylor and back to it. */
    @Nested
    @Order(3)
    class RunOfTheCrystalCaverns {
        private static final int TEMPLATE = 10;
        private static final int GUIDE_AT_THE_ENTRANCE = 32_281;
        private static final int GUIDE_BEHIND_A_BOSS = 32_280;
        private static final int GUIDE_BEHIND_BAYLOR = 32_279;
        private static final int CONTAMINATED_CRYSTAL = 9_690;
        private static final int SECRET_KEY = 9_694;
        private static final int BLUE_CRYSTAL = 9_695;
        private static final int RED_CRYSTAL = 9_696;
        private static final int CLEAR_CRYSTAL = 9_697;
        private static final int LOHAN = 22_275;
        private static final int PROVO = 22_277;
        private static final int TOURMALINE = 22_292;
        private static final int TEROD = 22_301;
        private static final int DOLPH = 22_299;
        private static final int DARNEL = 25_531;
        private static final int BAYLOR = 29_099;
        private static final int ALARM = 18_474;
        private static final int DETECT_TRAP = 470;
        private static final int DEFUSE_TRAP = 471;
        private static final int TEARS = 25_534;
        private static final int GOLEM = 32_328;
        private static final int CRYSTAL_FRAGMENT = 9_693;
        private static final int SCALE_OF_A_DRAGON = 2_369;
        private static final int KECHI = 25_532;
        private static final int HENCHMAN = 25_533;
        private static final int RED_CORAL = 9_692;
        private static final int HEAL = 1_011;
        private static final int FALSE_ORACLE = 32_274;
        private static final int FIRST_ORACLE = 32_275;
        private static final List<Location> BEHIND_THE_ORACLES = List.of(
                new Location(147_529, 152_587, -12_169),
                new Location(150_194, 152_610, -12_169),
                new Location(149_743, 149_986, -12_141));
        private static final int LEVEL = 82;
        /** The secret rooms behind a door each; the first is behind the trap. */
        private static final List<Location> SECRET_ROOMS = List.of(
                new Location(144_213, 142_492, -11_850),
                new Location(147_442, 143_729, -12_200),
                new Location(149_477, 143_528, -12_075));

        private static final int FIRST_SECRET_DOOR = 24_220_002;
        private static final Location DOOR_OF_THE_STEAM = new Location(144_653, 152_606, -12_126);
        private static final Location DEEP_IN_THE_STEAM = new Location(146_795, 152_641, -12_165);

        @Test
        void party_shouldReachDarnelAndBaylor_andWaitForTheNextDay() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    gather(fight);
                    run[0] = enter(fight);
                });
                try {
                    fight.require("both are in the caverns", () -> areInside(fight, run[0]));
                    fight.require(
                            "the run is taken with the entry", () -> isTaken(hero(fight)) && isTaken(mate(fight)));

                    fight.act(() ->
                            click("CrystalCaverns", "EmeraldSteam", run[0].getNpc(GUIDE_AT_THE_ENTRANCE), hero(fight)));
                    fight.require("the way to the gatekeepers is open", () -> isOpen(run[0], 24_220_021));
                    fight.require(
                            "two guards stand beside each of them",
                            () -> (alive(run[0], 22_276) == 2) && (alive(run[0], 22_278) == 2));
                    strikeDown(fight, run[0], LOHAN);
                    fight.require("with Lohan's death the other way is closed", () -> alive(run[0], PROVO) == 0);
                    clear(fight, run[0]);
                    for (int guard : new int[] {TOURMALINE, TEROD, TOURMALINE, DOLPH}) {
                        fight.require("one guard after the other", () -> alive(run[0], guard) == 1);
                        strikeDown(fight, run[0], guard);
                    }

                    fight.act(() -> {
                        bring(hero(fight), new Location(143_680, 142_608, -11_886), run[0].getInstanceId());
                        final Trap trap = Objects.requireNonNull(
                                World.getNearestVisibleObjectInRange(hero(fight), Trap.class, 300, _ -> true));
                        SkillData.getInstance().getSkill(DETECT_TRAP, 7).applyEffects(hero(fight), trap);
                        SkillData.getInstance().getSkill(DEFUSE_TRAP, 7).applyEffects(hero(fight), trap);
                    });
                    fight.play(Duration.ofSeconds(1));
                    fight.require("the trap held the first secret room shut", () -> isOpen(run[0], 24_220_001));
                    clear(fight, run[0]);

                    fight.act(() -> fight.give(hero(fight), SECRET_KEY, SECRET_ROOMS.size()));
                    for (int room = 0; room < SECRET_ROOMS.size(); room++) {
                        final int door = FIRST_SECRET_DOOR + room;
                        final Location place = SECRET_ROOMS.get(room);
                        fight.act(() -> bring(hero(fight), place, run[0].getInstanceId()));
                        fight.play(Duration.ofSeconds(1));
                        fight.require("the key opens the room", () -> isOpen(run[0], door));
                        if (room == (SECRET_ROOMS.size() - 1)) {
                            fight.act(
                                    () -> monsters(run[0]).stream().skip(1).forEach(monster -> strike(fight, monster)));
                            fight.play(Duration.ofSeconds(8));
                            fight.require(
                                    "Darnel waits for the last of them",
                                    () -> (alive(run[0], DARNEL) == 0)
                                            && !monsters(run[0]).isEmpty());
                        }
                        clear(fight, run[0]);
                    }
                    fight.require("the keys are used up", () -> count(hero(fight), SECRET_KEY) == 0);
                    fight.require("Darnel is here", () -> alive(run[0], DARNEL) == 1);
                    fight.require(
                            "and the way to him open", () -> isOpen(run[0], 24_220_005) && isOpen(run[0], 24_220_006));
                    strikeDown(fight, run[0], DARNEL);
                    fight.require(
                            "each has a blue crystal for the contaminated one",
                            () -> both(fight).stream()
                                    .allMatch(player -> (count(player, BLUE_CRYSTAL) == 1)
                                            && (count(player, CONTAMINATED_CRYSTAL) == 0)));

                    fight.act(() -> {
                        both(fight)
                                .forEach(player ->
                                        bring(player, new Location(152_761, 145_950, -12_588), run[0].getInstanceId()));
                        talk("BaylorsLair", run[0].getNpc(GUIDE_BEHIND_A_BOSS), hero(fight));
                        arrive(fight);
                    });
                    fight.require(
                            "nobody comes to Baylor with one crystal",
                            () -> !hero(fight).isImmobilized());
                    fight.act(() -> {
                        both(fight).forEach(player -> {
                            fight.give(player, RED_CRYSTAL, 1);
                            fight.give(player, CLEAR_CRYSTAL, 1);
                        });
                        talk("BaylorsLair", run[0].getNpc(GUIDE_BEHIND_A_BOSS), hero(fight));
                        arrive(fight);
                    });
                    fight.require(
                            "with all three both stand in his ring and cannot move",
                            () -> both(fight).stream()
                                    .allMatch(player -> player.isImmobilized()
                                            && player.isInsideRadius2D(new Location(153_571, 142_075, -12_737), 200)));
                    fight.play(Duration.ofSeconds(62));
                    fight.require("he has come", () -> alive(run[0], BAYLOR) == 1);
                    fight.require(
                            "and they may fight", () -> both(fight).stream().noneMatch(Player::isImmobilized));
                    fight.act(() -> run[0].getNpc(BAYLOR)
                            .reduceCurrentHp(run[0].getNpc(BAYLOR).getMaxHp() / 10.0, hero(fight), null));
                    fight.play(Duration.ofSeconds(45));
                    fight.require("an alarm goes off in the fight", () -> alive(run[0], ALARM) == 1);
                    strikeDown(fight, run[0], ALARM);
                    strikeDown(fight, run[0], BAYLOR);
                    fight.require("he is dead", () -> alive(run[0], BAYLOR) == 0);
                    fight.require("and somebody leads out", () -> alive(run[0], GUIDE_BEHIND_BAYLOR) == 1);
                    fight.act(
                            () -> click("BaylorsLair", "TeleportOut", run[0].getNpc(GUIDE_BEHIND_BAYLOR), hero(fight)));
                    fight.play(Duration.ofMinutes(5));
                    fight.act(() -> arrive(fight));
                    fight.require("five minutes later the run is closed", () -> isClosed(run[0]));
                    fight.require(
                            "and both are at the entrance",
                            () -> both(fight).stream()
                                    .allMatch(player -> (player.getInstanceId() == 0)
                                            && player.isInsideRadius2D(World.getNpc(GUIDE_AT_THE_ENTRANCE), 1_000)));

                    fight.act(() -> {
                        both(fight).forEach(player -> {
                            fight.give(player, CONTAMINATED_CRYSTAL, 1);
                            bringToTheEntrance(player);
                        });
                        enter(fight);
                    });
                    fight.require("no second run on this day", () -> hero(fight).getInstanceId() == 0);
                    fight.act(() -> {
                        both(fight)
                                .forEach(player -> InstanceManager.getInstance().deleteInstanceTime(player, TEMPLATE));
                        run[0] = enter(fight);
                    });
                    fight.require("one on the next", () -> areInside(fight, run[0]));
                    fight.require(
                            "from its beginning",
                            () -> !isOpen(run[0], 24_220_021) && (alive(run[0], GUIDE_AT_THE_ENTRANCE) == 1));
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        both(fight).forEach(player -> {
                            InstanceManager.getInstance().deleteInstanceTime(player, TEMPLATE);
                            forget(player);
                        });
                    });
                }
            }));
        }

        /** Through the NPC, as a player does. */
        @Test
        void steamRoom_shouldBeginAgain_eachTimeItsFiveMinutesAreOver() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    gather(fight);
                    run[0] = enter(fight);
                });
                try {
                    fight.act(() ->
                            click("CrystalCaverns", "EmeraldSteam", run[0].getNpc(GUIDE_AT_THE_ENTRANCE), hero(fight)));
                    strikeDown(fight, run[0], PROVO);
                    fight.require("Provo's death fills the corridor of steam", () -> steamed(run[0]) == 6);
                    for (int time = 0; time < 2; time++) {
                        fight.act(() -> {
                            both(fight).forEach(player -> bring(player, DEEP_IN_THE_STEAM, run[0].getInstanceId()));
                            strike(fight, run[0].getAliveNpcs(22_418).getFirst());
                        });
                        fight.play(Duration.ofMinutes(4));
                        fight.require("one of them is dead", () -> steamed(run[0]) == 5);
                        fight.play(Duration.ofMinutes(1));
                        fight.act(() -> arrive(fight));
                        fight.require(
                                "after five minutes the party begins from the door",
                                () -> both(fight).stream()
                                        .allMatch(player -> player.isInsideRadius2D(DOOR_OF_THE_STEAM, 300)));
                        fight.require("with all of them again", () -> steamed(run[0]) == 6);
                    }
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        both(fight)
                                .forEach(player -> InstanceManager.getInstance().deleteInstanceTime(player, TEMPLATE));
                    });
                }
            }));
        }

        /** Two golems that eat their way to a door each, and Tears, who has to be cured of her invulnerability. */
        @Test
        void party_shouldFeedTheGolems_andSlayTears_byTheWayOfTheCoralGarden() {
            inTheCaverns((fight, run) -> {
                fight.act(() -> talk("CoralGarden", run.getNpc(GUIDE_AT_THE_ENTRANCE), hero(fight)));
                fight.require(
                        "the way to the garden is open", () -> isOpen(run, 24_220_024) && isOpen(run, 24_220_025));
                clear(fight, run);
                fight.require("Tears waits behind a door", () -> (alive(run, TEARS) == 1) && !isOpen(run, 24_220_026));
                fight.require("two golems stand in the empty garden", () -> alive(run, GOLEM) == 2);

                final List<Npc> golems = new ArrayList<>();
                fight.act(() -> run.getAliveNpcs(GOLEM).stream()
                        .sorted(Comparator.comparingInt(Npc::getX))
                        .forEach(golems::add));
                feed(fight, golems.getFirst(), 139_494);
                fight.require("one golem at its place opens nothing", () -> !isOpen(run, 24_220_026));
                feed(fight, golems.getLast(), 142_999);
                fight.require("two do", () -> isOpen(run, 24_220_026));

                final Npc tears = ask(fight, () -> run.getNpc(TEARS));
                fight.act(() -> {
                    both(fight).forEach(player -> bring(player, tears.getLocation(), run.getInstanceId()));
                    tears.reduceCurrentHp(tears.getMaxHp() * 0.95, hero(fight), null);
                });
                fight.play(Duration.ofSeconds(1));
                fight.require("near her death nothing harms her", tears::isInvul);
                for (int time = 0; (time < 20) && ask(fight, tears::isInvul); time++) {
                    fight.act(() -> both(fight).forEach(player -> see(tears, player, SCALE_OF_A_DRAGON)));
                    fight.play(Duration.ofSeconds(4));
                }
                fight.require("until everybody uses a dragon's scale at once", () -> !tears.isInvul());
                strikeDown(fight, run, TEARS);
                requireTheCrystal(fight, run, CLEAR_CRYSTAL);
            });
        }

        /** It goes to the nearest fragment within 300, and to the next one from there. */
        private static void feed(RecordedFight fight, Npc golem, int to) {
            for (int time = 0; (time < 8) && ask(fight, () -> Math.abs(golem.getX() - to) > 90); time++) {
                fight.act(() -> {
                    final int step = Math.clamp((long) to - golem.getX(), -250, 250);
                    GroundItems.dropAt(
                            golem, hero(fight), CRYSTAL_FRAGMENT, 1, golem.getX() + step, golem.getY(), golem.getZ());
                });
                fight.play(Duration.ofSeconds(20));
            }
            fight.require("the golem has come to its place", () -> Math.abs(golem.getX() - to) <= 90);
        }

        private static <T> T ask(RecordedFight fight, Supplier<T> question) {
            final List<T> answer = new ArrayList<>(1);
            fight.act(() -> answer.add(question.get()));
            return answer.getFirst();
        }

        private static void see(Npc npc, Player caster, int skill) {
            final Skill seen = SkillData.getInstance().getSkill(skill, 1);
            EventDispatcher.getInstance()
                    .notifyEventAsync(new OnNpcSkillSee(npc, caster, seen, List.of(npc), false), npc);
        }

        private static void requireTheCrystal(RecordedFight fight, InstanceWorld run, int crystal) {
            fight.require(
                    "each has the crystal of this way for the contaminated one",
                    () -> both(fight).stream()
                            .allMatch(player ->
                                    (count(player, crystal) == 1) && (count(player, CONTAMINATED_CRYSTAL) == 0)));
            fight.require("a guide stands there", () -> alive(run, GUIDE_BEHIND_A_BOSS) == 1);
        }

        private void inTheCaverns(BiConsumer<RecordedFight, InstanceWorld> way) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    gather(fight);
                    run[0] = enter(fight);
                });
                try {
                    way.accept(fight, run[0]);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        both(fight).forEach(player -> {
                            InstanceManager.getInstance().deleteInstanceTime(player, TEMPLATE);
                            forget(player);
                        });
                    });
                }
            }));
        }

        /** Three corridors, an Oracle at the end of each, and Kechi behind the last. */
        @Test
        void party_shouldSlayKechi_byTheWayOfTheSteamCorridor() {
            inTheCaverns((fight, run) -> {
                fight.act(
                        () -> click("CrystalCaverns", "EmeraldSteam", run.getNpc(GUIDE_AT_THE_ENTRANCE), hero(fight)));
                strikeDown(fight, run, PROVO);
                clear(fight, run);
                for (int corridor = 0; corridor < BEHIND_THE_ORACLES.size(); corridor++) {
                    final int number = FIRST_ORACLE + corridor;
                    final Npc oracle = ask(fight, () -> run.getNpc(number));
                    final Location behind = BEHIND_THE_ORACLES.get(corridor);
                    fight.require("the corridor is empty", () -> monsters(run).isEmpty());
                    fight.act(() ->
                            both(fight).forEach(player -> bring(player, oracle.getLocation(), run.getInstanceId())));
                    for (int time = 0; (time < 200) && ask(fight, () -> alive(run, FALSE_ORACLE) > 0); time++) {
                        fight.act(() -> see(oracle, hero(fight), HEAL));
                    }
                    fight.act(() -> {
                        talk("SteamCorridor", oracle, hero(fight));
                        arrive(fight);
                    });
                    fight.require("healed the true one stays alone", () -> alive(run, FALSE_ORACLE) == 0);
                    fight.require(
                            "without coral nobody goes on and nothing begins",
                            () -> monsters(run).isEmpty() && !hero(fight).isInsideRadius2D(behind, 300));
                    fight.act(() -> {
                        both(fight).forEach(player -> fight.give(player, RED_CORAL, 1));
                        talk("SteamCorridor", oracle, hero(fight));
                        arrive(fight);
                    });
                    fight.require(
                            "for coral both stand in the next corridor",
                            () -> both(fight).stream()
                                    .allMatch(player ->
                                            player.isInsideRadius2D(behind, 300) && (count(player, RED_CORAL) == 0)));
                    fight.require("with its monsters", () -> !monsters(run).isEmpty());
                    if (corridor < (BEHIND_THE_ORACLES.size() - 1)) {
                        clear(fight, run);
                    }
                }
                fight.act(() -> monsters(run).forEach(monster -> strike(fight, monster)));
                fight.play(Duration.ofSeconds(8));

                fight.require("Kechi is here", () -> alive(run, KECHI) == 1);
                fight.require("and the way to it open", () -> isOpen(run, 24_220_023) && isOpen(run, 24_220_061));
                fight.act(() -> {
                    final Npc kechi = run.getNpc(KECHI);
                    both(fight).forEach(player -> bring(player, kechi.getLocation(), run.getInstanceId()));
                    kechi.reduceCurrentHp(1, hero(fight), null);
                });
                fight.play(Duration.ofSeconds(5));
                fight.require(
                        "the fight begins behind shut doors",
                        () -> !isOpen(run, 24_220_023) && !isOpen(run, 24_220_061));
                fight.play(Duration.ofMinutes(1));
                fight.require("nine henchmen come", () -> alive(run, HENCHMAN) == 9);
                strikeDown(fight, run, KECHI);
                requireTheCrystal(fight, run, RED_CRYSTAL);
                fight.play(Duration.ofMinutes(3));
                fight.require("and no more of them after its death", () -> alive(run, HENCHMAN) == 9);
            });
        }

        private static long steamed(InstanceWorld run) {
            return alive(run, 22_305) + alive(run, 22_418);
        }

        /** Before the entrance, each with a crystal. */
        private static void gather(RecordedFight fight) {
            final Player hero = fight.player("hero", PlayerClass.WARLORD, LEVEL, 0);
            final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
            hero.setParty(party);
            fight.player("mate", PlayerClass.WARLORD, LEVEL, 100).joinParty(party);
            both(fight).forEach(player -> {
                player.setInvul(true);
                fight.give(player, CONTAMINATED_CRYSTAL, 1);
                bringToTheEntrance(player);
            });
        }

        private InstanceWorld enter(RecordedFight fight) {
            talk("CrystalCaverns", World.getNpc(GUIDE_AT_THE_ENTRANCE), hero(fight));
            arrive(fight);
            return InstanceManager.getInstance().getWorld(hero(fight));
        }

        private static void bringToTheEntrance(Player player) {
            bring(player, World.getNpc(GUIDE_AT_THE_ENTRANCE).getLocation(), 0);
        }

        private static void bring(Player player, Location place, int instance) {
            player.teleToLocation(place, instance, 0);
            player.onTeleported();
        }

        /** The clients have loaded the new place. */
        private static void arrive(RecordedFight fight) {
            both(fight).forEach(Player::onTeleported);
        }

        private static List<Player> both(RecordedFight fight) {
            return List.of(hero(fight), mate(fight));
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private static boolean areInside(RecordedFight fight, InstanceWorld run) {
            return (run != null)
                    && both(fight).stream().allMatch(player -> player.getInstanceId() == run.getInstanceId());
        }

        private static boolean isTaken(Player player) {
            return InstanceManager.getInstance().getInstanceTime(player, TEMPLATE) > ClockBridge.wallMillis();
        }

        private static boolean isOpen(InstanceWorld run, int door) {
            return run.getDoor(door).isOpen();
        }

        private static boolean isClosed(InstanceWorld run) {
            return InstanceManager.getInstance().getInstance(run.getInstanceId()) == null;
        }

        private static long count(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }

        private static long alive(InstanceWorld run, int id) {
            return run.getAliveNpcs(id).stream().filter(Npc::isSpawned).count();
        }

        private static List<Monster> monsters(InstanceWorld run) {
            return run.getAliveNpcs(Monster.class).stream()
                    .filter(Monster::isSpawned)
                    .toList();
        }

        /** Every monster of the run, until none has been left; a boss that comes with the last of them stays. */
        private static void clear(RecordedFight fight, InstanceWorld run) {
            fight.act(() -> monsters(run).forEach(monster -> strike(fight, monster)));
            fight.play(Duration.ofSeconds(8));
        }

        private static void strikeDown(RecordedFight fight, InstanceWorld run, int id) {
            fight.act(() -> run.getAliveNpcs(id).stream().filter(Npc::isSpawned).forEach(npc -> strike(fight, npc)));
            fight.play(Duration.ofSeconds(8));
        }

        private static void strike(RecordedFight fight, Npc npc) {
            npc.setInvul(false);
            npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null);
        }
    }

    /** The Dark Cloud Mansion: seven rooms, each opened by the one before it, and a crystal for both who have come. */
    @Nested
    @Order(3)
    class RunOfTheDarkCloudMansion {
        private static final int TEMPLATE = 9;
        private static final int YIYEN = 32_282;
        private static final int SYMBOL_OF_TRUTH = 32_291;
        private static final int MONOLITH = 32_324;
        private static final int SHADOW_COLUMN = 22_402;
        private static final int GOLEMS = 18_369;
        private static final int[] SAMPLES_OF_BELETH = {18_371, 18_372, 18_373, 18_374, 18_375, 18_376, 18_377};
        private static final int CRYSTAL = 9_690;
        private static final int DOOR_OF_THE_START = 24_230_001;
        private static final int DOOR_OF_THE_FIRST_ROOM = 24_230_002;
        private static final int DOOR_OF_THE_SECOND_ROOM = 24_230_005;
        private static final int DOOR_OF_THE_THIRD_ROOM = 24_230_003;
        private static final int DOOR_OF_THE_FOURTH_ROOM = 24_230_004;
        private static final int DOOR_OF_THE_FIFTH_ROOM = 24_230_006;
        private static final int FIRST_WALL = 24_230_007;
        private static final int ROWS_OF_COLUMNS = 7;
        private static final Location OUTSIDE = new Location(139_968, 150_367, -3_111);
        private static final Duration UNTIL_A_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void pair_shouldPassEveryRoom_andHaveACrystalEach() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Party party = new Party(player(fight, "hero"), PartyDistributionType.FINDERS_KEEPERS);
                    hero(fight).setParty(party);
                    player(fight, "mate").joinParty(party);
                    run[0] = enter(fight);
                });
                try {
                    fight.require(
                            "both are in",
                            () -> run[0].getTemplateId() == TEMPLATE
                                    && mate(fight).getInstanceId() == run[0].getInstanceId());
                    fight.require("before a closed door", () -> !isOpen(run[0], DOOR_OF_THE_START));

                    clear(fight, run[0]);
                    fight.require("the hall comes after the start", () -> isOpen(run[0], DOOR_OF_THE_START));
                    clear(fight, run[0]);
                    fight.require("then the first room", () -> isOpen(run[0], DOOR_OF_THE_FIRST_ROOM));
                    clear(fight, run[0]);
                    fight.require(
                            "the hall is full again", () -> !monsters(run[0]).isEmpty());
                    clear(fight, run[0]);
                    fight.require("then the second room", () -> isOpen(run[0], DOOR_OF_THE_SECOND_ROOM));

                    touchTheMonoliths(fight, run[0]);
                    fight.require(
                            "the stones touched in their order go",
                            () -> run[0].getAliveNpcs(MONOLITH).stream().noneMatch(Npc::isSpawned));
                    clear(fight, run[0]);
                    fight.require("then the third room", () -> isOpen(run[0], DOOR_OF_THE_THIRD_ROOM));
                    clear(fight, run[0]);
                    fight.require("then the fourth room", () -> isOpen(run[0], DOOR_OF_THE_FOURTH_ROOM));

                    breakTheColumns(fight, run[0]);
                    fight.require(
                            "behind the last wall somebody waits",
                            () -> !monsters(run[0]).isEmpty());
                    clear(fight, run[0]);
                    fight.require("then the fifth room", () -> isOpen(run[0], DOOR_OF_THE_FIFTH_ROOM));

                    fight.act(() -> scratch(fight, sample(run[0], false)));
                    fight.play(Duration.ofSeconds(5));
                    fight.require(
                            "a false Beleth is left alone with who struck him",
                            () -> samples(run[0]).size() == 1);
                    clear(fight, run[0]);
                    fight.play(Duration.ofSeconds(7));
                    fight.require(
                            "after his death all seven stand again",
                            () -> samples(run[0]).size() == 7);
                    for (int found = 0; found < 3; found++) {
                        fight.act(() -> scratch(fight, sample(run[0], true)));
                        fight.play(Duration.ofSeconds(2));
                    }
                    fight.require(
                            "the three true ones end it",
                            () -> !run[0].getAliveNpcs(SYMBOL_OF_TRUTH).isEmpty());

                    fight.act(() -> {
                        final Npc symbol = run[0].getNpc(SYMBOL_OF_TRUTH);
                        for (Player player : List.of(hero(fight), hero(fight), mate(fight))) {
                            symbol.openTalk(player, 0);
                        }
                    });
                    fight.require("each has one crystal", () -> (count(hero(fight)) == 1) && (count(mate(fight)) == 1));
                    fight.act(() -> leave(run[0], hero(fight)));
                    fight.require("who is ready goes", () -> isOutside(hero(fight)));
                    fight.require("without the other", () -> mate(fight).getInstanceId() == run[0].getInstanceId());
                    fight.act(() -> leave(run[0], mate(fight)));
                    fight.play(Duration.ofSeconds(1));
                    fight.require(
                            "the last one closes the mansion",
                            () -> isOutside(mate(fight))
                                    && InstanceManager.getInstance().getInstance(run[0].getInstanceId()) == null);

                    final InstanceWorld first = run[0];
                    fight.act(() -> run[0] = enter(fight));
                    fight.require(
                            "both may come again at once",
                            () -> (run[0].getInstanceId() != first.getInstanceId())
                                    && !isOpen(run[0], DOOR_OF_THE_START));
                } finally {
                    fight.act(() -> InstanceManager.getInstance().destroyInstance(run[0].getInstanceId()));
                }
            }));
        }

        /** Nobody knows their order: who errs has a golem to kill, and tries another one. */
        private static void touchTheMonoliths(RecordedFight fight, InstanceWorld run) {
            final List<Npc> stones = new ArrayList<>();
            fight.act(() -> {
                stones.addAll(run.getAliveNpcs(MONOLITH));
                assertThat(stones).hasSize(6);
                stones.getFirst().openTalk(hero(fight), 0);
            });
            for (int round = 0; round < stones.size(); round++) {
                fight.act(
                        () -> stones.stream().filter(Npc::isSpawned).forEach(stone -> stone.openTalk(hero(fight), 0)));
            }
            fight.require(
                    "a wrong stone calls a golem",
                    () -> !run.getAliveNpcs(GOLEMS, GOLEMS + 1).isEmpty());
        }

        private static void breakTheColumns(RecordedFight fight, InstanceWorld run) {
            for (int row = 0; row < ROWS_OF_COLUMNS; row++) {
                final int wall = FIRST_WALL + row;
                final int[] y = {179_280 - (125 * row)};
                fight.require("a wall stands behind each row", () -> !isOpen(run, wall));
                fight.act(() -> run.getAliveNpcs(SHADOW_COLUMN).stream()
                        .filter(column -> column.getSpawn().getY() == y[0])
                        .filter(column -> !column.isInvul())
                        .findFirst()
                        .orElseThrow()
                        .doDie(hero(fight)));
                fight.play(UNTIL_A_DEATH_IS_TOLD);
                fight.require("and falls with a true column of it", () -> isOpen(run, wall));
            }
        }

        private static Player player(RecordedFight fight, String name) {
            final Player player = fight.player(name, PlayerClass.WARLORD, 80, 0);
            player.setInvul(true);
            return player;
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private InstanceWorld enter(RecordedFight fight) {
            final Npc yiyen = World.getNpc(YIYEN);
            for (Player player : List.of(hero(fight), mate(fight))) {
                player.teleToLocation(yiyen.getLocation(), 0, 0);
                player.onTeleported();
            }
            talk("DarkCloudMansion", yiyen, hero(fight));
            hero(fight).onTeleported();
            mate(fight).onTeleported();
            return InstanceManager.getInstance().getWorld(hero(fight));
        }

        private void leave(InstanceWorld run, Player player) {
            talk("DarkCloudMansion", run.getNpc(SYMBOL_OF_TRUTH), player);
            player.onTeleported();
        }

        private static boolean isOutside(Player player) {
            return (player.getInstanceId() == 0) && player.isInsideRadius2D(OUTSIDE, 300);
        }

        private static List<Npc> monsters(InstanceWorld run) {
            return run.getAliveNpcs().stream()
                    .filter(npc -> npc.isSpawned() && npc.isMonster() && (npc.getId() != SHADOW_COLUMN))
                    .toList();
        }

        private static void clear(RecordedFight fight, InstanceWorld run) {
            fight.act(() -> monsters(run).forEach(monster -> monster.doDie(hero(fight))));
            fight.play(UNTIL_A_DEATH_IS_TOLD);
        }

        private static void scratch(RecordedFight fight, Npc sample) {
            sample.reduceCurrentHp(1, hero(fight), null);
        }

        /** One that nobody has struck. */
        private Npc sample(InstanceWorld run, boolean real) {
            final ScriptState<?> states =
                    (ScriptState<?>) ReflectionTestUtils.getField(newScript("DarkCloudMansion"), "samples");
            return samples(run).stream()
                    .filter(sample ->
                            Boolean.TRUE.equals(ReflectionTestUtils.getField(states.of(sample), "real")) == real)
                    .filter(sample -> Boolean.FALSE.equals(ReflectionTestUtils.getField(states.of(sample), "struck")))
                    .findFirst()
                    .orElseThrow();
        }

        private static List<Npc> samples(InstanceWorld run) {
            return run.getAliveNpcs(SAMPLES_OF_BELETH).stream()
                    .filter(Npc::isSpawned)
                    .toList();
        }

        private static boolean isOpen(InstanceWorld run, int door) {
            return run.getDoor(door).isOpen();
        }

        private static long count(Player player) {
            return player.getInventory().getInventoryItemCount(CRYSTAL, -1);
        }
    }

    /** The Devil's Isle: Lematan leaves the fight on the shore at half of his health and ends it on his ship. */
    @Nested
    @Order(3)
    class RunOfTheDevilsIsle {
        private static final int SURVIVOR = 32_498;
        private static final int ALL_OF_THE_ISLE = 180;
        private static final int LEMATAN = 18_633;
        private static final int FOLLOWER = 18_634;
        private static final int ADVENTURER = 32_511;
        private static final Location ON_THE_SHIP = new Location(85_000, -208_699, -3_336);
        private static final Duration UNTIL_HIS_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void lematan_shouldFleeToHisShip_andFallThere() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 73, 0);
                    hero.setInvul(true);
                    final QuestState quest = ScriptManager.getInstance()
                            .getScript("Q00129_PailakaDevilsLegacy")
                            .newQuestState(hero);
                    quest.startQuest();
                    click("PailakaDevilsLegacy", "enter", World.getNpc(SURVIVOR), hero);
                    hero.onTeleported();
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.playUntil(() -> run[0].getAliveNpcs().size() == ALL_OF_THE_ISLE);

                    fight.act(() -> {
                        final Npc lematan = run[0].getNpc(LEMATAN);
                        hero(fight).teleToLocation(lematan.getLocation(), run[0].getInstanceId(), 0);
                        hero(fight).onTeleported();
                        strike(fight, lematan, 0.51);
                    });
                    fight.playUntil(() -> run[0].getNpc(LEMATAN).isInsideRadius3D(ON_THE_SHIP, 50));
                    fight.require(
                            "his followers are around him",
                            () -> run[0].getAliveNpcs(FOLLOWER).size() == 8);

                    fight.act(() -> {
                        hero(fight).teleToLocation(ON_THE_SHIP, run[0].getInstanceId(), 0);
                        hero(fight).onTeleported();
                        strike(fight, run[0].getNpc(LEMATAN), 1);
                    });
                    fight.play(UNTIL_HIS_DEATH_IS_TOLD);
                    fight.require(
                            "he has fallen, and they are gone",
                            () -> run[0].getAliveNpcs(LEMATAN, FOLLOWER).isEmpty());
                    fight.require(
                            "the adventurer waits on the ship",
                            () -> run[0].getAliveNpcs(ADVENTURER).size() == 1);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        forget(hero(fight));
                    });
                }
            }));
        }

        private static void strike(RecordedFight fight, Npc npc, double partOfItsLife) {
            npc.reduceCurrentHp((npc.getMaxHp() * partOfItsLife) + 1, hero(fight), null);
        }
    }

    /** The Monastery of Silence: both tombs, Etis van Etina, the way out and in again. */
    @Nested
    @Order(3)
    class RunOfTheMonasteryOfSilence {
        private static final int ODD_GLOBE = 32_815;
        private static final int ERIS = 32_792;
        private static final int ELCADIA = 32_787;
        private static final int ETIS = 18_949;
        private static final int[] GUARDIANS_OF_SOLINA = {18_952, 18_953, 18_954, 18_955};
        private static final int[] GUARDIANS_OF_THE_TOMB = {18_956, 18_957, 18_958, 18_959};
        private static final int A_DOOR_OF_THE_ROOMS = 21_100_001;
        private static final int[] DOORS_BEFORE_THE_TOMB = {21_100_101, 21_100_102, 21_100_103, 21_100_104};
        private static final int DOOR_OF_THE_TOMB = 21_100_018;
        private static final int TOMB_OF_THE_SAINTESS = 32_843;
        private static final int DEVICE_OF_THE_SCROLL = 32_838;
        /** Scroll, shield, sword and staff. */
        private static final List<Integer> RELICS = List.of(17_228, 17_229, 17_230, 17_231);
        /** What is done with each, and the device it is done at. */
        private static final Map<String, Integer> USES = Map.of(
                "USE_SCROLL", DEVICE_OF_THE_SCROLL, "USE_SHIELD", 32_839, "USE_SWORD", 32_840, "USE_STAFF", 32_841);

        @Test
        void player_shouldPassBothTombs_andLeaveWithElcadiaAfterTheDeathOfEtis() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    hero.setInvul(true);
                    start("Q10295_SevenSignsSolinasTomb", hero).setCond(1);
                    start("Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal", hero).setCond(2);
                    RELICS.forEach(relic -> fight.give(hero, relic, 1));
                    run[0] = enter(hero);
                });
                try {
                    fight.play(Duration.ofSeconds(2));
                    fight.require("Elcadia comes along", () -> alive(run[0], ELCADIA) == 1);
                    fight.require("the rooms are open", () -> isOpen(run[0], A_DOOR_OF_THE_ROOMS));
                    fight.require("the way to the tomb is shut", () -> !isOpen(run[0], DOORS_BEFORE_THE_TOMB));

                    does(fight, run[0], "ENTER_Q10295", ERIS);
                    USES.forEach((use, device) -> does(fight, run[0], use, device));
                    // Without a relic nothing comes.
                    does(fight, run[0], "USE_SCROLL", DEVICE_OF_THE_SCROLL);
                    fight.require("a guardian for each relic", () -> alive(run[0], GUARDIANS_OF_SOLINA) == 4);
                    kill(fight, run[0], GUARDIANS_OF_SOLINA);
                    fight.require(
                            "the quest goes on",
                            () -> counter(fight, "Q10295_SevenSignsSolinasTomb", "sealBroken") == 1);

                    does(fight, run[0], "CASKET_ROOM", ERIS);
                    does(fight, run[0], "TOMB_GUARDIAN_SPAWN", TOMB_OF_THE_SAINTESS);
                    fight.require("the way to the tomb is open", () -> isOpen(run[0], DOORS_BEFORE_THE_TOMB));
                    fight.require("the tomb is not", () -> !isOpen(run[0], DOOR_OF_THE_TOMB));
                    kill(fight, run[0], GUARDIANS_OF_THE_TOMB);
                    fight.require("now it is", () -> isOpen(run[0], DOOR_OF_THE_TOMB));
                    fight.require(
                            "the quest is done here",
                            () -> counter(fight, "Q10295_SevenSignsSolinasTomb", "tombOpened") == 1);

                    does(fight, run[0], "START_MOVIE_Q10296", ERIS);
                    fight.play(Duration.ofSeconds(61));
                    fight.act(() -> hero(fight).onTeleported());
                    fight.require("Etis waits after the film", () -> alive(run[0], ETIS) == 1);
                    kill(fight, run[0], ETIS);
                    fight.require(
                            "his death counts",
                            () -> counter(fight, "Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal", "etisDefeated") == 1);
                    fight.play(Duration.ofSeconds(65));
                    fight.require(
                            "Elcadia is back with the player",
                            () -> run[0].getAliveNpcs(ELCADIA).getFirst().isInsideRadius2D(hero(fight), 300));

                    does(fight, run[0], "EXIT", ERIS);
                    fight.require("the player is out", () -> hero(fight).getInstanceId() == 0);
                    fight.require("Elcadia is not left behind", () -> alive(run[0], ELCADIA) == 0);
                    fight.act(() -> enter(hero(fight)));
                    fight.require("Elcadia comes along again", () -> alive(run[0], ELCADIA) == 1);
                } finally {
                    fight.act(() -> InstanceManager.getInstance().destroyInstance(run[0].getInstanceId()));
                }
            }));
        }

        private InstanceWorld enter(Player player) {
            talk("SSQMonasteryOfSilence", new Npc(NpcData.getInstance().getTemplate(ODD_GLOBE)), player);
            player.onTeleported();
            return InstanceManager.getInstance().getWorld(player);
        }

        private static QuestState start(String quest, Player player) {
            final QuestState state =
                    ScriptManager.getInstance().getScript(quest).newQuestState(player);
            state.setState(State.STARTED);
            return state;
        }

        private static int counter(RecordedFight fight, String quest, String name) {
            return hero(fight).getQuestState(quest).getInt(name);
        }

        private void does(RecordedFight fight, InstanceWorld run, String link, int npc) {
            fight.act(() -> {
                click("SSQMonasteryOfSilence", link, run.getNpc(npc), hero(fight));
                hero(fight).onTeleported();
            });
        }

        private static void kill(RecordedFight fight, InstanceWorld run, int... ids) {
            fight.act(() ->
                    run.getAliveNpcs(ids).forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
            fight.play(Duration.ofSeconds(8));
        }

        /** The list of an instance keeps whom a script has taken away. */
        private static long alive(InstanceWorld run, int... ids) {
            return run.getAliveNpcs(ids).stream().filter(Npc::isSpawned).count();
        }

        private static boolean isOpen(InstanceWorld run, int... doors) {
            return IntStream.of(doors).allMatch(door -> run.getDoor(door).isOpen());
        }
    }

    /** The town of the natives: Amaskari brings her prisoners along. */
    @Nested
    @Order(3)
    class RunOfTheTownOfTheNatives {
        private static final int KANAF = 32_346;
        private static final int AMASKARI = 22_449;
        private static final int PRISONER_OF_HERS = 22_450;
        private static final int TOWN_GUARD = 22_359;

        /** As a game master, who needs no party. */
        @Test
        void amaskari_shouldWaitWithHerPrisoners_amongTheGuards() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = new InstanceWorld[1];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 80, 0);
                    hero.setInvul(true);
                    hero.setAccessLevel(100);
                    talk("UrbanArea", World.getNpc(KANAF), hero);
                    hero.onTeleported();
                    run[0] = InstanceManager.getInstance().getWorld(hero);
                });
                try {
                    fight.playUntil(() -> run[0].getAliveNpcs(TOWN_GUARD).size() == 40);
                    fight.require(
                            "Amaskari is there",
                            () -> run[0].getAliveNpcs(AMASKARI).size() == 1);
                    fight.require(
                            "with her prisoners around her",
                            () -> World.getVisibleObjectsInRange(run[0].getNpc(AMASKARI), Npc.class, 1_000).stream()
                                            .filter(npc -> npc.getId() == PRISONER_OF_HERS)
                                            .count()
                                    == 10);
                } finally {
                    fight.act(() -> {
                        InstanceManager.getInstance().destroyInstance(run[0].getInstanceId());
                        forget(hero(fight));
                    });
                }
            }));
        }
    }

    /** The Chambers of Delusion: the rooms change under a party until it goes, or until the raid of a great one is over. */
    @Nested
    @Order(3)
    class RunsOfTheChambersOfDelusion {
        private static final int EAST = 127;
        private static final int GUARDIAN_OF_THE_EAST = 32_658;
        private static final int AENKINEL_OF_THE_EAST = 25_690;
        private static final int GREAT = 131;
        private static final int GUARDIAN_OF_THE_GREAT_SEAL = 32_662;
        private static final int AENKINEL_OF_THE_GREAT_SEAL = 25_694;
        /** With the managers of the rooms. */
        private static final int ALL_OF_THE_EAST = 30;

        private static final int ALL_OF_THE_GREAT_SEAL = 59;
        private static final int MARK_OF_DELUSION = 15_311;
        private static final int LEVEL = 82;
        private static final List<String> PARTY = List.of("leader", "mate", "quitter");
        /** Eight to ten minutes, with the earthquake before it. */
        private static final Duration UNTIL_THE_NEXT_ROOM = Duration.ofSeconds(601);

        private static final Duration UNTIL_ITS_DEATH_IS_TOLD = Duration.ofSeconds(8);

        @Test
        void party_shouldGoFromRoomToRoom_andComeAgainAtOnce() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = {gather(fight, GUARDIAN_OF_THE_EAST)};
                try {
                    fight.require("the party is in the chamber", () -> run[0].getTemplateId() == EAST);
                    fight.require("in one room of it", () -> areTogether(fight, PARTY));
                    fight.require(
                            "the leader alone has the mark",
                            () -> (marks(fight, "leader") == 1) && marks(fight, "mate") == 0);

                    final Location[] room = new Location[1];
                    fight.act(() -> {
                        room[0] = leader(fight).getLocation();
                        ask(fight, run[0], "leader", "next_room");
                    });
                    fight.require("the leader takes them to another room", () -> isAnother(fight, room[0]));
                    fight.require("all of them", () -> areTogether(fight, PARTY));
                    fight.require("for the mark", () -> marks(fight, "leader") == 0);
                    fight.act(() -> {
                        room[0] = leader(fight).getLocation();
                        ask(fight, run[0], "leader", "next_room");
                    });
                    fight.require("without one nobody goes", () -> !isAnother(fight, room[0]));

                    fight.play(UNTIL_THE_NEXT_ROOM);
                    arrive(fight);
                    fight.require("the rooms change by themselves", () -> isAnother(fight, room[0]));
                    fight.require("for all of them", () -> areTogether(fight, PARTY));

                    fight.act(() -> quitter(fight).leaveParty());
                    fight.play(Duration.ofSeconds(61));
                    arrive(fight);
                    fight.require(
                            "who leaves the party is put out, where it came from",
                            () -> isWith(quitter(fight), GUARDIAN_OF_THE_EAST));
                    fight.require("the others stay", () -> isInside(fight, run[0], "leader", "mate"));

                    fight.act(
                            () -> run[0].getAliveNpcs(AENKINEL_OF_THE_EAST).forEach(boss -> boss.doDie(leader(fight))));
                    fight.play(UNTIL_ITS_DEATH_IS_TOLD);
                    fight.require(
                            "his death leaves the boxes", () -> !boxes(run[0]).isEmpty());
                    fight.act(() -> room[0] = leader(fight).getLocation());
                    fight.play(Duration.ofSeconds(61));
                    arrive(fight);
                    fight.require("a minute after it the room changes", () -> isAnother(fight, room[0]));
                    fight.play(Duration.ofSeconds(10));
                    fight.require(
                            "and he comes back",
                            () -> !run[0].getAliveNpcs(AENKINEL_OF_THE_EAST).isEmpty());

                    fight.act(() -> ask(fight, run[0], "leader", "go_out"));
                    fight.require(
                            "the leader takes them out",
                            () -> isWith(leader(fight), GUARDIAN_OF_THE_EAST)
                                    && isWith(mate(fight), GUARDIAN_OF_THE_EAST));
                    fight.play(Duration.ofSeconds(61));
                    fight.require("and closes the chamber behind them", () -> isClosed(run[0]));

                    final InstanceWorld first = run[0];
                    run[0] = enter(fight, GUARDIAN_OF_THE_EAST);
                    fight.require(
                            "they may come again at once, into a new one",
                            () -> isInside(fight, run[0], "leader", "mate")
                                    && (run[0].getInstanceId() != first.getInstanceId()));
                    fight.require("with a new mark", () -> marks(fight, "leader") == 1);
                } finally {
                    leaveNothing(fight, run[0], EAST);
                }
            }));
        }

        @Test
        void chamber_shouldClose_andWhoHasLoggedOutInItComeBackOutside_onceTheLeaderHasLedTheOthersOut() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = {gather(fight, GUARDIAN_OF_THE_EAST)};
                try {
                    final List<Supplier<Player>> saved = new ArrayList<>();
                    final Location[] exit = new Location[1];
                    fight.act(() -> {
                        exit[0] = InstanceManager.getInstance()
                                .getInstance(run[0].getInstanceId())
                                .getExitLoc();
                        quitter(fight).leaveWorld();
                        saved.add(StatScenario.saved(quitter(fight)));
                    });
                    fight.act(() -> ask(fight, run[0], "leader", "go_out"));
                    fight.require(
                            "the others are outside",
                            () -> isWith(leader(fight), GUARDIAN_OF_THE_EAST)
                                    && isWith(mate(fight), GUARDIAN_OF_THE_EAST));

                    fight.play(Duration.ofSeconds(12));

                    fight.require("the chamber is closed", () -> isClosed(run[0]));
                    fight.act(() -> {
                        final Player back = saved.getFirst().get();
                        EntryPlace.settle(back);
                        assertThat(back.getLocation()).isEqualTo(exit[0]);
                    });
                } finally {
                    leaveNothing(fight, run[0], EAST);
                }
            }));
        }

        /** Or nobody would wait for a change of rooms: out and in again until he stands there. */
        @ParameterizedTest(name = "guardian {0}, {1} entries")
        @CsvSource({GUARDIAN_OF_THE_EAST + ", 30", GUARDIAN_OF_THE_GREAT_SEAL + ", 60"})
        void party_shouldNotMeetTheRaid_byComingInAgainAndAgain(int guardian, int entries) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = {gather(fight, guardian)};
                try {
                    final List<String> met = new ArrayList<>();
                    for (int i = 0; i < entries; i++) {
                        if (isBeforeTheRaid(fight, run[0])) {
                            met.add("entry " + i);
                        } else {
                            fight.act(() -> ask(fight, run[0], "leader", "next_room"));
                            if (isBeforeTheRaid(fight, run[0])) {
                                met.add("mark " + i);
                            }
                        }
                        fight.act(() -> ask(fight, run[0], "leader", "go_out"));
                        fight.play(Duration.ofSeconds(1));
                        run[0] = comeAgain(fight, guardian);
                    }
                    assertThat(met).isEmpty();
                } finally {
                    leaveNothing(fight, run[0], guardian == GUARDIAN_OF_THE_EAST ? EAST : GREAT);
                }
            }));
        }

        @Test
        void time_shouldLeadToTheRaidOfASmallChamber() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = {gather(fight, GUARDIAN_OF_THE_EAST)};
                try {
                    boolean met = false;
                    for (int i = 0; (i < 20) && !met; i++) {
                        fight.play(UNTIL_THE_NEXT_ROOM);
                        arrive(fight);
                        met = isBeforeTheRaid(fight, run[0]);
                        fight.act(() -> ask(fight, run[0], "leader", "go_out"));
                        fight.play(Duration.ofSeconds(1));
                        run[0] = comeAgain(fight, GUARDIAN_OF_THE_EAST);
                    }
                    assertThat(met).isTrue();
                } finally {
                    leaveNothing(fight, run[0], EAST);
                }
            }));
        }

        @Test
        void party_shouldMeetTheRaidAtTheEnd_andWaitForTheNextDay() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final InstanceWorld[] run = {gather(fight, GUARDIAN_OF_THE_GREAT_SEAL)};
                try {
                    fight.require("the party is in the great chamber", () -> run[0].getTemplateId() == GREAT);
                    fight.play(Duration.ofMinutes(60));
                    arrive(fight);
                    fight.require(
                            "in the last minutes it stands before the raid",
                            () -> areTogether(fight, PARTY)
                                    && run[0].getAliveNpcs(AENKINEL_OF_THE_GREAT_SEAL).stream()
                                            .anyMatch(boss -> boss.isInsideRadius2D(leader(fight), 1_000)));
                    fight.require("and has got more time for it", () -> isInside(fight, run[0], "leader", "mate"));

                    final Location[] room = new Location[1];
                    fight.act(() -> room[0] = leader(fight).getLocation());
                    fight.play(UNTIL_THE_NEXT_ROOM);
                    arrive(fight);
                    fight.require("nobody is taken from that room", () -> !isAnother(fight, room[0]));

                    fight.act(() ->
                            run[0].getAliveNpcs(AENKINEL_OF_THE_GREAT_SEAL).forEach(boss -> boss.doDie(leader(fight))));
                    fight.play(UNTIL_ITS_DEATH_IS_TOLD);
                    fight.require(
                            "his death leaves the boxes", () -> !boxes(run[0]).isEmpty());
                    fight.require(
                            "and takes the run of the day from everybody",
                            () -> PARTY.stream().allMatch(name -> isTaken(fight.creature(name))));
                    fight.play(Duration.ofMinutes(5).plusSeconds(1));
                    arrive(fight);
                    fight.require("five minutes later the chamber is closed", () -> isClosed(run[0]));
                    fight.require(
                            "and all are outside",
                            () -> PARTY.stream()
                                    .allMatch(name -> fight.creature(name).getInstanceId() == 0));

                    fight.act(() -> {
                        PARTY.forEach(name -> bring(fight.creature(name), GUARDIAN_OF_THE_GREAT_SEAL));
                        askTheGuardian(fight, GUARDIAN_OF_THE_GREAT_SEAL);
                    });
                    fight.require(
                            "no second run on this day", () -> leader(fight).getInstanceId() == 0);

                    fight.act(() -> PARTY.forEach(
                            name -> InstanceManager.getInstance().deleteInstanceTime(fight.creature(name), GREAT)));
                    run[0] = enter(fight, GUARDIAN_OF_THE_GREAT_SEAL);
                    fight.require(
                            "one on the next, with its raid",
                            () -> isInside(fight, run[0], "leader", "mate", "quitter")
                                    && !run[0].getAliveNpcs(AENKINEL_OF_THE_GREAT_SEAL)
                                            .isEmpty());
                } finally {
                    leaveNothing(fight, run[0], GREAT);
                }
            }));
        }

        private InstanceWorld gather(RecordedFight fight, int guardian) {
            fight.act(() -> {
                final Player leader = fight.player("leader", PlayerClass.WARLORD, LEVEL, 0);
                final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
                leader.setParty(party);
                fight.player("mate", PlayerClass.WARLORD, LEVEL, 100).joinParty(party);
                fight.player("quitter", PlayerClass.WARLORD, LEVEL, 200).joinParty(party);
                for (String name : PARTY) {
                    fight.<Player>creature(name).setInvul(true);
                    bring(fight.creature(name), guardian);
                }
            });
            return enter(fight, guardian);
        }

        private static void bring(Player player, int guardian) {
            player.teleToLocation(World.getNpc(guardian).getLocation());
            player.onTeleported();
        }

        /** @return the chamber with everybody in it, the monsters too */
        private InstanceWorld enter(RecordedFight fight, int guardian) {
            final InstanceWorld[] run = new InstanceWorld[1];
            fight.act(() -> {
                askTheGuardian(fight, guardian);
                run[0] = InstanceManager.getInstance().getWorld(leader(fight));
            });
            Objects.requireNonNull(run[0], "the party is not let in");
            fight.playUntil(() -> run[0].getAliveNpcs().size()
                    == (guardian == GUARDIAN_OF_THE_EAST ? ALL_OF_THE_EAST : ALL_OF_THE_GREAT_SEAL));
            arrive(fight);
            return run[0];
        }

        /** Through the NPC, as a player does. */
        private void askTheGuardian(RecordedFight fight, int guardian) {
            talk("ChambersOfDelusion", World.getNpc(guardian), leader(fight));
            PARTY.forEach(name -> fight.<Player>creature(name).onTeleported());
        }

        /** Each way out ends a little aside, so after many of them the party would stand too far apart to be let in. */
        private InstanceWorld comeAgain(RecordedFight fight, int guardian) {
            fight.act(() -> PARTY.forEach(name -> bring(fight.creature(name), guardian)));
            return enter(fight, guardian);
        }

        private void ask(RecordedFight fight, InstanceWorld run, String who, String link) {
            final Player player = fight.creature(who);
            final Npc manager = run.getAliveNpcs().stream()
                    .filter(npc -> npc.getName().equals("Delusion Manager"))
                    .min(Comparator.comparingDouble(player::calculateDistance2D))
                    .orElseThrow();
            click("ChambersOfDelusion", link, manager, player);
            PARTY.forEach(name -> fight.<Player>creature(name).onTeleported());
        }

        /** The clients have loaded the new place. */
        private static void arrive(RecordedFight fight) {
            fight.act(() -> PARTY.forEach(name -> fight.<Player>creature(name).onTeleported()));
        }

        private static Player leader(RecordedFight fight) {
            return fight.creature("leader");
        }

        private static Player mate(RecordedFight fight) {
            return fight.creature("mate");
        }

        private static Player quitter(RecordedFight fight) {
            return fight.creature("quitter");
        }

        private static boolean areTogether(RecordedFight fight, List<String> names) {
            return names.stream()
                    .allMatch(name -> fight.<Player>creature(name).isInsideRadius2D(leader(fight), 300)
                            && (fight.creature(name).getInstanceId()
                                    == leader(fight).getInstanceId()));
        }

        private static boolean isBeforeTheRaid(RecordedFight fight, InstanceWorld run) {
            final boolean[] before = new boolean[1];
            fight.act(() -> before[0] = run.getAliveNpcs(AENKINEL_OF_THE_EAST, AENKINEL_OF_THE_GREAT_SEAL).stream()
                    .anyMatch(boss -> boss.isInsideRadius2D(leader(fight), 650)));
            return before[0];
        }

        /** The rooms lie 850 and more from one another. */
        private static boolean isAnother(RecordedFight fight, Location room) {
            return !leader(fight).isInsideRadius2D(room, 500);
        }

        private static boolean isInside(RecordedFight fight, InstanceWorld run, String... names) {
            return Stream.of(names).allMatch(name -> fight.creature(name).getInstanceId() == run.getInstanceId());
        }

        private static boolean isWith(Player player, int guardian) {
            return (player.getInstanceId() == 0) && player.isInsideRadius2D(World.getNpc(guardian), 300);
        }

        private static List<Npc> boxes(InstanceWorld run) {
            return run.getAliveNpcs().stream()
                    .filter(npc -> (npc.getId() == 18_838) || (npc.getId() == 18_820))
                    .toList();
        }

        private static long marks(RecordedFight fight, String name) {
            return fight.<Player>creature(name).getInventory().getInventoryItemCount(MARK_OF_DELUSION, -1);
        }

        private static boolean isTaken(Player player) {
            return InstanceManager.getInstance().getInstanceTime(player, GREAT) > ClockBridge.wallMillis();
        }

        private static boolean isClosed(InstanceWorld run) {
            return InstanceManager.getInstance().getInstance(run.getInstanceId()) == null;
        }

        private static void leaveNothing(RecordedFight fight, InstanceWorld run, int template) {
            fight.act(() -> {
                InstanceManager.getInstance().destroyInstance(run.getInstanceId());
                for (String name : PARTY) {
                    InstanceManager.getInstance().deleteInstanceTime(fight.creature(name), template);
                    forget(fight.creature(name));
                }
            });
        }
    }

    /** The Conquerors' Sepulcher from the statue to the goblet, and the same party again an hour later. */
    @Nested
    @Order(3)
    class RunsOfTheFourSepulchers {
        private static final int STATUE = 31_921;
        private static final int SEPULCHER = 200_221;
        private static final int[] GATEKEEPERS = {31_925, 31_926, 31_927, 31_928, 31_929};
        private static final int[] GATES = {25_150_012, 25_150_013, 25_150_014, 25_150_015, 25_150_016};
        private static final int MYSTERIOUS_CHEST = 31_468;
        private static final int KEY_CHEST = 31_467;
        private static final int TELEPORTER = 31_452;
        private static final int REWARD_CHEST = 18_256;
        private static final int CONQUEROR = 25_346;
        private static final int ENTRANCE_PASS = 7_075;
        private static final int USED_PASS = 7_261;
        private static final int CHAPEL_KEY = 7_260;
        private static final int GOBLET_OF_THE_CONQUEROR = 7_258;
        private static final int[] GOBLETS = {7_256, 7_257, 7_258, 7_259};
        private static final int MONSTERS_OF_THE_FIFTH_ROOM = 35;
        private static final int LEAST_REWARD_CHESTS = 58;
        private static final Location FIFTH_ROOM = new Location(189_306, -85_571, -7_216);
        private static final List<String> PARTY = List.of("hero", "second", "third", "fourth");

        @Test
        void party_shouldWinAGoblet_andFindTheSepulcherFromItsBeginning_anHourLater() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> formTheParty(fight));
                try {
                    fight.act(() -> follow(fight, statue(), "ENTER"));
                    fight.require(
                            "nobody enters before the hour", () -> !sepulcher().hasPlayersInside());

                    fight.play(Duration.ofMinutes(56));
                    fight.act(() -> follow(fight, statue(), "ENTER"));
                    fight.require("the party is in", () -> membersInside(fight) == PARTY.size());
                    fight.require("a pass is taken from each", () -> held(fight, ENTRANCE_PASS) == PARTY.size());
                    fight.require("a used one is given to each", () -> held(fight, USED_PASS) == PARTY.size());
                    fight.play(Duration.ofMinutes(4).plusSeconds(5));
                    for (int room = 0; room < GATES.length; room++) {
                        clearTheRoom(fight);
                        passTheGate(fight, room);
                    }
                    fight.playUntil(() -> !inside(CONQUEROR).isEmpty());
                    fight.act(() -> {
                        final Npc conqueror = inside(CONQUEROR).getFirst();
                        gather(fight, conqueror.getX(), conqueror.getY(), conqueror.getZ());
                        strikeDown(fight, List.of(conqueror));
                    });
                    fight.play(Duration.ofSeconds(10));
                    fight.require(
                            "everybody has the goblet of the shadow",
                            () -> held(fight, GOBLET_OF_THE_CONQUEROR) == PARTY.size());
                    fight.require(
                            "it is the only one of the four",
                            () -> IntStream.of(GOBLETS)
                                            .mapToLong(goblet -> held(fight, goblet))
                                            .sum()
                                    == held(fight, GOBLET_OF_THE_CONQUEROR));
                    fight.require(
                            "the way out is there", () -> inside(TELEPORTER).size() == 1);
                    fight.require(
                            "so are the chests", () -> !inside(REWARD_CHEST).isEmpty());

                    fight.play(Duration.ofMinutes(50));
                    fight.require(
                            "the time is over for everybody", () -> !sepulcher().hasPlayersInside());
                    fight.act(() -> gather(fight));
                    waitForTheHour(fight);
                    fight.act(() -> follow(fight, statue(), "ENTER"));
                    fight.require("the party is in again", () -> membersInside(fight) == PARTY.size());
                    fight.require(
                            "nothing of the first run is left",
                            () -> inside(REWARD_CHEST, TELEPORTER).isEmpty());
                    fight.require(
                            "every gate is shut", () -> IntStream.of(GATES).noneMatch(gate -> isOpen(gate)));
                    fight.play(Duration.ofMinutes(5));
                    clearTheRoom(fight);
                    passTheGate(fight, 0);
                } finally {
                    leaveNothing(fight);
                }
            }));
        }

        @Test
        void rooms_shouldFill_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(this::fillTheLargestRooms);
        }

        private void fillTheLargestRooms(PassWatch passes) {
            onLoop(() -> RecordedFight.stageForMeasuring(context, StatScenario::player, 7, fight -> {
                fight.act(() -> formTheParty(fight));
                try {
                    fight.skip(Duration.ofMinutes(56));
                    fight.act(() -> follow(fight, statue(), "ENTER"));
                    fight.require("the party is in", () -> membersInside(fight) == PARTY.size());
                    for (int gate = 0; gate < GATES.length - 1; gate++) {
                        final int next = gate;
                        fight.act(() -> {
                            fight.give(hero(fight), CHAPEL_KEY, 1);
                            follow(fight, inside(GATEKEEPERS[next]).getFirst(), "OPEN_GATE");
                        });
                    }
                    fight.act(() -> gather(fight, FIFTH_ROOM.getX(), FIFTH_ROOM.getY(), FIFTH_ROOM.getZ()));
                    fight.play(Duration.ofSeconds(3));
                    passes.play(
                            fight,
                            "the fifth room",
                            Duration.ofSeconds(4),
                            () -> firstTalk(inside(MYSTERIOUS_CHEST).getFirst(), hero(fight)),
                            () -> {});
                    fight.require("its monsters are there", () -> monsters().size() == MONSTERS_OF_THE_FIFTH_ROOM);

                    fight.act(() -> monsters().forEach(Npc::deleteMe));
                    passes.play(
                            fight,
                            "the treasury",
                            Duration.ofSeconds(10),
                            () -> strikeDown(fight, List.of(Quest.addSpawn(CONQUEROR, FIFTH_ROOM))),
                            () -> {});
                    fight.require(
                            "its chests are there", () -> inside(REWARD_CHEST).size() >= LEAST_REWARD_CHESTS);
                } finally {
                    leaveNothing(fight);
                }
            }));
        }

        private static void formTheParty(RecordedFight fight) {
            final Quest goblets = ScriptManager.getInstance().getScript("Q00620_FourGoblets");
            Party party = null;
            for (String name : PARTY) {
                final Player member = fight.player(name, PlayerClass.WARRIOR, 0);
                member.setInvul(true);
                goblets.newQuestState(member).startQuest();
                fight.give(member, ENTRANCE_PASS, 2);
                if (party == null) {
                    party = new Party(member, PartyDistributionType.FINDERS_KEEPERS);
                    member.setParty(party);
                } else {
                    member.joinParty(party);
                }
            }
            gather(fight);
        }

        private static void leaveNothing(RecordedFight fight) {
            fight.act(() -> {
                // The zone would keep them, and let nobody else in.
                gather(fight);
                inside(MYSTERIOUS_CHEST, KEY_CHEST, TELEPORTER).forEach(Npc::deleteMe);
                monsters().forEach(Npc::deleteMe);
                PARTY.forEach(name -> forget(fight.creature(name)));
            });
        }

        /** Until there is a key: a monster that comes later is struck down too, and a petrified one once it can be. */
        private void clearTheRoom(RecordedFight fight) {
            fight.require(
                    "a chest calls the monsters", () -> inside(MYSTERIOUS_CHEST).size() == 1);
            fight.act(() -> firstTalk(inside(MYSTERIOUS_CHEST).getFirst(), hero(fight)));
            fight.require("they have come", () -> !monsters().isEmpty());
            final boolean[] key = new boolean[1];
            for (int step = 0; (step < 100) && !key[0]; step++) {
                fight.act(() -> strikeDown(fight, monsters()));
                fight.play(Duration.ofSeconds(6));
                fight.act(() -> key[0] = !inside(KEY_CHEST).isEmpty());
            }
            fight.require("there is a key", () -> inside(KEY_CHEST).size() == 1);
            fight.act(() -> firstTalk(inside(KEY_CHEST).getFirst(), hero(fight)));
            fight.require("the hero has it", () -> held(fight, CHAPEL_KEY) == 1);
        }

        private void passTheGate(RecordedFight fight, int room) {
            fight.require("the gate %d is shut".formatted(room + 1), () -> !isOpen(GATES[room]));
            fight.act(() -> follow(fight, inside(GATEKEEPERS[room]).getFirst(), "OPEN_GATE"));
            fight.require("the gate %d opens".formatted(room + 1), () -> isOpen(GATES[room]));
            fight.play(Duration.ofSeconds(16));
            fight.require("and shuts behind them", () -> !isOpen(GATES[room]));
        }

        private static void waitForTheHour(RecordedFight fight) {
            final int[] minute = new int[1];
            for (int waited = 0; waited < 60; waited++) {
                fight.act(() -> minute[0] = (int) (ClockBridge.wallMillis() / 60_000 % 60));
                if (minute[0] >= 55) {
                    return;
                }
                fight.play(Duration.ofMinutes(1));
            }
        }

        private static void gather(RecordedFight fight) {
            gather(fight, 181_000, -85_595, -7_200);
        }

        private static void gather(RecordedFight fight, int x, int y, int z) {
            for (String name : PARTY) {
                final Player member = fight.creature(name);
                member.teleToLocation(x, y, z);
                member.onTeleported();
            }
        }

        private void follow(RecordedFight fight, Npc npc, String link) {
            click("FourSepulchers", link, npc, hero(fight));
            for (String name : PARTY) {
                ((Player) fight.creature(name)).onTeleported();
            }
        }

        private static void strikeDown(RecordedFight fight, List<Npc> npcs) {
            npcs.forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null));
        }

        private static Npc statue() {
            return World.getNpc(STATUE);
        }

        private static List<Npc> monsters() {
            return sepulcher().getCharactersInside().stream()
                    .filter(Monster.class::isInstance)
                    .map(Npc.class::cast)
                    .filter(npc -> !npc.isDead())
                    .toList();
        }

        private static List<Npc> inside(int... ids) {
            return sepulcher().getCharactersInside().stream()
                    .filter(Npc.class::isInstance)
                    .map(Npc.class::cast)
                    .filter(npc -> !npc.isDead() && IntStream.of(ids).anyMatch(id -> id == npc.getId()))
                    .toList();
        }

        private static long membersInside(RecordedFight fight) {
            return PARTY.stream()
                    .filter(name -> sepulcher().isCharacterInZone(fight.creature(name)))
                    .count();
        }

        private static long held(RecordedFight fight, int item) {
            return PARTY.stream()
                    .mapToLong(name ->
                            ((Player) fight.creature(name)).getInventory().getInventoryItemCount(item, -1))
                    .sum();
        }

        private static boolean isOpen(int door) {
            return DoorData.getInstance().getDoor(door).isOpen();
        }

        private static ZoneType sepulcher() {
            return ZoneManager.getInstance().getZoneById(SEPULCHER);
        }

        private static void firstTalk(Npc npc, Player player) {
            EventDispatcher.getInstance().notifyEvent(new OnNpcFirstTalk(npc, player), npc);
        }
    }

    /** Tully's Workshop: its doors, the seventh floor and what Tully leaves behind him. */
    @Nested
    @Order(3)
    class TullysWorkshop {
        private static final int DOORMAN = 18_445;
        private static final int[] HIS_DOORS = {19_260_001, 19_260_002};
        private static final int[] FOLLOWERS = {25_600, 25_601, 25_602};
        private static final int CUBE = 32_467;
        private static final Location SEVENTH_FLOOR = new Location(-12_501, 281_397, -11_936);
        private static final int EIGHTH_FLOOR = -10_492;
        private static final int TULLY = 25_544;
        private static final Location HIS_ROOM = new Location(-12_557, 273_901, -9_000);
        private static final int[] DOORS_OF_HIS_ROOM = {19_260_051, 19_260_052};
        private static final int CONTRAPTION = 32_371;
        private static final int TOMBSTONE = 32_344;
        private static final int[] MEDALS = {10_427, 10_428, 10_429, 10_430, 10_431};
        private static final List<String> NAMES = List.of("hero", "second", "third", "fourth", "fifth");
        private static final List<Integer> KINDS_OF_THE_SEVENTH_FLOOR =
                List.of(25_597, 25_598, 25_599, 25_600, 25_601, 25_602);
        private static final int MONSTERS_OF_THE_SEVENTH_FLOOR = 35;
        private static final Duration UNTIL_THE_CUBE_COMES = Duration.ofMinutes(1);
        private static final Duration CUBE_STAYS = Duration.ofMinutes(10);
        private static final Duration UNTIL_THE_FLOOR_FILLS = Duration.ofMinutes(2);

        @Test
        void doorman_shouldOpenItsDoors_andShutThemTwoMinutesLater() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 0);
                    click("TullyWorkshop", "open", World.getNpc(DOORMAN), hero);
                });
                fight.require("the doors are open", () -> areOpen(HIS_DOORS));
                fight.play(Duration.ofSeconds(125));
                fight.require(
                        "the doors are shut", () -> IntStream.of(HIS_DOORS).noneMatch(door -> areOpen(door)));
            }));
        }

        @Test
        void seventhFloor_shouldLetThePlayersOut_onceItsMastersAreDead() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    moveTo(fight.player("hero", PlayerClass.WARRIOR, 0), SEVENTH_FLOOR);
                    hero(fight).setInvul(true);
                });
                try {
                    fight.require(
                            "three masters are there",
                            () -> seen(fight, FOLLOWERS).size() == 3);
                    fight.act(() -> seen(fight, FOLLOWERS)
                            .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)));
                    fight.play(Duration.ofSeconds(70));
                    fight.require(
                            "the cube is on their floor",
                            () -> seen(fight, CUBE).size() == 1);
                    fight.act(() ->
                            moveTo(hero(fight), seen(fight, CUBE).getFirst().getLocation()));
                    fight.play(Duration.ofMinutes(10));
                    fight.act(() -> hero(fight).onTeleported());
                    fight.require(
                            "it takes whoever stands near it to the eighth",
                            () -> hero(fight).getZ() > EIGHTH_FLOOR - 100);
                    fight.play(Duration.ofMinutes(2).plusSeconds(5));
                    fight.act(() -> moveTo(hero(fight), SEVENTH_FLOOR));
                    fight.require(
                            "the masters are back", () -> seen(fight, FOLLOWERS).size() == 3);
                } finally {
                    fight.act(() -> forget(hero(fight)));
                }
            }));
        }

        @Test
        void seventhFloor_shouldEmptyAndFill_whileNoPassOfTheWorldTakesTooLong() {
            PassWatch.requireShortPasses(this::emptyAndFillTheSeventhFloor);
        }

        private void emptyAndFillTheSeventhFloor(PassWatch passes) {
            onLoop(() -> RecordedFight.stageForMeasuring(context, StatScenario::player, 7, fight -> {
                fight.act(() -> formAParty(fight, SEVENTH_FLOOR));
                try {
                    fight.play(Duration.ofSeconds(3));
                    fight.require(
                            "the floor is full", () -> onTheSeventhFloor().size() == MONSTERS_OF_THE_SEVENTH_FLOOR);
                    passes.play(
                            fight,
                            "the floor empties",
                            Duration.ofSeconds(10),
                            () -> onTheSeventhFloor().stream()
                                    .filter(npc -> IntStream.of(FOLLOWERS).anyMatch(id -> id == npc.getId()))
                                    .forEach(npc -> npc.reduceCurrentHp(npc.getMaxHp() + 1, hero(fight), null)),
                            () -> {});
                    fight.require("nobody is left", () -> onTheSeventhFloor().isEmpty());
                    fight.skip(UNTIL_THE_CUBE_COMES);
                    fight.skip(CUBE_STAYS);
                    fight.skip(UNTIL_THE_FLOOR_FILLS.minusSeconds(1));
                    passes.play(fight, "the floor fills", Duration.ofSeconds(4), () -> {}, () -> {});
                    fight.require(
                            "everybody is back", () -> onTheSeventhFloor().size() == MONSTERS_OF_THE_SEVENTH_FLOOR);
                } finally {
                    fight.act(() -> NAMES.forEach(name -> forget(fight.creature(name))));
                }
            }));
        }

        private static List<Npc> onTheSeventhFloor() {
            return KINDS_OF_THE_SEVENTH_FLOOR.stream()
                    .flatMap(id -> World.getNpcs(id).stream())
                    .filter(npc -> !npc.isDead())
                    .toList();
        }

        private static void formAParty(RecordedFight fight, Location place) {
            Party party = null;
            for (String name : NAMES) {
                final Player member = fight.player(name, PlayerClass.WARRIOR, 0);
                member.setInvul(true);
                moveTo(member, place);
                if (party == null) {
                    party = new Party(member, PartyDistributionType.FINDERS_KEEPERS);
                    member.setParty(party);
                } else {
                    member.joinParty(party);
                }
            }
        }

        @Test
        void tully_shouldLeaveFiveMedals_whichOpenTheWayOut() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    formAParty(fight, HIS_ROOM);
                    final Npc tully = Quest.addSpawn(TULLY, HIS_ROOM);
                    tully.reduceCurrentHp(tully.getMaxHp() + 1, hero(fight), null);
                });
                try {
                    fight.play(Duration.ofSeconds(10));
                    fight.require("his room is open", () -> areOpen(DOORS_OF_HIS_ROOM));
                    // They fight the golems first, and the detonator gives them ten minutes.
                    fight.play(Duration.ofMinutes(2));
                    fight.require(
                            "five contraptions wait",
                            () -> seen(fight, CONTRAPTION).size() == MEDALS.length);
                    fight.act(() -> {
                        final List<Npc> contraptions = seen(fight, CONTRAPTION);
                        for (int i = 0; i < NAMES.size(); i++) {
                            wake(contraptions.get(i));
                            click("TullyDetonator", "take_reward", contraptions.get(i), fight.creature(NAMES.get(i)));
                        }
                    });
                    fight.require(
                            "each of the five has its own medal",
                            () -> IntStream.of(MEDALS).allMatch(medal -> held(fight, medal) == 1));
                    fight.act(() -> {
                        final Npc tombstone = seen(fight, TOMBSTONE).getFirst();
                        NAMES.forEach(name -> moveTo(fight.creature(name), tombstone.getLocation()));
                        talk("TullyDetonator", tombstone, hero(fight));
                        NAMES.forEach(name -> ((Player) fight.creature(name)).onTeleported());
                    });
                    fight.require(
                            "they are out",
                            () -> NAMES.stream()
                                    .allMatch(name ->
                                            ((Player) fight.creature(name)).isInsideRadius2D(26_612, 248_567, 0, 200)));
                    fight.require(
                            "the tombstone has taken the medals",
                            () -> IntStream.of(MEDALS).allMatch(medal -> held(fight, medal) == 0));
                } finally {
                    fight.act(() -> NAMES.forEach(name -> forget(fight.creature(name))));
                }
            }));
        }

        private static long held(RecordedFight fight, int medal) {
            return NAMES.stream()
                    .mapToLong(name ->
                            ((Player) fight.creature(name)).getInventory().getInventoryItemCount(medal, -1))
                    .sum();
        }

        /** As a touch with luck does, whatever the dice of the scene say. */
        private void wake(Npc contraption) {
            final ScriptState<?> states =
                    (ScriptState<?>) ReflectionTestUtils.getField(newScript("TullyDetonator"), "contraptions");
            ReflectionTestUtils.setField(states.of(contraption), "works", true);
        }

        private static void moveTo(Player player, Location place) {
            player.teleToLocation(place);
            player.onTeleported();
        }

        private static boolean areOpen(int... doors) {
            return IntStream.of(doors)
                    .allMatch(door -> DoorData.getInstance().getDoor(door).isOpen());
        }

        /** On the floor of the hero: a player sees through the ceilings, and each floor has a cube of its own. */
        private static List<Npc> seen(RecordedFight fight, int... ids) {
            return World.getVisibleObjects(hero(fight), Npc.class).stream()
                    .filter(npc -> !npc.isDead()
                            && (Math.abs(npc.getZ() - hero(fight).getZ()) < 700)
                            && IntStream.of(ids).anyMatch(id -> id == npc.getId()))
                    .toList();
        }
    }

    @Nested
    @Order(3)
    class WandersInAnInstance {
        /** The monsters of the Mithril Mine may wander by their own data and walk no round: only the template forbids it. */
        @ParameterizedTest(name = "template {0}: somebody wanders {2}")
        @CsvSource({"138, general, false", "43, general, true"})
        void monsters_shouldWanderOnlyWhereTheTemplateLetsThem(int template, String group, boolean wander) {
            final List<Boolean> wandering = onLoop(() -> {
                final Instance instance = InstanceManager.getInstance().createDynamicInstance(template);
                try {
                    return instance.spawnGroup(group).stream()
                            .filter(Npc::isMonster)
                            .map(Npc::isRandomWalkingEnabled)
                            .toList();
                } finally {
                    InstanceManager.getInstance().destroyInstance(instance.getId());
                }
            });

            assertThat(wandering).as("a check of the check").isNotEmpty();
            assertThat(wandering.contains(true)).isEqualTo(wander);
        }
    }
}

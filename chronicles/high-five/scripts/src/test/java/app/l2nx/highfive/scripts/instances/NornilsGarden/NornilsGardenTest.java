/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.NornilsGarden;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00179_IntoTheLargeCavern.Q00179_IntoTheLargeCavern;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NornilsGardenTest {
    private static final int TEMPLATE = 11;
    private static final int OPEN_WORLD = 0;
    private static final int GUARD_OUTSIDE = 32_330;
    private static final int MENACING_MACHINE = 32_258;
    private static final int GARDEN_GUARD = 18_362;
    private static final int SPICULAS_GUARD = 18_355;
    private static final int HERB_JAR = 18_478;
    private static final int HIDDEN_DOOR = 16_200_010;
    private static final int WARRIORS_GATE = 20_110;
    private static final int MIDWAY_GATE = 20_111;
    private static final String FIRST_GUARD = "firstGuard";
    private static final Location AT_THE_GUARD = new Location(-84_728, 60_089, -2_576);
    private static final Location ENTRANCE = new Location(-111_184, 74_540, -12_430);
    private static final List<SkillHolder> BLESSINGS = List.of(
            new SkillHolder(4322, 1), new SkillHolder(4327, 1), new SkillHolder(4329, 1), new SkillHolder(4324, 1));

    private final Quests quests = mock(Quests.class);
    private final Casting casting = mock(Casting.class);
    private final Drops drops = mock(Drops.class);
    private final Death death = mock(Death.class);
    private final Movements movements = mock(Movements.class);
    private final Queue<Integer> draws = new ArrayDeque<>();
    private final Map<Integer, ListenersContainer> zones = new HashMap<>();
    private final Map<Integer, Door> doors = new HashMap<>();
    private final List<Integer> opened = new ArrayList<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private DungeonStage stage;
    private ScriptPlay play;
    private Instance garden;
    private Player leader;
    private Player kamael;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(100)).thenAnswer(_ -> draws.remove());
        bindings.add(FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice));
        stageTheZones();
        stageTheDoors();
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    when(npc.isDead()).thenReturn(true);
                    return null;
                })
                .when(death)
                .kill(any(), any());

        stage = new DungeonStage();
        bindings.add(stage);
        play = stage.play(
                new NornilsGarden(new Reflections(), new Parties(), quests, casting, drops, death, movements));
        stage.group(FIRST_GUARD, GARDEN_GUARD);
        stageTheGarden();
        leader = person("Leona", Race.HUMAN, PlayerClass.FIGHTER);
        kamael = person("Marcus", Race.KAMAEL, PlayerClass.MALE_SOLDIER);
        setOnTheQuest(kamael, true);
    }

    /** Its doors have to be there before the first party comes. */
    private void stageTheGarden() {
        final InstanceManager manager = InstanceManager.getInstance();
        garden = manager.createDynamicInstance(TEMPLATE);
        doReturn(garden).when(manager).createDynamicInstance(TEMPLATE);
        when(garden.getDoor(anyInt()))
                .thenAnswer(call -> doors.computeIfAbsent(call.getArgument(0), _ -> mock(Door.class)));
    }

    private void stageTheZones() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(anyInt())).thenAnswer(call -> {
            final ListenersContainer listeners =
                    zones.computeIfAbsent(call.getArgument(0), _ -> new ListenersContainer());
            final ScriptZone zone = mock(ScriptZone.class);
            when(zone.addListener(any())).thenAnswer(added -> listeners.addListener(added.getArgument(0)));
            return zone;
        });
        final MockedStatic<ZoneManager> managers = mockStatic(ZoneManager.class);
        managers.when(ZoneManager::getInstance).thenReturn(manager);
        bindings.add(managers);
    }

    private void stageTheDoors() {
        final MockedStatic<Doors> all = mockStatic(Doors.class);
        all.when(() -> Doors.open(any())).thenAnswer(call -> {
            final Door door = call.getArgument(0);
            when(door.isOpen()).thenReturn(true);
            doors.forEach((id, known) -> {
                if (known == door) {
                    opened.add(id);
                }
            });
            return null;
        });
        bindings.add(all);
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private Player person(String name, Race race, PlayerClass playerClass) {
        final Player person = stage.player(name);
        when(person.getRace()).thenReturn(race);
        when(person.getPlayerClass()).thenReturn(playerClass);
        when(person.getLevel()).thenReturn(18);
        when(person.getX()).thenReturn(AT_THE_GUARD.getX());
        when(person.getY()).thenReturn(AT_THE_GUARD.getY());
        when(person.getZ()).thenReturn(AT_THE_GUARD.getZ());
        when(person.isPlayer()).thenReturn(true);
        when(person.asPlayer()).thenReturn(person);
        when(person.isInInstance()).thenAnswer(_ -> person.getInstanceId() > OPEN_WORLD);
        setOnTheQuest(person, false);
        return person;
    }

    private void setOnTheQuest(Player player, boolean started) {
        final QuestProgress progress = mock(QuestProgress.class);
        when(progress.isStarted()).thenReturn(started);
        when(quests.of(player, Q00179_IntoTheLargeCavern.class)).thenReturn(progress);
    }

    private void ask(Player player) {
        play.click(player, GUARD_OUTSIDE, "enter_instance");
    }

    private void enter() {
        stage.party(leader, kamael);
        ask(leader);
        assertThat(List.of(leader.getInstanceId(), kamael.getInstanceId())).containsOnly(garden.getId());
    }

    private Attackable inside(int npcId) {
        return stage.bring(npcId, garden.getId());
    }

    private void comeInto(int zoneId, Creature creature) {
        final OnCreatureZoneEnter visit = new OnCreatureZoneEnter(creature, null);
        WorldLoopExtension.runInPass(() -> zones.get(zoneId)
                .getListeners(visit.getType())
                .forEach(listener -> listener.executeEvent(visit, null)));
    }

    private static MessageShown named(MessageKey message, String name) {
        return MessageShown.builder(message).player(name).build();
    }

    @Nested
    class Entry {
        @Test
        void guard_shouldTellOfTheTest_andOfWhatItAsksFor() {
            final Npc guard = play.npc(GUARD_OUTSIDE);

            play.firstTalk(leader, guard);
            play.click(leader, guard, "32330-01.html");

            assertThat(play.pagesOf(leader)).containsExactly("32330.html", "32330-01.html");
        }

        @Test
        void party_shouldBeLetIn_onceNothingIsMissingAnyMore() {
            ask(leader);
            verify(leader).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            assertThat(play.pagesOf(leader)).containsExactly("32330-05.html");

            stage.party(leader, kamael);
            ask(kamael);
            verify(kamael).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            assertThat(play.pagesOf(kamael)).containsExactly("32330-08.html");

            when(kamael.getLevel()).thenReturn(22);
            when(kamael.getPlayerClass()).thenReturn(PlayerClass.TROOPER);
            when(kamael.getX()).thenReturn(AT_THE_GUARD.getX() + 501);
            setOnTheQuest(kamael, false);
            isRefused("32330-06.html", MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
            when(kamael.getLevel()).thenReturn(16);
            isRefused("32330-07.html", MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
            when(kamael.getLevel()).thenReturn(17);
            isRefused("32330-06.html", MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
            when(kamael.getPlayerClass()).thenReturn(PlayerClass.MALE_SOLDIER);
            isRefused(
                    "32330-08.html",
                    MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED);
            when(kamael.getX()).thenReturn(AT_THE_GUARD.getX() + 500);
            isRefused("32330-08.html", MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED);

            setOnTheQuest(kamael, true);
            when(kamael.getLevel()).thenReturn(21);
            enter();
        }

        private void isRefused(String page, MessageKey reason) {
            clearInvocations(leader);
            ask(leader);

            assertThat(play.pagesOf(leader)).containsExactly(page);
            verify(leader).tell(named(reason, "Marcus"));
            verify(leader, never()).teleToLocation(any(), anyInt(), anyInt());
        }

        @Test
        void party_shouldBeRefusedWithoutAWord_whenNobodyIsAKamael() {
            stage.party(leader, person("Selina", Race.ELF, PlayerClass.ELVEN_FIGHTER));

            ask(leader);

            assertThat(play.pagesOf(leader)).containsExactly("32330-08.html");
            verify(leader, never()).tell(any(MessageShown.class));
            assertThat(leader.getInstanceId()).isEqualTo(OPEN_WORLD);
        }

        @Test
        void leader_shouldReadOfTheFirstMemberWhoMayNotEnter() {
            final Player last = person("Selina", Race.ELF, PlayerClass.ELVEN_FIGHTER);
            stage.party(leader, kamael, last);
            setOnTheQuest(kamael, false);
            when(last.getLevel()).thenReturn(22);

            isRefused("32330-08.html", MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED);
            verify(kamael, never()).tell(any(MessageShown.class));
        }

        @Test
        void newRun_shouldHaveItsFirstGuard_aHiddenDoor_andTheWayBackToTheLeader() {
            enter();

            verify(leader).teleToLocation(ENTRANCE, garden.getId(), 0);
            verify(kamael).teleToLocation(ENTRANCE, garden.getId(), 0);
            verify(garden).setExitLoc(AT_THE_GUARD);
            verify(doors.get(HIDDEN_DOOR)).setMeshIndex(2);
            assertThat(stage.calledGroups()).containsExactly(FIRST_GUARD);
            assertThat(play.pagesOf(leader)).isEmpty();
        }

        @Test
        void everybody_shouldBeBlessed_theSummonToo() {
            final Summon summon = mock(Summon.class);
            when(kamael.getSummon()).thenReturn(summon);

            enter();

            BLESSINGS.forEach(blessing -> verify(casting).strikeEach(List.of(leader, kamael, summon), blessing));
            verifyNoMoreInteractions(casting);
        }

        @Test
        void whoComesBack_shouldBeBlessedAlone_andFindTheSameGarden() {
            enter();
            stage.put(kamael, OPEN_WORLD);
            when(kamael.getParty()).thenReturn(null);
            clearInvocations(casting, kamael);

            ask(kamael);

            verify(kamael).teleToLocation(ENTRANCE, garden.getId(), 0);
            BLESSINGS.forEach(blessing -> verify(casting).strikeEach(List.of(kamael), blessing));
            verifyNoMoreInteractions(casting);
            assertThat(stage.calledGroups()).containsExactly(FIRST_GUARD);
        }

        @ParameterizedTest(name = "level {0}")
        @ValueSource(ints = {16, 22})
        void whoComesBack_shouldStayOutside_whenTheLevelFitsNoMore(int level) {
            enter();
            stage.put(kamael, OPEN_WORLD);
            when(kamael.getLevel()).thenReturn(level);
            clearInvocations(casting, kamael);

            ask(kamael);

            verify(kamael)
                    .tell(named(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY, "Marcus"));
            assertThat(kamael.getInstanceId()).isEqualTo(OPEN_WORLD);
            assertThat(play.pagesOf(kamael)).isEmpty();
            verifyNoInteractions(casting);
        }
    }

    @Nested
    class Gates {
        @ParameterizedTest(name = "zone {0} opens {1}")
        @CsvSource({"20110, 16200001,", "20111, 16200004, ambushAtTheMidwayGate", "20112, 16200013, ambushAtTheLastGate"
        })
        void gate_shouldOpenBeforeWhoComes_andItsAmbushSpringOnce(int zone, int gate, String ambush) {
            enter();

            comeInto(zone, leader);
            comeInto(zone, kamael);

            assertThat(opened).containsExactly(gate);
            assertThat(stage.calledGroups())
                    .isEqualTo(ambush == null ? List.of(FIRST_GUARD) : List.of(FIRST_GUARD, ambush));
        }

        @ParameterizedTest(name = "dead {0}, in a teleport {1}, in the game {2}, in the open world {3}")
        @CsvSource({
            "true, false, true, false",
            "false, true, true, false",
            "false, false, false, false",
            "false, false, true, true"
        })
        void gate_shouldStayClosed(boolean dead, boolean teleporting, boolean online, boolean outside) {
            enter();
            when(leader.isDead()).thenReturn(dead);
            when(leader.isTeleporting()).thenReturn(teleporting);
            when(leader.isOnline()).thenReturn(online);
            if (outside) {
                stage.put(leader, OPEN_WORLD);
            }

            comeInto(MIDWAY_GATE, leader);

            assertThat(opened).isEmpty();
            assertThat(stage.calledGroups()).containsExactly(FIRST_GUARD);
        }

        @Test
        void gate_shouldStayClosed_beforeASummon() {
            enter();
            final Summon summon = mock(Summon.class);
            when(summon.asPlayer()).thenReturn(leader);
            final int run = garden.getId();
            when(summon.getInstanceId()).thenReturn(run);

            comeInto(WARRIORS_GATE, summon);

            assertThat(opened).isEmpty();
        }
    }

    @Nested
    class Guards {
        @Test
        void firstGuard_shouldCallItsAmbushWithTheFirstBlow_andNoOtherOfItsKind() {
            enter();
            final Attackable firstGuard = stage.last(GARDEN_GUARD);

            play.attack(kamael, inside(GARDEN_GUARD), false);
            assertThat(stage.calledGroups()).containsExactly(FIRST_GUARD);

            play.attack(kamael, firstGuard, false);
            play.attack(kamael, firstGuard, true);
            assertThat(stage.calledGroups()).containsExactly(FIRST_GUARD, "ambushOfTheFirstGuard");
        }

        @Test
        void spiculasGuard_shouldCallItsAmbushWithItsDeath_once() {
            enter();

            stage.kill(kamael, inside(SPICULAS_GUARD));
            stage.kill(kamael, inside(SPICULAS_GUARD));

            assertThat(stage.calledGroups()).containsExactly(FIRST_GUARD, "ambushOfSpiculasGuard");
        }

        @ParameterizedTest(name = "guard {0}: key {1}, bridge {2}")
        @CsvSource({
            "18352, 9703,",
            "18353, 9704,",
            "18354, 9705,",
            "18355, 9706,",
            "18356, 9707, 16200024",
            "18357, 9708, 16200025",
            "18358, 9713,",
            "18359, 9709, 16200023",
            "18360, 9710,",
            "18361, 9711,",
            "25528, 9712,"
        })
        void guard_shouldDropItsKey_forWhoHasNotTalkedToTheGuardOutside(int guardId, int key, Integer bridge) {
            enter();
            final Attackable guard = inside(guardId);

            stage.kill(kamael, guard);

            verify(drops).drop(guard, kamael, key, 1);
            verifyNoMoreInteractions(drops);
            assertThat(opened).isEqualTo(bridge == null ? List.of() : List.of(bridge));
        }
    }

    @Nested
    class Jars {
        @ParameterizedTest(name = "draws {0} and {1}: {2}")
        @CsvSource({
            "9, 99, 8602x1 8601x2 8600x3",
            "10, 99, 8601x2 8600x3",
            "39, 99, 8601x2 8600x3",
            "40, 99, 8600x3",
            "69, 99, 8600x3",
            "70, 9, 8605x1 8604x2 8603x3",
            "99, 10, 8604x2 8603x3",
            "99, 39, 8604x2 8603x3",
            "99, 40, 8603x3",
            "99, 69, 8603x3",
            "39, 69, 8601x2 8600x3 8603x3"
        })
        void jar_shouldDropWhatIsDrawn_andBreak(int life, int mana, String herbs) {
            enter();
            final Attackable jar = inside(HERB_JAR);
            final List<String> dropped = new ArrayList<>();
            doAnswer(call -> dropped.add(call.getArgument(2) + "x" + call.getArgument(3)))
                    .when(drops)
                    .drop(eq(jar), eq(leader), anyInt(), anyLong());
            draws.addAll(List.of(life, mana));

            play.attack(leader, jar, false);

            assertThat(dropped).containsExactly(herbs.split(" "));
            verify(death).kill(jar, leader);
        }

        @Test
        void jar_shouldDropNothing_whenTheDrawsMiss_norWhenItIsBrokenAlready() {
            enter();
            final Attackable jar = inside(HERB_JAR);
            draws.addAll(List.of(70, 70));

            play.attack(leader, jar, false);
            play.attack(leader, jar, false);

            verifyNoInteractions(drops);
            verify(death).kill(jar, leader);
        }
    }

    @Nested
    class Passwords {
        @ParameterizedTest(name = "device {0}")
        @ValueSource(ints = {32_260, 32_261, 32_262})
        void device_shouldAskOnlyWhoIsOnTheQuest(int deviceId) {
            enter();
            final Npc device = inside(deviceId);

            play.talk(leader, device);
            play.talk(kamael, device);

            assertThat(play.pagesOf(leader)).singleElement().asString().doesNotStartWith(String.valueOf(deviceId));
            assertThat(play.pagesOf(kamael)).containsExactly(deviceId + "-01.html");
        }

        @ParameterizedTest(name = "device {0} opens {1} after {2} letters")
        @CsvSource({"32260, 16200014, 3", "32261, 16200015, 3", "32262, 16200016, 4"})
        void device_shouldOpenItsDoor_onlyForTheWholePassword(int deviceId, int door, int letters) {
            enter();
            final Npc device = inside(deviceId);
            final List<String> expected = new ArrayList<>();

            type(device, letters - 1, expected);
            expected.add(deviceId + "-00.html");
            assertThat(play.pagesOf(kamael)).isEqualTo(expected);
            assertThat(opened).isEmpty();

            type(device, letters, expected);
            assertThat(play.pagesOf(kamael)).isEqualTo(expected);
            assertThat(opened).containsExactly(door);

            play.click(kamael, device, "check");
            assertThat(play.pagesOf(kamael)).last().isEqualTo(deviceId + "-00.html");
        }

        private void type(Npc device, int letters, List<String> pages) {
            play.click(kamael, device, device.getId() + "-02.html");
            pages.add(device.getId() + "-02.html");
            for (int letter = 1; letter <= letters; letter++) {
                play.click(kamael, device, String.valueOf(letter));
                pages.add(device.getId() + "-0" + (letter + 2) + ".html");
            }
            play.click(kamael, device, "check");
        }

        static Stream<Arguments> lettersOfThePasswords() {
            return Stream.of(32_260, 32_261, 32_262).flatMap(device -> {
                final int letters = device == 32_262 ? 4 : 3;
                return IntStream.rangeClosed(1, letters).mapToObj(letter -> arguments(device, letters, letter));
            });
        }

        @ParameterizedTest(name = "device {0}: letter {2} of {1} is wrong")
        @MethodSource("lettersOfThePasswords")
        void door_shouldStayShut_whenOneLetterIsWrong(int deviceId, int letters, int wrong) {
            enter();
            final Npc device = inside(deviceId);

            play.click(kamael, device, deviceId + "-02.html");
            for (int letter = 1; letter <= letters; letter++) {
                final String page = deviceId + "-0" + (letter + 2) + ".html";
                play.click(kamael, device, letter == wrong ? page : String.valueOf(letter));
            }
            play.click(kamael, device, "check");

            assertThat(play.pagesOf(kamael)).last().isEqualTo(deviceId + "-00.html");
            assertThat(opened).isEmpty();
        }

        @ParameterizedTest(name = "device {0}: letter {2} typed {1} times")
        @MethodSource("lettersOfThePasswords")
        void letter_shouldCountOnlyInItsPlace(int deviceId, int letters, int letter) {
            enter();
            final Npc device = inside(deviceId);

            play.click(kamael, device, deviceId + "-02.html");
            for (int i = 0; i < letters; i++) {
                play.click(kamael, device, String.valueOf(letter));
                assertThat(play.pagesOf(kamael)).last().isEqualTo(deviceId + "-0" + (letter + 2) + ".html");
            }
            play.click(kamael, device, "check");

            assertThat(play.pagesOf(kamael)).last().isEqualTo(deviceId + "-00.html");
            assertThat(opened).isEmpty();
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(
                strings = {
                    "32260-00.html",
                    "32260-03.html",
                    "32260-04.html",
                    "32260-05.html",
                    "32261-00.html",
                    "32261-03.html",
                    "32261-04.html",
                    "32261-05.html",
                    "32262-00.html",
                    "32262-03.html",
                    "32262-04.html",
                    "32262-05.html",
                    "32262-06.html"
                })
        void wrongLetter_shouldLeadToTheNextPage(String page) {
            enter();

            play.click(kamael, inside(Integer.parseInt(page.substring(0, 5))), page);

            assertThat(play.pagesOf(kamael)).containsExactly(page);
            assertThat(opened).isEmpty();
        }

        @Test
        void letters_shouldBeCountedForEachPlayer() {
            enter();
            setOnTheQuest(leader, true);
            final Npc device = inside(32_260);

            play.click(kamael, device, "1");
            play.click(leader, device, "1");

            assertThat(play.pagesOf(leader)).containsExactly("32260-03.html");
        }
    }

    @Nested
    class WayOut {
        @Test
        void machine_shouldLeadOutOfTheGarden_andWhoGoesStaysAMember() {
            enter();

            play.click(kamael, inside(MENACING_MACHINE), "exit");

            verify(movements).teleportNear(kamael, new Location(-74_058, 52_040, -3_680));
            final int run = WorldLoopExtension.callInPass(
                    () -> InstanceManager.getInstance().getPlayerWorld(kamael).getInstanceId());
            assertThat(run).isEqualTo(garden.getId());
        }

        @Test
        void machine_shouldLeadNobodyAway_inTheOpenWorld() {
            play.click(kamael, MENACING_MACHINE, "exit");

            verifyNoInteractions(movements);
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.SSQMonasteryOfSilence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q10294_SevenSignsToTheMonasteryOfSilence.Q10294_SevenSignsToTheMonasteryOfSilence;
import app.l2nx.highfive.scripts.quests.Q10295_SevenSignsSolinasTomb.Q10295_SevenSignsSolinasTomb;
import app.l2nx.highfive.scripts.quests.Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SSQMonasteryOfSilenceTest {
    private static final int ODD_GLOBE = 32815;
    private static final int ERIS = 32792;
    private static final int ELCADIA = 32787;
    private static final int TOMB_OF_THE_SAINTESS = 32843;
    private static final int GUARDIAN_OF_SOLINA = 18952;
    private static final int GUARDIAN_OF_THE_TOMB = 18956;
    private static final int TRAINEE = 27403;
    private static final int SUPPLICANT = 27404;
    private static final int ETIS = 18949;
    private static final int DOOR_OF_THE_TOMB = 21100018;
    private static final int[] DOORS_OF_THE_ROOMS =
            IntStream.rangeClosed(21100001, 21100016).toArray();
    private static final int[] DOORS_BEFORE_THE_TOMB =
            IntStream.rangeClosed(21100101, 21100104).toArray();

    private static final int TEMPLATE = 151;
    private static final int MONASTERY = 300_001;
    private static final int OPEN_WORLD = 0;
    private static final Location ENTRANCE = new Location(120717, -86879, -3424);
    private static final Location OUTSIDE = new Location(115983, -87351, -3397);
    private static final Location SPACE = new Location(76736, -241021, -10780);
    private static final Location PLACE_OF_ETIS = new Location(76625, -240824, -10832);
    private static final Location ELCADIA_WAITS = new Location(115927, -87005, -3392);
    private static final Location PLACE_OF_THE_PLAYER = new Location(120717, -86879, -3419);

    private final Bag bag = new Bag();
    private final Quests quests = mock(Quests.class);
    private final QuestProgress monasteryQuest = mock(QuestProgress.class);
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);
    private final Speech speech = mock(Speech.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene film = mock(Scene.class);
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance reflection = mock(Instance.class);
    private final InstanceWorld run = mock(InstanceWorld.class);
    private final Life life = Lives.begin();
    private final Map<Integer, Door> doorsById = new HashMap<>();
    private final List<Npc> spawned = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private int fromTheLast;
    private FixedClockBinding clock;
    private MockedStatic<Doors> doors;
    private MockedStatic<Q10295_SevenSignsSolinasTomb> tombQuest;
    private MockedStatic<Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal> etisQuest;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) - 1 - fromTheLast);
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        final MockedStatic<InstanceManager> instances = mocked(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        doors = mocked(Doors.class);
        tombQuest = mocked(Q10295_SevenSignsSolinasTomb.class);
        etisQuest = mocked(Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.class);
        stageTheReflection();
        when(quests.of(any(), eq(Q10294_SevenSignsToTheMonasteryOfSilence.class)))
                .thenReturn(monasteryQuest);

        play = new ScriptPlay(new SSQMonasteryOfSilence(
                new Reflections(), quests, bag, ScriptPlay.timers(), spawns, ai, movements, speech, scenes));
        player = play.player();
        when(player.getX()).thenReturn(PLACE_OF_THE_PLAYER.getX());
        when(player.getY()).thenReturn(PLACE_OF_THE_PLAYER.getY());
        when(player.getZ()).thenReturn(PLACE_OF_THE_PLAYER.getZ());
        when(scenes.forPlayer(player)).thenReturn(film);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        doAnswer(_ -> {
                    when(player.getInstanceId()).thenReturn(MONASTERY);
                    return null;
                })
                .when(player)
                .teleToLocation(ENTRANCE, MONASTERY, 0);
        when(spawns.spawn(anyInt(), any(), eq(MONASTERY))).thenAnswer(call -> appear(call.getArgument(0)));
        doAnswer(call -> {
                    vanish(call.getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
    }

    private void stageTheReflection() {
        when(manager.getInstance(MONASTERY)).thenReturn(reflection);
        when(manager.createDynamicInstance(TEMPLATE)).thenReturn(reflection);
        when(manager.lifeOf(MONASTERY)).thenReturn(life);
        when(manager.getWorld(MONASTERY)).thenReturn(run);
        when(reflection.getId()).thenReturn(MONASTERY);
        when(reflection.getTemplateId()).thenReturn(TEMPLATE);
        when(reflection.getDoor(anyInt()))
                .thenAnswer(call -> doorsById.computeIfAbsent(call.getArgument(0), _ -> mock(Door.class)));
        when(reflection.getNpc(ELCADIA))
                .thenAnswer(_ -> spawned.stream()
                        .filter(npc -> npc.getId() == ELCADIA)
                        .findFirst()
                        .orElse(null));
        when(run.getAliveNpcs(ETIS))
                .thenAnswer(_ -> spawned.stream()
                        .filter(npc -> (npc.getId() == ETIS) && !npc.isDead())
                        .toList());
    }

    @AfterEach
    void tearDown() {
        play.close();
        statics.forEach(MockedStatic::close);
        clock.close();
    }

    @ParameterizedTest
    @ValueSource(ints = {32817, 32818, 32819, 32820})
    void firstTalk_shouldOpenThePageOfTheDevice(int device) {
        play.firstTalk(player, inside(device));

        assertThat(play.pagesOf(player)).containsExactly(device + ".html");
    }

    @ParameterizedTest
    @ValueSource(
            ints = {ODD_GLOBE, ERIS, ELCADIA, 32793, 32803, 32804, 32805, 32806, 32807, 32837, 32838, 32842, 32843})
    void firstTalk_shouldBeLeftToOthers_atEverybodyElse(int npcId) {
        final boolean answers = WorldLoopExtension.callInPass(
                () -> inside(npcId).getTemplate().hasListener(EventType.ON_NPC_FIRST_TALK));

        assertThat(answers).isFalse();
    }

    @Test
    void entry_shouldLeadIntoTheMonastery_withElcadiaAtTheSide() {
        play.talk(player, ODD_GLOBE);

        verify(player).teleToLocation(ENTRANCE, MONASTERY, 0);
        verify(spawns).spawn(ELCADIA, PLACE_OF_THE_PLAYER, MONASTERY);
    }

    @Test
    void entry_shouldBringANewElcadia_toWhoComesBack() {
        final Npc before = enter();
        when(manager.getPlayerWorld(player)).thenReturn(run);
        when(run.getInstanceId()).thenReturn(MONASTERY);
        when(run.getTemplateId()).thenReturn(TEMPLATE);
        when(player.getInstanceId()).thenReturn(OPEN_WORLD);

        play.talk(player, ODD_GLOBE);
        play.pass(Duration.ofSeconds(5));

        verify(spawns).despawn(before);
        verify(movements, never()).follow(before, player);
        verify(movements).follow(spawned.getLast(), player);
    }

    @Test
    void entry_shouldBringNoElcadia_whenThePlayerIsKeptOut() {
        final InstanceWorld otherRun = mock(InstanceWorld.class);
        when(otherRun.getPlayersCount()).thenReturn(1);
        when(manager.getPlayerWorld(player)).thenReturn(otherRun);

        play.talk(player, ODD_GLOBE);

        verify(player, never()).teleToLocation(any(), anyInt(), anyInt());
        verifyNoInteractions(spawns);
    }

    @Test
    void elcadia_shouldRunAfterThePlayer_everyFiveSeconds() {
        final Npc elcadia = enter();

        play.pass(Duration.ofMillis(4_999));
        verifyNoInteractions(movements);
        play.pass(Duration.ofMillis(1));
        play.pass(Duration.ofSeconds(5));

        verify(movements, times(2)).run(elcadia);
        verify(movements, times(2)).follow(elcadia, player);
    }

    @Test
    void elcadia_shouldSayNothing_toAPlayerWithoutTheQuests() {
        enter();

        play.pass(Duration.ofSeconds(30));

        verifyNoInteractions(speech);
    }

    @Test
    void elcadia_shouldSpeakOfTheBooks_toWhoIsOnTheQuestOfTheMonastery() {
        when(monasteryQuest.isStarted()).thenReturn(true);

        hearAllLines(
                NpcStringId
                        .WE_MUST_SEARCH_HIGH_AND_LOW_IN_EVERY_ROOM_FOR_THE_READING_DESK_THAT_CONTAINS_THE_BOOK_WE_SEEK,
                NpcStringId.REMEMBER_THE_CONTENT_OF_THE_BOOKS_THAT_YOU_FOUND_YOU_CAN_T_TAKE_THEM_OUT_WITH_YOU,
                NpcStringId.IT_SEEMS_THAT_YOU_CANNOT_REMEMBER_TO_THE_ROOM_OF_THE_WATCHER_WHO_FOUND_THE_BOOK);
    }

    @Test
    void elcadia_shouldSpeakOfTheBarrier_toWhoIsAtTheSeal() {
        tombQuest
                .when(() -> Q10295_SevenSignsSolinasTomb.isAtTheSeal(quests, player))
                .thenReturn(true);

        hearAllLines(
                NpcStringId.THE_GUARDIAN_OF_THE_SEAL_DOESN_T_SEEM_TO_GET_INJURED_AT_ALL_UNTIL_THE_BARRIER_IS_DESTROYED,
                NpcStringId
                        .THE_DEVICE_LOCATED_IN_THE_ROOM_IN_FRONT_OF_THE_GUARDIAN_OF_THE_SEAL_IS_DEFINITELY_THE_BARRIER_THAT_CONTROLS_THE_GUARDIAN_S_POWER,
                NpcStringId
                        .TO_REMOVE_THE_BARRIER_YOU_MUST_FIND_THE_RELICS_THAT_FIT_THE_BARRIER_AND_ACTIVATE_THE_DEVICE);
    }

    private void hearAllLines(NpcStringId... lines) {
        final Npc elcadia = enter();
        play.pass(Duration.ofMillis(9_999));
        verifyNoInteractions(speech);
        fromTheLast = lines.length - 1;
        play.pass(Duration.ofMillis(1));
        while (fromTheLast > 0) {
            fromTheLast--;
            play.pass(Duration.ofSeconds(10));
        }

        final InOrder said = inOrder(speech);
        for (NpcStringId line : lines) {
            said.verify(speech).say(elcadia, line);
        }
        said.verifyNoMoreInteractions();
    }

    @ParameterizedTest(name = "{0} of {1}")
    @CsvSource({
        "TELE2, 32792, 85794, -249788, -8320",
        "CENTER, 32804, 85794, -249788, -8320",
        "CENTER, 32805, 85794, -249788, -8320",
        "CENTER, 32806, 85794, -249788, -8320",
        "CENTER, 32807, 85794, -249788, -8320",
        "EAST, 32817, 88665, -249784, -8320",
        "WEST, 32818, 82531, -249405, -8320",
        "NORTH, 32819, 85792, -252336, -8320",
        "SOUTH, 32820, 85798, -246566, -8320",
        "BACK, 32803, 120710, -86971, -3392",
        "ENTER_Q10295, 32792, 45545, -249423, -6788",
        "CASKET_ROOM, 32792, 56033, -252944, -6792",
        "CASKET_ROOM, 32837, 56033, -252944, -6792",
        "SOLINAS_RESTING_PLACE, 32792, 55955, -250394, -6792",
        "SOLINAS_RESTING_PLACE, 32787, 55955, -250394, -6792",
        "SOLINAS_RESTING_PLACE, 32842, 55955, -250394, -6792",
        "ERIS_OFFICE, 32793, 120717, -86879, -3424",
        "ERIS_OFFICE, 32844, 120717, -86879, -3424",
        "DIRECTORS_ROOM, 32837, 120717, -86879, -3424"
    })
    void way_shouldTakeThePlayerAndElcadia(String link, int npcId, int x, int y, int z) {
        final Npc elcadia = enter();

        play.click(player, inside(npcId), link);

        verify(movements).teleport(player, new Location(x, y, z), MONASTERY);
        verify(movements).teleport(elcadia, new Location(x, y, z), MONASTERY);
        verifyNoMoreInteractions(movements);
    }

    @ParameterizedTest
    @CsvSource({"TELE2, SSQ2_HOLY_BURIAL_GROUND_OPENING", "ENTER_Q10295, SSQ2_SOLINA_TOMB_OPENING"})
    void wayToATomb_shouldShowItsMovie_afterTwoSeconds(String link, Movie movie) {
        enter();
        play.click(player, inside(ERIS), link);

        play.pass(Duration.ofMillis(1_999));
        verifyNoInteractions(film);
        play.pass(Duration.ofMillis(1));

        verify(film).movie(movie);
    }

    @ParameterizedTest
    @ValueSource(ints = {ERIS, ELCADIA})
    void exit_shouldLeadIntoTheOpenWorld_andElcadiaVanishes(int npcId) {
        when(monasteryQuest.isStarted()).thenReturn(true);
        final Npc elcadia = enter();

        play.click(player, npcId == ELCADIA ? elcadia : inside(npcId), "EXIT");
        play.pass(Duration.ofMinutes(1));

        verify(movements).teleport(player, OUTSIDE, OPEN_WORLD);
        verify(spawns).despawn(elcadia);
        verify(movements, never()).follow(any(), any());
        verifyNoInteractions(speech);
        verify(run, never()).removeAllowed(any());
    }

    @Test
    void doorsOfTheRooms_shouldOpen_aSecondAfterErisAppears() {
        play.spawn(inside(ERIS));

        play.pass(Duration.ofMillis(999));
        doors.verifyNoInteractions();
        play.pass(Duration.ofMillis(1));

        assertOpened(DOORS_OF_THE_ROOMS);
    }

    @Test
    void doorsBeforeTheTomb_shouldClose_aSecondAfterItAppears() {
        for (int door : DOORS_BEFORE_THE_TOMB) {
            final Door open = mock(Door.class);
            when(open.isOpen()).thenReturn(true);
            doorsById.put(door, open);
        }

        play.spawn(inside(TOMB_OF_THE_SAINTESS));
        play.pass(Duration.ofMillis(999));
        doors.verifyNoInteractions();
        play.pass(Duration.ofMillis(1));

        for (int door : DOORS_BEFORE_THE_TOMB) {
            doors.verify(() -> Doors.close(doorsById.get(door)));
        }
        doors.verifyNoMoreInteractions();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "USE_SCROLL, 32838, 17228, 18952, 45399, -253051, -6765, 16584",
        "USE_SHIELD, 32839, 17229, 18953, 48736, -249632, -6768, -32628",
        "USE_SWORD, 32840, 17230, 18954, 45392, -246303, -6768, -16268",
        "USE_STAFF, 32841, 17231, 18955, 42016, -249648, -6764, 0"
    })
    void relic_shouldCallItsGuardianOnce_andIsGone(
            String link, int device, int relic, int guardian, int x, int y, int z, int heading) {
        bag.with(relic, 1);

        play.click(player, inside(device), link);
        play.click(player, inside(device), link);

        verify(spawns).spawn(guardian, new Location(x, y, z, heading), MONASTERY);
        verifyNoMoreInteractions(spawns);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void seal_shouldBreak_withTheFourthGuardian() {
        for (int i = 0; i < 3; i++) {
            play.kill(player, inside(GUARDIAN_OF_SOLINA + i));
        }
        verifyNoInteractions(film);
        tombQuest.verify(() -> Q10295_SevenSignsSolinasTomb.breakTheSeal(any(), any()), never());

        play.kill(player, inside(GUARDIAN_OF_SOLINA + 3));
        play.kill(player, inside(GUARDIAN_OF_SOLINA));

        verify(film).movie(Movie.SSQ2_SOLINA_TOMB_CLOSING);
        tombQuest.verify(() -> Q10295_SevenSignsSolinasTomb.breakTheSeal(quests, player));
    }

    @Test
    void tomb_shouldOpenItsDoors_andBringTheGuardiansWithTheirSlaves() {
        play.click(player, inside(TOMB_OF_THE_SAINTESS), "TOMB_GUARDIAN_SPAWN");

        assertOpened(DOORS_BEFORE_THE_TOMB);
        assertAppeared(GUARDIAN_OF_THE_TOMB, new Location(55498, -252781, -6752));
        assertAppeared(GUARDIAN_OF_THE_TOMB + 1, new Location(55520, -252160, -6752));
        assertAppeared(GUARDIAN_OF_THE_TOMB + 2, new Location(56635, -252776, -6752, -32180));
        assertAppeared(GUARDIAN_OF_THE_TOMB + 3, new Location(56672, -252156, -6754, 32252));
        assertAppeared(
                TRAINEE,
                new Location(55680, -252832, -6752),
                new Location(55825, -252792, -6752),
                new Location(55687, -252718, -6752),
                new Location(55824, -252679, -6752),
                new Location(55672, -252099, -6751),
                new Location(55810, -252262, -6752),
                new Location(55824, -252112, -6752),
                new Location(55669, -252227, -6752));
        assertAppeared(
                SUPPLICANT,
                new Location(56480, -252833, -6751),
                new Location(56481, -252725, -6752),
                new Location(56368, -252787, -6752),
                new Location(56368, -252669, -6752),
                new Location(56463, -252225, -6751),
                new Location(56469, -252108, -6752),
                new Location(56336, -252168, -6752),
                new Location(56336, -252288, -6752));
        verifyNoMoreInteractions(spawns);
        assertThat(play.pagesOf(player)).containsExactly("32843-01.html");
    }

    @Test
    void tomb_shouldCallItsGuardsOnce_andOpenItsPageEachTime() {
        play.click(player, inside(TOMB_OF_THE_SAINTESS), "TOMB_GUARDIAN_SPAWN");
        play.click(player, inside(TOMB_OF_THE_SAINTESS), "TOMB_GUARDIAN_SPAWN");

        assertThat(spawned).hasSize(20);
        assertThat(play.pagesOf(player)).containsExactly("32843-01.html", "32843-01.html");
    }

    @Test
    void slavesOfTheTomb_shouldAttackThePlayer_andItsGuardiansWait() {
        play.click(player, inside(TOMB_OF_THE_SAINTESS), "TOMB_GUARDIAN_SPAWN");

        spawned.stream()
                .filter(npc -> (npc.getId() == TRAINEE) || (npc.getId() == SUPPLICANT))
                .forEach(slave -> verify(ai).attack(slave, player));
        verifyNoMoreInteractions(ai);
    }

    @Test
    void tomb_shouldOpen_withTheFourthGuardian() {
        for (int i = 0; i < 3; i++) {
            play.kill(player, inside(GUARDIAN_OF_THE_TOMB + i));
        }
        doors.verifyNoInteractions();
        tombQuest.verify(() -> Q10295_SevenSignsSolinasTomb.openTheTomb(any(), any()), never());

        play.kill(player, inside(GUARDIAN_OF_THE_TOMB + 3));
        play.kill(player, inside(GUARDIAN_OF_THE_TOMB));

        assertOpened(DOOR_OF_THE_TOMB);
        tombQuest.verify(() -> Q10295_SevenSignsSolinasTomb.openTheTomb(quests, player));
    }

    @Test
    void guardiansOfTheSealAndOfTheTomb_shouldBeCountedApart() {
        play.kill(player, inside(GUARDIAN_OF_SOLINA));
        play.kill(player, inside(GUARDIAN_OF_SOLINA + 1));
        play.kill(player, inside(GUARDIAN_OF_THE_TOMB));
        play.kill(player, inside(GUARDIAN_OF_THE_TOMB + 1));

        verifyNoInteractions(film);
        doors.verifyNoInteractions();
    }

    @Test
    void movieBeforeEtis_shouldSendElcadiaAway_andLeadToHimAfterAMinute() {
        final Npc elcadia = enter();

        play.click(player, inside(ERIS), "START_MOVIE_Q10296");
        play.pass(Duration.ofMillis(59_999));

        verify(film).movie(Movie.SSQ2_BOSS_OPENING);
        verify(movements).teleport(elcadia, ELCADIA_WAITS, MONASTERY);
        verify(movements, never()).teleport(eq(player), any(), anyInt());
        play.pass(Duration.ofMillis(1));
        assertStandsBeforeEtis(elcadia);
    }

    @Test
    void movieBeforeEtis_shouldLeadNobodyBack_whoHasLeftMeanwhile() {
        enter();
        play.click(player, inside(ERIS), "START_MOVIE_Q10296");
        play.pass(Duration.ofSeconds(55));

        when(player.getInstanceId()).thenReturn(OPEN_WORLD);
        play.pass(Duration.ofSeconds(10));

        verify(movements, never()).teleport(eq(player), any(), anyInt());
        verify(spawns, never()).spawn(eq(ETIS), any(), anyInt());
    }

    @Test
    void linkToEtis_shouldLeadToHimAtOnce() {
        final Npc elcadia = enter();

        play.click(player, inside(ERIS), "TELEPORT_SPACE");

        assertStandsBeforeEtis(elcadia);
    }

    @Test
    void linkToEtis_shouldEndTheWaitForTheMovie() {
        final Npc elcadia = enter();
        final Npc eris = inside(ERIS);
        play.click(player, eris, "START_MOVIE_Q10296");
        play.pass(Duration.ofSeconds(30));
        play.click(player, eris, "START_MOVIE_Q10296");

        play.click(player, eris, "TELEPORT_SPACE");
        play.pass(Duration.ofMinutes(2));

        assertStandsBeforeEtis(elcadia);
    }

    @Test
    void movieBeforeEtis_shouldBeWaitedForOnce_whenAskedForTwice() {
        final Npc elcadia = enter();
        final Npc eris = inside(ERIS);
        play.click(player, eris, "START_MOVIE_Q10296");
        play.pass(Duration.ofSeconds(30));

        play.click(player, eris, "START_MOVIE_Q10296");
        play.pass(Duration.ofSeconds(30));
        assertStandsBeforeEtis(elcadia);
        play.pass(Duration.ofMinutes(2));

        assertStandsBeforeEtis(elcadia);
    }

    @Test
    void etis_shouldAppearAgain_onlyWhenHeIsDead() {
        final Npc elcadia = enter();
        play.click(player, inside(ERIS), "TELEPORT_SPACE");
        play.click(player, inside(ERIS), "TELEPORT_SPACE");
        verify(spawns).spawn(eq(ETIS), any(), anyInt());

        when(spawned.getLast().isDead()).thenReturn(true);
        play.click(player, inside(ERIS), "TELEPORT_SPACE");

        verify(spawns, times(2)).spawn(eq(ETIS), any(), anyInt());
        verify(movements, times(3)).teleport(elcadia, SPACE, MONASTERY);
    }

    @Test
    void deathOfEtis_shouldCount_andBringElcadiaBackAfterTheMovie() {
        final Npc elcadia = enter();

        play.kill(player, inside(ETIS));

        verify(film).movie(Movie.SSQ2_BOSS_CLOSING);
        verify(movements).teleport(elcadia, ELCADIA_WAITS, MONASTERY);
        etisQuest.verify(() -> Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.defeatEtis(quests, player));
        play.pass(Duration.ofMillis(62_999));
        verify(movements, never()).teleport(elcadia, PLACE_OF_THE_PLAYER, MONASTERY);
        play.pass(Duration.ofMillis(1));
        verify(movements).teleport(elcadia, PLACE_OF_THE_PLAYER, MONASTERY);
    }

    @Test
    void kill_shouldNotReachTheScript_outsideTheMonastery() {
        play.kill(player, ETIS);

        verifyNoInteractions(film);
        etisQuest.verifyNoInteractions();
    }

    /** @return the Elcadia of this entry */
    private Npc enter() {
        play.talk(player, ODD_GLOBE);
        clearInvocations(spawns);
        return spawned.getLast();
    }

    private void assertStandsBeforeEtis(Npc elcadia) {
        verify(movements).teleport(player, SPACE, MONASTERY);
        verify(movements).teleport(elcadia, SPACE, MONASTERY);
        assertAppeared(ETIS, PLACE_OF_ETIS);
    }

    private void assertAppeared(int npcId, Location... places) {
        for (Location place : places) {
            verify(spawns).spawn(npcId, place, MONASTERY);
        }
    }

    private void assertOpened(int... doorIds) {
        for (int door : doorIds) {
            doors.verify(() -> Doors.open(doorsById.get(door)));
        }
        doors.verifyNoMoreInteractions();
    }

    private Attackable inside(int npcId) {
        final Attackable npc = play.npc(npcId);
        when(npc.getInstanceId()).thenReturn(MONASTERY);
        return npc;
    }

    private Npc appear(int npcId) {
        final Npc npc = inside(npcId);
        spawned.add(npc);
        return npc;
    }

    private void vanish(Npc npc) {
        spawned.remove(npc);
        Lives.end(npc);
    }

    private <T> MockedStatic<T> mocked(Class<T> type) {
        final MockedStatic<T> mock = mockStatic(type);
        statics.add(mock);
        return mock;
    }
}

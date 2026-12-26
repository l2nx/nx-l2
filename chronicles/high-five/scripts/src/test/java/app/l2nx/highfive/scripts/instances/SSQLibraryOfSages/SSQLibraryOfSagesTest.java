/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.SSQLibraryOfSages;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SSQLibraryOfSagesTest {
    private static final int SOPHIA_OUTSIDE = 32596;
    private static final int SOPHIA_IN_THE_LIBRARY = 32861;
    private static final int SOPHIA_UNDERGROUND = 32863;
    private static final int ELCADIA = 32785;
    private static final int TEMPLATE = 156;
    private static final int LIBRARY = 300_001;
    private static final int OPEN_WORLD = 0;
    private static final Location ENTRANCE = new Location(37063, -49813, -1128);
    private static final Location UNDERGROUND = new Location(37355, -50065, -1127);
    private static final Location PLACE_OF_THE_PLAYER = new Location(37063, -49813, -1123, 1_000);

    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final Speech speech = mock(Speech.class);
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance reflection = mock(Instance.class);
    private final Life life = Lives.begin();
    private final List<Npc> elcadias = new ArrayList<>();
    private int fromTheLast;
    private FixedClockBinding clock;
    private MockedStatic<InstanceManager> instances;
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) - 1 - fromTheLast);
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        when(manager.getInstance(LIBRARY)).thenReturn(reflection);
        when(manager.createDynamicInstance(TEMPLATE)).thenReturn(reflection);
        when(manager.lifeOf(LIBRARY)).thenReturn(life);
        when(reflection.getId()).thenReturn(LIBRARY);
        when(reflection.getTemplateId()).thenReturn(TEMPLATE);
        instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        world = mockStatic(World.class);

        play = new ScriptPlay(new SSQLibraryOfSages(new Reflections(), ScriptPlay.timers(), spawns, movements, speech));
        player = play.player();
        when(player.getLocation()).thenReturn(PLACE_OF_THE_PLAYER);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        doAnswer(_ -> {
                    when(player.getInstanceId()).thenReturn(LIBRARY);
                    return null;
                })
                .when(player)
                .teleToLocation(ENTRANCE, LIBRARY, 0);
        when(spawns.spawn(ELCADIA, PLACE_OF_THE_PLAYER, LIBRARY)).thenAnswer(_ -> appear());
        doAnswer(call -> {
                    vanish(call.getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
    }

    @AfterEach
    void tearDown() {
        play.close();
        world.close();
        instances.close();
        clock.close();
    }

    @ParameterizedTest
    @ValueSource(ints = {SOPHIA_IN_THE_LIBRARY, ELCADIA, 32809, 32810, 32811, 32812, 32813})
    void firstTalk_shouldOpenThePageOfTheNpc(int npcId) {
        play.firstTalk(player, inside(npcId));

        assertThat(play.pagesOf(player)).containsExactly(npcId + ".html");
    }

    @Test
    void entry_shouldLeadIntoTheLibrary_withElcadiaAtTheSide() {
        play.talk(player, SOPHIA_OUTSIDE);

        verify(player).teleToLocation(ENTRANCE, LIBRARY, 0);
        assertThat(elcadias).hasSize(1);
    }

    @Test
    void entry_shouldBringANewElcadia_toWhoComesBack() {
        play.talk(player, SOPHIA_OUTSIDE);
        standOutsideAsAMember();

        play.talk(player, SOPHIA_OUTSIDE);
        play.pass(Duration.ofSeconds(3));

        assertThat(elcadias).hasSize(2);
        verify(spawns).despawn(elcadias.getFirst());
        verify(movements, never()).follow(elcadias.getFirst(), player);
        verify(movements).follow(elcadias.getLast(), player);
    }

    @Test
    void entry_shouldBringNoElcadia_whenThePlayerIsKeptOut() {
        final InstanceWorld otherRun = mock(InstanceWorld.class);
        when(otherRun.getPlayersCount()).thenReturn(1);
        when(manager.getPlayerWorld(player)).thenReturn(otherRun);

        play.talk(player, SOPHIA_OUTSIDE);

        verify(player, never()).teleToLocation(any(), anyInt(), anyInt());
        verifyNoInteractions(spawns);
    }

    @Test
    void elcadia_shouldRunAfterThePlayer_andSayOneOfHerLines() {
        play.talk(player, SOPHIA_OUTSIDE);
        final Npc elcadia = elcadias.getFirst();

        play.pass(Duration.ofMillis(2_999));
        verifyNoInteractions(movements, speech);
        play.pass(Duration.ofMillis(1));
        for (int i = 1; i < 4; i++) {
            fromTheLast = i;
            play.pass(Duration.ofSeconds(10));
        }

        verify(movements, times(4)).run(elcadia);
        verify(movements, times(4)).follow(elcadia, player);
        final InOrder lines = inOrder(speech);
        lines.verify(speech).say(elcadia, NpcStringId.THE_BOOK_THAT_WE_SEEK_IS_CERTAINLY_HERE_SEARCH_INCH_BY_INCH);
        lines.verify(speech).say(elcadia, NpcStringId.AN_UNDERGROUND_LIBRARY_I_HATE_DAMP_AND_SMELLY_PLACES);
        lines.verify(speech).say(elcadia, NpcStringId.THIS_LIBRARY_IT_S_HUGE_BUT_THERE_AREN_T_MANY_USEFUL_BOOKS_RIGHT);
        lines.verify(speech).say(elcadia, NpcStringId.I_MUST_ASK_LIBRARIAN_SOPHIA_ABOUT_THE_BOOK);
        lines.verifyNoMoreInteractions();
    }

    @Test
    void wayDown_shouldTakeThePlayerAndElcadia() {
        play.talk(player, SOPHIA_OUTSIDE);

        play.click(player, inside(SOPHIA_IN_THE_LIBRARY), "TELEPORT2");

        verify(movements).teleport(player, UNDERGROUND);
        verify(movements).teleport(elcadias.getFirst(), UNDERGROUND);
    }

    @Test
    void wayUp_shouldTakeThePlayerAndElcadia_whoStillFollows() {
        play.talk(player, SOPHIA_OUTSIDE);

        play.click(player, inside(SOPHIA_UNDERGROUND), "ENTER");
        play.pass(Duration.ofSeconds(3));

        verify(movements).teleport(player, ENTRANCE);
        verify(movements).teleport(elcadias.getFirst(), ENTRANCE);
        verify(movements).follow(elcadias.getFirst(), player);
    }

    @Test
    void exit_shouldLeadIntoTheOpenWorld_andElcadiaVanishes() {
        play.talk(player, SOPHIA_OUTSIDE);
        play.pass(Duration.ofSeconds(3));
        clearInvocations(movements, speech);

        play.click(player, inside(SOPHIA_IN_THE_LIBRARY), "exit");
        play.pass(Duration.ofMinutes(1));

        verify(movements).teleport(player, ENTRANCE, OPEN_WORLD);
        verify(spawns).despawn(elcadias.getFirst());
        verify(movements, never()).follow(any(), any());
        verifyNoInteractions(speech);
    }

    private Npc inside(int npcId) {
        final Npc npc = play.npc(npcId);
        when(npc.getInstanceId()).thenReturn(LIBRARY);
        return npc;
    }

    private Npc appear() {
        final int handle = 500 + elcadias.size();
        final Npc elcadia = inside(ELCADIA);
        when(elcadia.getObjectId()).thenReturn(handle);
        world.when(() -> World.findObject(handle)).thenReturn(elcadia);
        elcadias.add(elcadia);
        return elcadia;
    }

    private void vanish(Npc npc) {
        final int handle = npc.getObjectId();
        world.when(() -> World.findObject(handle)).thenReturn(null);
        Lives.end(npc);
    }

    private void standOutsideAsAMember() {
        final InstanceWorld run = new InstanceWorld();
        WorldLoopExtension.runInPass(() -> run.setInstance(reflection));
        when(manager.getPlayerWorld(player)).thenReturn(run);
        when(player.getInstanceId()).thenReturn(OPEN_WORLD);
    }
}

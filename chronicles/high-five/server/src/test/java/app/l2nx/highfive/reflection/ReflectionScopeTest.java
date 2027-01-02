/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ReflectionScopeTest {
    private static final int REFLECTION = 5;
    private static final int DOOR = 23_140_101;

    private final Npc inside = mock(Npc.class);
    private final Instance reflection = mock(Instance.class);
    private final InstanceWorld world = mock(InstanceWorld.class);
    private final ReflectionScope<Object> scope = new ReflectionScope<>(137, ScriptState.of(Object.class, Object::new));
    private MockedStatic<InstanceManager> manager;

    @BeforeEach
    void setUp() {
        when(inside.getInstanceId()).thenReturn(REFLECTION);
        final InstanceManager reflections = mock(InstanceManager.class);
        when(reflections.getInstance(REFLECTION)).thenReturn(reflection);
        when(reflections.getWorld(REFLECTION)).thenReturn(world);
        manager = mockStatic(InstanceManager.class);
        manager.when(InstanceManager::getInstance).thenReturn(reflections);
    }

    @AfterEach
    void close() {
        manager.close();
    }

    @Test
    void openDoor_shouldOpenAClosedOne_andNameOneThatIsNot() {
        final Door door = mock(Door.class);
        when(reflection.getDoor(DOOR)).thenReturn(door);

        try (MockedStatic<Doors> doors = mockStatic(Doors.class)) {
            scope.openDoor(inside, DOOR);
            doors.verify(() -> Doors.open(door));

            assertThatThrownBy(() -> scope.openDoor(inside, 1)).hasMessageContaining("No door 1");
        }
    }

    @Test
    void closeDoor_shouldCloseAnOpenOne_andNameOneThatIsNot() {
        final Door door = mock(Door.class);
        when(door.isOpen()).thenReturn(true);
        when(reflection.getDoor(DOOR)).thenReturn(door);

        try (MockedStatic<Doors> doors = mockStatic(Doors.class)) {
            scope.closeDoor(inside, DOOR);
            doors.verify(() -> Doors.close(door));

            assertThatThrownBy(() -> scope.closeDoor(inside, 1)).hasMessageContaining("No door 1");
        }
    }

    @Test
    void hideDoor_shouldMakeItLookLikeTheWall_andTellItsViewers() {
        final Door door = mock(Door.class);
        when(reflection.getDoor(DOOR)).thenReturn(door);

        scope.hideDoor(inside, DOOR);

        final InOrder order = inOrder(door);
        order.verify(door).setMeshIndex(2);
        order.verify(door).broadcastStatusUpdate();
    }

    @Test
    void makeBreakable_shouldLetPlayersStrikeTheseDoors_andNameOneThatIsNot() {
        final Door first = mock(Door.class);
        final Door second = mock(Door.class);
        when(reflection.getDoor(DOOR)).thenReturn(first);
        when(reflection.getDoor(DOOR + 1)).thenReturn(second);

        scope.makeBreakable(inside, DOOR, DOOR + 1);

        verify(first).setIsAttackableDoor(true);
        verify(second).setIsAttackableDoor(true);
        assertThatThrownBy(() -> scope.makeBreakable(inside, 1)).hasMessageContaining("No door 1");
    }

    @Test
    void enterTogether_shouldLeadWhoComesBack_whereTheOthersAreByNow() {
        final ReflectionScope<AtomicInteger> rooms =
                new ReflectionScope<>(137, ScriptState.of(AtomicInteger.class, AtomicInteger::new));
        final Player player = mock(Player.class);
        when(world.getTemplateId()).thenReturn(137);
        when(world.getInstanceId()).thenReturn(REFLECTION);
        when(reflection.getTemplateId()).thenReturn(137);
        when(reflection.getEnterLocs()).thenReturn(List.of());
        when(InstanceManager.getInstance().getPlayerWorld(player)).thenReturn(world);
        final Life life = Lives.begin();
        when(InstanceManager.getInstance().lifeOf(REFLECTION)).thenReturn(life);

        final EntryOutcome outcome = WorldLoopExtension.callInPass(() -> {
            rooms.of(inside).set(4);
            return rooms.enterTogether(player, List.of(player), room -> new Location(room.get(), 0, 0), _ -> false);
        });

        assertThat(outcome).isEqualTo(EntryOutcome.RETURNED);
        verify(player).teleToLocation(new Location(4, 0, 0), REFLECTION, 0);
    }

    @Test
    void enterTogether_shouldAskTheStateOfTheRunForEachMember() {
        final ReflectionScope<AtomicInteger> entrances =
                new ReflectionScope<>(137, ScriptState.of(AtomicInteger.class, AtomicInteger::new));
        final Player leader = mock(Player.class);
        final Player second = mock(Player.class);
        when(reflection.getId()).thenReturn(REFLECTION);
        when(InstanceManager.getInstance().createDynamicInstance(137)).thenReturn(reflection);
        final Life life = Lives.begin();
        when(InstanceManager.getInstance().lifeOf(REFLECTION)).thenReturn(life);
        final ArgumentCaptor<Consumer<Player>> turn = ArgumentCaptor.captor();

        try (MockedStatic<Reentries> _ = mockStatic(Reentries.class);
                MockedStatic<Parting> partings = mockStatic(Parting.class)) {
            WorldLoopExtension.runInPass(() -> entrances.enterTogether(
                    leader,
                    List.of(leader, second),
                    entrance -> new Location(entrance.incrementAndGet(), 0, 0),
                    _ -> true));
            partings.verify(() -> Parting.sendAway(any(), any(), turn.capture()));
        }
        WorldLoopExtension.runInPass(() -> turn.getValue().accept(second));

        verify(leader).teleToLocation(new Location(1, 0, 0), REFLECTION, 0);
        verify(second).teleToLocation(new Location(2, 0, 0), REFLECTION, 0);
    }

    @ParameterizedTest(name = "template of the own run: {0}")
    @CsvSource(
            nullValues = "none",
            value = {"137, true", "138, false", "none, false"})
    void hasRun_shouldAskForThisTemplate(Integer templateOfTheRun, boolean expected) {
        final Player player = mock(Player.class);
        if (templateOfTheRun != null) {
            when(world.getTemplateId()).thenReturn(templateOfTheRun);
            when(InstanceManager.getInstance().getPlayerWorld(player)).thenReturn(world);
        }

        assertThat(scope.hasRun(player)).isEqualTo(expected);
    }

    @Test
    void lockAfter_shouldLockAtItsTime_alsoWhenTheReflectionHasClosedByThen() {
        try (MockedStatic<Reentries> reentries = mockStatic(Reentries.class)) {
            WorldLoopExtension.runInPass(() -> scope.lockAfter(inside, Duration.ofMinutes(10)));
            when(InstanceManager.getInstance().getInstance(REFLECTION)).thenReturn(null);
            when(InstanceManager.getInstance().getWorld(REFLECTION)).thenReturn(null);

            WorldLoopExtension.passAfter(Duration.ofMinutes(9));
            reentries.verifyNoInteractions();

            WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            reentries.verify(() -> Reentries.lockAll(world));
        }
    }

    @Test
    void endIn_shouldSetTheTimeLeft_andKeepTheEmptyTimeOfTheTemplate() {
        scope.endIn(inside, Duration.ofMinutes(5));

        verify(reflection).setDuration(300_000);
        verify(reflection, never()).setEmptyDestroyTime(anyLong());
    }

    @Test
    void age_shouldBeTheTimeSinceTheReflectionWasMade() {
        final Instance made = WorldLoopExtension.callInPass(() -> new Instance(REFLECTION));
        when(InstanceManager.getInstance().getInstance(REFLECTION)).thenReturn(made);

        WorldLoopExtension.passAfter(Duration.ofMinutes(20));

        final Duration age = WorldLoopExtension.callInPass(() -> scope.age(inside));
        assertThat(age).isEqualTo(Duration.ofMinutes(20));
    }

    @Test
    void timeLeft_shouldCountDownToTheEndOfTheRun_alsoToOneThatWasChanged() {
        final long now = WorldLoopExtension.callInPass(ClockBridge::gameMillis);
        when(reflection.getInstanceEndTime()).thenReturn(now + 300_000);

        WorldLoopExtension.passAfter(Duration.ofMinutes(2));
        assertThat(WorldLoopExtension.callInPass(() -> scope.timeLeft(inside))).isEqualTo(Duration.ofMinutes(3));

        when(reflection.getInstanceEndTime()).thenReturn(now + 1_500_000);
        assertThat(WorldLoopExtension.callInPass(() -> scope.timeLeft(inside))).isEqualTo(Duration.ofMinutes(23));
    }

    @Test
    void eject_shouldPutThePlayerOut_asTheEndOfTheReflectionDoes_andKeepThemAMember() {
        final Player player = mock(Player.class);
        when(player.getInstanceId()).thenReturn(REFLECTION);

        scope.eject(player);

        verify(reflection).eject(player);
        verify(world, never()).removeAllowed(any());
    }

    @Test
    void closeOnceEmpty_shouldNotWaitForTheEmptyTimeOfTheTemplate() {
        scope.closeOnceEmpty(inside);

        verify(reflection).setEmptyDestroyTime(0);
    }

    @Test
    void spawnGroupInTurn_shouldCallTheGroupForAsLongAsTheRunLasts() {
        final TimerScope run = mock(TimerScope.class);
        final Consumer<Npc> each = _ -> {};
        when(InstanceManager.getInstance().timersOf(REFLECTION)).thenReturn(run);

        scope.spawnGroupInTurn(REFLECTION, "hall", each);

        verify(reflection).spawnGroupInTurn("hall", run, each);
    }

    @Test
    void clear_shouldTakeEveryNpcOutOfTheReflection() {
        scope.clear(REFLECTION);

        verify(reflection).removeNpcs();
    }

    @Test
    void neverBringBack_shouldStopEveryoneOfTheIds_alsoWhoseBodyIsGone() {
        final Npc alive = npc(7, 100);
        final Npc decayed = npc(8, 0);
        when(decayed.isDecayed()).thenReturn(true);
        final Npc other = npc(9, 100);

        WorldLoopExtension.runInPass(() -> {
            final Instance rooms = new Instance(REFLECTION);
            List.of(alive, decayed, other).forEach(rooms::addNpc);
            final InstanceWorld run = new InstanceWorld();
            run.setInstance(rooms);
            when(InstanceManager.getInstance().getWorld(REFLECTION)).thenReturn(run);

            scope.neverBringBack(inside, 7, 8);
        });

        verify(alive.getSpawn()).stopRespawn();
        verify(decayed.getSpawn()).stopRespawn();
        verify(other.getSpawn(), never()).stopRespawn();
    }

    @Test
    void findAll_shouldBeTheNpcsOfTheIds_thatStandInThisReflection_inTheOrderTheyCame() {
        final Npc first = standing(7);
        final Npc second = standing(8);
        final Npc third = standing(7);
        final Npc takenAway = npc(7, 100);
        final Npc ofAnotherKind = standing(9);

        WorldLoopExtension.runInPass(() -> {
            runWith(REFLECTION, first, takenAway, second, ofAnotherKind, third);
            runWith(6, standing(7));

            assertThat(scope.findAll(inside, 8, 7)).containsExactly(first, second, third);
            assertThat(scope.findAll(inside, 10)).isEmpty();
        });
    }

    /** A reflection that closes is kept until the last has left it, but its run is over. */
    @Test
    void isInside_shouldBeFalse_onceTheRunIsOver() {
        when(reflection.getTemplateId()).thenReturn(137);
        assertThat(scope.isInside(inside)).isTrue();

        when(InstanceManager.getInstance().getWorld(REFLECTION)).thenReturn(null);

        assertThat(scope.isInside(inside)).isFalse();
    }

    private static void runWith(int reflection, Npc... npcs) {
        final Instance hall = new Instance(reflection);
        List.of(npcs).forEach(hall::addNpc);
        final InstanceWorld run = new InstanceWorld();
        run.setInstance(hall);
        when(InstanceManager.getInstance().getWorld(reflection)).thenReturn(run);
    }

    private static Npc standing(int id) {
        final Npc npc = npc(id, 100);
        when(npc.isSpawned()).thenReturn(true);
        return npc;
    }

    @Test
    void status_shouldBeThatOfTheReflectionTheObjectIsIn() {
        final Npc insideAnother = mock(Npc.class);
        final InstanceWorld another = mock(InstanceWorld.class);
        when(insideAnother.getInstanceId()).thenReturn(6);
        when(InstanceManager.getInstance().getWorld(6)).thenReturn(another);
        when(world.getStatus()).thenReturn(2);
        when(another.getStatus()).thenReturn(3);

        assertThat(scope.status(inside)).isEqualTo(2);
        assertThat(scope.status(insideAnother)).isEqualTo(3);
    }

    private static Npc npc(int id, double hp) {
        final Npc npc = mock(Npc.class);
        final Spawn spawn = mock(Spawn.class);
        when(npc.getId()).thenReturn(id);
        when(npc.getCurrentHp()).thenReturn(hp);
        when(npc.getSpawn()).thenReturn(spawn);
        return npc;
    }

    /** It may be a member of another one too. */
    @ParameterizedTest(name = "of this template: {0}")
    @ValueSource(booleans = {true, false})
    void leave_shouldTakeThePlayerOffTheReflectionItIsIn(boolean ofThisTemplate) {
        final Player player = mock(Player.class);
        final InstanceWorld other = mock(InstanceWorld.class);
        when(player.getInstanceId()).thenReturn(REFLECTION);
        when(reflection.getTemplateId()).thenReturn(ofThisTemplate ? 137 : 138);
        when(InstanceManager.getInstance().getPlayerWorld(player)).thenReturn(other);
        final Location outside = new Location(1, 2, 3);

        scope.leave(player, outside);

        verify(world, times(ofThisTemplate ? 1 : 0)).removeAllowed(player);
        verify(other, never()).removeAllowed(player);
        verify(player).teleToLocation(outside, 0, 0);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.SummonAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.skill.Cooldowns;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({WorldLoopExtension.class, MockitoExtension.class})
@ResourceLock(WorldLoopExtension.LOCK)
class MovementsTest {
    private final Movements movements = new Movements();
    private final Npc npc = mock(Npc.class);
    private final CreatureAI ai = mock(CreatureAI.class);

    @Captor
    private ArgumentCaptor<Iterable<Player>> players;

    @Captor
    private ArgumentCaptor<Predicate<Player>> due;

    @Captor
    private ArgumentCaptor<Consumer<Player>> piece;

    @ParameterizedTest(name = "danger at {0} {1}")
    @CsvSource({"0, 100, 600, 100", "200, 100, -400, 100", "100, 0, 100, 600"})
    void fleeFrom_shouldRunStraightAway_asFarAsTheGroundLets(int dangerX, int dangerY, int x, int y) {
        final Location reached = new Location(1, 2, 3);
        when(npc.getX()).thenReturn(100);
        when(npc.getY()).thenReturn(100);
        when(npc.getAI()).thenReturn(ai);
        final int[] wanted = new int[2];

        try (MockedStatic<Geo> ground = mockStatic(Geo.class)) {
            ground.when(() -> Geo.reachable(any(), anyInt(), anyInt(), anyInt()))
                    .thenAnswer(call -> {
                        wanted[0] = call.getArgument(1);
                        wanted[1] = call.getArgument(2);
                        return reached;
                    });
            movements.fleeFrom(npc, new Location(dangerX, dangerY, 0), 500);
        }

        assertThat(wanted).containsExactly(x, y);
        final InOrder order = inOrder(npc, ai);
        order.verify(npc).setRunning();
        order.verify(ai).setIntentionMoveTo(reached);
    }

    @ParameterizedTest(name = "{0} away of {1}: {2}")
    @CsvSource({"2500, 2500, false", "2501, 2500, true"})
    void fetchHome_shouldBringItBack_onlyFromBeyondTheLeash(int away, int leash, boolean fetched) {
        final Spawn home = mock(Spawn.class);
        when(npc.getSpawn()).thenReturn(home);
        when(npc.calculateDistance2D(home)).thenReturn((double) away);
        when(npc.getInstanceId()).thenReturn(7);

        assertThat(movements.fetchHome(npc, leash)).isEqualTo(fetched);

        verify(npc, times(fetched ? 1 : 0)).teleToLocation(home, 7, 0);
    }

    /** The list is taken at once, and each is asked again when their turn comes. */
    @Test
    void sendAway_shouldTakeWhoIsStillInTheZone_andHasToGo() {
        final NoRestartZone zone = mock(NoRestartZone.class);
        final Player raider = mock(Player.class);
        final Player gone = mock(Player.class);
        final Player gameMaster = mock(Player.class);
        final Player late = mock(Player.class);
        final List<Player> inside = new ArrayList<>(List.of(raider, gone, gameMaster));
        when(zone.getPlayersInside()).thenReturn(List.copyOf(inside));
        when(zone.isCharacterInZone(any())).thenAnswer(call -> inside.contains(call.<Player>getArgument(0)));
        final Location outside = new Location(1, 2, 3);

        try (MockedStatic<Parting> parting = mockStatic(Parting.class)) {
            WorldLoopExtension.runInPass(() -> movements.sendAway(zone, player -> player != gameMaster, () -> outside));
            inside.remove(gone);
            inside.add(late);
            parting.verify(
                    () -> Parting.sendAwayWithLateOnes(eq(zone), players.capture(), due.capture(), piece.capture()));
        }

        assertThat(players.getValue()).containsExactly(raider, gone, gameMaster);
        assertThat(players.getValue()).filteredOn(due.getValue()).containsExactly(raider);
        piece.getValue().accept(raider);
        verify(raider).teleToLocation(outside, 0, 0);
    }

    /** At once for who is away already, and again for who leaves the game before their turn. */
    @Test
    void sendAway_shouldLetNobodyBack_whoWasSavedInside() {
        final NoRestartZone zone = mock(NoRestartZone.class);
        final Deque<Runnable> waiting = new ArrayDeque<>();
        try (MockedStatic<Parting> _ = mockStatic(Parting.class);
                MockedStatic<MassWork> pieces = mockStatic(MassWork.class)) {
            pieces.when(() -> MassWork.run(eq(MassWork.Kind.CROWD), any(Runnable.class)))
                    .then(call -> waiting.add(call.getArgument(1)));

            movements.sendAway(zone, _ -> true, () -> new Location(1, 2, 3));
        }
        verify(zone).letNobodyBack();
        waiting.forEach(Runnable::run);

        verify(zone, times(2)).letNobodyBack();
    }

    @ParameterizedTest(name = "it has followed its owner before: {0}")
    @ValueSource(booleans = {true, false})
    void release_shouldLetASummonDoWhatItDidBeforeItWasHeld(boolean follows) {
        final Player owner = mock(Player.class);
        final SummonAI mind = mock(SummonAI.class);
        final Summon summon = mock(Summon.class);
        ReflectionTestUtils.setField(summon, "owner", owner);
        when(summon.getAI()).thenReturn(mind);
        when(summon.getFollowStatus()).thenCallRealMethod();
        doCallRealMethod().when(summon).setFollowStatus(anyBoolean());
        doCallRealMethod().when(summon).setImmobilized(anyBoolean());

        WorldLoopExtension.runInPass(() -> {
            summon.setFollowStatus(follows);
            clearInvocations(mind);
            movements.hold(summon);
            assertThat(Cooldowns.areSkillsOff(summon)).isTrue();
            verify(mind, never()).setIntentionFollow(any());

            movements.release(summon);

            assertThat(Cooldowns.areSkillsOff(summon)).isFalse();
        });
        verify(summon).abortAttack();
        verify(summon).abortCast();
        verify(mind, times(follows ? 1 : 0)).setIntentionFollow(owner);
        verify(mind, times(follows ? 1 : 0)).setStartFollowController(true);
    }

    @Test
    void run_shouldSetItRunning() {
        movements.run(npc);

        verify(npc).setRunning();
    }

    @Test
    void reachable_shouldLookFromTheHeightTheNpcStandsAt() {
        final Location reached = new Location(1, 2, 3);
        when(npc.getZ()).thenReturn(70);

        try (MockedStatic<Geo> ground = mockStatic(Geo.class)) {
            ground.when(() -> Geo.reachable(npc, 10, 20, 70)).thenReturn(reached);

            assertThat(movements.reachable(npc, 10, 20)).isSameAs(reached);
        }
    }

    @Test
    void teleportNear_shouldLeaveRoomForTheNextOne() {
        final Player player = mock(Player.class);
        final Location gate = new Location(1, 2, 3);

        movements.teleportNear(player, gate);

        verify(player).teleToLocation(gate, true);
    }

    @Test
    void teleportNear_shouldSpreadThePlayers_asFarAsIsAskedFor() {
        final Player player = mock(Player.class);
        final Location hall = new Location(1, 2, 3);

        movements.teleportNear(player, hall, 80);

        verify(player).teleToLocation(hall, 80);
    }

    @ParameterizedTest(name = "let go by the script: {0}")
    @ValueSource(booleans = {false, true})
    void immobilize_shouldKeepItInItsPlace_untilItIsLetGoOrDecays(boolean byTheScript) {
        WorldLoopExtension.runInPass(() -> {
            Lives.begin(npc);
            movements.immobilize(npc);
        });
        verify(npc).setImmobilized(true);
        verify(npc, never()).setImmobilized(false);

        WorldLoopExtension.runInPass(() -> {
            if (byTheScript) {
                movements.letGo(npc);
            } else {
                Lives.end(npc);
            }
        });

        verify(npc).setImmobilized(false);
    }
}

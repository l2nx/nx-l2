/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.movement.Destination;
import app.l2nx.highfive.movement.Movement;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.movement.view.RunningChanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;

/** What the clients see of the orders one client gives its player. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class MovementBroadcastTest {
    private static final Duration INTERVAL = WorldLoopExtension.MOVEMENT_INTERVAL;

    private final RecordingPort own = new RecordingPort();
    private final RecordingPort viewer = new RecordingPort();
    private final Player player = mock(Player.class, CALLS_REAL_METHODS);

    @BeforeEach
    void playerInView() {
        final PlayerStat stat = mock(PlayerStat.class);
        when(stat.getMoveSpeed()).thenReturn(200.0);
        ReflectionTestUtils.setField(player, "stat", stat);
        ReflectionTestUtils.setField(player, "location", new Location(100, 0, 0));
        doReturn(mock(WorldRegion.class)).when(player).getWorldRegion();
        doReturn(false).when(player).isMovementDisabled();
        doReturn(mock(PlayerTemplate.class)).when(player).getTemplate();
        doReturn(false).when(player).isInsideZone(any());
        doNothing().when(player).setLastServerPosition(anyInt(), anyInt(), anyInt());
        doReturn(own).when(player).getPort();
        doAnswer(call -> {
                    call.<Consumer<ClientPort>>getArgument(0).accept(viewer);
                    return null;
                })
                .when(player)
                .forEachViewerPort(any());
        WorldLoopExtension.runInPass(() -> {
            Movement.bind(mock(MovementSystems.class));
            ReflectionTestUtils.setField(player, "ai", new PlayerAI(player));
        });
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> Movement.bind(null));
    }

    private void order(int x) {
        WorldLoopExtension.runInPass(() -> {
            player.moveToLocation(x, 0, 0, 0);
            player.broadcastMoveToLocation();
        });
    }

    private void stop() {
        WorldLoopExtension.runInPass(() -> player.stopMove(null));
    }

    private void place() {
        WorldLoopExtension.runInPass(() -> Replication.emitPlaceToViewers(player, PositionCorrected.of(player)));
    }

    private static List<Object> movements(RecordingPort port) {
        return port.events().stream().map(MovementBroadcastTest::shown).toList();
    }

    private static Object shown(ViewEvent event) {
        return event instanceof MovementStarted started && started.destination() instanceof Destination.Point point
                ? point.x()
                : event.getClass().getSimpleName();
    }

    @Test
    void moveToLocation_shouldReachTheViewersInTheSamePass_whenItIsTheFirst() {
        order(500);

        assertThat(movements(own)).containsExactly(500);
        assertThat(movements(viewer)).containsExactly(500);
    }

    @Test
    void moveToLocation_shouldReachTheViewersOncePerInterval_whenTheClientOrdersFortyTimesASecond() {
        for (int i = 1; i <= 40; i++) {
            order(1_000 + i);
            WorldLoopExtension.passAfter(Duration.ofMillis(25));
        }
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(movements(own)).hasSize(40);
        assertThat(movements(viewer)).hasSizeBetween(10, 11).endsWith(1_040);
    }

    @Test
    void stopMove_shouldCountAsAMovement_whenItTakesTurnsWithAnOrder() {
        order(500);
        stop();
        order(600);
        stop();
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(movements(own)).containsExactly(500, "MovementStopped", 600, "MovementStopped");
        assertThat(movements(viewer)).containsExactly(500, "MovementStopped");
    }

    /** Every client has the goal since the player set out: a stop would put a copy that is still short of it there. */
    @Test
    void arrival_shouldTellNobodyAnything() {
        ReflectionTestUtils.setField(player, "spawned", true);
        doNothing().when(player).revalidateZone(anyBoolean());
        order(110);
        WorldLoopExtension.passAfter(INTERVAL);

        final boolean arrived = WorldLoopExtension.callInPass(() -> {
            final boolean there = player.updatePosition();
            player.moveToNextRoutePoint();
            return there;
        });
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(arrived).isTrue();
        assertThat(movements(own)).containsExactly(110);
        assertThat(movements(viewer)).containsExactly(110);
    }

    private void aGoalWithinReach() {
        ReflectionTestUtils.setField(player, "spawned", true);
        doNothing().when(player).revalidateZone(anyBoolean());
        WorldLoopExtension.runInPass(() -> player.moveToLocation(120, 0, 0, 60));
        WorldLoopExtension.passAfter(INTERVAL);
    }

    /** The server ended the way without a word, and the client stood at the old goal while its player was elsewhere. */
    @Test
    void moveToLocation_shouldTellThatTheWayBeforeHasEnded_whenTheNewGoalIsWithinReach() {
        order(500);

        aGoalWithinReach();

        assertThat(WorldLoopExtension.callInPass(player::isMoving)).isFalse();
        assertThat(movements(own)).containsExactly(500, "MovementStopped", "ActionCancelled");
        assertThat(movements(viewer)).containsExactly(500, "MovementStopped");
    }

    /** Who strikes from the spot asks before every blow whether the target is near. */
    @Test
    void moveToLocation_shouldTellNoStop_whenThePlayerStandsWithinReach() {
        for (int blow = 0; blow < 5; blow++) {
            aGoalWithinReach();
        }

        assertThat(movements(own)).hasSize(5).containsOnly("ActionCancelled");
        assertThat(viewer.events()).isEmpty();
    }

    /** On the way to a target its AI says so already. */
    @Test
    void moveToPawn_shouldTellOneStop_whenTheTargetIsWithinReachAtLast() {
        final WorldObject pawn = mock(WorldObject.class);
        when(pawn.getX()).thenReturn(500);
        ReflectionTestUtils.setField(player, "spawned", true);
        doNothing().when(player).revalidateZone(anyBoolean());
        WorldLoopExtension.runInPass(() -> player.getAI().moveToPawn(pawn, 60));
        ReflectionTestUtils.setField(player, "location", new Location(460, 0, 0));
        WorldLoopExtension.passAfter(Duration.ofSeconds(2));

        WorldLoopExtension.runInPass(() -> player.getAI().moveToPawn(pawn, 60));
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(movements(own)).containsOnlyOnce("MovementStopped");
        assertThat(movements(viewer)).containsOnlyOnce("MovementStopped");
    }

    @Test
    void emitPlaceToViewers_shouldAddNothing_whileThePlayerWalks() {
        order(500);
        order(600);
        place();
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(movements(own)).containsExactly(500, 600);
        assertThat(movements(viewer)).containsExactly(500, 600);
    }

    /** Or the viewers would see it go back to where its way ended. */
    @Test
    void emitPlaceToViewers_shouldFollowTheWaitingWay_whenThePlayerHasArrived() {
        order(500);
        stop();
        place();
        WorldLoopExtension.passAfter(INTERVAL);
        place();
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(movements(viewer)).containsExactly(500, "MovementStopped", "PositionCorrected", "PositionCorrected");
    }

    static Stream<Named<BiConsumer<Player, RunningChanged>>> waysToTheViewers() {
        return Stream.of(
                Named.of("a hit", Replication::emit),
                Named.of(
                        "a cast, which names its targets",
                        (player, event) -> Replication.emit(player, event, List.of())),
                Named.of("what the player itself does not get", Replication::emitToViewers));
    }

    /**
     * Seen before the step that waits, a hit or a cast begins where the player no longer stands and the copy jumps after
     * it; a stop behind it would end its animation.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("waysToTheViewers")
    void emit_shouldSendAWaitingMovementFirst(BiConsumer<Player, RunningChanged> emit) {
        order(500);
        stop();
        assertThat(movements(viewer)).as("the stop waits").containsExactly(500);

        WorldLoopExtension.runInPass(() -> emit.accept(player, new RunningChanged(1, true)));
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(movements(viewer)).containsExactly(500, "MovementStopped", "RunningChanged");
    }

    /** Of a player that is forgotten nothing waits: at its next place the viewers would see it set out from the old one. */
    @Test
    void forget_shouldTakeAWaitingMovementAlong() {
        order(500);
        order(600);
        WorldLoopExtension.runInPass(() -> Replication.forget(player));
        ReflectionTestUtils.setField(player, "location", new Location(9_000, 0, 0));
        ReflectionTestUtils.setField(player, "move", null);

        place();
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(movements(viewer)).containsExactly(500, "PositionCorrected");
    }

    /**
     * Its owner orders it as it orders itself: the client of the owner has every event, the others the last one. The owner
     * shares the frame of the others on its event loop, so it gets that one too.
     */
    @Test
    void emitMovement_shouldReachTheOwnerAtOnce_andTheOthersOncePerInterval_whenASummonMoves() {
        final Summon summon = summonInViewOf(true);

        for (int i = 1; i <= 40; i++) {
            move(summon);
            WorldLoopExtension.passAfter(Duration.ofMillis(25));
        }
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(viewer.events()).hasSizeBetween(10, 11);
        assertThat(own.events()).hasSize(40 + viewer.events().size());
    }

    @Test
    void emitMovement_shouldTellTheOwnerNothing_whenItsSummonIsOutOfView() {
        final Summon summon = summonInViewOf(false);

        move(summon);

        assertThat(own.events()).isEmpty();
        assertThat(viewer.events()).hasSize(1);
    }

    /** The last state is never lost, also when a hit goes out while it waits. */
    @Test
    void emit_shouldSendAWaitingMovementOfASummonFirst() {
        final Summon summon = summonInViewOf(true);
        move(summon);
        move(summon);

        WorldLoopExtension.runInPass(() -> Replication.emit(summon, new RunningChanged(1, true)));
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(movements(viewer)).containsExactly("MovementStopped", "MovementStopped", "RunningChanged");
    }

    private static void move(Summon summon) {
        WorldLoopExtension.runInPass(() -> Replication.emitMovement(summon, MovementStopped.of(summon)));
    }

    private Summon summonInViewOf(boolean seen) {
        final Summon summon = mock(Summon.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(summon, "location", new Location(100, 0, 0));
        doReturn(player).when(summon).controller();
        final ClientView view = mock(ClientView.class);
        when(view.contains(summon)).thenReturn(seen);
        doReturn(view).when(player).clientView();
        doAnswer(call -> {
                    final Consumer<ClientPort> send = call.getArgument(0);
                    if (seen) {
                        send.accept(own);
                    }
                    send.accept(viewer);
                    return null;
                })
                .when(summon)
                .forEachViewerPort(any());
        return summon;
    }

    @Test
    void emitMovement_shouldGoToAllAtOnce_whenNoClientGivesTheOrders() {
        final Creature monster = mock(Creature.class);
        doAnswer(call -> {
                    call.<Consumer<ClientPort>>getArgument(0).accept(viewer);
                    return null;
                })
                .when(monster)
                .forEachViewerPort(any());

        WorldLoopExtension.runInPass(() -> {
            Replication.emitMovement(monster, MovementStopped.of(monster));
            Replication.emitMovement(monster, MovementStopped.of(monster));
        });

        assertThat(viewer.events()).hasSize(2);
    }
}

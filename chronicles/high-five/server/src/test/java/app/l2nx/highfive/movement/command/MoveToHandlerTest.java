/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.GameMasterStates;
import app.l2nx.highfive.entity.actor.GameMasterStates.ClickMove;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.ZoneBuildManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.movement.KeyboardMovement;
import app.l2nx.highfive.movement.KeyboardSettings;
import app.l2nx.highfive.movement.LastPlace;
import app.l2nx.highfive.movement.MoveInput;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.session.GameContexts;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.KEYBOARD")
class MoveToHandlerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final MoveTo MOUSE_MOVE = MoveTo.builder()
            .targetX(10)
            .targetY(20)
            .targetZ(30)
            .originX(1)
            .originY(2)
            .originZ(3)
            .input(MoveInput.MOUSE)
            .build();

    private final Player player = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final ReportedPlaces places = mock(ReportedPlaces.class);
    private final MoveToHandler handler = new MoveToHandler(places);
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);

    @AfterEach
    void closeStatics() {
        ships.close();
    }

    @BeforeEach
    void setUp() {
        when(player.getPort()).thenReturn(port);
        WorldLoopExtension.runInPass(() -> LastPlace.keep(player, new GeoPoint(0, 0, 0)));
    }

    @Nested
    class Context {
        @Test
        void context_shouldBeThePlayerInTheWorld() {
            assertThat(handler.context()).isSameAs(GameContexts.WORLD);
        }
    }

    @Nested
    class Handle {
        @Test
        void handle_shouldRefuseAnOverloadedPlayerWithTheMessageAndTheCancel() {
            when(player.isOverloaded()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> handler.handle(player, MOUSE_MOVE));

            verify(port).emit(MessageShown.of(MessageKey.CANNOT_MOVE_TOO_ENCUMBERED));
            verify(port).emit(ActionCancelled.INSTANCE);
            verify(player, never()).getAI();
        }

        @Test
        void handle_shouldRefuseToWalkOffAVehicle_thatMoves() {
            final Vehicle vehicle = mock(Vehicle.class);
            when(vehicle.isMoving()).thenReturn(true);
            ships.when(() -> Vehicle.isAboard(player)).thenReturn(true);
            ships.when(() -> Vehicle.of(player)).thenReturn(vehicle);

            WorldLoopExtension.runInPass(() -> handler.handle(player, MOUSE_MOVE));

            verify(port).emit(ActionCancelled.INSTANCE);
            verify(player, never()).getAI();
        }

        @Test
        void handle_shouldStopAndCancel_whenTheTargetIsTheOrigin() {
            final Location here = new Location(1, 2, 3);
            when(player.getLocation()).thenReturn(here);

            WorldLoopExtension.runInPass(() -> handler.handle(
                    player,
                    MOUSE_MOVE.toBuilder().targetX(1).targetY(2).targetZ(3).build()));

            verify(player).stopMove(here);
            verify(port).emit(ActionCancelled.INSTANCE);
            verify(player, never()).getAI();
        }

        @Test
        void handle_shouldCancelAKeyboardMove_whenKeyboardMovementIsOff() {
            final MoveTo move = MOUSE_MOVE.toBuilder().input(MoveInput.KEYBOARD).build();

            try (MockedStatic<Geo> geo = mockStatic(Geo.class);
                    ChangedSetting<KeyboardSettings> _ = ChangedSetting.of(GameSettings.KEYBOARD, "enabled=false")) {
                geo.when(() -> Geo.standable(anyInt(), anyInt(), anyInt())).thenReturn(true);

                WorldLoopExtension.runInPass(() -> handler.handle(player, move));
            }

            verify(port).emit(ActionCancelled.INSTANCE);
            assertThat(WorldLoopExtension.callInPass(() -> KeyboardMovement.isOn(player)))
                    .isFalse();
            verify(player, never()).getAI();
        }

        @ParameterizedTest(name = "a skill moves the player: {0}")
        @ValueSource(booleans = {false, true})
        void handle_shouldAskWhetherTheClientCanBeAtTheKeyboardOrigin(boolean blink) {
            WorldLoopExtension.runInPass(() -> Observers.begin(player));
            final MoveTo move = MOUSE_MOVE.toBuilder()
                    .targetX(50_000)
                    .input(MoveInput.KEYBOARD)
                    .build();

            try (MockedStatic<Geo> geo = mockStatic(Geo.class);
                    MockedStatic<Flights> flights = mockStatic(Flights.class)) {
                flights.when(() -> Flights.isInFlight(player)).thenReturn(blink);
                geo.when(() -> Geo.standable(anyInt(), anyInt(), anyInt())).thenReturn(true);

                WorldLoopExtension.runInPass(() -> handler.handle(player, move));
            }

            verify(places, times(blink ? 0 : 1)).follow(player, 1, 2, 3);
            verify(player, never()).setSyncedXYZ(anyInt(), anyInt(), anyInt());
            assertThat(WorldLoopExtension.callInPass(() -> KeyboardMovement.isOn(player)))
                    .isTrue();
            verify(port).emit(ActionCancelled.INSTANCE);
            verify(player, never()).getAI();
        }

        /** Up to 1,000 units were taken over in every packet, through walls and closed doors too. */
        @ParameterizedTest(name = "origin {0} units away, the way open: {1}, taken over: {2}")
        @CsvSource({"100,true,true", "100,false,false", "500,true,false", "999,true,false", "65536,true,false"})
        void handle_shouldTakeOverTheKeyboardOrigin_onlyWhenThePlayerCanHaveWalkedThere(
                int away, boolean open, boolean takenOver) {
            final PlayerStat stat = mock(PlayerStat.class);
            when(stat.getMoveSpeed()).thenReturn(200.0);
            when(player.getStat()).thenReturn(stat);
            // Ends the order after its origin.
            WorldLoopExtension.runInPass(() -> GameMasterStates.setClickMove(player, ClickMove.MARKS));
            final GeoEngine engine = mock(GeoEngine.class);
            when(engine.standable(anyInt(), anyInt(), anyInt())).thenReturn(true);
            when(engine.covers(anyInt(), anyInt())).thenReturn(true);
            when(engine.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                    .thenAnswer(call -> new GeoPoint(call.getArgument(open ? 3 : 0), 0, 0));
            final MoveTo move = MOUSE_MOVE.toBuilder()
                    .originX(away)
                    .originY(0)
                    .originZ(0)
                    .input(MoveInput.KEYBOARD)
                    .build();
            final ChangedSetting<KeyboardSettings> keyboard = ChangedSetting.of(GameSettings.KEYBOARD, "enabled=true");

            try (MockedStatic<ZoneBuildManager> zones = mockStatic(ZoneBuildManager.class)) {
                zones.when(ZoneBuildManager::getInstance).thenReturn(mock(ZoneBuildManager.class));
                WorldLoopExtension.runInPass(() -> {
                    Geo.bind(engine, null);
                    try {
                        new MoveToHandler(new ReportedPlaces(new SimpleMeterRegistry())).handle(player, move);
                    } finally {
                        Geo.bind(null, null);
                    }
                });
            } finally {
                keyboard.close();
            }

            verify(player, times(takenOver ? 1 : 0)).setSyncedXYZ(away, 0, 0);
        }
    }
}

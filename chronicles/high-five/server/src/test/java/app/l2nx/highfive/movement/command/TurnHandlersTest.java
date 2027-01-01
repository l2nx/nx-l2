/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.movement.KeyboardSettings;
import app.l2nx.highfive.movement.view.TurnEnded;
import app.l2nx.highfive.movement.view.TurnStarted;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.KEYBOARD")
class TurnHandlersTest {
    private static final int PLAYER = 7;
    private static final int SHIP = 8;

    private final Player player = mock(Player.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final ChangedSetting<KeyboardSettings> configured =
            ChangedSetting.of(GameSettings.KEYBOARD, "enabled=true");
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);
    private final MockedStatic<Helm> helm = mockStatic(Helm.class);
    private final MockedStatic<Observers> observers = mockStatic(Observers.class);
    private MockedStatic<Replication> replication;

    @BeforeEach
    void setUp() {
        final GameClient client = mock(GameClient.class);
        when(player.getClient()).thenReturn(client);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.ROTATION)).thenReturn(true);
        when(player.getObjectId()).thenReturn(PLAYER);
        replication = mockStatic(Replication.class);
    }

    @AfterEach
    void tearDown() {
        ships.close();
        replication.close();
        helm.close();
        observers.close();
        configured.close();
    }

    @ParameterizedTest
    @CsvSource({"1, 1", "-1, -1", "900, 1"})
    void start_shouldBeSeen(int side, int seen) {
        new StartTurnHandler().handle(player, new StartTurn(100, side));

        replication.verify(() -> Replication.emit(player, new TurnStarted(PLAYER, 100, seen, 0)));
    }

    @ParameterizedTest
    @CsvSource({"100, 100", "-1, 65535", "65537, 1"})
    void end_shouldLeaveThePlayerLookingThere(int heading, int kept) {
        when(player.getHeading()).thenReturn(kept);

        new EndTurnHandler().handle(player, new EndTurn(heading));

        final InOrder order = inOrder(player);
        order.verify(player).setHeading(kept);
        replication.verify(() -> Replication.emit(player, new TurnEnded(PLAYER, kept, 0)));
    }

    @Test
    void turn_shouldBeThatOfTheShip_whenItsCaptainTurns() {
        final Vehicle ship = mock(Vehicle.class);
        when(ship.getObjectId()).thenReturn(SHIP);
        when(ship.getHeading()).thenReturn(100);
        ships.when(() -> Vehicle.of(player)).thenReturn(ship);
        helm.when(() -> Helm.isHeldBy(player)).thenReturn(true);

        new EndTurnHandler().handle(player, new EndTurn(100));

        verify(ship).setHeading(100);
        verify(player, never()).setHeading(anyInt());
        replication.verify(() -> Replication.emit(ship, new TurnEnded(SHIP, 100, 0)));
    }

    static Stream<Named<Predicate<Player>>> statesThatHold() {
        return Stream.of(
                Named.of("dead", Player::isAlikeDead),
                Named.of("stunned", Player::isStunned),
                Named.of("asleep", Player::isSleeping),
                Named.of("paralysed", Player::isParalyzed),
                Named.of("out of control", Player::isOutOfControl));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("statesThatHold")
    void start_shouldNotBeSeen_whenThePlayerIsHeld(Predicate<Player> state) {
        when(state.test(player)).thenReturn(true);

        new StartTurnHandler().handle(player, new StartTurn(100, 1));

        replication.verifyNoInteractions();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("statesThatHold")
    void end_shouldShowTheHeadingOfTheServer_whenThePlayerIsHeld(Predicate<Player> state) {
        when(state.test(player)).thenReturn(true);
        when(player.getHeading()).thenReturn(500);

        new EndTurnHandler().handle(player, new EndTurn(100));

        verify(player, never()).setHeading(anyInt());
        replication.verify(() -> Replication.emit(player, new TurnEnded(PLAYER, 500, 0)));
    }

    @Test
    void end_shouldTurnThePlayer_whenOnlyItsFeetAreHeld() {
        when(player.isRooted()).thenReturn(true);
        when(player.isMovementDisabled()).thenReturn(true);

        new EndTurnHandler().handle(player, new EndTurn(100));

        verify(player).setHeading(100);
    }

    @Test
    void end_shouldTurnTheView_whenThePlayerWatches() {
        when(player.isParalyzed()).thenReturn(true);
        observers.when(() -> Observers.isObserver(player)).thenReturn(true);

        new EndTurnHandler().handle(player, new EndTurn(100));

        verify(player).setHeading(100);
    }

    @Test
    void turn_shouldBeDropped_whenThereAreTooMany() {
        when(limits.admits(PacketLimit.ROTATION)).thenReturn(false);

        verifyNothingHappens();
    }

    @Test
    void turn_shouldBeDropped_whenTheKeysDoNotMoveAnybody() {
        configured.to("enabled=false");

        verifyNothingHappens();
    }

    private void verifyNothingHappens() {
        new StartTurnHandler().handle(player, new StartTurn(100, 1));
        new EndTurnHandler().handle(player, new EndTurn(100));

        verify(player, never()).setHeading(anyInt());
        replication.verify(() -> Replication.emit(any(Creature.class), any(TurnEnded.class)), never());
        replication.verify(() -> Replication.emit(any(Creature.class), any(TurnStarted.class)), never());
    }
}

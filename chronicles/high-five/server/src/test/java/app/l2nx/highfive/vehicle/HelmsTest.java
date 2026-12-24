/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.siege.CombatFlags;
import java.time.Clock;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HelmsTest {
    private static final int CLAN = 5;
    private static final Location AT_THE_HELM = new Location(0x16e, 0, 0x6b);

    private final Player player = mock(Player.class);
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class, CALLS_REAL_METHODS);
    private Vehicle ship;

    @AfterEach
    void closeStatics() {
        ships.close();
    }

    @BeforeEach
    void onBoardAtTheHelm() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        ship = WorldLoopExtension.callInPass(() -> new Vehicle(VehicleKind.AIRSHIP, new Helm(CLAN)));
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        ships.when(() -> Vehicle.of(any())).thenReturn(ship);
        stand(player, AT_THE_HELM);
    }

    @Test
    void take_shouldGiveTheHelm_toOneAtATime() {
        final Player second = mock(Player.class);
        stand(second, AT_THE_HELM);

        assertThat(take(player)).isTrue();
        assertThat(take(second)).isFalse();

        assertThat(WorldLoopExtension.callInPass(() -> ship.helm().captain() == player))
                .isTrue();
    }

    private static void stand(Player player, Location deck) {
        WorldLoopExtension.runInPass(() -> Vehicle.of(player).setOnDeck(player, deck));
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_BECAUSE_YOU_ARE_TOO_FAR,
                        player -> stand(player, new Location(0, 0, 0))),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_BATTLE,
                        player -> when(player.isInCombat()).thenReturn(true)),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_SITTING_POSITION,
                        player -> WorldLoopExtension.runInPass(() -> Seats.take(player))),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_YOU_ARE_PETRIFIED,
                        player -> when(player.isParalyzed()).thenReturn(true)),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_A_CURSED_WEAPON_IS_EQUIPPED,
                        player -> WorldLoopExtension.runInPass(() -> CursedHolders.take(player, 8_190))),
                refusal(MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_FISHING, _ -> {}),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHEN_YOU_ARE_DEAD,
                        player -> when(player.isAlikeDead()).thenReturn(true)),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_USING_A_SKILL,
                        player -> when(player.isCastingNow()).thenReturn(true)),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_TRANSFORMED,
                        player -> WorldLoopExtension.runInPass(() -> Shapes.set(player, mock(Transform.class)))),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_HOLDING_A_FLAG,
                        player -> WorldLoopExtension.runInPass(() -> CombatFlags.take(player))),
                refusal(MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_DUEL, _ -> {}));
    }

    private static Arguments refusal(MessageKey reason, Consumer<Player> state) {
        return Arguments.of(reason, state);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void take_shouldRefuse_andSayWhy(MessageKey reason, Consumer<Player> state) {
        state.accept(player);
        try (MockedStatic<Angling> angling = mockStatic(Angling.class);
                MockedStatic<Duels> duels = mockStatic(Duels.class)) {
            angling.when(() -> Angling.isFishing(player))
                    .thenReturn(reason == MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_FISHING);
            duels.when(() -> Duels.isInDuel(player))
                    .thenReturn(reason == MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_DUEL);

            assertThat(take(player)).isFalse();
        }

        verify(player).tell(reason);
        verify(player, never()).broadcastUserInfo();
        assertThat(WorldLoopExtension.callInPass(() -> ship.helm().captain() == player))
                .isFalse();
    }

    @Test
    void leave_shouldFreeTheHelm_whenItIsTheCaptainWhoLeaves() {
        final Player second = mock(Player.class);
        assertThat(take(player)).isTrue();

        WorldLoopExtension.runInPass(() -> Helms.leave(second));
        assertThat(WorldLoopExtension.callInPass(() -> ship.helm().captain())).isSameAs(player);

        WorldLoopExtension.runInPass(() -> Helms.leave(player));
        assertThat(WorldLoopExtension.callInPass(() -> ship.helm().captain())).isNull();
    }

    private boolean take(Player hopeful) {
        return WorldLoopExtension.callInPass(() -> {
            Helms.take(ship, hopeful);
            return ship.helm().captain() == hopeful;
        });
    }
}

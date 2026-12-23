/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.stream.Stream;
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
class AirShipHelmTest {
    private static final int CLAN = 5;
    private static final Location AT_THE_HELM = new Location(0x16e, 0, 0x6b);

    private final Player player = mock(Player.class);
    private ControllableAirShip ship;

    @BeforeEach
    void onBoardAtTheHelm() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        ship = WorldLoopExtension.callInPass(() -> new ControllableAirShip(new CreatureTemplate(new StatSet()), CLAN));
        when(player.getAirShip()).thenReturn(ship);
        when(player.getInVehiclePosition()).thenReturn(AT_THE_HELM);
    }

    @Test
    void setCaptain_shouldGiveTheHelm_toOneAtATime() {
        final Player second = mock(Player.class);
        when(second.getAirShip()).thenReturn(ship);
        when(second.getInVehiclePosition()).thenReturn(AT_THE_HELM);

        assertThat(take(player)).isTrue();
        assertThat(take(second)).isFalse();

        assertThat(WorldLoopExtension.callInPass(() -> ship.isCaptain(player))).isTrue();
    }

    @Test
    void setCaptain_shouldRefuse_whoIsNotOnBoard() {
        when(player.getAirShip()).thenReturn(null);

        assertThat(take(player)).isFalse();
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_BECAUSE_YOU_ARE_TOO_FAR,
                        player -> when(player.getInVehiclePosition()).thenReturn(new Location(0, 0, 0))),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_BATTLE,
                        player -> when(player.isInCombat()).thenReturn(true)),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_SITTING_POSITION,
                        player -> when(player.isSitting()).thenReturn(true)),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_YOU_ARE_PETRIFIED,
                        player -> when(player.isParalyzed()).thenReturn(true)),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_A_CURSED_WEAPON_IS_EQUIPPED,
                        player -> when(player.isCursedWeaponEquipped()).thenReturn(true)),
                refusal(MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_FISHING, _ -> {}),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHEN_YOU_ARE_DEAD,
                        player -> when(player.isAlikeDead()).thenReturn(true)),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_USING_A_SKILL,
                        player -> when(player.isCastingNow()).thenReturn(true)),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_TRANSFORMED,
                        player -> when(player.isTransformed()).thenReturn(true)),
                refusal(
                        MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_HOLDING_A_FLAG,
                        player -> when(player.isCombatFlagEquipped()).thenReturn(true)),
                refusal(MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_DUEL, _ -> {}));
    }

    private static Arguments refusal(MessageKey reason, Consumer<Player> state) {
        return Arguments.of(reason, state);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void setCaptain_shouldRefuse_andSayWhy(MessageKey reason, Consumer<Player> state) {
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
        assertThat(WorldLoopExtension.callInPass(() -> ship.isCaptain(player))).isFalse();
    }

    @Test
    void removePassenger_shouldFreeTheHelm_whenTheCaptainLeaves() {
        assertThat(take(player)).isTrue();

        WorldLoopExtension.runInPass(() -> ship.removePassenger(player));

        assertThat(WorldLoopExtension.callInPass(() -> ship.getCaptainId())).isZero();
    }

    private boolean take(Player hopeful) {
        return WorldLoopExtension.callInPass(() -> ship.setCaptain(hopeful));
    }
}

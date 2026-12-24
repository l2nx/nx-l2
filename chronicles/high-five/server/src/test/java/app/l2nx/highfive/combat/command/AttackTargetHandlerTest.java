/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.function.BiConsumer;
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
class AttackTargetHandlerTest {
    private static final int TARGET = 9;

    private final Player player = mock(Player.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final WorldObject target = mock(WorldObject.class);
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);

    @AfterEach
    void closeStatics() {
        ships.close();
    }

    @BeforeEach
    void theTargetIsSelected() {
        final GameClient client = mock(GameClient.class);
        when(player.getClient()).thenReturn(client);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.PLAYER_ACTION)).thenReturn(true);
        when(player.getEffectList()).thenReturn(mock(EffectList.class));
        when(player.getTargetId()).thenReturn(TARGET);
        when(player.getTarget()).thenReturn(target);
        when(target.isTargetable()).thenReturn(true);
        when(target.isVisibleFor(player)).thenReturn(true);
    }

    @Test
    void handle_shouldAttackTheSelectedTarget() {
        attack();

        verify(target).onForcedAttack(player);
        verify(player, never()).tell(ActionCancelled.INSTANCE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void handle_shouldEndTheAction_whenTheTargetCannotBeAttacked(String reason, BiConsumer<Player, WorldObject> given) {
        given.accept(player, target);

        attack();

        verify(target, never()).onForcedAttack(any());
        verify(player).tell(ActionCancelled.INSTANCE);
    }

    static Stream<Arguments> handle_shouldEndTheAction_whenTheTargetCannotBeAttacked() {
        return Stream.of(
                refused("it is gone", (player, _) -> when(player.getTarget()).thenReturn(null)),
                refused(
                        "it is in another instance",
                        (_, target) -> when(target.getInstanceId()).thenReturn(5)),
                refused(
                        "it is invisible",
                        (player, target) -> when(target.isVisibleFor(player)).thenReturn(false)),
                refused(
                        "nobody may select it",
                        (_, target) -> when(target.isTargetable()).thenReturn(false)));
    }

    private static Arguments refused(String reason, BiConsumer<Player, WorldObject> given) {
        return Arguments.of(reason, given);
    }

    @Test
    void handle_shouldOnlySelect_whenAnotherTargetIsSelected() {
        final WorldObject other = mock(WorldObject.class);
        when(player.getTargetId()).thenReturn(0);
        when(other.isTargetable()).thenReturn(true);
        when(other.isVisibleFor(player)).thenReturn(true);

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.findObject(TARGET)).thenReturn(other);
            attack();
        }

        verify(other).onAction(player);
        verify(other, never()).onForcedAttack(any());
    }

    @Test
    void handle_shouldRefuseAReportedPlayer_whenThePenaltyForbidsAttacks() {
        final BuffInfo penalty = mock(BuffInfo.class);
        final AbstractEffect effect = mock(AbstractEffect.class);
        when(player.getEffectList().getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY))
                .thenReturn(penalty);
        when(penalty.getEffects()).thenReturn(List.of(effect));
        when(effect.checkCondition(-1)).thenReturn(false);

        attack();

        verify(player).tell(MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
        verify(target, never()).onForcedAttack(any());
    }

    @Test
    void handle_shouldRefuseAPassengerOfABoat() {
        ships.when(() -> Vehicle.isOnBoat(player)).thenReturn(true);

        attack();

        verify(player).tell(MessageKey.THIS_IS_NOT_ALLOWED_WHILE_RIDING_A_FERRY_OR_BOAT);
        verify(player).tell(ActionCancelled.INSTANCE);
        verify(target, never()).onForcedAttack(any());
    }

    @Test
    void handle_shouldDoNothing_whenThePlayerAsksTooOften() {
        when(limits.admits(PacketLimit.PLAYER_ACTION)).thenReturn(false);

        attack();

        verifyNoInteractions(target);
    }

    private void attack() {
        WorldLoopExtension.runInPass(() -> new AttackTargetHandler().handle(player, new AttackTarget(TARGET)));
    }
}

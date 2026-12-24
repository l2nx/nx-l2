/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClickObjectHandlerTest {
    private static final int OBJECT = 7;
    private static final ClickObject CLICK = new ClickObject(OBJECT, false);
    private static final ClickObject SHIFT_CLICK = new ClickObject(OBJECT, true);

    private final Player player = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final EffectList effects = mock(EffectList.class);
    private final WorldObject object = mock(WorldObject.class);
    private final ClickObjectHandler handler = new ClickObjectHandler();
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);

    @AfterEach
    void closeStatics() {
        ships.close();
    }

    @BeforeEach
    void setUp() {
        final GameClient client = mock(GameClient.class);
        when(player.getClient()).thenReturn(client);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.PLAYER_ACTION)).thenReturn(true);
        when(player.getPort()).thenReturn(port);
        when(player.getEffectList()).thenReturn(effects);
        when(player.getTargetId()).thenReturn(OBJECT);
        when(player.getTarget()).thenReturn(object);
        when(object.isTargetable()).thenReturn(true);
        when(object.isVisibleFor(player)).thenReturn(true);
    }

    @Test
    void context_shouldBeThePlayerInTheWorld() {
        assertThat(handler.context()).isSameAs(GameContexts.WORLD);
    }

    @Test
    void handle_shouldAnswer_whenTheClicksComeTooFast() {
        when(limits.admits(PacketLimit.PLAYER_ACTION)).thenReturn(false);

        WorldLoopExtension.runInPass(() -> handler.handle(player, CLICK));

        verify(object, never()).onAction(player);
        verify(port).emit(ActionCancelled.INSTANCE);
    }

    @Test
    void handle_shouldClickTheObject() {
        WorldLoopExtension.runInPass(() -> handler.handle(player, CLICK));

        final InOrder order = inOrder(player, object);
        order.verify(player).onActionRequest();
        order.verify(object).onAction(player);
        verifyNoInteractions(port);
    }

    @Test
    void handle_shouldOnlySelect_whenShiftIsHeld() {
        WorldLoopExtension.runInPass(() -> handler.handle(player, SHIFT_CLICK));

        verify(object).onAction(player, false);
        verify(object, never()).onActionShift(any());
    }

    @Test
    void handle_shouldShowTheDataOfTheObject_whenAGameMasterHoldsShift() {
        when(player.isGM()).thenReturn(true);

        WorldLoopExtension.runInPass(() -> handler.handle(player, SHIFT_CLICK));

        verify(object).onActionShift(player);
    }

    @Test
    void handle_shouldRefuseAnObserver() {
        WorldLoopExtension.runInPass(() -> Observers.begin(player));

        WorldLoopExtension.runInPass(() -> handler.handle(player, CLICK));

        verifyRefused(MessageKey.OBSERVERS_CANNOT_PARTICIPATE);
    }

    @Test
    void handle_shouldRefuseAReportedPlayer_whenThePenaltyForbidsClicks() {
        final BuffInfo penalty = mock(BuffInfo.class);
        final AbstractEffect effect = mock(AbstractEffect.class);
        when(effects.getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY)).thenReturn(penalty);
        when(penalty.getEffects()).thenReturn(List.of(effect));
        when(effect.checkCondition(-4)).thenReturn(false);

        WorldLoopExtension.runInPass(() -> handler.handle(player, CLICK));

        verifyRefused(MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
    }

    @Test
    void handle_shouldClickTheAirship_whenThePlayerClicksItsHelm() {
        final Vehicle ship = mock(Vehicle.class);
        final Helm helm = mock(Helm.class);
        when(player.getTargetId()).thenReturn(0);
        ships.when(() -> Vehicle.of(player)).thenReturn(ship);
        when(ship.helm()).thenReturn(helm);
        when(helm.handle()).thenReturn(OBJECT);
        when(ship.isTargetable()).thenReturn(true);
        when(ship.isVisibleFor(player)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> handler.handle(player, CLICK));

        verify(ship).onAction(player);
    }

    @Test
    void handle_shouldRefuseAnObjectOnlyAGameMasterMayTarget() {
        when(object.isTargetable()).thenReturn(false);

        WorldLoopExtension.runInPass(() -> handler.handle(player, CLICK));

        verifyCancelled();
    }

    @Test
    void handle_shouldRefuseAnObjectOfAnotherInstance() {
        when(object.getInstanceId()).thenReturn(3);

        WorldLoopExtension.runInPass(() -> handler.handle(player, CLICK));

        verifyCancelled();
    }

    @Test
    void handle_shouldRefuseAnObjectThePlayerDoesNotSee() {
        when(object.isVisibleFor(player)).thenReturn(false);

        WorldLoopExtension.runInPass(() -> handler.handle(player, CLICK));

        verifyCancelled();
    }

    private void verifyRefused(MessageKey reason) {
        verify(port).emit(MessageShown.of(reason));
        verifyCancelled();
    }

    private void verifyCancelled() {
        verify(port).emit(ActionCancelled.INSTANCE);
        verify(object, never()).onAction(any());
        verify(object, never()).onAction(any(), anyBoolean());
        verify(player, never()).onActionRequest();
    }
}

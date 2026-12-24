/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.action.view.TargetCleared;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ClearTargetHandlerTest {
    private static final ClearTarget CAST_FIRST = new ClearTarget(true);
    private static final ClearTarget AT_ONCE = new ClearTarget(false);

    private final Player player = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final ClearTargetHandler handler = new ClearTargetHandler();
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
        when(limits.admits(PacketLimit.TARGET_CANCEL)).thenReturn(true);
        when(player.getPort()).thenReturn(port);
        when(player.getTarget()).thenReturn(mock(WorldObject.class));
    }

    @Test
    void context_shouldBeThePlayerInTheWorld() {
        assertThat(handler.context()).isSameAs(GameContexts.WORLD);
    }

    @Test
    void handle_shouldGiveUpTheCastAndKeepTheTarget() {
        when(player.isCastingNow()).thenReturn(true);
        when(player.canAbortCast()).thenReturn(true);

        handler.handle(player, CAST_FIRST);

        verify(player).abortCast();
        verify(player, never()).setTarget(any());
    }

    @Test
    void handle_shouldClearTheTarget_whenNothingIsCast() {
        handler.handle(player, CAST_FIRST);

        verify(player).setTarget(null);
    }

    @Test
    void handle_shouldClearTheTargetDuringACast_whenTheClientDropsItAtOnce() {
        when(player.isCastingNow()).thenReturn(true);
        when(player.canAbortCast()).thenReturn(true);

        handler.handle(player, AT_ONCE);

        verify(player).setTarget(null);
        verify(player, never()).abortCast();
    }

    @Test
    void handle_shouldKeepALockedTarget() {
        when(player.isLockedTarget()).thenReturn(true);

        handler.handle(player, AT_ONCE);

        verify(port).emit(MessageShown.of(MessageKey.TARGET_LOCKED));
        verify(player, never()).setTarget(any());
    }

    @Test
    void handle_shouldDoNothing_whenThePlayerCancelsTooOften() {
        when(limits.admits(PacketLimit.TARGET_CANCEL)).thenReturn(false);

        handler.handle(player, AT_ONCE);

        verify(player, never()).setTarget(any());
        verifyNoInteractions(port);
    }

    @Test
    void handle_shouldReleaseTheHelm_whenThePlayerOfAnAirshipHasNoTarget() {
        when(player.getTarget()).thenReturn(null);
        ships.when(() -> Vehicle.isOnAirship(player)).thenReturn(true);

        try (MockedStatic<Replication> replication = mockStatic(Replication.class)) {
            handler.handle(player, AT_ONCE);

            replication.verify(() -> Replication.emit(eq(player), any(TargetCleared.class)));
        }
    }
}

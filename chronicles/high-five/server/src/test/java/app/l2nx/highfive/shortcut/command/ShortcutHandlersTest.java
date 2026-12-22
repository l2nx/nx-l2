/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.entity.actor.holders.player.Shortcut;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.view.ShortcutShown;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ShortcutHandlersTest {
    private static final PlaceShortcut SKILL = PlaceShortcut.builder()
            .position(27)
            .type(ShortcutType.SKILL)
            .id(3)
            .level(102)
            .ofSummon(true)
            .build();

    private final Player player = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final PlaceShortcutHandler place = new PlaceShortcutHandler();
    private final RemoveShortcutHandler remove = new RemoveShortcutHandler();

    @BeforeEach
    void setUp() {
        when(player.getPort()).thenReturn(port);
    }

    @Test
    void context_shouldBeThePlayerInTheWorld() {
        assertThat(place.context()).isSameAs(GameContexts.WORLD);
        assertThat(remove.context()).isSameAs(GameContexts.WORLD);
    }

    @Test
    void handle_shouldKeepTheShortcutAndThenShowIt() {
        WorldLoopExtension.runInPass(() -> place.handle(player, SKILL));

        final InOrder order = inOrder(player, port);
        order.verify(player).registerShortcut(any(Shortcut.class));
        order.verify(port)
                .emit(new ShortcutShown(ShownShortcut.builder()
                        .position(27)
                        .type(ShortcutType.SKILL)
                        .id(3)
                        .level(102)
                        .ofSummon(true)
                        .build()));
    }

    @Test
    void handle_shouldRemoveTheShortcutByItsSlotAndPage() {
        remove.handle(player, new RemoveShortcut(27));

        verify(player).deleteShortcut(3, 2);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, -12, 132, Integer.MIN_VALUE, Integer.MAX_VALUE})
    void handle_shouldChangeNothing_outsideThePages(int position) {
        place.handle(player, SKILL.toBuilder().position(position).build());
        remove.handle(player, new RemoveShortcut(position));

        verify(player, never()).registerShortcut(any());
        verify(player, never()).deleteShortcut(anyInt(), anyInt());
        verifyNoInteractions(port);
    }
}

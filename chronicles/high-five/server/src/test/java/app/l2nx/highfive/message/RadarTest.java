/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.message.view.RadarChanged.Change;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RadarTest {
    private final Player player = mock(Player.class);
    private final List<Object> shown = new ArrayList<>();

    @BeforeEach
    void setUp() {
        final ClientPort port = mock(ClientPort.class);
        when(player.getPort()).thenReturn(port);
        doAnswer(call -> shown.add(call.getArgument(0))).when(port).emit(any());
    }

    @Test
    void mark_shouldReplaceTheFlagsWithAnArrow() {
        WorldLoopExtension.runInPass(() -> Radar.mark(player, 1, 2, 3));

        assertThat(shown).containsExactly(changed(Change.FLAGS_REMOVED, 1), changed(Change.ARROW_SHOWN, 1));
    }

    private boolean isMapAllowed() {
        return WorldLoopExtension.callInPass(() -> Radar.isMapAllowed(player));
    }

    @Test
    void allowMap_shouldLetThePlayerOpenIt() {
        assertThat(isMapAllowed()).isFalse();

        WorldLoopExtension.runInPass(() -> Radar.allowMap(player));

        assertThat(isMapAllowed()).isTrue();
    }

    @Test
    void flag_shouldShowAFlagOnly() {
        WorldLoopExtension.runInPass(() -> Radar.flag(player, 1, 2, 3));

        assertThat(shown).containsExactly(changed(Change.FLAG_SHOWN, 1));
    }

    @Test
    void unmark_shouldRemoveTheArrow_alsoOfAPlaceNeverMarked() {
        WorldLoopExtension.runInPass(() -> Radar.unmark(player, 1, 2, 3));

        assertThat(shown).containsExactly(changed(Change.ARROW_REMOVED, 1));
    }

    @Test
    void clear_shouldTakeEveryMarkedPlaceOnce() {
        WorldLoopExtension.runInPass(() -> {
            Radar.mark(player, 1, 2, 3);
            Radar.mark(player, 1, 2, 3);
            Radar.mark(player, 5, 2, 3);
            Radar.mark(player, 9, 2, 3);
            Radar.unmark(player, 5, 2, 3);
            shown.clear();
            Radar.clear(player);
            Radar.clear(player);
        });

        assertThat(shown).containsExactly(changed(Change.FLAGS_REMOVED, 1), changed(Change.FLAGS_REMOVED, 9));
    }

    private static RadarChanged changed(Change change, int x) {
        return RadarChanged.builder().change(change).x(x).y(2).z(3).build();
    }
}

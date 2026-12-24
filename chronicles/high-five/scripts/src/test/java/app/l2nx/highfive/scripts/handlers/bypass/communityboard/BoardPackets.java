/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.communityboard.view.BoardShown;
import app.l2nx.highfive.entity.actor.Player;
import java.util.List;
import org.mockito.ArgumentCaptor;

/** The board pages a mocked player was shown. */
final class BoardPackets {
    private BoardPackets() {}

    /** The last one. */
    static String page(Player player) {
        final ArgumentCaptor<ViewEvent> told = ArgumentCaptor.forClass(ViewEvent.class);
        verify(player, atLeastOnce()).tell(told.capture());
        final List<BoardShown> pages = told.getAllValues().stream()
                .filter(BoardShown.class::isInstance)
                .map(BoardShown.class::cast)
                .toList();
        assertThat(pages).as("board pages shown").isNotEmpty();
        return pages.getLast().html();
    }
}

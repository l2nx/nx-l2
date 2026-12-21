/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowBoard;
import java.lang.reflect.Field;
import java.util.List;
import org.mockito.ArgumentCaptor;

/** The packets a mocked player was sent, and the board page among them as the client shows it. */
final class BoardPackets {
    // A page that fits one part travels as part 101, followed by empty parts 102 and 103.
    private static final String FIRST_PART = "101\u0008";

    private BoardPackets() {}

    static List<ServerPacket> sent(Player player) {
        final ArgumentCaptor<ServerPacket> sent = ArgumentCaptor.forClass(ServerPacket.class);
        verify(player, atLeastOnce()).sendPacket(sent.capture());
        return sent.getAllValues();
    }

    /** The last board page sent to the player. */
    static String page(Player player) {
        final List<String> pages = sent(player).stream()
                .filter(ShowBoard.class::isInstance)
                .map(packet -> (String) read(packet, "content"))
                .filter(content -> content.startsWith(FIRST_PART))
                .toList();
        assertThat(pages).as("board pages sent").isNotEmpty();
        return pages.getLast().substring(FIRST_PART.length());
    }

    static Object read(Object target, String fieldName) {
        try {
            final Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}

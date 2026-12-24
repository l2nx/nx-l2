/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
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
class SiegeNewsReaderTest {
    private static final int CLAN = 7;
    private static final MessageShown FINISHED = MessageShown.of(MessageKey.THE_FORTRESS_BATTLE_OF_S1_HAS_FINISHED);

    private final SiegeNewsReader reader = new SiegeNewsReader();

    @BeforeEach
    void publish() {
        WorldLoopExtension.runInPass(() -> reader.on(SiegeNews.builder()
                .clanIds(List.of(CLAN))
                .messages(List.of(FINISHED))
                .build()));
    }

    @Test
    void entered_shouldTellAMemberOnce() {
        final Player member = player(1, CLAN);

        WorldLoopExtension.runInPass(() -> {
            reader.entered(member);
            reader.entered(member);
        });

        verify(member, times(1)).tell(FINISHED);
    }

    @Test
    void entered_shouldTellNobodyElse() {
        final Player stranger = player(2, 0);

        WorldLoopExtension.runInPass(() -> reader.entered(stranger));

        verify(stranger, never()).tell(any(MessageShown.class));
    }

    private static Player player(int id, int clan) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(id);
        when(player.getClanId()).thenReturn(clan);
        return player;
    }
}

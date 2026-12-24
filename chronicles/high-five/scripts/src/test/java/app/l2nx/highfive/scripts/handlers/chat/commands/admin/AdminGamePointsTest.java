/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminGamePointsTest {
    private final Player master = mock(Player.class);
    private final Player customer = mock(Player.class);

    @BeforeEach
    void aimAtACustomerWithTenPoints() {
        when(master.getTarget()).thenReturn(customer);
        when(customer.isPlayer()).thenReturn(true);
        when(customer.asPlayer()).thenReturn(customer);
        when(customer.getGamePoints()).thenReturn(10L);
    }

    private void add(long points) {
        WorldLoopExtension.runInPass(() -> new AdminGamePoints().onCommand("admin_add_game_points " + points, master));
    }

    @Test
    void add_shouldAddUpToTheMostThereCanBe() {
        add(Long.MAX_VALUE - 10);

        verify(customer).setGamePoints(Long.MAX_VALUE);
    }

    @Test
    void add_shouldRefuseInWordsAndChangeNothing_whenTheSumIsTooLarge() {
        add(Long.MAX_VALUE - 9);

        verify(customer, never()).setGamePoints(anyLong());
        verify(master).sendMessage(contains("nothing is added"));
    }
}

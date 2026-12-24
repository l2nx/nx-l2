/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00620_FourGoblets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The ghosts take a player to the tomb who has done the quest and has no state of it any more. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00620_FourGobletsTest {
    private static final int GHOST_CHAMBERLAIN = 31920;
    private static final int USED_GRAVE_PASS = 7261;
    private static final int ANTIQUE_BROOCH = 7262;

    private final HeldItems items = new HeldItems();
    private final Q00620_FourGoblets quest = mock(Q00620_FourGoblets.class, CALLS_REAL_METHODS);
    private final Player player = items.player(80, 80, 1_000);
    private final Npc ghost = mock(Npc.class);
    private final EtcItem pass = items.template(USED_GRAVE_PASS, "is_questitem", true);
    private final EtcItem brooch = items.template(ANTIQUE_BROOCH, "is_questitem", true);

    @BeforeEach
    void meetTheGhost() {
        when(ghost.getId()).thenReturn(GHOST_CHAMBERLAIN);
    }

    @AfterEach
    void close() {
        items.close();
    }

    @Test
    void teleport_shouldTakeWhoeverHasTheBrooch_andLeaveItToThem() {
        give(brooch);

        final String page = ask("TELEPORT_TO_4S");

        assertThat(page).isNull();
        verify(player).teleToLocation(new Location(178298, -84574, -7216));
        assertThat(count(ANTIQUE_BROOCH)).isOne();
    }

    @Test
    void teleport_shouldTakeOnePass_whenThereIsNoBrooch() {
        give(pass);

        final String page = ask("TELEPORT_TO_IT");

        assertThat(page).isNull();
        verify(player).teleToLocation(new Location(186942, -75602, -2834));
        assertThat(count(USED_GRAVE_PASS)).isZero();
    }

    @Test
    void teleport_shouldSayWhatIsMissing_whenThePlayerHasNeither() {
        final String page = ask("TELEPORT_TO_4S");

        assertThat(page).isEqualTo("31920-00.html");
        verify(player, never()).teleToLocation(any(ILocational.class));
    }

    private String ask(String event) {
        return WorldLoopExtension.callInPass(() -> quest.onEvent(event, ghost, player));
    }

    private void give(EtcItem item) {
        WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), item, 1));
    }

    private long count(int itemId) {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.request;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;

/** Players in the world who know nothing but their requests. */
public final class RequestingPlayers implements AutoCloseable {
    private static final int FIRST_HANDLE = 268_200_001;

    private final List<Player> players = new ArrayList<>();

    public Player enter(String name) {
        final Player player = mock(Player.class);
        final BlockList blocked = new BlockList(player);
        when(player.getObjectId()).thenReturn(FIRST_HANDLE + players.size());
        when(player.getName()).thenReturn(name);
        when(player.getBlockList()).thenReturn(blocked);
        when(player.isProcessingRequest()).thenAnswer(_ -> PlayerRequests.isOpen(player));
        players.add(player);
        WorldLoopExtension.runInPass(() -> World.addObject(player));
        return player;
    }

    @Override
    public void close() {
        WorldLoopExtension.runInPass(() -> players.forEach(World::removeObject));
    }
}

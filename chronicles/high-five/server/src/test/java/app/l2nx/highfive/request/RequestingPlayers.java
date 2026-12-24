/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.request;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.List;

/** Players in the world who know nothing but their requests. */
public final class RequestingPlayers implements AutoCloseable {
    private static final int FIRST_HANDLE = 268_200_001;

    private final List<Player> players = new ArrayList<>();

    public Player enter(String name) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(FIRST_HANDLE + players.size());
        when(player.getName()).thenReturn(name);
        when(player.changedState(any())).thenReturn(new ChangedState());
        asksWithoutALimit(player);
        players.add(player);
        WorldLoopExtension.runInPass(() -> World.addObject(player));
        return player;
    }

    public static void asksWithoutALimit(Player player) {
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(mock(FloodProtectors.class, _ -> true));
        when(player.getClient()).thenReturn(client);
    }

    public static void isOverTheLimit(Player player, PacketLimit limit) {
        final FloodProtectors limits = mock(FloodProtectors.class, _ -> true);
        when(limits.admits(limit)).thenReturn(false);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);
    }

    @Override
    public void close() {
        WorldLoopExtension.runInPass(() -> players.forEach(World::removeObject));
    }
}

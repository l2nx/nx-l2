/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.replication.ChangedState;
import org.springframework.test.util.ReflectionTestUtils;

public final class WorldTestObjects {
    private WorldTestObjects() {}

    public static Player player(int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.isPlayer()).thenReturn(true);
        when(player.isPlayable()).thenReturn(true);
        when(player.isOnline()).thenReturn(true);
        when(player.controller()).thenReturn(player);
        when(player.changedState(any())).thenReturn(new ChangedState());
        StandIns.withVitals(player);
        place(player);
        final ClientPort port = new PacketPort(player);
        when(player.getPort()).thenReturn(port);
        return player;
    }

    /** Brings a broadcast packet to {@link Player#sendPacket}, where the tests look for it. */
    private record PacketPort(Player player) implements ClientPort {
        @Override
        public void emit(ViewEvent event) {}

        @Override
        public void emitAndClose(ViewEvent event) {}

        @Override
        public void legacy(LegacyPacket packet) {
            player.sendPacket((ServerPacket) packet);
        }

        @Override
        public void legacyAndClose(LegacyPacket packet) {}
    }

    /** For a mock: a view, and the place that is asked for its instance. */
    public static void place(Player player) {
        final ClientView view = new ClientView(player);
        when(player.clientView()).thenReturn(view);
        ReflectionTestUtils.setField(player, "location", new Location(0, 0, 0));
    }

    /** For a mock that calls its real methods: its fields are empty. */
    public static void giveView(Player viewer) {
        ReflectionTestUtils.setField(viewer, "clientView", new ClientView(viewer));
    }

    public static void show(Player viewer, WorldObject object) {
        viewer.clientView().show(object);
    }

    public static void forget(Player viewer, WorldObject object) {
        viewer.clientView().forget(object);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestJoinSiegeTest {
    private static final int MESSENGER = 268_439_041;
    private static final int GIRAN = 3;
    private static final int GODDARD = 7;
    private static final int DEVASTATED_CASTLE = 34;

    private final Player player = WorldTestObjects.player(268_439_040);

    /** The messenger stands at Giran; a clan without the right to register is refused only after the NPC was asked. */
    @ParameterizedTest(name = "{0} opened, residence {1} named: {2}")
    @CsvSource({
        "SIEGE_REGISTRATION, " + GIRAN + ", true",
        "SIEGE_REGISTRATION, " + GODDARD + ", false",
        "HALL_SIEGE_REGISTRATION, " + DEVASTATED_CASTLE + ", true",
        "HALL_SIEGE_REGISTRATION, " + GIRAN + ", false"
    })
    void run_shouldGoOn_onlyForTheResidenceOfTheNpc(NpcService opened, int residenceId, boolean goesOn) {
        final Castle giran = mock(Castle.class);
        when(giran.getResidenceId()).thenReturn(GIRAN);
        final SiegableHall hall = mock(SiegableHall.class);
        when(hall.getId()).thenReturn(DEVASTATED_CASTLE);
        final Npc messenger = mock(Npc.class);
        when(messenger.getObjectId()).thenReturn(MESSENGER);
        when(messenger.canInteract(player)).thenReturn(true);
        when(messenger.getCastle()).thenReturn(giran);
        when(messenger.getConquerableHall()).thenReturn(hall);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleById(anyInt()))
                .thenAnswer(call -> call.<Integer>getArgument(0) < DEVASTATED_CASTLE ? giran : null);
        final ByteBuf frame =
                Unpooled.buffer().writeIntLE(residenceId).writeIntLE(1).writeIntLE(1);
        final RequestJoinSiege packet = new RequestJoinSiege();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<CastleManager> residences = mockStatic(CastleManager.class);
                    MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS)) {
                residences.when(CastleManager::getInstance).thenReturn(castles);
                world.when(() -> World.findObject(MESSENGER)).thenReturn(messenger);
                NpcServices.open(player, opened, messenger);
                packet.run();
            }
        });

        verify(player, times(goesOn ? 1 : 0)).hasAccess(any());
    }
}

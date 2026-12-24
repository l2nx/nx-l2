/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Calendar;
import java.util.List;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("FeatureConfig")
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestSetCastleSiegeTimeTest {
    private static final int CLAN = 268_439_080;
    private static final int OTHER_CLAN = 268_439_081;
    private static final int GIRAN = 3;

    @ParameterizedTest(name = "castle of clan {0}: {1}")
    @CsvSource({CLAN + ", true", OTHER_CLAN + ", false", "0, false"})
    void run_shouldGoOn_onlyForTheLeaderOfTheClanThatOwnsTheCastle(int ownerId, boolean goesOn) {
        final Castle castle = mock(Castle.class);
        when(castle.getOwnerId()).thenReturn(ownerId);
        when(castle.isTimeRegistrationOver()).thenReturn(true);

        send(castle, 1_000);

        verify(castle, times(goesOn ? 1 : 0)).isTimeRegistrationOver();
    }

    /** The window offers 16:00 and 20:00. */
    @ParameterizedTest(name = "{0}:00 of the siege day")
    @CsvSource({"16, 1", "20, 1", "4, 0", "17, 0"})
    void run_shouldTakeOnlyAnHourTheWindowOffers(int hour, int taken) {
        final List<Integer> offered = FeatureConfig.SIEGE_HOUR_LIST;
        FeatureConfig.SIEGE_HOUR_LIST = List.of(16, 20);
        try {
            final long chosen =
                    WorldLoopExtension.callInPass(() -> siegeDay(hour).getTimeInMillis());
            final Castle castle = mock(Castle.class);
            when(castle.getOwnerId()).thenReturn(CLAN);
            when(castle.getSiegeDate()).thenReturn(WorldLoopExtension.callInPass(() -> siegeDay(18)));
            when(castle.getSiege()).thenReturn(mock(Siege.class));

            send(castle, chosen);

            verify(castle, times(taken)).setSiegeDate(chosen);
        } finally {
            FeatureConfig.SIEGE_HOUR_LIST = offered;
        }
    }

    private static Calendar siegeDay(int hour) {
        final Calendar day = ClockBridge.calendar();
        day.set(2026, Calendar.DECEMBER, 27, hour, 0, 0);
        day.set(Calendar.MILLISECOND, 0);
        return day;
    }

    private static void send(Castle castle, long chosen) {
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleById(GIRAN)).thenReturn(castle);
        final Player leader = mock(Player.class);
        when(leader.getClanId()).thenReturn(CLAN);
        when(leader.isClanLeader()).thenReturn(true);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(leader);
        final ByteBuf frame = Unpooled.buffer().writeIntLE(GIRAN).writeIntLE((int) (chosen / 1_000));
        final RequestSetCastleSiegeTime packet = new RequestSetCastleSiegeTime();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }

        try (MockedStatic<CastleManager> residences = mockStatic(CastleManager.class);
                MockedStatic<NpcServices> services = mockStatic(NpcServices.class);
                MockedStatic<World> _ = mockStatic(World.class)) {
            residences.when(CastleManager::getInstance).thenReturn(castles);
            services.when(() -> NpcServices.admits(eq(leader), any(), any())).thenReturn(true);
            WorldLoopExtension.runInPass(packet::run);
        }
    }
}

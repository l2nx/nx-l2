/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna.command;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.henna.HennaMerchant;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HennaServiceTest {
    @ParameterizedTest(name = "opened by an NPC: {0}")
    @ValueSource(booleans = {true, false})
    void handle_shouldDrawAndErase_onlyWhenAnNpcOpenedTheService(boolean opened) {
        final Player player = WorldTestObjects.player(1);
        final GameClient client = mock(GameClient.class);
        final FloodProtectors flood = mock(FloodProtectors.class);
        when(flood.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(flood);
        when(player.getClient()).thenReturn(client);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<NpcServices> services = mockStatic(NpcServices.class);
                    MockedStatic<HennaMerchant> merchant = mockStatic(HennaMerchant.class)) {
                services.when(() -> NpcServices.admits(player, NpcService.HENNA_DRAW))
                        .thenReturn(opened);
                services.when(() -> NpcServices.admits(player, NpcService.HENNA_ERASE))
                        .thenReturn(opened);
                new DrawHennaHandler().handle(player, new DrawHenna(7));
                new EraseHennaHandler().handle(player, new EraseHenna(7));
                merchant.verify(() -> HennaMerchant.draw(player, 7), times(opened ? 1 : 0));
                merchant.verify(() -> HennaMerchant.erase(player, 7), times(opened ? 1 : 0));
            }
        });
    }
}

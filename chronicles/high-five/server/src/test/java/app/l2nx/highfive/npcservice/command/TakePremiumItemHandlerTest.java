/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npcservice.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.holders.PremiumItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.logging.RecordedLogs;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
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
@ResourceLock("PlayerConfig")
class TakePremiumItemHandlerTest {
    private static final int ENTRY = 3;

    private final long maxAdena = PlayerConfig.MAX_ADENA;
    private final HeldItems items = new HeldItems();
    private final EtcItem adena = items.adena();

    @AfterEach
    void close() {
        PlayerConfig.MAX_ADENA = maxAdena;
        items.close();
    }

    @ParameterizedTest(name = "holds {0} of 1000, asks for 100")
    @CsvSource({"900, 1000", "901, 901"})
    void handle_shouldKeepTheEntry_whenTheAdenaDoesNotFit(long held, long after) {
        PlayerConfig.MAX_ADENA = 1_000;
        final boolean fits = after != held;
        final Player player = items.player(80, 80, 1_000);
        when(player.hasPremiumItems()).thenReturn(true);
        when(player.isInventoryUnder90(false)).thenReturn(true);
        when(player.getPremiumItem(ENTRY)).thenReturn(new PremiumItem(Inventory.ADENA_ID, 100, "Event"));
        WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), adena, held));

        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);
        try (MockedStatic<NpcServices> services = mockStatic(NpcServices.class)) {
            services.when(() -> NpcServices.admits(any(), any())).thenReturn(true);
            WorldLoopExtension.runInPass(() ->
                    new TakePremiumItemHandler().handle(player, new TakePremiumItem(ENTRY, player.getObjectId(), 100)));
        }

        final long actual = WorldLoopExtension.<Long>callInPass(player.getInventory()::getAdena);
        assertThat(actual).isEqualTo(after);
        verify(player, times(fits ? 1 : 0)).deletePremiumItem(ENTRY);
        verify(player, fits ? never() : times(1)).tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
    }

    /** The client keeps the window open after the last item, so a second click is no trick. */
    @Test
    void handle_shouldOnlySaySo_whenNothingIsLeft() {
        final Player player = items.player(80, 80, 1_000);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);

        try (MockedStatic<NpcServices> services = mockStatic(NpcServices.class);
                RecordedLogs logs = RecordedLogs.of(RefusalLog.class)) {
            services.when(() -> NpcServices.admits(any(), any())).thenReturn(true);
            WorldLoopExtension.runInPass(() ->
                    new TakePremiumItemHandler().handle(player, new TakePremiumItem(ENTRY, player.getObjectId(), 1)));

            assertThat(logs.events()).isEmpty();
        }
        verify(player).tell(MessageKey.THERE_ARE_NO_MORE_DIMENSIONAL_ITEMS_TO_BE_FOUND);
    }

    @Test
    void handle_shouldGiveNothing_whenNoNpcOpenedTheService() {
        final Player player = items.player(80, 80, 1_000);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);
        when(player.hasPremiumItems()).thenReturn(true);

        try (MockedStatic<NpcServices> services = mockStatic(NpcServices.class)) {
            services.when(() -> NpcServices.admits(any(), any())).thenReturn(false);
            WorldLoopExtension.runInPass(() ->
                    new TakePremiumItemHandler().handle(player, new TakePremiumItem(ENTRY, player.getObjectId(), 100)));
        }

        verify(player, never()).getPremiumItem(ENTRY);
        verify(player, never()).deletePremiumItem(ENTRY);
    }

    @Test
    void handle_shouldGiveNothing_whenNoHonestClientAsksSo() {
        final Player player = items.player(80, 80, 1_000);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);
        when(player.hasPremiumItems()).thenReturn(true);
        final int owner = player.getObjectId() + 1;

        try (MockedStatic<NpcServices> services = mockStatic(NpcServices.class);
                RecordedLogs logs = RecordedLogs.of(RefusalLog.class)) {
            services.when(() -> NpcServices.admits(any(), any())).thenReturn(true);
            WorldLoopExtension.runInPass(
                    () -> new TakePremiumItemHandler().handle(player, new TakePremiumItem(ENTRY, owner, 100)));

            assertThat(logs.events()).hasSize(1);
        }

        verify(player, never()).getPremiumItem(ENTRY);
        verify(player, never()).deletePremiumItem(ENTRY);
    }
}

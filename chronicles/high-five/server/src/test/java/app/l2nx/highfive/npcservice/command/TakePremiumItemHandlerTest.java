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

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.holders.PremiumItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.PremiumItems;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterPremiumItem;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.logging.RecordedLogs;
import java.util.List;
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
@ResourceLock("GameSettings.ITEM")
class TakePremiumItemHandlerTest {
    private static final int ENTRY = 3;

    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000");
    private final HeldItems items = new HeldItems();
    private final EtcItem adena = items.adena();

    @AfterEach
    void close() {
        maxAdena.close();
        items.close();
    }

    private static void keepAnEntry(Player player) {
        final CharacterPremiumItem entry = CharacterPremiumItem.builder()
                .id(new CharacterPremiumItem.Key(EntityIds.next(), ENTRY))
                .itemTemplateId(Inventory.ADENA_ID)
                .count(100)
                .senderName("Event")
                .build();
        WorldLoopExtension.runInPass(() -> PremiumItems.load(player, List.of(entry)));
    }

    private static boolean isKept(Player player) {
        return WorldLoopExtension.callInPass(() -> {
            final PremiumItem entry = PremiumItems.find(player, ENTRY);
            return (entry != null) && (entry.getCount() == 100);
        });
    }

    @ParameterizedTest(name = "holds {0} of 1000, asks for 100")
    @CsvSource({"900, 1000", "901, 901"})
    void handle_shouldKeepTheEntry_whenTheAdenaDoesNotFit(long held, long after) {
        final boolean fits = after != held;
        final Player player = items.player(80, 80, 1_000);
        keepAnEntry(player);
        when(player.isInventoryUnder90(false)).thenReturn(true);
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
        assertThat(isKept(player)).isEqualTo(!fits);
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
        keepAnEntry(player);

        try (MockedStatic<NpcServices> services = mockStatic(NpcServices.class)) {
            services.when(() -> NpcServices.admits(any(), any())).thenReturn(false);
            WorldLoopExtension.runInPass(() ->
                    new TakePremiumItemHandler().handle(player, new TakePremiumItem(ENTRY, player.getObjectId(), 100)));
        }

        assertThat(isKept(player)).isTrue();
    }

    @Test
    void handle_shouldGiveNothing_whenNoHonestClientAsksSo() {
        final Player player = items.player(80, 80, 1_000);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);
        keepAnEntry(player);
        final int owner = player.getObjectId() + 1;

        try (MockedStatic<NpcServices> services = mockStatic(NpcServices.class);
                RecordedLogs logs = RecordedLogs.of(RefusalLog.class)) {
            services.when(() -> NpcServices.admits(any(), any())).thenReturn(true);
            WorldLoopExtension.runInPass(
                    () -> new TakePremiumItemHandler().handle(player, new TakePremiumItem(ENTRY, owner, 100)));

            assertThat(logs.events()).hasSize(1);
        }

        assertThat(isKept(player)).isTrue();
    }
}

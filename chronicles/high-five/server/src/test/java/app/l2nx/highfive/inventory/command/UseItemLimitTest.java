/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.FloodProtectorConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.time.Duration;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** With the limits of a real client and the settings of the datapack. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class UseItemLimitTest {
    private static final int FOOD = 20_000_091;

    private final HeldItems items = new HeldItems();
    private final EtcItem food = items.template(FOOD, "is_stackable", true);
    private final Player player = items.player(80, 80, 1_000);

    @BeforeEach
    void connect() {
        FloodProtectorConfig.load();
        final GameClient client = mock(GameClient.class);
        final FloodProtectors limits = new FloodProtectors(client);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);
        when(player.getEffectList()).thenReturn(mock(EffectList.class));
    }

    @AfterEach
    void close() {
        items.close();
    }

    @Test
    void otherLimits_shouldBeUntouched_rightAfterAllWornPiecesWereChanged() {
        final Item stack = hold();
        useAll(stack, 17);

        assertThat(left(stack)).isEqualTo(983);
        verify(player, never()).tell(ActionCancelled.INSTANCE);
        final FloodProtectors limits = player.getClient().getFloodProtectors();
        WorldLoopExtension.runInPass(() -> {
            assertThat(limits.admits(PacketLimit.PLAYER_ACTION)).as("a hit").isTrue();
            assertThat(IntStream.range(0, 20)).as("gestures").allMatch(_ -> limits.admits(PacketLimit.GESTURE));
        });
    }

    @Test
    void item_shouldBeKeptAndTheClientAnswered_whenTheLimitIsReached() {
        final Item stack = hold();

        useAll(stack, 50);
        assertThat(left(stack)).as("twenty at once").isEqualTo(980);
        verify(player, times(30)).tell(ActionCancelled.INSTANCE);

        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        useAll(stack, 50);
        assertThat(left(stack)).as("ten a second later").isEqualTo(970);
    }

    private Item hold() {
        return WorldLoopExtension.callInPass(() -> items.hold(player.getInventory(), food, 1_000));
    }

    private void useAll(Item stack, int packets) {
        final ItemHandler handlers = mock(ItemHandler.class);
        when(handlers.getHandler(any(EtcItem.class)))
                .thenReturn((_, item, _) -> ItemTransfers.take(ItemProcessType.NONE, player, item, 1, null));
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<ItemHandler> bound = mockStatic(ItemHandler.class)) {
                bound.when(ItemHandler::getInstance).thenReturn(handlers);
                for (int i = 0; i < packets; i++) {
                    new UseItemHandler().handle(player, new UseItem(stack.getObjectId(), false));
                }
            }
        });
    }

    private static long left(Item stack) {
        return WorldLoopExtension.<Long>callInPass(stack::getCount);
    }
}

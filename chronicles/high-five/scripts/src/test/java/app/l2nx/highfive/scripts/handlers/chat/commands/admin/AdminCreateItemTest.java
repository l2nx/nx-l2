/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class AdminCreateItemTest {
    private static final int RING = 20_000_301;
    private static final int MAX_ADENA = 1_000;

    private final HeldItems held = new HeldItems();
    private final EtcItem adena = held.adena();
    private final Player master = player("Gm");
    private final Player target = player("Ann");
    private final ChangedSetting<ItemSettings> settings =
            ChangedSetting.of(GameSettings.ITEM, "max-adena=" + MAX_ADENA);
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);

    AdminCreateItemTest() {
        held.template(RING);
    }

    @BeforeEach
    void theMasterTargetsAnn() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        when(master.getTarget()).thenReturn(target);
    }

    @AfterEach
    void close() {
        pages.close();
        settings.close();
        held.close();
    }

    private Player player(String name) {
        final Player player = held.player(10, 10, 1000);
        when(player.getName()).thenReturn(name);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        return player;
    }

    @Nested
    class OnCommand {
        @ParameterizedTest(name = "{0} into a bag with room for {1}")
        @CsvSource({
            "admin_create_item 57 1000,   400",
            "admin_create_item 57 1000 5, 400",
            "admin_create_item 57 1000,   0",
        })
        void onCommand_shouldTellTheMasterWhatArrived_whenTheBagTakesLess(String command, int room) {
            run(command, master, room);

            verify(master).sendSysMessage("You have spawned " + room + " Item 57(57) in Gm inventory.");
        }

        @Test
        void onCommand_shouldTellBothWhatArrived_whenTheBagOfTheTargetTakesLess() {
            run("admin_give_item_target 57 1000", target, 400);

            verify(master).sendSysMessage("You have spawned 400 Item 57(57) in Ann inventory.");
            verify(target).sendMessage("Admin spawned 400 Item 57 in your inventory.");
        }

        @ParameterizedTest
        @ValueSource(strings = {"admin_create_item 57 400", "admin_create_item 57 400 5"})
        void onCommand_shouldTellWhatArrived_whenAMailInFlightHoldsTheStack(String command) {
            WorldLoopExtension.runInPass(() -> {
                final IntList stack =
                        IntList.of(held.hold(master.getInventory(), adena, 100).getObjectId());
                WorldPartition.pendingItems().reserve(stack);
                try {
                    new AdminCreateItem().onCommand(command, master);
                } finally {
                    WorldPartition.pendingItems().release(stack);
                }
            });

            verify(master).sendSysMessage("You have spawned 400 Item 57(57) in Gm inventory.");
        }

        @ParameterizedTest
        @ValueSource(strings = {"admin_create_item 20000301 3", "admin_create_item 20000301 3 5"})
        void onCommand_shouldCountEachPiece_whenTheItemDoesNotStack(String command) {
            WorldLoopExtension.runInPass(() -> new AdminCreateItem().onCommand(command, master));

            verify(master).sendSysMessage("You have spawned 3 Item 20000301(20000301) in Gm inventory.");
        }

        private void run(String command, Player receiver, int room) {
            WorldLoopExtension.runInPass(() -> {
                held.hold(receiver.getInventory(), adena, MAX_ADENA - room);
                new AdminCreateItem().onCommand(command, master);
            });
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.enchant.EnchantSettings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import java.util.stream.Stream;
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
@ResourceLock("GameSettings.ENCHANT")
class AdminCreateItemTest {
    private static final int RING = 20_000_301;
    private static final int SWORD = 20_000_302;
    private static final int MAX_ADENA = 1_000;

    private final HeldItems held = new HeldItems();
    private final EtcItem adena = held.adena();
    private final Player master = player("Gm");
    private final Player target = player("Ann");
    private final ChangedSetting<ItemSettings> settings =
            ChangedSetting.of(GameSettings.ITEM, "max-adena=" + MAX_ADENA);
    // Off, or the highest enchant level would be read from the scrolls' data file.
    private final ChangedSetting<EnchantSettings> enchanting =
            ChangedSetting.of(GameSettings.ENCHANT, "over-enchanted-taken-away=false");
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
        enchanting.close();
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

        @Test
        void onCommand_shouldEnchantEachNewPiece_whenTheItemDoesNotStack() {
            final Weapon sword = held.weapon(SWORD, "enchant_enabled", true);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                final Item before = held.hold(master.getInventory(), sword, 1);
                before.setEnchantLevel(3);
                new AdminCreateItem().onCommand("admin_create_item " + SWORD + " 3 5", master);
                return master.getInventory().getItems().stream()
                        .map(Item::getEnchantLevel)
                        .toList();
            });

            assertThat(actual).containsExactlyInAnyOrder(3, 5, 5, 5);
        }

        @Test
        void onCommand_shouldTellOnceThatNothingIsEnchanted_whenNoPieceCanBe() {
            WorldLoopExtension.runInPass(
                    () -> new AdminCreateItem().onCommand("admin_create_item " + RING + " 3 5", master));

            verify(master).sendMessage("This item is not enchantable, no enchant applied.");
        }

        @Test
        void onCommand_shouldCountAPlayerAsServed_whenTheGiftFillsTheBagToTheLimit() {
            giveToAll(400);

            verify(target).sendMessage("Admin spawned 400 Item 57 in your inventory.");
            verify(master).sendMessage("1 players rewarded with Item 57");
        }

        @ParameterizedTest(name = "room for {0}")
        @ValueSource(ints = {399, 0})
        void onCommand_shouldNotCountAPlayerAsServed_whenTheBagTakesLessThanTheGift(int room) {
            giveToAll(room);

            verify(target, never()).sendMessage(anyString());
            verify(master).sendMessage("0 players rewarded with Item 57");
        }

        @ParameterizedTest(name = "[{0}]")
        @CsvSource({
            "admin_create_item,               //create_item <itemId> [amount]",
            "'admin_create_item ',            //create_item <itemId> [amount]",
            "admin_create_coin,               //create_coin <name> [amount]",
            "'admin_create_coin ',            //create_coin <name> [amount]",
            "admin_create_coin adena 1 000,   //create_coin <name> [amount]",
            "admin_give_item_target,          //give_item_target <itemId> [amount]",
            "'admin_give_item_target ',       //give_item_target <itemId> [amount]",
            "admin_give_item_target 57 1 000, //give_item_target <itemId> [amount]",
            "admin_give_item_to_all,          //give_item_to_all <itemId> [amount]",
            "'admin_give_item_to_all ',       //give_item_to_all <itemId> [amount]",
            "admin_give_item_to_all 57 1 000, //give_item_to_all <itemId> [amount]",
            "admin_give_item_to_all sword,    //give_item_to_all <itemId> [amount]",
            "admin_give_item_to_all 57 many,  //give_item_to_all <itemId> [amount]",
        })
        void onCommand_shouldTellTheUsageAndGiveNothing_whenTheArgumentsAreNoneItKnows(String command, String usage) {
            amongPlayers(() -> WorldLoopExtension.runInPass(() -> new AdminCreateItem().onCommand(command, master)));

            verify(master).sendSysMessage("Usage: " + usage);
            final List<Item> given = WorldLoopExtension.callInPass(() -> Stream.of(master, target)
                    .flatMap(player -> player.getInventory().getItems().stream())
                    .toList());
            assertThat(given).isEmpty();
        }

        @Test
        void onCommand_shouldTellThatTheItemDoesNotExistAndGiveNothing_whenTheCoinWithACountIsUnknown() {
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                new AdminCreateItem().onCommand("admin_create_coin doubloon 10", master);
                return List.copyOf(master.getInventory().getItems());
            });

            verify(master).sendSysMessage("This item doesn't exist.");
            assertThat(actual).isEmpty();
        }

        @ParameterizedTest(name = "[{0}]")
        @ValueSource(
                strings = {
                    "admin_delete_item",
                    "admin_delete_item ",
                    "admin_delete_item sword",
                    "admin_delete_item %d all",
                    "admin_delete_item %d 1 000",
                })
        void onCommand_shouldTellTheUsageOfDeleteItem_whenTheArgumentsAreMissingOrNoNumbers(String command) {
            assertThat(leftOfTen(command)).isEqualTo(10);

            verify(master).sendSysMessage("Usage: //delete_item <objectId> [count]");
        }

        @ParameterizedTest(name = "[{0}]")
        @ValueSource(strings = {"admin_use_item", "admin_use_item ", "admin_use_item sword", "admin_use_item %d 1"})
        void onCommand_shouldTellTheUsageOfUseItem_whenTheArgumentIsMissingOrNoNumber(String command) {
            assertThat(leftOfTen(command)).isEqualTo(10);

            verify(master).sendSysMessage("Usage: //use_item <objectId>");
        }

        private long leftOfTen(String command) {
            return WorldLoopExtension.callInPass(() -> {
                final Item stack = held.hold(master.getInventory(), adena, 10);
                new AdminCreateItem().onCommand(command.formatted(stack.getObjectId()), master);
                return master.getInventory().getAdena();
            });
        }

        private void giveToAll(int room) {
            amongPlayers(() -> run("admin_give_item_to_all 57 400", target, room));
        }

        private void amongPlayers(Runnable action) {
            when(target.isOnline()).thenReturn(true);
            when(target.getClient()).thenReturn(mock(GameClient.class));
            try (MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS)) {
                world.when(World::getPlayers).thenReturn(List.of(master, target));
                action.run();
            }
        }

        private void run(String command, Player receiver, int room) {
            WorldLoopExtension.runInPass(() -> {
                held.hold(receiver.getInventory(), adena, MAX_ADENA - room);
                new AdminCreateItem().onCommand(command, master);
            });
        }
    }
}

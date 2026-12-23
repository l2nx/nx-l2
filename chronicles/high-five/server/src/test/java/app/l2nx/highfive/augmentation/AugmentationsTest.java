/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation;

import static app.l2nx.protocol.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.AugmentationData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestConfirmCancelItem;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestConfirmGemStone;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestConfirmRefinerItem;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestConfirmTargetItem;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestRefine;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestRefineCancel;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPutCommissionResultForVariationMake;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPutIntensiveResultForVariationMake;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPutItemResultForVariationCancel;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPutItemResultForVariationMake;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExVariationCancelResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExVariationResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.network.codec.PacketWriter;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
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

/** What may be augmented, for what price, and what the player is told. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class AugmentationsTest {
    private static final int SWORD = 57_201;
    private static final int HERO_SWORD = 6_611;
    private static final int COMMON_SWORD = 11_605;
    private static final int STONE = 8_762;
    private static final int STONE_OF_JEWELS = 12_763;
    private static final int GEMSTONE_C = 2_131;
    private static final int GEMSTONE_D = 2_130;
    private static final int OPTION_1 = 17_508;
    private static final int OPTION_2 = 25_002;

    private final GameClient client = mock(GameClient.class);
    private final List<String> told = new ArrayList<>();
    private final int[] blacklist = PlayerConfig.AUGMENTATION_BLACKLIST;
    private HeldItems items;
    private MockedStatic<OptionData> options;
    private MockedStatic<AugmentationData> rolls;
    private MockedStatic<NpcServices> services;
    private Player player;

    @BeforeEach
    void setUp() {
        PlayerConfig.AUGMENTATION_BLACKLIST = new int[0];
        items = new HeldItems();
        options = mockStatic(OptionData.class);
        options.when(OptionData::getInstance).thenReturn(mock(OptionData.class));
        final AugmentationData data = mock(AugmentationData.class);
        when(data.generateRandomAugmentation(anyInt(), anyInt(), any(), anyInt(), any()))
                .thenAnswer(_ -> new Augmentation((OPTION_2 << 16) + OPTION_1));
        rolls = mockStatic(AugmentationData.class);
        rolls.when(AugmentationData::getInstance).thenReturn(data);
        services = mockStatic(NpcServices.class);
        services.when(() -> NpcServices.admits(any(), any())).thenReturn(true);
        final FloodProtectors flood = mock(FloodProtectors.class);
        when(flood.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(flood);
        player = WorldLoopExtension.callInPass(() -> items.player(80, 100, 1_000_000));
        when(client.getPlayer()).thenReturn(player);
        when(player.getLevel()).thenReturn(85);
        doAnswer(call -> told.add(call.getArgument(0).toString())).when(player).tell(any(MessageKey.class));
        doAnswer(call -> told.add(hex(call.getArgument(0)))).when(player).sendPacket(any());
        hold(items.adena(), 1_000_000);
    }

    @AfterEach
    void release() {
        services.close();
        rolls.close();
        options.close();
        items.close();
        PlayerConfig.AUGMENTATION_BLACKLIST = blacklist;
    }

    private Item hold(ItemTemplate template, long count) {
        return WorldLoopExtension.callInPass(() -> items.hold(player.getInventory(), template, count));
    }

    private Item stack(int itemId, long count) {
        return hold(items.template(itemId, "is_stackable", true), count);
    }

    private Item weapon(String grade, Object... more) {
        final List<Object> stats =
                new ArrayList<>(List.of("crystal_type", grade, "crystal_count", 1, "weapon_type", "SWORD"));
        stats.addAll(List.of(more));
        return hold(items.weapon(SWORD, stats.toArray()), 1);
    }

    private Item armor(String bodyPart) {
        final Map<String, Object> stats =
                new HashMap<>(Map.of("item_id", SWORD, "name", "Jewel", "bodypart", bodyPart, "crystal_type", "S"));
        return hold(items.known(new Armor(new StatSet(stats))), 1);
    }

    private void augmented(Item item) {
        WorldLoopExtension.runInPass(() -> item.setAugmentation(new Augmentation((OPTION_2 << 16) + OPTION_1)));
    }

    private void placeItem(Item item) {
        run(new RequestConfirmTargetItem(), frame -> frame.writeIntLE(handle(item)));
    }

    private void placeStone(Item item, Item stone) {
        run(
                new RequestConfirmRefinerItem(),
                frame -> frame.writeIntLE(handle(item)).writeIntLE(handle(stone)));
    }

    private void placeGems(Item item, Item stone, Item gems, long count) {
        run(
                new RequestConfirmGemStone(),
                frame -> frame.writeIntLE(handle(item))
                        .writeIntLE(handle(stone))
                        .writeIntLE(handle(gems))
                        .writeLongLE(count));
    }

    private void augment(Item item, Item stone, Item gems, long count) {
        run(
                new RequestRefine(),
                frame -> frame.writeIntLE(handle(item))
                        .writeIntLE(handle(stone))
                        .writeIntLE(handle(gems))
                        .writeLongLE(count));
    }

    private void placeForRemoval(Item item) {
        run(new RequestConfirmCancelItem(), frame -> frame.writeIntLE(handle(item)));
    }

    private void remove(Item item) {
        run(new RequestRefineCancel(), frame -> frame.writeIntLE(handle(item)));
    }

    private void run(ClientPacket packet, Consumer<ByteBuf> body) {
        final ByteBuf frame = Unpooled.buffer();
        body.accept(frame);
        packet.decode(client, frame);
        frame.release();
        WorldLoopExtension.runInPass(packet::run);
    }

    private static int handle(Item item) {
        return WorldLoopExtension.callInPass(item::getObjectId);
    }

    private long held(int itemId) {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    private static boolean isAugmented(Item item) {
        return WorldLoopExtension.callInPass(item::isAugmented);
    }

    private static String hex(ServerPacket packet) {
        return written(out -> {
            final PacketWriter buffer = new PacketWriter(out);
            switch (packet) {
                case ExPutItemResultForVariationMake placed -> placed.writeImpl(null, buffer);
                case ExPutIntensiveResultForVariationMake placed -> placed.writeImpl(null, buffer);
                case ExPutCommissionResultForVariationMake placed -> placed.writeImpl(null, buffer);
                case ExVariationResult result -> result.writeImpl(null, buffer);
                case ExPutItemResultForVariationCancel placed -> placed.writeImpl(null, buffer);
                case ExVariationCancelResult result -> result.writeImpl(null, buffer);
                default -> throw new IllegalArgumentException(packet.toString());
            }
        });
    }

    private static String ints(int... numbers) {
        final StringBuilder hex = new StringBuilder();
        for (int number : numbers) {
            hex.append(String.format("%08x", Integer.reverseBytes(number)));
        }
        return hex.toString();
    }

    private static String result(int option1, int option2, int ok) {
        return "fe5600" + ints(option1, option2, ok);
    }

    private static String removed(int ok) {
        return "fe5800" + ints(ok);
    }

    @Nested
    class PlaceItem {
        @ParameterizedTest(name = "a sword of grade {0}")
        @ValueSource(strings = {"C", "B", "A", "S", "S80", "S84"})
        void placeItem_shouldTakeAWeapon(String grade) {
            final Item sword = weapon(grade);

            placeItem(sword);

            assertThat(told).containsExactly("fe5300" + ints(handle(sword), SWORD, 1));
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({"rfinger;lfinger, true", "rear;lear, true", "neck, true", "chest, false"})
        void placeItem_shouldTakeJewels_andNoOtherArmor(String bodyPart, boolean taken) {
            final Item armor = armor(bodyPart);

            placeItem(armor);

            assertThat(told)
                    .containsExactly(
                            taken
                                    ? "fe5300" + ints(handle(armor), SWORD, 1)
                                    : MessageKey.THIS_IS_NOT_A_SUITABLE_ITEM.toString());
        }

        @Test
        void placeItem_shouldRefuseWhatCannotBeAugmented() {
            placeItem(weapon("D"));
            placeItem(hold(items.weapon(HERO_SWORD, "crystal_type", "S", "weapon_type", "SWORD"), 1));
            placeItem(hold(items.weapon(COMMON_SWORD, "crystal_type", "S", "weapon_type", "SWORD"), 1));
            placeItem(weapon("S", "weapon_type", "FISHINGROD"));
            placeItem(stack(STONE, 1));

            assertThat(told).hasSize(5).containsOnly(MessageKey.THIS_IS_NOT_A_SUITABLE_ITEM.toString());
        }

        @Test
        void placeItem_shouldSayThatItIsAugmented() {
            final Item sword = weapon("S");
            augmented(sword);

            placeItem(sword);

            assertThat(told)
                    .containsExactly(MessageKey.ONCE_AN_ITEM_IS_AUGMENTED_IT_CANNOT_BE_AUGMENTED_AGAIN.toString());
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "store, YOU_CANNOT_AUGMENT_ITEMS_WHILE_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP_IS_IN_OPERATION",
            "exchange, YOU_CANNOT_AUGMENT_ITEMS_WHILE_ENGAGED_IN_TRADE_ACTIVITIES",
            "dead, YOU_CANNOT_AUGMENT_ITEMS_WHILE_DEAD",
            "paralyzed, YOU_CANNOT_AUGMENT_ITEMS_WHILE_PARALYZED",
            "fishing, YOU_CANNOT_AUGMENT_ITEMS_WHILE_FISHING",
            "sitting, YOU_CANNOT_AUGMENT_ITEMS_WHILE_SITTING_DOWN"
        })
        void placeItem_shouldSayWhatThePlayerHasToEndFirst(String state, MessageKey message) {
            final Item sword = weapon("S");
            when(player.isDead()).thenReturn(state.equals("dead"));
            when(player.isParalyzed()).thenReturn(state.equals("paralyzed"));
            when(player.isSitting()).thenReturn(state.equals("sitting"));
            try (MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
                    MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
                    MockedStatic<Angling> angling = mockStatic(Angling.class)) {
                stores.when(() -> PrivateStores.isOpen(player)).thenReturn(state.equals("store"));
                exchanges.when(() -> Exchanges.isOpen(player)).thenReturn(state.equals("exchange"));
                angling.when(() -> Angling.isFishing(player)).thenReturn(state.equals("fishing"));

                placeItem(sword);
            }

            assertThat(told).startsWith(message.toString());
        }
    }

    @Nested
    class PlaceMaterials {
        @ParameterizedTest(name = "grade {0}: {2} of {1}")
        @CsvSource({"C, 2130, 20", "B, 2130, 30", "A, 2131, 20", "S, 2131, 25", "S80, 2132, 36", "S84, 2132, 36"})
        void placeStone_shouldNameTheGemstonesOfTheGrade(String grade, int gem, int count) {
            final Item sword = weapon(grade);
            final Item stone = stack(STONE, 3);

            placeStone(sword, stone);

            assertThat(told).containsExactly("fe5400" + ints(handle(stone), STONE, gem, count, 0, 1));
        }

        @ParameterizedTest(name = "grade {0}: {2} of {1}")
        @CsvSource({"C, 2130, 200", "B, 2130, 300", "A, 2131, 200", "S, 2131, 250", "S80, 2132, 360", "S84, 2132, 480"})
        void placeStone_shouldTakeMoreForAJewel(String grade, int gem, int count) {
            final Map<String, Object> stats =
                    new HashMap<>(Map.of("item_id", SWORD, "name", "Jewel", "bodypart", "neck", "crystal_type", grade));
            final Item jewel = hold(items.known(new Armor(new StatSet(stats))), 1);
            final Item stone = stack(STONE_OF_JEWELS, 3);

            placeStone(jewel, stone);

            assertThat(told).containsExactly("fe5400" + ints(handle(stone), STONE_OF_JEWELS, gem, count, 0, 1));
        }

        @Test
        void placeStone_shouldRefuseOneForOtherItems_orForAHigherLevel() {
            final Item sword = weapon("S");

            placeStone(sword, stack(STONE_OF_JEWELS, 1));
            placeStone(sword, stack(GEMSTONE_C, 1));
            when(player.getLevel()).thenReturn(75);
            placeStone(sword, stack(STONE, 1));

            assertThat(told).hasSize(3).containsOnly(MessageKey.THIS_IS_NOT_A_SUITABLE_ITEM.toString());
        }

        @Test
        void placeGems_shouldTakeTheRightNumberOfTheRightOnes() {
            final Item sword = weapon("S");
            final Item stone = stack(STONE, 1);
            final Item gems = stack(GEMSTONE_C, 25);

            placeGems(sword, stone, gems, 25);
            placeGems(sword, stone, gems, 24);
            placeGems(sword, stone, stack(GEMSTONE_D, 25), 25);

            assertThat(told)
                    .containsExactly(
                            "fe5500" + ints(handle(gems), GEMSTONE_C, 25, 0, 0, 0, 1),
                            MessageKey.GEMSTONE_QUANTITY_IS_INCORRECT.toString(),
                            MessageKey.THIS_IS_NOT_A_SUITABLE_ITEM.toString());
        }
    }

    @Nested
    class Augment {
        @Test
        void augment_shouldPutTheOptionsOnTheItem_forAStoneAndGemstones() {
            final Item sword = weapon("S");

            augment(sword, stack(STONE, 3), stack(GEMSTONE_C, 30), 25);

            assertThat(isAugmented(sword)).isTrue();
            assertThat(held(STONE)).isEqualTo(2);
            assertThat(held(GEMSTONE_C)).isEqualTo(5);
            assertThat(told).containsExactly(result(OPTION_1, OPTION_2, 1));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"augmented", "few gems", "other gems", "count", "grade"})
        void augment_shouldTakeNothing_whenSomethingDoesNotFit(String what) {
            final Item sword = weapon(what.equals("grade") ? "D" : "S");
            if (what.equals("augmented")) {
                augmented(sword);
            }
            final Item stone = stack(STONE, 3);
            final int gem = what.equals("other gems") ? GEMSTONE_D : GEMSTONE_C;
            final long gems = what.equals("few gems") ? 24 : 30;

            augment(sword, stone, stack(gem, gems), what.equals("count") ? 24 : 25);

            assertThat(isAugmented(sword)).isEqualTo(what.equals("augmented"));
            assertThat(held(STONE)).isEqualTo(3);
            assertThat(held(gem)).isEqualTo(gems);
            assertThat(told)
                    .containsExactly(
                            result(0, 0, 0), MessageKey.AUGMENTATION_FAILED_DUE_TO_INAPPROPRIATE_CONDITIONS.toString());
        }

        @Test
        void augment_shouldNeedTheSmith() {
            services.when(() -> NpcServices.admits(any(), any())).thenReturn(false);
            final Item sword = weapon("S");

            augment(sword, stack(STONE, 3), stack(GEMSTONE_C, 30), 25);

            assertThat(isAugmented(sword)).isFalse();
            assertThat(held(STONE)).isEqualTo(3);
            assertThat(told).containsExactly(result(0, 0, 0));
        }
    }

    @Nested
    class Remove {
        @ParameterizedTest(name = "grade {0} with {1} crystals: {2}")
        @CsvSource({
            "C, 1719, 95000",
            "C, 1720, 150000",
            "C, 2452, 210000",
            "B, 1745, 240000",
            "B, 1746, 270000",
            "A, 2159, 330000",
            "A, 2160, 390000",
            "A, 2824, 420000",
            "S, 1, 480000",
            "S80, 1, 920000",
            "S84, 1, 920000"
        })
        void remove_shouldCostByTheGradeAndTheCrystals(String grade, int crystals, int price) {
            final Item sword = weapon(grade, "crystal_count", crystals);
            augmented(sword);

            placeForRemoval(sword);
            remove(sword);

            assertThat(isAugmented(sword)).isFalse();
            assertThat(held(Inventory.ADENA_ID)).isEqualTo(1_000_000 - price);
            assertThat(told)
                    .containsExactly(
                            "fe5700" + ints(handle(sword), SWORD, OPTION_1, OPTION_2, price, 0, 1), removed(1));
        }

        @Test
        void remove_shouldLeaveTheOptions_withoutTheAdena() {
            WorldLoopExtension.runInPass(() ->
                    player.getInventory().getItemByItemId(Inventory.ADENA_ID).setCount(479_999));
            final Item sword = weapon("S");
            augmented(sword);

            remove(sword);

            assertThat(isAugmented(sword)).isTrue();
            assertThat(held(Inventory.ADENA_ID)).isEqualTo(479_999);
            assertThat(told).containsExactly(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA.toString(), removed(0));
        }

        @Test
        void remove_shouldSayThatNothingIsThere() {
            final Item sword = weapon("S");
            final String message = MessageKey.AUGMENTATION_REMOVAL_CAN_ONLY_BE_DONE_ON_AN_AUGMENTED_ITEM.toString();

            placeForRemoval(sword);
            remove(sword);

            assertThat(told).containsExactly(message, message, removed(0));
        }
    }
}

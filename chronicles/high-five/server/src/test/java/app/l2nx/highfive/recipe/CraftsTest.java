/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.RecipeHolder;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.recipe.model.CraftOrder;
import app.l2nx.highfive.recipe.model.RecipeBook;
import app.l2nx.highfive.recipe.model.Workshop;
import app.l2nx.highfive.trade.PrivateStores;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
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
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class CraftsTest {
    private static final int RECIPE_ID = 7;
    private static final int SWORD_ID = 20_000_070;
    private static final int PRODUCT_ID = 20_000_071;
    private static final long PRICE = 100;
    private static final int MASTER = 7;

    private static final int RARE_ID = 20_000_072;

    private HeldItems items;
    private EtcItem sword;
    private EtcItem adena;
    private Player crafter;
    private Player customer;
    private PlayerInventory crafterInventory;
    private PlayerInventory customerInventory;
    private final RecipeList recipeList = mock(RecipeList.class);
    private MockedStatic<RecipeData> recipeData;
    private final boolean masterwork = PlayerConfig.CRAFT_MASTERWORK;
    private boolean craftingEnabled;
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");

    @BeforeEach
    void setUp() {
        items = new HeldItems();
        sword = items.template(SWORD_ID);
        items.template(PRODUCT_ID);
        items.template(RARE_ID);
        adena = items.adena();
        crafter = items.player(10, 10, 1000);
        customer = items.player(10, 10, 1000);
        crafterInventory = crafter.getInventory();
        customerInventory = customer.getInventory();
        WorldLoopExtension.runInPass(() -> {
            RecipeBook.KEY.attach(crafter, new RecipeBook(List.of(RECIPE_ID), Map.of()));
            Workshop.KEY.attach(crafter, new Workshop(null, List.of()));
        });
        when(crafter.getSkillLevel(anyInt())).thenReturn(5);
        when(customer.getAdena()).thenAnswer(_ -> customerInventory.getAdena());

        when(recipeList.getId()).thenReturn(RECIPE_ID);
        when(recipeList.getLevel()).thenReturn(1);
        when(recipeList.getSuccessRate()).thenReturn(100);
        when(recipeList.getItemId()).thenReturn(PRODUCT_ID);
        when(recipeList.getCount()).thenReturn(1);
        when(recipeList.isDwarvenRecipe()).thenReturn(true);

        final RecipeData recipes = mock(RecipeData.class);
        when(recipes.getRecipeList(RECIPE_ID)).thenReturn(recipeList);
        recipeData = mockStatic(RecipeData.class);
        recipeData.when(RecipeData::getInstance).thenReturn(recipes);

        craftingEnabled = PlayerConfig.IS_CRAFTING_ENABLED;
        PlayerConfig.IS_CRAFTING_ENABLED = true;
        // As the server ships.
        PlayerConfig.CRAFT_MASTERWORK = true;
    }

    @AfterEach
    void tearDown() {
        recipeData.close();
        items.close();
        PlayerConfig.IS_CRAFTING_ENABLED = craftingEnabled;
        PlayerConfig.CRAFT_MASTERWORK = masterwork;
        maxAdena.close();
    }

    @Nested
    class CraftItem {
        @Test
        void craft_shouldTakeNothingAndCreateNothing_whenOnlyAWornItemCompletesTheMaterials() {
            needs(2);
            final Item[] held = new Item[2];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                held[0] = worn(held(crafterInventory, sword, 1));
                held[1] = held(crafterInventory, sword, 1);
                Crafts.craft(crafter, RECIPE_ID);
                return crafterInventory.getItems();
            });

            assertThat(actual).containsExactly(held);
        }

        @Test
        void craft_shouldTakeTheUnequippedMaterialsAndCreate_whenTheyCoverTheRecipe() {
            needs(2);
            final Item[] worn = new Item[1];
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                worn[0] = worn(held(crafterInventory, sword, 1));
                held(crafterInventory, sword, 1);
                held(crafterInventory, sword, 1);
                Crafts.craft(crafter, RECIPE_ID);
                return crafterInventory.getItems().stream().map(Item::getId).toList();
            });

            assertThat(actual).containsExactly(SWORD_ID, PRODUCT_ID);
            assertThat(WorldLoopExtension.callInPass(() -> crafterInventory.getAllItemsByItemId(SWORD_ID)))
                    .containsExactly(worn[0]);
        }
    }

    /** Each of the datapack: a recipe the server cannot turn into a deal would fail at its first craft. */
    @Test
    void craft_shouldUseUpTheMaterialsOfEveryRecipe() {
        recipeData.when(RecipeData::getInstance).thenCallRealMethod();
        final RecipeData recipes = RecipeData.getInstance();
        final List<RecipeList> all = Arrays.stream(recipes.getAllItemIds())
                .mapToObj(recipes::getRecipeByItemId)
                .toList();

        assertThat(all).hasSizeGreaterThan(900);
        for (RecipeList recipe : all) {
            WorldLoopExtension.runInPass(() -> craft(recipe));
        }
    }

    private void craft(RecipeList recipe) {
        final Player maker = items.player(100, 100, 1000);
        RecipeBook.KEY.attach(maker, new RecipeBook(List.of(recipe.getId()), Map.of()));
        when(maker.getSkillLevel(anyInt())).thenReturn(10);
        when(maker.getCurrentMp()).thenReturn(1_000_000.0);
        when(maker.getCurrentHp()).thenReturn(1_000_000.0);
        items.template(recipe.getItemId(), "is_stackable", true);
        if (recipe.hasRareProduct()) {
            items.template(recipe.getRareItemId(), "is_stackable", true);
        }
        for (RecipeHolder material : recipe.getRecipes()) {
            final EtcItem template = items.template(material.itemId(), "is_stackable", true);
            items.hold(maker.getInventory(), template, material.quantity());
        }

        Crafts.craft(maker, recipe.getId());

        for (RecipeHolder material : recipe.getRecipes()) {
            assertThat(maker.getInventory().getInventoryItemCount(material.itemId(), -1))
                    .as("material %s of recipe %s", material.itemId(), recipe.getId())
                    .isZero();
        }
        HeldItems.forgetTheItems();
    }

    /** Whether there is room is asked before the lots are drawn, else a full inventory would let a player try again. */
    @Nested
    class NoRoom {
        @Test
        void craft_shouldTakeNothing_whenOnlyTheRareProductHasNoRoom() {
            needs(1);
            when(recipeList.getRareItemId()).thenReturn(RARE_ID);
            when(recipeList.getRareCount()).thenReturn(1);
            when(recipeList.hasRareProduct()).thenReturn(true);
            items.template(RARE_ID, "weight", 1001);
            assertThat(make()).containsExactly(SWORD_ID);
        }

        @Test
        void craft_shouldTakeNothing_whenTheProductHasNoRoomAndTheCraftWouldFail() {
            needs(1);
            when(recipeList.getSuccessRate()).thenReturn(0);
            items.template(PRODUCT_ID, "weight", 1001);

            assertThat(make()).containsExactly(SWORD_ID);
            verify(crafter).tell(MessageKey.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT);
        }

        private List<Integer> make() {
            return WorldLoopExtension.callInPass(() -> {
                held(crafterInventory, sword, 1);
                Crafts.craft(crafter, RECIPE_ID);
                return crafterInventory.getItems().stream().map(Item::getId).toList();
            });
        }
    }

    @Nested
    class CraftFor {
        @Test
        void craftFor_shouldMoveThePriceAndTheProduct() {
            needs(1);
            offer(PRICE);
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                held(customerInventory, sword, 1);
                held(customerInventory, adena, 3 * PRICE);
                Crafts.craftFor(customer, crafter, new WorkshopOffer(RECIPE_ID, PRICE));
                return new long[] {
                    customerInventory.getAdena(),
                    crafterInventory.getAdena(),
                    customerInventory.getInventoryItemCount(SWORD_ID, -1),
                    customerInventory.getInventoryItemCount(PRODUCT_ID, -1)
                };
            });

            assertThat(actual).containsExactly(2 * PRICE, PRICE, 0, 1);
        }

        @Test
        void craftFor_shouldCreateNothing_whenTheStoreDoesNotListTheRecipe() {
            needs(1);
            final Item[] material = new Item[1];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                material[0] = held(customerInventory, sword, 1);
                Crafts.craftFor(customer, crafter, new WorkshopOffer(RECIPE_ID, PRICE));
                return customerInventory.getItems();
            });

            assertThat(actual).containsExactly(material);
        }

        @Test
        void craftFor_shouldCreateNothing_whenThePriceWasRaisedAfterTheCustomerSawIt() {
            needs(1);
            offer(10 * PRICE);
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                held(customerInventory, sword, 1);
                held(customerInventory, adena, 20 * PRICE);
                Crafts.craftFor(customer, crafter, new WorkshopOffer(RECIPE_ID, PRICE));
                return new long[] {customerInventory.getAdena(), customerInventory.getInventoryItemCount(SWORD_ID, -1)};
            });

            assertThat(actual).containsExactly(20 * PRICE, 1);
        }

        @Test
        void craftFor_shouldTakeNothing_whenTheCrafterCannotHoldThePrice() {
            needs(1);
            offer(PRICE);
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                held(customerInventory, sword, 1);
                held(customerInventory, adena, 2 * PRICE);
                held(crafterInventory, adena, GameSettings.ITEM.get().maxAdena() - PRICE + 1);
                Crafts.craftFor(customer, crafter, new WorkshopOffer(RECIPE_ID, PRICE));
                return new long[] {customerInventory.getAdena(), customerInventory.getInventoryItemCount(SWORD_ID, -1)};
            });

            assertThat(actual).containsExactly(2 * PRICE, 1);
            verify(customer, never()).tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        }
    }

    /** The draw decides about the product only: everybody has paid by then. */
    @Nested
    class Failed {
        @BeforeEach
        void failEveryTime() {
            needs(1);
            when(recipeList.getSuccessRate()).thenReturn(0);
            when(recipeList.getMpCost()).thenReturn(30);
            when(crafter.getCurrentMp()).thenReturn(30.0);
        }

        @Test
        void craft_shouldUseUpTheMaterialAndTheMp_andCreateNothing() {
            final boolean tried = WorldLoopExtension.callInPass(() -> {
                held(crafterInventory, sword, 1);
                return Crafts.craft(crafter, RECIPE_ID);
            });

            assertThat(tried).isTrue();
            assertThat(itemsOf(crafterInventory)).isEmpty();
            verify(crafter).reduceCurrentMp(30);
            verify(crafter).tell(MessageKey.YOU_FAILED_AT_MIXING_THE_ITEM);
        }

        @Test
        void craftFor_shouldPayTheMaster_whoHasTriedAllTheSame() {
            when(crafter.getName()).thenReturn("Master");
            offer(PRICE);
            final boolean tried = orders(2 * PRICE);

            assertThat(tried).isTrue();
            assertThat(itemsOf(customerInventory)).containsExactly(Inventory.ADENA_ID);
            assertThat(adenaOf(customerInventory)).isEqualTo(PRICE);
            assertThat(adenaOf(crafterInventory)).isEqualTo(PRICE);
            verify(crafter).reduceCurrentMp(30);
            verify(customer)
                    .tell(MessageShown.builder(MessageKey.C1_HAS_FAILED_TO_CREATE_S2_AT_THE_PRICE_OF_S3_ADENA)
                            .text("Master")
                            .item(PRODUCT_ID)
                            .number(PRICE)
                            .build());
        }
    }

    /** Drawn apart from the success: with 100 of 100 it comes every time. */
    @Nested
    class Rare {
        private final double chance = PlayerConfig.CRAFT_MASTERWORK_CHANCE_RATE;

        @BeforeEach
        void drawItEveryTime() {
            needs(1);
            PlayerConfig.CRAFT_MASTERWORK_CHANCE_RATE = 1;
            when(recipeList.hasRareProduct()).thenReturn(true);
            when(recipeList.getRarity()).thenReturn(100);
            when(recipeList.getRareCount()).thenReturn(1);
        }

        @AfterEach
        void restore() {
            PlayerConfig.CRAFT_MASTERWORK_CHANCE_RATE = chance;
        }

        @ParameterizedTest(name = "masterwork is on: {0}")
        @CsvSource({"true," + RARE_ID, "false," + PRODUCT_ID})
        void craft_shouldCreateTheRareProduct_unlessMasterworkIsOff(boolean on, int created) {
            PlayerConfig.CRAFT_MASTERWORK = on;
            when(recipeList.getRareItemId()).thenReturn(RARE_ID);

            assertThat(make()).containsExactly(created);
        }

        /** Not a better item but more of the same, as for arrows: masterwork has no say in it. */
        @Test
        void craft_shouldCreateTheLargerNumber_evenWhenMasterworkIsOff() {
            PlayerConfig.CRAFT_MASTERWORK = false;
            items.template(PRODUCT_ID, "is_stackable", true);
            when(recipeList.getCount()).thenReturn(500);
            when(recipeList.getRareItemId()).thenReturn(PRODUCT_ID);
            when(recipeList.getRareCount()).thenReturn(1_000);

            assertThat(make()).containsExactly(PRODUCT_ID);
            assertThat(countOf(crafterInventory, PRODUCT_ID)).isEqualTo(1_000);
        }

        private List<Integer> make() {
            WorldLoopExtension.runInPass(() -> {
                held(crafterInventory, sword, 1);
                Crafts.craft(crafter, RECIPE_ID);
            });
            return itemsOf(crafterInventory);
        }
    }

    @Nested
    class Refused {
        @BeforeEach
        void giveTheMasterEnoughMp() {
            needs(1);
            when(recipeList.getMpCost()).thenReturn(30);
            when(crafter.getCurrentMp()).thenReturn(30.0);
        }

        static Stream<Arguments> reasons() {
            return Stream.of(
                    reason("crafting is switched off", _ -> PlayerConfig.IS_CRAFTING_ENABLED = false),
                    reason(
                            "the master is dead",
                            test -> when(test.crafter.isAlikeDead()).thenReturn(true)),
                    reason(
                            "the customer is dead",
                            test -> when(test.customer.isAlikeDead()).thenReturn(true)),
                    reason(
                            "the master has unlearned the level of the recipe",
                            test -> when(test.recipeList.getLevel()).thenReturn(6)),
                    reason(
                            "the recipe has no material",
                            test -> when(test.recipeList.getRecipes()).thenReturn(new RecipeHolder[0])),
                    reason("one material of two is missing", test -> test.needs(2)),
                    reason(
                            "the MP of the master are 1 short",
                            test -> when(test.crafter.getCurrentMp()).thenReturn(29.0)),
                    reason(
                            "the customer has a store open",
                            test -> WorldLoopExtension.runInPass(
                                    () -> PrivateStores.open(test.customer, PrivateStoreType.BUY))));
        }

        private static Arguments reason(String name, Consumer<CraftsTest> given) {
            return arguments(named(name, given));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("reasons")
        void craftFor_shouldTakeNothingFromAnybody(Consumer<CraftsTest> given) {
            offer(PRICE);
            given.accept(CraftsTest.this);

            final boolean tried = orders(PRICE);

            assertThat(tried).isFalse();
            assertThat(itemsOf(customerInventory)).containsExactlyInAnyOrder(SWORD_ID, Inventory.ADENA_ID);
            assertThat(adenaOf(customerInventory)).isEqualTo(PRICE);
            assertThat(itemsOf(crafterInventory)).isEmpty();
            verify(crafter, never()).reduceCurrentMp(anyDouble());
        }

        @Test
        void craftFor_shouldTakeNoMaterial_whenTheAdenaIsShort() {
            offer(PRICE);

            final boolean tried = orders(PRICE - 1);

            assertThat(tried).isFalse();
            assertThat(countOf(customerInventory, SWORD_ID)).isEqualTo(1);
            assertThat(adenaOf(customerInventory)).isEqualTo(PRICE - 1);
            verify(customer).tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            verify(crafter, never()).reduceCurrentMp(anyDouble());
        }
    }

    @Test
    void craftFor_shouldMoveNoAdena_whenTheMasterWorksForNothing() {
        needs(1);
        offer(0);
        items.template(PRODUCT_ID, "is_stackable", true);
        when(recipeList.getCount()).thenReturn(3);

        final boolean tried = WorldLoopExtension.callInPass(() -> {
            held(customerInventory, sword, 1);
            return Crafts.craftFor(customer, crafter, new WorkshopOffer(RECIPE_ID, 0));
        });

        assertThat(tried).isTrue();
        assertThat(countOf(customerInventory, PRODUCT_ID)).isEqualTo(3);
        assertThat(itemsOf(crafterInventory)).isEmpty();
    }

    private boolean orders(long money) {
        return WorldLoopExtension.callInPass(() -> {
            held(customerInventory, sword, 1);
            held(customerInventory, adena, money);
            return Crafts.craftFor(customer, crafter, new WorkshopOffer(RECIPE_ID, PRICE));
        });
    }

    private static List<Integer> itemsOf(PlayerInventory inventory) {
        return WorldLoopExtension.callInPass(
                () -> inventory.getItems().stream().map(Item::getId).toList());
    }

    private static long countOf(PlayerInventory inventory, int template) {
        return WorldLoopExtension.callInPass(() -> inventory.getInventoryItemCount(template, -1));
    }

    private static long adenaOf(PlayerInventory inventory) {
        return WorldLoopExtension.callInPass(inventory::getAdena);
    }

    /** Several pieces, each a deal of its own. */
    @Nested
    class Orders {
        private MockedStatic<World> world;

        @BeforeEach
        void findTheMaster() {
            needs(1);
            offer(PRICE);
            world = mockStatic(World.class, Mockito.CALLS_REAL_METHODS);
            world.when(() -> World.getPlayer(MASTER)).thenReturn(crafter);
        }

        @AfterEach
        void release() {
            world.close();
        }

        @Test
        void order_shouldMakeWhatTheMaterialsAllow_andTellOnceThatTheyAreOut() {
            carries(customer, 5, 20 * PRICE);

            order(customer, 10);
            rests(15);

            assertThat(result(customer)).containsExactly(5, 0, 15 * PRICE);
            assertThat(adenaOf(crafter)).isEqualTo(5 * PRICE);
            verify(customer, times(1))
                    .tell(MessageShown.builder(MessageKey.YOU_ARE_MISSING_S2_S1_REQUIRED_TO_CREATE_THAT)
                            .item(SWORD_ID)
                            .number(1)
                            .build());
        }

        @Test
        void order_shouldEndAtThePriceTheCustomerSaw_whenTheMasterRaisesIt() {
            carries(customer, 5, 20 * PRICE);

            order(customer, 5);
            rests(1);
            offer(3 * PRICE);
            rests(5);

            assertThat(result(customer)).containsExactly(2, 3, 18 * PRICE);
        }

        @Test
        void order_shouldEnd_whenTheMasterClosesTheWorkshop() {
            carries(customer, 5, 20 * PRICE);

            order(customer, 5);
            WorldLoopExtension.runInPass(() -> PrivateStores.close(crafter));
            rests(5);

            assertThat(result(customer)).containsExactly(1, 4, 19 * PRICE);
        }

        @Test
        void order_shouldTakeNothingFromTheSecondCustomer_whenTheMpOfTheMasterIsEnoughForOne() {
            final Player second = items.player(10, 10, 1000);
            when(second.getAdena()).thenAnswer(_ -> second.getInventory().getAdena());
            final double[] mp = {30};
            when(recipeList.getMpCost()).thenReturn(30);
            when(crafter.getCurrentMp()).thenAnswer(_ -> mp[0]);
            doAnswer(call -> mp[0] -= call.<Double>getArgument(0)).when(crafter).reduceCurrentMp(anyDouble());
            carries(customer, 1, PRICE);
            carries(second, 1, PRICE);

            order(customer, 1);
            order(second, 1);
            rests(3);

            assertThat(result(customer)).containsExactly(1, 0, 0);
            assertThat(result(second)).containsExactly(0, 1, PRICE);
            assertThat(adenaOf(crafter)).isEqualTo(PRICE);
            verify(second).tell(MessageKey.NOT_ENOUGH_MP);
        }

        private void carries(Player player, int swords, long money) {
            WorldLoopExtension.runInPass(() -> {
                for (int i = 0; i < swords; i++) {
                    held(player.getInventory(), sword, 1);
                }
                held(player.getInventory(), adena, money);
            });
        }

        private void order(Player player, int pieces) {
            WorldLoopExtension.runInPass(() -> {
                for (int i = 0; i < pieces; i++) {
                    CraftOrders.add(player, new CraftOrder(MASTER, new WorkshopOffer(RECIPE_ID, PRICE)));
                }
            });
        }

        private void rests(int times) {
            for (int i = 0; i < times; i++) {
                WorldLoopExtension.passAfter(Duration.ofMillis(100));
            }
        }

        /** Products, materials left, adena. */
        private long[] result(Player player) {
            return WorldLoopExtension.callInPass(() -> new long[] {
                player.getInventory().getInventoryItemCount(PRODUCT_ID, -1),
                player.getInventory().getInventoryItemCount(SWORD_ID, -1),
                player.getInventory().getAdena()
            });
        }

        private long adenaOf(Player player) {
            return WorldLoopExtension.callInPass(() -> player.getInventory().getAdena());
        }
    }

    private void offer(long price) {
        WorldLoopExtension.runInPass(() -> {
            Workshops.setOffers(crafter, List.of(new WorkshopOffer(RECIPE_ID, price)));
            PrivateStores.open(crafter, PrivateStoreType.MANUFACTURE);
        });
    }

    private void needs(int swords) {
        when(recipeList.getRecipes()).thenReturn(new RecipeHolder[] {new RecipeHolder(SWORD_ID, swords)});
    }

    private Item held(PlayerInventory inventory, EtcItem template, long count) {
        return items.hold(inventory, template, count);
    }

    private static Item worn(Item item) {
        item.setItemLocation(ItemLocation.PAPERDOLL, Inventory.PAPERDOLL_RFINGER);
        return item;
    }
}

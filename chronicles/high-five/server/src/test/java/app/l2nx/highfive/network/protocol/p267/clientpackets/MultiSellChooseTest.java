/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.aggregate.UnheldRow;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.CommunityBoardConfig;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.multisell.Entry;
import app.l2nx.highfive.mechanics.multisell.Ingredient;
import app.l2nx.highfive.mechanics.multisell.PreparedListContainer;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.shop.MultisellWindows;
import app.l2nx.highfive.util.FloodProtectors;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("CommunityBoardConfig")
@ResourceLock("GeneralConfig")
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class MultiSellChooseTest {
    private static final int LIST_ID = 1;
    private static final int ENTRY_ID = 2;
    private static final int TOKEN_ID = 20_000_060;
    private static final int SWORD_ID = 20_000_061;
    private static final int CLAN_ID = 268_435_601;
    private static final int NPC_HANDLE = 268_435_603;
    private static final int NPC_ID = 30_001;

    private HeldItems items;
    private Player player;
    private PlayerInventory inventory;
    private EtcItem sword;
    private final GameClient client = mock(GameClient.class);
    private final Castle castle = mock(Castle.class);
    private final Entry entry = mock(Entry.class);
    private final PreparedListContainer list = mock(PreparedListContainer.class);
    private final Npc npc = mock(Npc.class);
    private final List<String> actual = new ArrayList<>();
    private long amountLimit;

    @BeforeEach
    void playerFacesATaxedEntry() {
        items = new HeldItems();
        player = items.player(80, 80, 100_000);
        inventory = player.getInventory();
        items.adena();
        final EtcItem token = items.template(TOKEN_ID, "is_stackable", true, "weight", 5_000);
        sword = items.template(SWORD_ID);
        when(player.isOnline()).thenReturn(true);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canUseMultiSell()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);

        when(entry.getEntryId()).thenReturn(ENTRY_ID);
        when(entry.isStackable()).thenReturn(true);
        when(entry.getProducts()).thenReturn(List.of());
        final List<Ingredient> tokens = List.of(ingredient(TOKEN_ID, 5));
        when(entry.getIngredients()).thenReturn(tokens);
        when(list.getListId()).thenReturn(LIST_ID);
        when(list.isNpcAllowed(-1)).thenReturn(true);
        when(list.getEntries()).thenReturn(List.of(entry));
        when(list.getNpcObjectId()).thenReturn(NPC_HANDLE);
        when(npc.getCastle()).thenReturn(castle);
        WorldLoopExtension.runInPass(() -> MultisellWindows.open(player, list));
        WorldLoopExtension.runInPass(() -> items.hold(inventory, token, 5));

        amountLimit = GeneralConfig.MULTISELL_AMOUNT_LIMIT;
        GeneralConfig.MULTISELL_AMOUNT_LIMIT = 10_000;
    }

    @AfterEach
    void restoreLimit() {
        items.close();
        GeneralConfig.MULTISELL_AMOUNT_LIMIT = amountLimit;
    }

    @Nested
    class Exchange {
        @Test
        void run_shouldTakeTheIngredientsAndPayTheCastleTax_inOneMove() {
            when(entry.getTaxAmount()).thenReturn(30L);
            doAnswer(_ -> actual.add(
                            "tax paid, moving " + WorldPartition.writeBehind().isMoving()))
                    .when(castle)
                    .depositTax(30L);

            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            assertThat(actual).containsExactly("tax paid, moving true");
            assertThat(held(TOKEN_ID)).isZero();
        }

        @Test
        void run_shouldCommitTheFamePaidWithTheClanReputationBought_inOneTransaction() {
            final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
            when(transactions.getTransaction(any())).thenAnswer(_ -> {
                actual.add("begin");
                return mock(TransactionStatus.class);
            });
            doAnswer(_ -> actual.add("commit")).when(transactions).commit(any());
            WorldLoopExtension.installWriteBehind(new AggregateWriter(
                    mock(JdbcTemplate.class), transactions, Runnable::run, new SimpleMeterRegistry()));
            final UUID characterId = EntityIds.next();
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                    .register(new Character(
                            characterId,
                            List.of(new AggregatePart<>(
                                    "fame",
                                    Map.of("fame", 100),
                                    () -> Map.of("fame", 0),
                                    new Recording(),
                                    held -> Map.of())))));
            when(player.getItemHolding()).thenReturn(new ItemHolding(() -> characterId, _ -> {}));
            when(player.getFame()).thenReturn(100);
            final Clan clan = mock(Clan.class);
            doAnswer(_ -> {
                        WorldPartition.writeBehind().linkUnheld(List.of(), new UnheldRow() {
                            @Override
                            public UUID id() {
                                return UUID.randomUUID();
                            }

                            @Override
                            public Write freeze(boolean reconcile) {
                                return () -> {
                                    actual.add("clan");
                                    return () -> {};
                                };
                            }
                        });
                        return null;
                    })
                    .when(clan)
                    .addReputationScore(50);
            when(player.getClan()).thenReturn(clan);
            final List<Ingredient> fame = List.of(ingredient(MultisellData.FAME, 100));
            final List<Ingredient> reputation = List.of(ingredient(MultisellData.CLAN_REPUTATION, 50));
            when(entry.getIngredients()).thenReturn(fame);
            when(entry.getProducts()).thenReturn(reputation);

            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(actual).containsExactly("begin", "character", "clan", "commit");
        }
    }

    @Nested
    class Reach {
        @BeforeEach
        void theListBelongsToOneNpc() {
            when(list.isNpcAllowed(-1)).thenReturn(false);
            when(list.isNpcAllowed(NPC_ID)).thenReturn(true);
            when(npc.getId()).thenReturn(NPC_ID);
        }

        @Test
        void run_shouldExchange_whileTheNpcThatOpenedTheWindowIsNear() {
            when(player.isInsideRadius3D(npc, Npc.INTERACTION_DISTANCE)).thenReturn(true);

            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            assertThat(held(TOKEN_ID)).isZero();
        }

        @Test
        void run_shouldCloseTheWindow_whenTheNpcThatOpenedItIsFar() {
            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            assertThat(held(TOKEN_ID)).isEqualTo(5);
            assertThat(WorldLoopExtension.<PreparedListContainer>callInPass(() -> MultisellWindows.listOf(player)))
                    .isNull();
        }
    }

    @Nested
    class Refusal {
        @Test
        void run_shouldExchangeNothingAndKeepTheWindow_whenThePlayerIsDead() {
            when(player.isAlikeDead()).thenReturn(true);

            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            assertThat(held(TOKEN_ID)).isEqualTo(5);
            assertThat(WorldLoopExtension.<PreparedListContainer>callInPass(() -> MultisellWindows.listOf(player)))
                    .isSameAs(list);
        }

        @Test
        void run_shouldExchangeNothing_whenTheListIsOfTheBoardAndThePlayerFights() {
            when(list.getNpcObjectId()).thenReturn(0);
            when(player.isInCombat()).thenReturn(true);
            final boolean board = CommunityBoardConfig.CUSTOM_CB_ENABLED;
            final boolean shops = CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS;
            final boolean combatDisabled = CommunityBoardConfig.COMMUNITYBOARD_COMBAT_DISABLED;
            CommunityBoardConfig.CUSTOM_CB_ENABLED = true;
            CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS = true;
            CommunityBoardConfig.COMMUNITYBOARD_COMBAT_DISABLED = true;
            try {
                WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);
            } finally {
                CommunityBoardConfig.CUSTOM_CB_ENABLED = board;
                CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS = shops;
                CommunityBoardConfig.COMMUNITYBOARD_COMBAT_DISABLED = combatDisabled;
            }

            assertThat(held(TOKEN_ID)).isEqualTo(5);
            verify(player).tell((TextKey) ServerText.BOARD_NOT_NOW);
        }

        @Test
        void run_shouldAskForTheWholeWeight_whenItIsMoreThanAnIntHolds() {
            sells(ingredient(TOKEN_ID, 1_000_000));

            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            assertThat(held(TOKEN_ID)).isEqualTo(5);
            verify(player.getPort()).emit(MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT));
        }

        @Test
        void run_shouldTakeNothing_whenTheAdenaItSellsWouldPassTheLimit() {
            final long maxAdena = PlayerConfig.MAX_ADENA;
            PlayerConfig.MAX_ADENA = 100;
            sells(ingredient(Inventory.ADENA_ID, 101));
            try {
                WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);
            } finally {
                PlayerConfig.MAX_ADENA = maxAdena;
            }

            assertThat(held(TOKEN_ID)).isEqualTo(5);
            verify(player.getPort()).emit(MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT));
        }
    }

    /** Points are no items: what does not fit under their maximum is lost. */
    @Nested
    class PointsForTokens {
        private final int maxFame = PlayerConfig.MAX_PERSONAL_FAME_POINTS;

        @BeforeEach
        void fameForTokens() {
            PlayerConfig.MAX_PERSONAL_FAME_POINTS = 1_000;
            sells(ingredient(MultisellData.FAME, 600_000_000));
        }

        @AfterEach
        void restore() {
            PlayerConfig.MAX_PERSONAL_FAME_POINTS = maxFame;
        }

        @Test
        void run_shouldTakeNothing_whenNoPointFits() {
            when(player.getFame()).thenReturn(1_000);

            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            assertThat(held(TOKEN_ID)).isEqualTo(5);
            verify(player, never()).setFame(anyInt());
            verify(player).tell(ServerText.NO_ROOM_FOR_POINTS);
        }

        @Test
        void run_shouldFillThePointsUp_whenSomeFit() {
            when(player.getFame()).thenReturn(999);
            final List<Ingredient> token = List.of(ingredient(TOKEN_ID, 1));
            when(entry.getIngredients()).thenReturn(token);

            WorldLoopExtension.runInPass(() -> choose(5));

            assertThat(held(TOKEN_ID)).isZero();
            verify(player).setFame(1_000);
        }

        @Test
        void run_shouldTakeNothing_forTheReputationOfNoClan() {
            sells(ingredient(MultisellData.CLAN_REPUTATION, 50));

            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            assertThat(held(TOKEN_ID)).isEqualTo(5);
        }
    }

    /** Two swords for a dual one: an entry may name an ingredient twice. */
    @Nested
    class Swords {
        @BeforeEach
        void twoSwordsForOne() {
            final List<Ingredient> swords = List.of(ingredient(SWORD_ID, 1), ingredient(SWORD_ID, 1));
            when(entry.getIngredients()).thenReturn(swords);
        }

        @Test
        void run_shouldTakeTheLeastEnchantedOnes() {
            sells(ingredient(TOKEN_ID, 1));

            WorldLoopExtension.runInPass(() -> {
                enchanted(3);
                final Item best = enchanted(7);
                enchanted(0);
                choose();
                assertThat(inventory.getAllItemsByItemId(SWORD_ID)).containsExactly(best);
            });

            assertThat(held(TOKEN_ID)).isEqualTo(6);
        }

        /** Of two equal ones in the bag, first the one the player would rather keep. */
        @Test
        void run_shouldTakeThePlainOnesFirst() {
            final List<Ingredient> oneSword = List.of(ingredient(SWORD_ID, 1));
            when(entry.getIngredients()).thenReturn(oneSword);

            WorldLoopExtension.runInPass(() -> {
                final Item augmented = enchanted(3);
                augmented.setAugmentation(new Augmentation(77));
                final Item withFire = enchanted(3);
                withFire.setElementAttr(Elementals.FIRE, 60);
                final Item plain = enchanted(3);

                choose();
                assertThat(inventory.getAllItemsByItemId(SWORD_ID)).doesNotContain(plain);
                choose();
                assertThat(inventory.getAllItemsByItemId(SWORD_ID)).containsExactly(augmented);
            });
        }

        @ParameterizedTest(name = "shown item gone: {0}")
        @ValueSource(booleans = {false, true})
        void run_shouldTakeTheItemItShows_orNone(boolean gone) {
            final Ingredient price = ingredient(SWORD_ID, 1);
            when(price.getEnchantLevel()).thenReturn(4);
            when(entry.getIngredients()).thenReturn(List.of(price));
            when(list.getMaintainEnchantment()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> {
                final Item twin = enchanted(4);
                final Item shown = enchanted(4);
                shown.setAugmentation(new Augmentation(77));
                when(entry.getShownItemHandle()).thenReturn(shown.getObjectId());
                if (gone) {
                    shown.setEnchantLevel(0);
                }

                choose();

                assertThat(inventory.getAllItemsByItemId(SWORD_ID))
                        .containsExactlyElementsOf(gone ? List.of(twin, shown) : List.of(twin));
            });

            verify(player, times(gone ? 1 : 0)).tell(ServerText.STORE_HAS_CHANGED);
        }

        @Test
        void run_shouldNotPlanManyOfWhatDoesNotStack() {
            when(entry.isStackable()).thenReturn(false);
            sells(ingredient(SWORD_ID, 1));

            WorldLoopExtension.runInPass(() -> choose(10_000));

            verify(entry, never()).getIngredients();
        }

        @Test
        void run_shouldTakeNothing_whenOneOfThemIsMissing() {
            WorldLoopExtension.runInPass(() -> {
                enchanted(0);
                choose();
            });

            assertThat(held(SWORD_ID)).isEqualTo(1);
        }

        @Test
        void run_shouldGiveTheEnchantTheListShows_whenItKeepsIt() {
            when(list.getMaintainEnchantment()).thenReturn(true);
            entry.getIngredients()
                    .forEach(price -> when(price.getEnchantLevel()).thenReturn(4));
            final Ingredient made = ingredient(TOKEN_ID + 10, 1);
            items.template(TOKEN_ID + 10);
            when(made.getEnchantLevel()).thenReturn(4);
            sells(made);

            WorldLoopExtension.runInPass(() -> {
                enchanted(4);
                enchanted(4);
                final Item other = enchanted(5);
                choose();

                assertThat(inventory.getAllItemsByItemId(SWORD_ID)).containsExactly(other);
                assertThat(inventory.getItemByItemId(TOKEN_ID + 10).getEnchantLevel())
                        .isEqualTo(4);
            });
        }

        @Test
        void run_shouldPassOnTheAugmentationAndTheAttributes_whenTheListKeepsTheEnchant() {
            when(list.getMaintainEnchantment()).thenReturn(true);
            items.template(TOKEN_ID + 10);
            sells(ingredient(TOKEN_ID + 10, 1));

            WorldLoopExtension.runInPass(() -> {
                enchanted(0).setAugmentation(new Augmentation(77));
                enchanted(0).setElementAttr(Elementals.FIRE, 60);
                choose();

                final Item made = inventory.getItemByItemId(TOKEN_ID + 10);
                assertThat(made.getAugmentation().getAugmentationId()).isEqualTo(77);
                assertThat(made.getElementals()[0].getValue()).isEqualTo(60);
            });
        }

        @Test
        void run_shouldOnlyAskForAnIngredientThatIsKept() {
            final boolean recipes = PlayerConfig.ALT_BLACKSMITH_USE_RECIPES;
            PlayerConfig.ALT_BLACKSMITH_USE_RECIPES = false;
            final Ingredient tool = ingredient(SWORD_ID, 1);
            when(tool.getMaintainIngredient()).thenReturn(true);
            when(entry.getIngredients()).thenReturn(List.of(tool));
            sells(ingredient(TOKEN_ID, 1));
            try {
                WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);
                assertThat(held(TOKEN_ID)).as("without the tool").isEqualTo(5);

                WorldLoopExtension.runInPass(() -> {
                    enchanted(0);
                    choose();
                });
            } finally {
                PlayerConfig.ALT_BLACKSMITH_USE_RECIPES = recipes;
            }

            assertThat(held(TOKEN_ID)).isEqualTo(6);
            assertThat(held(SWORD_ID)).isEqualTo(1);
        }

        private Item enchanted(int level) {
            final Item item = items.hold(inventory, sword, 1);
            item.setEnchantLevel(level);
            return item;
        }
    }

    private void sells(Ingredient product) {
        when(entry.getProducts()).thenReturn(List.of(product));
    }

    private long held(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> inventory.getInventoryItemCount(itemId, -1));
    }

    private record Character(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "character";
        }
    }

    private final class Recording implements PartWriter<Integer> {
        @Override
        public List<Integer> insert(List<Integer> rows) {
            return update(rows);
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            actual.add("character");
            return rows;
        }

        @Override
        public void delete(Collection<Integer> rows) {}
    }

    private static Ingredient ingredient(int itemId, long count) {
        final Ingredient ingredient = mock(Ingredient.class);
        when(ingredient.getItemId()).thenReturn(itemId);
        when(ingredient.getItemCount()).thenReturn(count);
        return ingredient;
    }

    private void choose() {
        choose(1);
    }

    private void choose(long amount) {
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(LIST_ID)
                .writeIntLE(ENTRY_ID)
                .writeLongLE(amount)
                .writeShortLE(0)
                .writeIntLE(0)
                .writeIntLE(0)
                .writeZero(16);
        final MultiSellChoose packet = new MultiSellChoose();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        try (MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS)) {
            world.when(() -> World.findObject(NPC_HANDLE)).thenReturn(npc);
            packet.run();
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.aggregate.UnheldRow;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.custom.CommunityBoardConfig;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.mechanics.multisell.Entry;
import app.l2nx.highfive.mechanics.multisell.Ingredient;
import app.l2nx.highfive.mechanics.multisell.PreparedListContainer;
import app.l2nx.highfive.mechanics.siege.Castle;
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
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("CommunityBoardConfig")
@ResourceLock("GeneralConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class MultiSellChooseTest {
    private static final int LIST_ID = 1;
    private static final int ENTRY_ID = 2;
    private static final int TOKEN_ID = 20_000_060;
    private static final int TOKEN_OBJECT_ID = 268_435_600;
    private static final int CLAN_ID = 268_435_601;
    private static final int NPC_HANDLE = 268_435_603;
    private static final int NPC_ID = 30_001;

    private final Player player = WorldTestObjects.player(268_435_602);
    private final GameClient client = mock(GameClient.class);
    private final Castle castle = mock(Castle.class);
    private final Entry entry = mock(Entry.class);
    private final PreparedListContainer list = mock(PreparedListContainer.class);
    private final Npc npc = mock(Npc.class);
    private final List<String> actual = new ArrayList<>();
    private long amountLimit;

    @BeforeEach
    void playerFacesATaxedEntry() {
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
        final Item held = mock(Item.class);
        when(held.isStackable()).thenReturn(true);
        when(held.getObjectId()).thenReturn(TOKEN_OBJECT_ID);
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.validateWeight(anyLong())).thenReturn(true);
        when(inventory.validateCapacity(anyLong())).thenReturn(true);
        when(inventory.getInventoryItemCount(TOKEN_ID, -1, false)).thenReturn(5L);
        when(inventory.getItemByItemId(TOKEN_ID)).thenReturn(held);
        when(player.getInventory()).thenReturn(inventory);

        amountLimit = GeneralConfig.MULTISELL_AMOUNT_LIMIT;
        GeneralConfig.MULTISELL_AMOUNT_LIMIT = 10_000;
    }

    @AfterEach
    void restoreLimit() {
        GeneralConfig.MULTISELL_AMOUNT_LIMIT = amountLimit;
    }

    @Nested
    class Exchange {
        @Test
        void run_shouldTakeTheIngredientsAndPayTheCastleTax_inOneMove() {
            when(entry.getTaxAmount()).thenReturn(30L);
            when(player.destroyItem(eq(ItemProcessType.FEE), eq(TOKEN_OBJECT_ID), eq(5L), any(), anyBoolean()))
                    .thenAnswer(_ -> {
                        actual.add("ingredients taken, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return true;
                    });
            doAnswer(_ -> actual.add(
                            "tax paid, moving " + WorldPartition.writeBehind().isMoving()))
                    .when(castle)
                    .depositTax(30L);

            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            assertThat(actual).containsExactly("ingredients taken, moving true", "tax paid, moving true");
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
            when(player.destroyItem(eq(ItemProcessType.FEE), eq(TOKEN_OBJECT_ID), eq(5L), any(), anyBoolean()))
                    .thenAnswer(_ -> actual.add("ingredients taken"));
            when(list.isNpcAllowed(-1)).thenReturn(false);
            when(list.isNpcAllowed(NPC_ID)).thenReturn(true);
            when(npc.getId()).thenReturn(NPC_ID);
        }

        @Test
        void run_shouldExchange_whileTheNpcThatOpenedTheWindowIsNear() {
            when(player.isInsideRadius3D(npc, Npc.INTERACTION_DISTANCE)).thenReturn(true);

            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            assertThat(actual).containsExactly("ingredients taken");
        }

        @Test
        void run_shouldCloseTheWindow_whenTheNpcThatOpenedItIsFar() {
            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            assertThat(actual).isEmpty();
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

            verify(player, never()).destroyItem(any(), anyInt(), anyLong(), any(), anyBoolean());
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

            verify(player, never()).destroyItem(any(), anyInt(), anyLong(), any(), anyBoolean());
            verify(player).sendMessage("You can't use the Community Board right now.");
        }

        @Test
        void run_shouldAskForTheWholeWeight_whenItIsMoreThanAnIntHolds() {
            final Ingredient heavy = ingredient(TOKEN_ID, 1_000_000);
            when(heavy.isStackable()).thenReturn(true);
            when(heavy.getWeight()).thenReturn(5_000);
            when(entry.getIngredients()).thenReturn(List.of());
            when(entry.getProducts()).thenReturn(List.of(heavy));
            final PlayerInventory inventory = player.getInventory();
            when(inventory.validateWeight(5_000_000_000L)).thenReturn(false);

            WorldLoopExtension.runInPass(MultiSellChooseTest.this::choose);

            verify(inventory, never()).addItem(any(), anyInt(), anyLong(), any(), any());
        }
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
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(LIST_ID)
                .writeIntLE(ENTRY_ID)
                .writeLongLE(1)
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

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.EmptyDatapackExtension;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.auction.ItemAuctionState;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.itemauction.ItemAuction;
import app.l2nx.highfive.itemauction.ItemAuctionAggregate;
import app.l2nx.highfive.itemauction.ItemAuctionInstance;
import app.l2nx.highfive.itemauction.ItemAuctionManager;
import app.l2nx.highfive.itemauction.ItemAuctionSettings;
import app.l2nx.highfive.itemauction.repository.ItemAuctionRepository;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.StringReader;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionDefinition;
import org.xml.sax.InputSource;

/** The auctions of one auctioneer: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class, EmptyDatapackExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM_AUCTION")
class ItemAuctionAggregateWriteTest extends RepositoryTest {
    private static final int INSTANCE = 77_001;
    private static final Instant WALL = WorldLoopExtension.WALL_START;
    private static final String AUCTIONEER = """
        <instance id="77001" interval="1" hour_of_day="17">
            <item auctionItemId="1" itemId="9901" itemCount="1" auctionInitBid="100" auctionLength="300" />
        </instance>\
        """;

    private final ItemAuctionRepository repository = new ItemAuctionRepository(JDBC, registry);
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final UUID firstId = insertCharacter();
    private final UUID secondId = insertCharacter();
    private final Player first = bidder(firstId);
    private final Player second = bidder(secondId);
    private final Player third = bidder(insertCharacter());

    private final ChangedSetting<ItemAuctionSettings> settings =
            ChangedSetting.of(GameSettings.ITEM_AUCTION, "kept-for=7d");
    private int failures;
    private int startedId;
    private ItemAuctionManager manager;
    private ItemAuctionInstance instance;

    @BeforeEach
    void storeAuctions() {
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(anyInt())).thenReturn(mock(ItemTemplate.class));
        final MockedStatic<ItemData> itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(items);
        bridges.add(itemData);
        final MockedStatic<ItemManager> itemManager = mockStatic(ItemManager.class);
        itemManager
                .when(() -> ItemManager.createItem(any(), anyInt(), anyLong(), any(), any()))
                .thenAnswer(_ -> {
                    final Item item = mock(Item.class);
                    when(item.getTemplate()).thenReturn(mock(ItemTemplate.class));
                    return item;
                });
        bridges.add(itemManager);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE) {
                    @Override
                    protected void doBegin(Object transaction, TransactionDefinition definition) {
                        if (failures > 0) {
                            failures--;
                            throw new CannotCreateTransactionException("The database is away");
                        }
                        super.doBegin(transaction, definition);
                    }
                },
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM item_auctions WHERE npc_id = ?").param(INSTANCE).update();
        startedId = insertAuction(WALL.minusSeconds(3600), WALL.plus(Duration.ofDays(1)), ItemAuctionState.STARTED);
        insertBid(startedId, firstId, 500L);
        insertBid(startedId, secondId, 300L);
        insertAuction(
                WALL.plus(Duration.ofDays(2)),
                WALL.plus(Duration.ofDays(2)).plus(Duration.ofHours(5)),
                ItemAuctionState.CREATED);
        load();
    }

    @AfterEach
    void restore() {
        WorldLoopExtension.runInPass(instance::shutdown);
        bridges.forEach(MockedStatic::close);
        settings.close();
    }

    private Player bidder(UUID characterId) {
        final PlayerInventory purse = mock(PlayerInventory.class);
        when(purse.hasRoomForAdena(anyLong())).thenReturn(true);
        final Player player = mock(Player.class);
        when(player.getInventory()).thenReturn(purse);
        when(player.getObjectId()).thenReturn(registry.handleOf(characterId));
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        return player;
    }

    private static int insertAuction(Instant startsAt, Instant endsAt, ItemAuctionState state) {
        return JDBC.sql("""
            INSERT INTO item_auctions (npc_id, auction_item_id, starts_at, ends_at, state)
            VALUES (?, 1, ?, ?, ?)
            RETURNING id\
            """)
                .params(INSTANCE, JdbcTimes.utc(startsAt), JdbcTimes.utc(endsAt), state.name())
                .query(Integer.class)
                .single();
    }

    private static void insertBid(int auctionId, UUID characterId, Long amount) {
        JDBC.sql("INSERT INTO item_auction_bids (item_auction_id, character_id, bid_amount) VALUES (?, ?, ?)")
                .params(auctionId, characterId, amount)
                .update();
    }

    private void load() {
        if (instance != null) {
            WorldLoopExtension.runInPass(instance::shutdown);
        }
        manager = new ItemAuctionManager(repository, new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)));
        instance = WorldLoopExtension.callInPass(() -> {
            try {
                return new ItemAuctionInstance(
                        INSTANCE,
                        DocumentBuilderFactory.newInstance()
                                .newDocumentBuilder()
                                .parse(new InputSource(new StringReader(AUCTIONEER)))
                                .getDocumentElement());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private ItemAuction started() {
        return WorldLoopExtension.callInPass(() -> instance.getAuction(startedId));
    }

    private ItemAuction next() {
        return WorldLoopExtension.callInPass(instance::getNextAuction);
    }

    private boolean unsaved() {
        return WorldLoopExtension.callInPass(() -> WorldPartition.writeBehind()
                .hasUnsavedChanges(AggregateIds.named(ItemAuctionAggregate.TYPE, INSTANCE)));
    }

    private void save() {
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                .save(AggregateIds.named(ItemAuctionAggregate.TYPE, INSTANCE), CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        assertThat(repository.findByInstance(INSTANCE))
                .containsExactlyInAnyOrderElementsOf(
                        WorldLoopExtension.callInPass(() -> manager.auctionRows(INSTANCE)));
        assertThat(repository.findBidsByInstance(INSTANCE))
                .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(() -> manager.bidRows(INSTANCE)));
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheAuctionsAsMemoryHoldsThem(Consumer<ItemAuctionAggregateWriteTest> change) {
            change.accept(ItemAuctionAggregateWriteTest.this);

            save();

            assertStoredAsMemoryHolds();
        }

        static Stream<Named<Consumer<ItemAuctionAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of(
                            "insert: a bid placed",
                            t -> WorldLoopExtension.runInPass(() -> t.started().registerBid(t.third, 600))),
                    Named.of(
                            "update: a bid raised",
                            t -> WorldLoopExtension.runInPass(() -> t.started().registerBid(t.first, 700))),
                    Named.of(
                            "update: a bid cancelled",
                            t -> WorldLoopExtension.runInPass(() -> t.started().cancelBid(t.second))),
                    Named.of(
                            "update: the next auction started",
                            t -> WorldLoopExtension.runInPass(() ->
                                    t.next().setAuctionState(ItemAuctionState.CREATED, ItemAuctionState.STARTED))),
                    Named.of(
                            "delete: a bid cancelled after the auction finished",
                            t -> WorldLoopExtension.runInPass(() -> {
                                final ItemAuction auction = t.started();
                                auction.setAuctionState(ItemAuctionState.STARTED, ItemAuctionState.FINISHED);
                                auction.cancelBid(t.second);
                            })));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            assertThat(unsaved()).isFalse();
        }

        @Test
        void save_shouldDeleteAnExpiredAuctionWithItsBids_whenTheLoadDropsIt() {
            final int expired = insertAuction(
                    WALL.minus(Duration.ofDays(30)),
                    WALL.minus(Duration.ofDays(30)).plus(Duration.ofHours(5)),
                    ItemAuctionState.FINISHED);
            insertBid(expired, firstId, 900L);
            load();

            save();

            assertStoredAsMemoryHolds();
            assertThat(repository.findByInstance(INSTANCE)).hasSize(2);
        }

        @Test
        void save_shouldWriteNothing_whenTheNextAuctionWasCreated() {
            JDBC.sql("DELETE FROM item_auctions WHERE npc_id = ? AND state = 'CREATED'")
                    .param(INSTANCE)
                    .update();
            load();

            final boolean actual = unsaved();

            assertThat(actual).isFalse();
            assertThat(repository.findByInstance(INSTANCE))
                    .hasSize(2)
                    .containsExactlyInAnyOrderElementsOf(
                            WorldLoopExtension.callInPass(() -> manager.auctionRows(INSTANCE)));
        }

        @Test
        void save_shouldWriteNothing_whenADeletedCharacterIsForgotten() {
            JDBC.sql("DELETE FROM characters WHERE id = ?").param(secondId).update();
            WorldLoopExtension.runInPass(() -> manager.forgetCharacter(registry.handleOf(secondId), secondId));

            final boolean actual = unsaved();

            assertThat(actual).isFalse();
            assertThat(WorldLoopExtension.callInPass(() -> started().getBidFor(registry.handleOf(secondId))))
                    .isNull();
        }
    }

    @Nested
    class AfterARestart {
        /** Two bids as high as each other: only who has won tells which one was paid for the item. */
        @ParameterizedTest(name = "won by the first: {0}")
        @ValueSource(booleans = {true, false})
        void cancelBid_shouldRefuseWhoHasWon_andGiveTheOtherBidBack(boolean wonByTheFirst) {
            JDBC.sql("UPDATE item_auction_bids SET bid_amount = 500 WHERE item_auction_id = ?")
                    .param(startedId)
                    .update();
            repository.finish(startedId, wonByTheFirst ? firstId : secondId);
            load();

            final boolean winner = cancelBid(wonByTheFirst ? first : second);
            final boolean loser = cancelBid(wonByTheFirst ? second : first);

            assertThat(winner).as("the winner gets the bid back").isFalse();
            assertThat(loser).as("the other one gets the bid back").isTrue();
        }

        @Test
        void cancelBid_shouldGiveTheNextHighestBidBack_whenTheWinnerWasDeleted() {
            repository.finish(startedId, firstId);
            JDBC.sql("DELETE FROM characters WHERE id = ?").param(firstId).update();
            load();

            final boolean actual = cancelBid(second);

            assertThat(actual).isTrue();
        }

        private boolean cancelBid(Player player) {
            return WorldLoopExtension.callInPass(() -> started().cancelBid(player));
        }
    }

    @Nested
    class Finish {
        /** The save is tried again between the commit of the finish and its answer, and compares with the database. */
        @Test
        void save_shouldLeaveTheAuctionFinished_whenTheSaveBeforeTheEndHasFailed() {
            failures = 1;
            WorldLoopExtension.runInPass(() -> started().registerBid(first, 700));
            save();
            assertThat(outcomes).as("the save before the end").doesNotContain(new SaveOutcome.Committed());
            WorldLoopExtension.runInPass(() -> started().endBidding());
            repository.finish(startedId, firstId);

            save();

            assertThat(repository.findBidsByInstance(INSTANCE))
                    .as("the bids after the save that was tried again")
                    .extracting(bid -> bid.bid().lastBid())
                    .contains(700L);
            assertThat(repository.finish(startedId, firstId))
                    .as("the auction ends a second time")
                    .isFalse();
        }

        @Test
        void save_shouldWriteNothing_whenTheDeletedWinnerIsForgotten() {
            WorldLoopExtension.runInPass(() -> started().endBidding());
            repository.finish(startedId, firstId);
            WorldLoopExtension.runInPass(() -> started().finishCommitted());
            JDBC.sql("DELETE FROM characters WHERE id = ?").param(firstId).update();
            WorldLoopExtension.runInPass(() -> manager.forgetCharacter(registry.handleOf(firstId), firstId));

            final boolean actual = unsaved();

            assertThat(actual).isFalse();
            assertThat(repository.findByInstance(INSTANCE))
                    .containsExactlyInAnyOrderElementsOf(
                            WorldLoopExtension.callInPass(() -> manager.auctionRows(INSTANCE)));
        }

        @Test
        void save_shouldKeepTheStoredState_whileTheFinishTransactionIsPending() {
            WorldLoopExtension.runInPass(() -> started().endBidding());

            save();

            assertStoredAsMemoryHolds();
            assertThat(repository.findByInstance(INSTANCE))
                    .filteredOn(row -> row.auctionId() == startedId)
                    .singleElement()
                    .extracting(row -> row.state())
                    .isEqualTo(ItemAuctionState.STARTED);
        }

        @Test
        void save_shouldWriteNothing_whenTheFinishTransactionCommitted() {
            WorldLoopExtension.runInPass(() -> started().endBidding());
            repository.finish(startedId, firstId);
            WorldLoopExtension.runInPass(() -> started().finishCommitted());

            final boolean actual = unsaved();

            assertThat(actual).isFalse();
            assertThat(WorldLoopExtension.callInPass(() -> manager.auctionRows(INSTANCE)))
                    .filteredOn(row -> row.auctionId() == startedId)
                    .singleElement()
                    .extracting(row -> row.state())
                    .isEqualTo(ItemAuctionState.FINISHED);
        }
    }
}

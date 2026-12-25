/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreOpener;
import app.l2nx.highfive.trade.StoreTestObjects;
import app.l2nx.highfive.trade.StoreWindows;
import app.l2nx.highfive.trade.command.OpenSellStore;
import app.l2nx.highfive.trade.view.SellListEditorShown;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** The windows and the sign of a private store as the High Five client gets them. */
@ResourceLock("GameSettings.ITEM")
class StoreWindowTranscriptTest extends TranscriptOfTwoClients {
    private static final String TITLE = "480069000000";

    private MockedStatic<AttackStanceTaskManager> stances;
    private MockedStatic<Postures> postures;

    StoreWindowTranscriptTest() {
        super(
                List.of(StoreOpener.class, OpenSellStore.class, Duels.class),
                items -> List.of(new StoreMappers(items), new ActionMappers()));
    }

    @BeforeEach
    void bothMayHaveAStore() {
        stances = mockStatic(AttackStanceTaskManager.class);
        stances.when(AttackStanceTaskManager::getInstance).thenReturn(mock(AttackStanceTaskManager.class));
        postures = mockStatic(Postures.class);
        for (Client client : List.of(seller, buyer)) {
            doReturn(false).when(client.player).isInsideZone(any());
            doReturn(false).when(client.player).isMounted();
            doReturn(5).when(client.player).getPrivateSellStoreLimit();
            doReturn(5).when(client.player).getPrivateBuyStoreLimit();
            postures.when(() -> Postures.standUp(client.player)).thenAnswer(_ -> transcript.add("stands up"));
            postures.when(() -> Postures.sitDown(client.player)).thenAnswer(_ -> transcript.add("sits down"));
        }
    }

    @AfterEach
    void closeStances() {
        stances.close();
        postures.close();
    }

    private void sellerOffers(PrivateStoreType kind) {
        WorldLoopExtension.runInPass(() -> {
            StoreLists.sellListOf(seller.player).setSoldAsAWhole(kind == PrivateStoreType.PACKAGE_SELL);
            StoreTestObjects.putOnSale(seller.player, held.get(0), 1, 100);
            StoreTestObjects.putOnSale(seller.player, held.get(1), 4, 2);
            PrivateStores.open(seller.player, kind);
        });
    }

    private void buyerAsks() {
        WorldLoopExtension.runInPass(() -> {
            StoreTestObjects.askFor(buyer.player, sword.getId(), 1, 300);
            StoreTestObjects.askFor(buyer.player, arrows.getId(), 40, 3);
            StoreTestObjects.askFor(buyer.player, Inventory.ADENA_ID, 1, 7);
            PrivateStores.open(buyer.player, PrivateStoreType.BUY);
        });
    }

    @Test
    void customer_shouldGetTheItemsOnSale() {
        sellerOffers(PrivateStoreType.SELL);
        WorldLoopExtension.runInPass(() -> buyer.player.doInteract(seller.player));

        assertThat(transcript)
                .containsExactly(
                        "Buyer gets 1f",
                        "Buyer gets a10100001000000000f40100000000000002000000110000103c2d31010000000001000000000"
                                + "00000050000000000000000000000000000000000fffffffff1d8fffffeff000000000000000000000000000"
                                + "000000000000064000000000000003200000000000000120000103d2d3101000000000400000000000000050"
                                + "000000000000000000000000000000000fffffffff1d8fffffeff00000000000000000000000000000000000"
                                + "0000002000000000000003200000000000000");
    }

    @Test
    void customer_shouldGetTheItemsOfAPackage() {
        sellerOffers(PrivateStoreType.PACKAGE_SELL);
        WorldLoopExtension.runInPass(() -> buyer.player.doInteract(seller.player));

        assertThat(transcript)
                .containsExactly(
                        "Buyer gets 1f",
                        "Buyer gets a10100001001000000f40100000000000002000000110000103c2d31010000000001000000000"
                                + "00000050000000000000000000000000000000000fffffffff1d8fffffeff000000000000000000000000000"
                                + "000000000000064000000000000003200000000000000120000103d2d3101000000000400000000000000050"
                                + "000000000000000000000000000000000fffffffff1d8fffffeff00000000000000000000000000000000000"
                                + "0000002000000000000003200000000000000");
    }

    @Test
    void customer_shouldGetWhatTheStoreAsksFor_withTheOwnItemsForIt() {
        buyerAsks();
        WorldLoopExtension.runInPass(() -> seller.player.doInteract(buyer.player));

        assertThat(transcript)
                .containsExactly(
                        "Seller gets 1f",
                        "Seller gets be02000010000000000000000003000000110000103c2d310100000000010000000000000005"
                                + "0000000000000000000000000000000000fffffffff1d8fffffeff0000000000000000000000000000000000"
                                + "000000110000102c0100000000000032000000000000000100000000000000120000103d2d3101000000000a"
                                + "00000000000000050000000000000000000000000000000000fffffffff1d8fffffeff000000000000000000"
                                + "0000000000000000000000120000100300000000000000320000000000000028000000000000000000000039"
                                + "000000000000000000000000000000040000000000000000000000000000000000fffffffff1d8fffffeff00"
                                + "0000000000000000000000000000000000000000000000070000000000000032000000000000000100000000"
                                + "000000");
    }

    @Test
    void ownerOfASellingStore_shouldGetWhatIsAndWhatCouldBeOnSale() {
        WorldLoopExtension.runInPass(() -> {
            StoreTestObjects.putOnSale(seller.player, held.get(1), 4, 2);
            StoreWindows.editSellList(seller.player, true);
        });

        assertThat(transcript)
                .containsExactly(
                        "stands up",
                        "Seller gets a00100001001000000000000000000000002000000110000103c2d3101000000000100000000"
                                + "000000050000000000000000000000000000000000fffffffff1d8fffffeff00000000000000000000000000"
                                + "000000000000003200000000000000120000103d2d3101000000000600000000000000050000000000000000"
                                + "000000000000000000fffffffff1d8fffffeff00000000000000000000000000000000000000003200000000"
                                + "00000001000000120000103d2d31010000000004000000000000000500000000000000000000000000000000"
                                + "00fffffffff1d8fffffeff000000000000000000000000000000000000000002000000000000003200000000"
                                + "000000");
    }

    // Listed in both halves it could be confirmed twice, and the whole list would be refused.
    @Test
    void ownerOfASellingStore_shouldFindAnItemInOneHalfOnly() {
        final List<ViewEvent> told = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> {
            doAnswer(call -> told.add(call.getArgument(0))).when(seller.player).tell(any(ViewEvent.class));
            StoreTestObjects.putOnSale(seller.player, held.get(0), 1, 100);
            StoreWindows.showSellEditor(seller.player, false);
        });

        assertThat(told).singleElement().isInstanceOfSatisfying(SellListEditorShown.class, window -> {
            assertThat(window.notOnSale()).extracting(ItemView::handle).containsExactly(ARROWS);
            assertThat(window.onSale()).extracting(row -> row.item().handle()).containsExactly(SWORD);
        });
    }

    // The owner would send the row back, and the server refuse the whole list.
    @Test
    void ownerOfASellingStore_shouldNotFindWhatTheyCannotSellNow() {
        final List<ViewEvent> told = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> {
            doAnswer(call -> told.add(call.getArgument(0))).when(seller.player).tell(any(ViewEvent.class));
            StoreTestObjects.putOnSale(seller.player, held.get(0), 1, 100);
            StoreTestObjects.putOnSale(seller.player, held.get(1), 4, 2);
            EnchantWindows.openWithStone(seller.player, held.get(1));
            StoreWindows.showSellEditor(seller.player, false);
            EnchantWindows.closeStone(seller.player);
        });

        assertThat(told)
                .filteredOn(SellListEditorShown.class::isInstance)
                .singleElement()
                .isInstanceOfSatisfying(
                        SellListEditorShown.class,
                        window -> assertThat(window.onSale())
                                .extracting(row -> row.item().handle())
                                .containsExactly(SWORD));
    }

    @Test
    void ownerOfABuyingStore_shouldGetWhatIsAskedForAndWhatIsCarried() {
        WorldLoopExtension.runInPass(() -> StoreTestObjects.askFor(seller.player, arrows.getId(), 40, 3));
        seller.sends("99");

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 99",
                        "stands up",
                        "Seller gets bd01000010000000000000000002000000110000103c2d310100000000010000000000000005"
                                + "0000000000000000000000000000000000fffffffff1d8fffffeff0000000000000000000000000000000000"
                                + "0000003200000000000000120000103d2d3101000000000a0000000000000005000000000000000000000000"
                                + "0000000000fffffffff1d8fffffeff0000000000000000000000000000000000000000320000000000000001"
                                + "000000000000003d2d3101000000002800000000000000050000000000000000000000000000000000ffffff"
                                + "fff1d8fffffeff00000000000000000000000000000000000000000300000000000000320000000000000028"
                                + "00000000000000");
    }

    @Test
    void sellingStore_shouldOpenWithItsSign() {
        seller.sends("97" + TITLE);
        seller.sends("31" + "00000000" + "01000000" + "12000010" + "0400000000000000" + "0200000000000000");

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 97480069000000",
                        "Seller gets a201000010480069000000",
                        "Seller sends 3100000000010000001200001004000000000000000200000000000000",
                        "sits down",
                        "Seller shows itself anew",
                        "Seller gets a201000010480069000000");
    }

    @Test
    void package_shouldOpenWithItsSign() {
        seller.sends("d04a00" + TITLE);
        seller.sends("31" + "01000000" + "01000000" + "12000010" + "0400000000000000" + "0200000000000000");

        assertThat(transcript)
                .containsExactly(
                        "Seller sends d04a00480069000000",
                        "Seller gets fe800001000010480069000000",
                        "Seller sends 3101000000010000001200001004000000000000000200000000000000",
                        "sits down",
                        "Seller shows itself anew",
                        "Seller gets fe800001000010480069000000");
    }

    @Test
    void buyingStore_shouldOpenWithItsSign() {
        buyer.sends("9d" + TITLE);
        buyer.sends("9a" + "01000000" + "3d2d3101" + "00000000" + "0400000000000000" + "0300000000000000"
                + "00000000000000000000000000000000");

        assertThat(transcript)
                .containsExactly(
                        "Buyer sends 9d480069000000",
                        "Buyer gets bf02000010480069000000",
                        "Buyer sends 9a010000003d2d31010000000004000000000000000300000000000000000000000000000000"
                                + "00000000000000",
                        "sits down",
                        "Buyer shows itself anew",
                        "Buyer gets bf02000010480069000000");
    }

    @Test
    void sellingStore_shouldCloseAndSaySo_whenTheListIsEmpty() {
        seller.sends("31" + "00000000" + "00000000");

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 310000000000000000",
                        "Seller gets 625b01000000000000",
                        "stands up",
                        "Seller shows itself anew");
    }

    @Test
    void store_shouldCloseWithoutAnswer_whenItsOwnerEndsIt() {
        sellerOffers(PrivateStoreType.SELL);
        seller.sends("96");
        buyerAsks();
        buyer.sends("9c");

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 96",
                        "stands up",
                        "Seller shows itself anew",
                        "Buyer sends 9c",
                        "stands up",
                        "Buyer shows itself anew");
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna;

import static app.l2nx.protocol.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.Henna;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.henna.repository.CharacterHennaRepository;
import app.l2nx.highfive.henna.repository.HennaTable;
import app.l2nx.highfive.henna.view.DrawnHennasShown;
import app.l2nx.highfive.henna.view.HennaOffersShown;
import app.l2nx.highfive.henna.view.HennaPreviewShown;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.stats.Stats;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.protocol.p267.serverpackets.HennaEquipList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.HennaPreview;
import app.l2nx.highfive.network.protocol.p267.serverpackets.HennaRemoveList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.network.codec.PacketWriter;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

/** What the symbol maker shows, and what a player gets, pays and is refused there. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HennaMerchantTest {
    private static final int STRONG = 20;
    private static final int WISE = 21;
    private static final int STRONG_DYE = 4445;
    private static final int WISE_DYE = 4446;

    private final HeldItems items = new HeldItems();
    private final CharacterHennaRepository rows = mock(CharacterHennaRepository.class);
    private final HennaTable table = new HennaTable(rows);
    private final Hennas hennas = new Hennas(table);
    private final Player player = mock(Player.class);
    private final Henna strong = henna(STRONG, STRONG_DYE, PlayerClass.GLADIATOR);
    private final Henna wise = henna(WISE, WISE_DYE, PlayerClass.SORCERER);
    private MockedStatic<HennaData> hennaData;

    private static Henna henna(int symbol, int dye, PlayerClass wearer) {
        final Henna henna = new Henna(new StatSet(Map.of(
                "dyeId", symbol,
                "dyeItemId", dye,
                "str", 2,
                "con", -1,
                "wear_fee", 100,
                "wear_count", 10,
                "cancel_fee", 50,
                "cancel_count", 5)));
        henna.setWearClassIds(List.of(wearer));
        return henna;
    }

    @BeforeEach
    void setUp() {
        items.template(STRONG_DYE, "is_stackable", true);
        items.template(WISE_DYE, "is_stackable", true);
        items.giveBag(player, 80, 20, 1_000);
        final HennaData data = mock(HennaData.class);
        when(data.getHenna(STRONG)).thenReturn(strong);
        when(data.getHenna(WISE)).thenReturn(wise);
        when(data.getHennaList(PlayerClass.GLADIATOR)).thenReturn(List.of(strong));
        hennaData = mockStatic(HennaData.class);
        hennaData.when(HennaData::getInstance).thenReturn(data);
        when(player.getAdena()).thenCallRealMethod();
        when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        when(player.getStats()).thenReturn(mock(Stats.class));
        when(player.getSTR()).thenReturn(40);
        when(player.getCON()).thenReturn(43);
        when(player.getDEX()).thenReturn(30);
        when(player.getINT()).thenReturn(21);
        when(player.getWIT()).thenReturn(11);
        when(player.getMEN()).thenReturn(25);
        when(rows.findAllByCharacterId(any())).thenReturn(List.of());
        WorldLoopExtension.runInPass(() -> hennas.loaded(player, SavedRows.read(List.of(table), UUID.randomUUID())));
    }

    @AfterEach
    void tearDown() {
        hennaData.close();
        items.close();
    }

    private void has(long dyes, long adena) {
        WorldLoopExtension.runInPass(() -> {
            if (dyes > 0) {
                items.hold(player.getInventory(), items.template(STRONG_DYE, "is_stackable", true), dyes);
            }
            items.hold(player.getInventory(), items.adena(), adena);
        });
    }

    private void drawn(Henna... symbols) {
        WorldLoopExtension.runInPass(() -> Stream.of(symbols).forEach(symbol -> hennas.draw(player, symbol)));
    }

    private void draw(int symbol) {
        WorldLoopExtension.runInPass(() -> HennaMerchant.draw(player, symbol));
    }

    private void erase(int symbol) {
        WorldLoopExtension.runInPass(() -> HennaMerchant.erase(player, symbol));
    }

    private long held(int itemId) {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    private List<Henna> symbols() {
        return WorldLoopExtension.callInPass(() -> hennas.drawnOn(player));
    }

    private <E extends ViewEvent> E told(Class<E> type, Runnable asked) {
        WorldLoopExtension.runInPass(asked);
        final ArgumentCaptor<E> event = ArgumentCaptor.forClass(type);
        verify(player).tell(event.capture());
        return event.getValue();
    }

    private static String hex(Consumer<PacketWriter> packet) {
        return written(out -> packet.accept(new PacketWriter(out)));
    }

    @Nested
    class Draw {
        @Test
        void draw_shouldTakeTheDyesAndTheFee() {
            has(12, 150);

            draw(STRONG);

            assertThat(symbols()).containsExactly(strong);
            assertThat(held(STRONG_DYE)).isEqualTo(2);
            assertThat(held(Inventory.ADENA_ID)).isEqualTo(50);
        }

        @ParameterizedTest(name = "{0} dyes and {1} adena")
        @CsvSource({"9, 100", "10, 99"})
        void draw_shouldTakeNothing_withoutTheWholePrice(long dyes, long adena) {
            has(dyes, adena);

            draw(STRONG);

            assertThat(symbols()).isEmpty();
            assertThat(held(STRONG_DYE)).isEqualTo(dyes);
            assertThat(held(Inventory.ADENA_ID)).isEqualTo(adena);
            verify(player).tell(MessageKey.THE_SYMBOL_CANNOT_BE_DRAWN);
        }

        @ParameterizedTest(name = "adena pending={0}")
        @ValueSource(booleans = {false, true})
        void draw_shouldTakeNothing_whenAMailInFlightReservedTheDyesOrTheAdena(boolean adenaPending) {
            has(10, 100);
            WorldLoopExtension.runInPass(() -> {
                final Item stack =
                        player.getInventory().getItemByItemId(adenaPending ? Inventory.ADENA_ID : STRONG_DYE);
                final IntList handle = IntList.of(stack.getObjectId());
                WorldPartition.pendingItems().reserve(handle);
                try {
                    HennaMerchant.draw(player, STRONG);
                } finally {
                    WorldPartition.pendingItems().release(handle);
                }
            });

            assertThat(symbols()).isEmpty();
            assertThat(held(STRONG_DYE)).isEqualTo(10);
            assertThat(held(Inventory.ADENA_ID)).isEqualTo(100);
        }

        @Test
        void draw_shouldTakeNothing_whenEverySlotIsTaken() {
            has(10, 100);
            drawn(strong, strong, strong);

            draw(STRONG);

            assertThat(symbols()).hasSize(3);
            assertThat(held(STRONG_DYE)).isEqualTo(10);
            verify(player).tell(MessageKey.NO_SLOT_EXISTS_TO_DRAW_THE_SYMBOL);
        }

        @ParameterizedTest(name = "the symbol {0}")
        @ValueSource(ints = {WISE, 99})
        void draw_shouldTakeNothing_forASymbolOfAnotherClassOrNoneAtAll(int symbol) {
            has(10, 100);

            draw(symbol);

            assertThat(symbols()).isEmpty();
            assertThat(held(Inventory.ADENA_ID)).isEqualTo(100);
        }
    }

    @Nested
    class Erase {
        @Test
        void erase_shouldGiveAPartOfTheDyesBack_forAFee() {
            has(0, 50);
            drawn(strong);

            erase(STRONG);

            assertThat(symbols()).isEmpty();
            assertThat(held(STRONG_DYE)).isEqualTo(5);
            assertThat(held(Inventory.ADENA_ID)).isZero();
        }

        @Test
        void erase_shouldLeaveTheSymbol_withoutTheFee() {
            has(0, 49);
            drawn(strong);

            erase(STRONG);

            assertThat(symbols()).containsExactly(strong);
            assertThat(held(STRONG_DYE)).isZero();
            assertThat(held(Inventory.ADENA_ID)).isEqualTo(49);
            verify(player).tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        }

        @Test
        void erase_shouldLeaveTheSymbol_whenAMailInFlightReservedTheAdena() {
            has(0, 50);
            drawn(strong);
            WorldLoopExtension.runInPass(() -> {
                final IntList handle = IntList.of(player.getInventory()
                        .getItemByItemId(Inventory.ADENA_ID)
                        .getObjectId());
                WorldPartition.pendingItems().reserve(handle);
                try {
                    HennaMerchant.erase(player, STRONG);
                } finally {
                    WorldPartition.pendingItems().release(handle);
                }
            });

            assertThat(symbols()).containsExactly(strong);
            assertThat(held(STRONG_DYE)).isZero();
        }

        @Test
        void erase_shouldGiveNothing_forASymbolThatIsNotDrawn() {
            has(0, 50);

            erase(STRONG);

            assertThat(held(STRONG_DYE)).isZero();
            assertThat(held(Inventory.ADENA_ID)).isEqualTo(50);
        }
    }

    /** The bytes for the client of High Five. */
    @Nested
    class Windows {
        private static final String PRICE =
                "14000000" + "5d110000" + "0a00000000000000" + "6400000000000000" + "01000000";
        private static final String GIVEN_BACK =
                "14000000" + "5d110000" + "0500000000000000" + "3200000000000000" + "01000000";
        private static final String ADENA = "3c00000000000000";

        @Test
        void offers_shouldNameThePrice() {
            has(1, 60);

            final var packet = new HennaEquipList(told(HennaOffersShown.class, () -> HennaMerchant.showOffers(player)));

            assertThat(hex(out -> packet.writeImpl(null, out)))
                    .isEqualTo("ee" + ADENA + "03000000" + "01000000" + PRICE);
        }

        @ParameterizedTest(name = "erased: {0}")
        @CsvSource({
            "false, 15000000 15 28000000 2a 2b000000 2a 19000000 19 1e000000 1e 0b000000 0b",
            "true, 15000000 15 28000000 26 2b000000 2c 19000000 19 1e000000 1e 0b000000 0b"
        })
        void preview_shouldCompareTheStats(boolean erased, String stats) {
            has(1, 60);

            final var packet = new HennaPreview(
                    told(HennaPreviewShown.class, () -> HennaMerchant.preview(player, STRONG, erased)));

            assertThat(hex(out -> packet.writeImpl(null, out)))
                    .isEqualTo((erased ? "e7" + GIVEN_BACK : "e4" + PRICE) + ADENA + stats.replace(" ", ""));
        }

        @Test
        void drawnOnes_shouldNameWhatTheyGiveBack() {
            has(1, 60);
            drawn(strong);

            final var packet = new HennaRemoveList(told(DrawnHennasShown.class, () -> HennaMerchant.showDrawn(player)));

            assertThat(hex(out -> packet.writeImpl(null, out)))
                    .isEqualTo("e6" + ADENA + "00000000" + "01000000" + GIVEN_BACK);
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.Henna;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.henna.repository.CharacterHenna;
import app.l2nx.highfive.henna.repository.CharacterHennaRepository;
import app.l2nx.highfive.henna.repository.HennaTable;
import app.l2nx.highfive.henna.view.HennasShown;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerHennaAdd;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerHennaRemove;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.stats.functions.AbstractFunction;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.groups.Tuple;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HennasTest {
    private static final UUID CHARACTER_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000001");
    private static final int STRONG = 20;
    private static final int STRONGER = 21;
    private static final int UNKNOWN = 99;
    private static final int DYE_ITEM = 4445;

    private final Henna strong = henna(STRONG, 3);
    private final Henna stronger = henna(STRONGER, 4);
    private final CharacterHennaRepository rows = mock(CharacterHennaRepository.class);
    private final HennaTable table = new HennaTable(rows);
    private final Hennas hennas = new Hennas(table);
    private final HennaData data = mock(HennaData.class);
    private final ClientPort port = mock(ClientPort.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Player player = mock(Player.class);
    private MockedStatic<HennaData> hennaData;

    private static Henna henna(int dye, int strength) {
        final Henna henna = new Henna(new StatSet(Map.of(
                "dyeId", dye,
                "dyeItemId", DYE_ITEM,
                "str", strength,
                "con", -1,
                "wear_fee", 100,
                "wear_count", 10,
                "cancel_fee", 50,
                "cancel_count", 5)));
        henna.setWearClassIds(List.of(PlayerClass.WARRIOR, PlayerClass.GLADIATOR));
        return henna;
    }

    private static CharacterHenna row(int classIndex, int slot, int dye) {
        return CharacterHenna.builder()
                .id(CharacterHenna.Key.builder()
                        .characterId(CHARACTER_ID)
                        .classIndex(classIndex)
                        .slot(slot)
                        .build())
                .hennaId(dye)
                .build();
    }

    @BeforeEach
    void setUp() {
        when(data.getHenna(STRONG)).thenReturn(strong);
        when(data.getHenna(STRONGER)).thenReturn(stronger);
        hennaData = mockStatic(HennaData.class);
        hennaData.when(HennaData::getInstance).thenReturn(data);
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
        when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        when(player.getPort()).thenReturn(port);
        when(player.getInventory()).thenReturn(inventory);
    }

    @AfterEach
    void tearDown() {
        hennaData.close();
    }

    private void load(CharacterHenna... saved) {
        when(rows.findAllByCharacterId(CHARACTER_ID)).thenReturn(List.of(saved));
        hennas.loaded(player, SavedRows.read(List.of(table), CHARACTER_ID));
    }

    @Nested
    class Rows {
        @Test
        void rows_shouldBeThoseThatWereLoaded_withTheDyesTheDatapackNoLongerKnows() {
            WorldLoopExtension.runInPass(() -> {
                load(row(0, 1, STRONG), row(0, 3, UNKNOWN), row(2, 2, STRONGER));

                assertThat(table.rows(player))
                        .containsExactlyInAnyOrder(row(0, 1, STRONG), row(0, 3, UNKNOWN), row(2, 2, STRONGER));
                assertThat(hennas.drawnOn(player)).containsExactly(strong);
            });
        }

        // A save that took a missing component for an empty one would delete the rows.
        @Test
        void rows_shouldFail_whenTheComponentIsMissing() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> table.rows(player)))
                    .hasStackTraceContaining("NullPointerException");
        }

        @Test
        void classRemoved_shouldForgetTheRowsOfThisClassOnly() {
            WorldLoopExtension.runInPass(() -> {
                load(row(0, 1, STRONG), row(2, 2, STRONGER));

                hennas.classRemoved(player, 2);

                assertThat(table.rows(player)).containsExactly(row(0, 1, STRONG));
            });
        }
    }

    @Nested
    class DrawAndErase {
        @Test
        void draw_shouldTakeTheFirstFreeSlot() {
            WorldLoopExtension.runInPass(() -> {
                load(row(0, 1, STRONG), row(0, 3, STRONG));

                hennas.draw(player, stronger);

                assertThat(table.rows(player)).contains(row(0, 2, STRONGER));
                assertThat(hennas.freeSlots(player)).isZero();
            });
        }

        @Test
        void erase_shouldFreeTheSlotAndGiveDyesBackForAFee() {
            WorldLoopExtension.runInPass(() -> {
                load(row(0, 1, STRONG), row(0, 2, STRONGER));

                hennas.erase(player, strong);

                assertThat(table.rows(player)).containsExactly(row(0, 2, STRONGER));
            });
            verify(inventory).addItem(ItemProcessType.RESTORE, DYE_ITEM, 5, player, null);
            verify(player).reduceAdena(ItemProcessType.FEE, 50, player, false);
        }

        @Test
        void drawAndErase_shouldTellTheScriptsWhichOfTheTwoHappened() {
            final EventDispatcher events = mock(EventDispatcher.class);
            when(events.hasListener(any(), eq(player))).thenReturn(true);
            try (MockedStatic<EventDispatcher> dispatcher = mockStatic(EventDispatcher.class)) {
                dispatcher.when(EventDispatcher::getInstance).thenReturn(events);
                WorldLoopExtension.runInPass(() -> {
                    load();
                    hennas.draw(player, strong);
                    verify(events).notifyEventAsync(new OnPlayerHennaAdd(player, strong), player);

                    hennas.erase(player, strong);
                    verify(events).notifyEventAsync(new OnPlayerHennaRemove(player, strong), player);
                });
            }
        }

        @ParameterizedTest
        @CsvSource({"FIGHTER, 0", "WARRIOR, 2", "GLADIATOR, 3"})
        void freeSlots_shouldGrowWithTheClassTransfers(PlayerClass playerClass, int expected) {
            when(player.getPlayerClass()).thenReturn(playerClass);
            WorldLoopExtension.runInPass(() -> {
                load();
                assertThat(hennas.freeSlots(player)).isEqualTo(expected);
            });
        }
    }

    @Nested
    class Bonus {
        @Test
        void bonus_shouldBeCappedAndShownAsGiven() {
            WorldLoopExtension.runInPass(() -> load(row(0, 1, STRONG), row(0, 2, STRONGER)));

            assertThat(given()).containsExactlyInAnyOrder(tuple(Stat.STAT_STR, 5.0), tuple(Stat.STAT_CON, -2.0));
            assertThat(WorldLoopExtension.callInPass(() -> hennas.shown(player)))
                    .isEqualTo(HennasShown.builder()
                            .str(5)
                            .con(-2)
                            .dyes(List.of(STRONG, STRONGER))
                            .build());
        }

        @Test
        void classChanged_shouldExchangeTheBonusOfTheOldClass() {
            WorldLoopExtension.runInPass(() -> {
                load(row(0, 1, STRONG), row(1, 1, STRONGER));
                clearInvocations(player);
                when(player.getClassIndex()).thenReturn(1);

                hennas.classChanged(player);
            });

            assertThat(given()).contains(tuple(Stat.STAT_STR, 4.0));
        }

        @Test
        void classChanged_shouldLeaveThePlayerWithoutABonus_whenItFails() {
            WorldLoopExtension.runInPass(() -> {
                load(row(0, 1, STRONG), row(1, 1, STRONGER));
                clearInvocations(player);
                when(player.getClassIndex()).thenReturn(1);
                when(data.getHenna(STRONGER)).thenThrow(new IllegalStateException("bad henna"));

                assertThatThrownBy(() -> hennas.classChanged(player)).hasMessage("bad henna");
            });

            assertThat(given()).isEmpty();
        }

        @Test
        void classChanged_shouldEraseWhatTheNewClassMayNotWear() {
            WorldLoopExtension.runInPass(() -> {
                load(row(0, 1, STRONG));
                when(player.getPlayerClass()).thenReturn(PlayerClass.PALADIN);

                hennas.classChanged(player);

                assertThat(table.rows(player)).isEmpty();
            });
            verify(inventory).addItem(eq(ItemProcessType.RESTORE), eq(DYE_ITEM), eq(5L), eq(player), any());
        }

        @Test
        void classChanged_shouldEraseSeveralAtOnce_withoutABonusInBetween() {
            WorldLoopExtension.runInPass(() -> {
                load(row(0, 1, STRONG), row(0, 2, STRONGER));
                when(player.getPlayerClass()).thenReturn(PlayerClass.PALADIN);
                clearInvocations(player);

                hennas.classChanged(player);
            });

            final ArgumentCaptor<List<AbstractFunction>> functions = ArgumentCaptor.captor();
            verify(player, atLeastOnce()).replaceStatFuncs(eq(hennas), functions.capture());
            assertThat(functions.getAllValues())
                    .extracting(given -> given.stream()
                            .filter(function -> function.getStat() == Stat.STAT_STR)
                            .mapToDouble(AbstractFunction::getValue)
                            .sum())
                    .containsExactly(5.0, 0.0);
        }

        private List<Tuple> given() {
            final ArgumentCaptor<List<AbstractFunction>> functions = ArgumentCaptor.captor();
            verify(player, atLeastOnce()).replaceStatFuncs(eq(hennas), functions.capture());
            return functions.getValue().stream()
                    .map(function -> tuple(function.getStat(), function.getValue()))
                    .toList();
        }
    }
}

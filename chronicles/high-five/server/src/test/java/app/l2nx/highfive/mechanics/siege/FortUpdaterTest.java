/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.residence.FortressSettings;
import java.util.ArrayList;
import java.util.List;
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
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.FORTRESS")
@ResourceLock(WorldLoopExtension.LOCK)
class FortUpdaterTest {
    private static final long FEE = 25_000;

    private final HeldItems items = new HeldItems();
    private final Fort fort = mock(Fort.class);
    private final Clan clan = mock(Clan.class);
    private final ItemContainer warehouse = items.warehouse(clan);
    private final Castle castle = mock(Castle.class);

    private final ChangedSetting<FortressSettings> settings =
            ChangedSetting.of(GameSettings.FORTRESS, "tribute=" + FEE);

    @BeforeEach
    void contractedFort() {
        when(fort.getOwnerClan()).thenReturn(clan);
        when(fort.getFortState()).thenReturn(2);
        when(fort.getContractedCastle()).thenReturn(castle);
    }

    @AfterEach
    void tearDown() {
        settings.close();
        items.close();
    }

    @Nested
    class PeriodicUpdate {
        @Test
        void run_shouldPayTheFeeToTheCastle_inOneMove() {
            final List<String> actual = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> items.hold(warehouse, items.adena(), FEE));
            doAnswer(call -> {
                        actual.add("fee taken, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return call.callRealMethod();
                    })
                    .when(warehouse)
                    .destroyItemByItemId(eq(ItemProcessType.FEE), eq(Inventory.ADENA_ID), eq(FEE), any(), any());
            doAnswer(_ -> {
                        WorldPartition.writeBehind().join(new UUID(0, 2));
                        return actual.add("fee paid, moving "
                                + WorldPartition.writeBehind().isMoving());
                    })
                    .when(castle)
                    .deposit(anyLong());

            final UUID fortId = new UUID(0, 1);
            when(fort.getPersistentId()).thenReturn(fortId);

            final boolean suppliesSavedWithTheFee = WorldLoopExtension.callInPass(() -> {
                new FortUpdater(fort, clan, FortUpdaterType.PERIODIC_UPDATE).run();
                return WorldPartition.writeBehind().isLinked(fortId);
            });

            assertThat(actual).containsExactly("fee taken, moving true", "fee paid, moving true");
            assertThat(suppliesSavedWithTheFee).isTrue();
        }

        @Test
        void run_shouldPayTheCastleNothing_whenTheFeeWasNotTaken() {
            WorldLoopExtension.runInPass(() -> new FortUpdater(fort, clan, FortUpdaterType.PERIODIC_UPDATE).run());

            verify(castle, never()).deposit(anyLong());
            verify(fort, never()).raiseSupplyLeveL();
            verify(fort).setFortState(1, 0);
        }

        @Test
        void run_shouldKeepTheContract_whenTheConfiguredFeeIsZero() {
            settings.to("tribute=0");

            WorldLoopExtension.runInPass(() -> new FortUpdater(fort, clan, FortUpdaterType.PERIODIC_UPDATE).run());

            verify(fort).raiseSupplyLeveL();
            verify(fort, never()).setFortState(anyInt(), anyInt());
        }
    }

    @Nested
    class MaxOwnTime {
        private static final int EIGHT_DAYS = 8 * 86_400;

        /** The timer was set while there was an end; a reload took the end away. */
        @ParameterizedTest(name = "held for {0}")
        @CsvSource({"7d, 1", "9d, 0", "0s, 0"})
        void run_shouldFreeOnlyAFortressHeldTooLong(String heldFor, int freed) {
            settings.to("held-for=" + heldFor);
            when(fort.getOwnedTime()).thenReturn(EIGHT_DAYS);

            WorldLoopExtension.runInPass(() -> new FortUpdater(fort, clan, FortUpdaterType.MAX_OWN_TIME).run());

            verify(fort, times(freed)).removeOwner();
        }
    }
}

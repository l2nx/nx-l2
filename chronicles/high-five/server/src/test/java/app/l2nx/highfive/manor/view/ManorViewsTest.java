/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.manor.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ManorViewsTest {
    private static final int CASTLE = 3;
    private static final int SEED = 81;
    private static final int CROP = 82;
    private static final int OTHER_CROP = 83;
    private static final SeedTraits TRAITS = new SeedTraits(5, 101, 102);

    private final CastleManorManager manor = mock(CastleManorManager.class);
    private final Player player = mock(Player.class);
    private final MockedStatic<CastleManorManager> manors = mockStatic(CastleManorManager.class);

    @BeforeEach
    void aManorWithOneSeed() {
        manors.when(CastleManorManager::getInstance).thenReturn(manor);
        final Seed seed = mock(Seed.class);
        when(seed.getSeedId()).thenReturn(SEED);
        when(seed.getCropId()).thenReturn(CROP);
        when(seed.getLevel()).thenReturn(5);
        when(seed.getReward(1)).thenReturn(101);
        when(seed.getReward(2)).thenReturn(102);
        when(seed.getSeedLimit()).thenReturn(10);
        when(seed.getSeedReferencePrice()).thenReturn(11);
        when(seed.getSeedMinPrice()).thenReturn(12);
        when(seed.getSeedMaxPrice()).thenReturn(13);
        when(seed.getCropLimit()).thenReturn(20);
        when(seed.getCropReferencePrice()).thenReturn(21);
        when(seed.getCropMinPrice()).thenReturn(22);
        when(seed.getCropMaxPrice()).thenReturn(23);
        when(manor.getSeed(SEED)).thenReturn(seed);
        when(manor.getSeedByCrop(CROP)).thenReturn(seed);
        when(manor.getCrops()).thenReturn(List.of(seed));
        when(manor.getSeedsForCastle(CASTLE)).thenReturn(Set.of(seed));
    }

    @AfterEach
    void closeManors() {
        manors.close();
    }

    @Test
    void seedsForSale_shouldLeaveOutWhatIsSoldOutOrHasNoPrice() {
        WorldLoopExtension.runInPass(() -> {
            when(player.getAdena()).thenReturn(1_000L);
            when(manor.getSeedProduction(CASTLE, false))
                    .thenReturn(List.of(
                            new SeedProduction(SEED, 4, 50, 9),
                            new SeedProduction(SEED + 100, 0, 50, 9),
                            new SeedProduction(SEED + 200, 4, 0, 9)));

            assertThat(SeedsForSaleShown.of(player, CASTLE))
                    .isEqualTo(new SeedsForSaleShown(1_000, CASTLE, List.of(new SeedsForSaleShown.Offer(SEED, 4, 50))));
        });
    }

    @Test
    void cropsToSell_shouldShowTheDemand_whereTheManorStillBuys() {
        WorldLoopExtension.runInPass(() -> {
            final PlayerInventory inventory = mock(PlayerInventory.class);
            when(player.getInventory()).thenReturn(inventory);
            final Item crops = mock(Item.class);
            when(crops.getObjectId()).thenReturn(7);
            when(crops.getId()).thenReturn(CROP);
            when(crops.getCount()).thenReturn(6L);
            when(inventory.getItemByItemId(CROP)).thenReturn(crops);
            when(manor.getCropIds()).thenReturn(Set.of(CROP, OTHER_CROP));
            when(manor.getCropProcure(CASTLE, CROP, false)).thenReturn(new CropProcure(CROP, 4, 2, 9, 50));

            assertThat(CropsToSellShown.of(player, CASTLE).rows())
                    .containsExactly(
                            new CropsToSellShown.Row(7, CROP, TRAITS, new CropsToSellShown.Demand(4, 50, 2), 6));

            when(manor.getCropProcure(CASTLE, CROP, false)).thenReturn(new CropProcure(CROP, 0, 2, 9, 50));
            assertThat(CropsToSellShown.of(player, CASTLE).rows())
                    .containsExactly(new CropsToSellShown.Row(7, CROP, TRAITS, null, 6));
        });
    }

    @Test
    void theNextPeriod_shouldBeShown_onceItIsApproved() {
        WorldLoopExtension.runInPass(() -> {
            when(manor.getSeedProduction(CASTLE, true)).thenReturn(List.of(new SeedProduction(SEED, 4, 50, 9)));
            when(manor.getCropProcure(CASTLE, true)).thenReturn(List.of(new CropProcure(CROP, 4, 2, 9, 50)));

            assertThat(SeedProductionShown.of(CASTLE, true, false).rows()).isEmpty();
            assertThat(CropProcurementShown.of(CASTLE, true, false).rows()).isEmpty();

            when(manor.isManorApproved()).thenReturn(true);
            assertThat(SeedProductionShown.of(CASTLE, true, false).rows())
                    .containsExactly(new SeedProductionShown.Row(SEED, 4, 9, 50, TRAITS));
            assertThat(CropProcurementShown.of(CASTLE, true, false).rows())
                    .containsExactly(new CropProcurementShown.Row(CROP, 4, 9, 50, 2, TRAITS));
        });
    }

    /** The client names the castle, so it may name one that does not exist. */
    @Test
    void aCastleWithoutAManor_shouldShowNothing() {
        WorldLoopExtension.runInPass(() -> {
            when(manor.getSeedProduction(99, false)).thenReturn(List.of());
            when(manor.getCropProcure(99, false)).thenReturn(List.of());

            assertThat(SeedProductionShown.of(99, false, false).rows()).isEmpty();
            assertThat(CropProcurementShown.of(99, false, false).rows()).isEmpty();
        });
    }

    @Test
    void basics_shouldBeThoseOfEverySeed() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(ManorBasicsShown.of(true))
                    .isEqualTo(new ManorBasicsShown(true, List.of(new ManorBasicsShown.Row(CROP, 11, 21, TRAITS))));
        });
    }

    @Test
    void plans_shouldShowWhatStartedInEachPeriod() {
        WorldLoopExtension.runInPass(() -> {
            when(manor.getSeedProduct(CASTLE, SEED, false)).thenReturn(new SeedProduction(SEED, 4, 50, 9));
            when(manor.getCropProcure(CASTLE, CROP, true)).thenReturn(new CropProcure(CROP, 4, 2, 8, 60));

            assertThat(SeedPlanShown.of(CASTLE).rows())
                    .containsExactly(
                            new SeedPlanShown.Row(SEED, TRAITS, 10, 11, 12, 13, new SeedPlanShown.Sale(9, 50), null));
            assertThat(CropPlanShown.of(CASTLE).rows())
                    .containsExactly(new CropPlanShown.Row(
                            CROP, TRAITS, 20, 22, 23, null, new CropPlanShown.Purchase(8, 60, 2)));
        });
    }

    @Test
    void buyers_shouldBeTheManorsThatStillBuy_byTheirCastle() {
        WorldLoopExtension.runInPass(() -> {
            final CastleManager castles = mock(CastleManager.class);
            final List<Castle> all = List.of(castle(5), castle(CASTLE), castle(4));
            when(castles.getCastles()).thenReturn(all);
            when(manor.getCropProcure(CASTLE, CROP, false)).thenReturn(new CropProcure(CROP, 4, 2, 9, 50));
            when(manor.getCropProcure(4, CROP, false)).thenReturn(new CropProcure(CROP, 0, 2, 9, 50));
            when(manor.getCropProcure(5, CROP, false)).thenReturn(new CropProcure(CROP, 6, 1, 9, 70));

            try (MockedStatic<CastleManager> managers = mockStatic(CastleManager.class)) {
                managers.when(CastleManager::getInstance).thenReturn(castles);

                assertThat(CropBuyersShown.of(CROP).rows())
                        .containsExactly(
                                new CropBuyersShown.Row(CASTLE, 4, 50, 2), new CropBuyersShown.Row(5, 6, 70, 1));
            }
        });
    }

    private static Castle castle(int id) {
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(id);
        return castle;
    }
}

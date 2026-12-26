/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clan.ClanGrowth;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.subclass.ClassMasterTerms.Offer;
import java.util.List;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClassMasterServicesTest {
    private static final int BOOK_OF_GIANTS = 6622;
    private static final int DUELIST = PlayerClass.DUELIST.getId();
    private static final Offer OFFER = Offer.builder()
            .name("Third class")
            .groups(List.of(CategoryType.THIRD_CLASS_GROUP))
            .cost(List.of(Items.adena(300), Items.item(Inventory.ANCIENT_ADENA_ID, 20)))
            .rewards(List.of(Items.item(BOOK_OF_GIANTS, 2)))
            .build();

    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 20, 1_000_000);
    private final ClassMasterServices services = new ClassMasterServices(new Items());

    private MockedStatic<ClassTransfers> transfers;
    private MockedStatic<RankChanges> ranks;

    @BeforeEach
    void holdAdena() {
        transfers = mockStatic(ClassTransfers.class);
        ranks = mockStatic(RankChanges.class);
        items.template(BOOK_OF_GIANTS, "is_stackable", true);
        WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), items.adena(), 1_000));
    }

    @AfterEach
    void restore() {
        ranks.close();
        transfers.close();
        items.close();
    }

    private void holdAncientAdena(long count) {
        WorldLoopExtension.runInPass(() -> items.hold(
                player.getInventory(), items.template(Inventory.ANCIENT_ADENA_ID, "is_stackable", true), count));
    }

    private List<Long> bag() {
        return WorldLoopExtension.callInPass(() -> List.of(
                player.getInventory().getInventoryItemCount(Inventory.ADENA_ID, -1),
                player.getInventory().getInventoryItemCount(Inventory.ANCIENT_ADENA_ID, -1),
                player.getInventory().getInventoryItemCount(BOOK_OF_GIANTS, -1)));
    }

    private boolean transfer(Offer offer) {
        return WorldLoopExtension.callInPass(() -> services.transfer(player, DUELIST, offer));
    }

    @Nested
    class Transfer {
        @Test
        void transfer_shouldTakeNothing_whenPartOfTheCostIsMissing() {
            holdAncientAdena(19);

            assertThat(transfer(OFFER.toBuilder().noble(true).build())).isFalse();

            assertThat(bag()).containsExactly(1_000L, 19L, 0L);
            transfers.verifyNoInteractions();
            ranks.verifyNoInteractions();
            verify(player, never()).broadcastUserInfo();
        }

        @Test
        void transfer_shouldTakeTheCost_andGiveTheRewardsAsWritten() {
            holdAncientAdena(50);

            assertThat(transfer(OFFER)).isTrue();

            assertThat(bag()).containsExactly(700L, 30L, 2L);
            transfers.verify(() -> ClassTransfers.transfer(player, DUELIST));
            ranks.verifyNoInteractions();
            verify(player).broadcastUserInfo();
        }

        @Test
        void transfer_shouldCostNothing_withoutAnOffer() {
            assertThat(transfer(null)).isTrue();

            assertThat(bag()).containsExactly(1_000L, 0L, 0L);
            transfers.verify(() -> ClassTransfers.transfer(player, DUELIST));
        }

        @ParameterizedTest(name = "noble {0}, hero {1}")
        @CsvSource({"true, false", "false, true", "true, true"})
        void transfer_shouldGiveTheRanksOfTheOffer(boolean noble, boolean hero) {
            holdAncientAdena(20);

            assertThat(transfer(OFFER.toBuilder().noble(noble).hero(hero).build()))
                    .isTrue();

            ranks.verify(() -> RankChanges.setNoble(player, true), times(noble ? 1 : 0));
            ranks.verify(() -> RankChanges.setHero(player, true), times(hero ? 1 : 0));
        }
    }

    @Nested
    class MakeNoble {
        @Test
        void makeNoble_shouldShowTheRankToAll() {
            WorldLoopExtension.runInPass(() -> services.makeNoble(player));

            ranks.verify(() -> RankChanges.setNoble(player, true));
            verify(player).broadcastUserInfo();
        }
    }

    @Nested
    class RaiseClan {
        @Test
        void raiseClan_shouldGiveOneLevel_andShowItToTheMembers() {
            final Clan clan = mock(Clan.class);
            when(clan.getLevel()).thenReturn(5);

            try (MockedStatic<ClanGrowth> growth = mockStatic(ClanGrowth.class)) {
                WorldLoopExtension.runInPass(() -> services.raiseClan(clan));

                growth.verify(() -> ClanGrowth.changeLevel(clan, 6));
            }
            verify(clan).broadcastClanStatus();
        }
    }
}

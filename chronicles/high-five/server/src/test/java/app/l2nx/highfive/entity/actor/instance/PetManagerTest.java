/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PetStat;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import java.time.Instant;
import java.util.ArrayList;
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
class PetManagerTest {
    private static final int MANAGER = 30_731;
    private static final int WOLF = 2_375;
    private static final int GREAT_WOLF = 9_882;
    private static final int WOLF_NPC = 12_077;
    private static final int GREAT_WOLF_NPC = 16_025;
    /** The experience of level {@code n} is a thousand times {@code n}. */
    private static final long A_LEVEL = 1_000;

    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000_000);
    private final PetManager manager = mock(PetManager.class, CALLS_REAL_METHODS);
    private final Pet oldPet = pet();
    private final Pet newPet = pet();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private int spawnedFrom;

    @BeforeEach
    void comeToTheManager() {
        doReturn(MANAGER).when(manager).getId();
        items.template(WOLF);
        items.template(GREAT_WOLF);
        final PetDataTable table = mock(PetDataTable.class);
        final PetData wolf = petOf(WOLF_NPC);
        final PetData greatWolf = petOf(GREAT_WOLF_NPC);
        when(table.getPetDataByItemId(WOLF)).thenReturn(wolf);
        when(table.getPetDataByItemId(GREAT_WOLF)).thenReturn(greatWolf);
        mocked(PetDataTable.class).when(PetDataTable::getInstance).thenReturn(table);
        mocked(NpcData.class).when(NpcData::getInstance).thenReturn(mock(NpcData.class));
        mocked(HtmCache.class).when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        mocked(Health.class);
        mocked(RefusalLog.class);
        mocked(Pet.class).when(() -> Pet.spawnPet(any(), any(), any())).thenAnswer(call -> {
            spawnedFrom = call.<Item>getArgument(2).getId();
            return newPet;
        });
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
        items.close();
    }

    private <T> MockedStatic<T> mocked(Class<T> type) {
        final MockedStatic<T> bridge = mockStatic(type);
        statics.add(bridge);
        return bridge;
    }

    private static PetData petOf(int npcId) {
        final PetData data = mock(PetData.class);
        when(data.getNpcId()).thenReturn(npcId);
        return data;
    }

    private static Pet pet() {
        final Pet pet = mock(Pet.class);
        final PetStat stat = mock(PetStat.class);
        when(pet.getStat()).thenReturn(stat);
        when(pet.asPet()).thenReturn(pet);
        when(stat.getExpForLevel(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) * A_LEVEL);
        return pet;
    }

    private Item hold(int itemId, int enchant) {
        return WorldLoopExtension.callInPass(() -> {
            final Item item = items.hold(player.getInventory(), items.template(itemId), 1);
            item.setEnchantLevel(enchant);
            return item;
        });
    }

    private long count(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    private void ask(String command) {
        WorldLoopExtension.runInPass(() -> manager.onBypassFeedback(player, command));
    }

    @Nested
    class Evolution {
        private void walkWith(int npcId, int level, long exp) {
            final Item collar = hold(WOLF, 0);
            when(player.hasPet()).thenReturn(true);
            when(player.getSummon()).thenReturn(oldPet);
            when(oldPet.getId()).thenReturn(npcId);
            when(oldPet.getName()).thenReturn("Rex");
            when(oldPet.getStat().getLevel()).thenReturn((byte) level);
            when(oldPet.getStat().getExp()).thenReturn(exp);
            doAnswer(_ -> ItemTransfers.take(ItemProcessType.FEE, player, collar, 1, null))
                    .when(oldPet)
                    .destroyControlItem(any(), anyBoolean());
        }

        @ParameterizedTest(name = "experience {0} becomes {1}")
        @CsvSource({"60000, 60000", "54000, 55000"})
        void pet_shouldKeepItsNameAndExperience_onANewCollar(long exp, long kept) {
            walkWith(WOLF_NPC, 55, exp);

            ask("evolve 1");

            assertThat(List.of(count(WOLF), count(GREAT_WOLF))).containsExactly(0L, 1L);
            assertThat(spawnedFrom).isEqualTo(GREAT_WOLF);
            verify(oldPet).unSummon(player);
            verify(newPet.getStat()).addExp(kept);
            verify(newPet).setName("Rex");
            verify(player).setPet(newPet);
        }

        @ParameterizedTest(name = "pet {0} of level {1}, dead: {2}")
        @CsvSource({"12077, 54, false", "12077, 55, true", "16025, 80, false"})
        void pet_shouldStayAsItIs(int npcId, int level, boolean dead) {
            walkWith(npcId, level, 60_000);
            when(oldPet.isAlikeDead()).thenReturn(dead);

            ask("evolve 1");

            assertThat(List.of(count(WOLF), count(GREAT_WOLF))).containsExactly(1L, 0L);
            verify(oldPet, never()).unSummon(any());
        }

        @Test
        void collar_shouldNotEvolve_withoutItsPet() {
            hold(WOLF, 80);

            ask("evolve 1");

            assertThat(List.of(count(WOLF), count(GREAT_WOLF))).containsExactly(1L, 0L);
        }
    }

    @Nested
    class Return {
        /** The enchantment of the collar is the level of its pet. */
        @ParameterizedTest(name = "a pet of level {0} comes back with {1}")
        @CsvSource({"70, 70000", "0, 55000"})
        void pet_shouldComeBackWithItsLevel(int enchant, long exp) {
            hold(WOLF, enchant);

            restore();

            assertThat(List.of(count(WOLF), count(GREAT_WOLF))).containsExactly(0L, 1L);
            verify(newPet.getStat()).addExp(exp);
            verify(player).setPet(newPet);
        }

        @ParameterizedTest(name = "experience {0} becomes {1}")
        @CsvSource({"80990, 80990", "54000, 55000"})
        void petKeptOnItsCollar_shouldComeBackWithItsNameAndExperience(long exp, long kept) {
            final Item collar = hold(WOLF, 80);
            WorldLoopExtension.runInPass(() -> collar.setPet(PetEntity.builder()
                    .name("Rex")
                    .level(80)
                    .exp(exp)
                    .currentHp(1)
                    .build()));

            restore();

            verify(newPet.getStat()).addExp(kept);
            verify(newPet).setName("Rex");
        }

        @Test
        void pet_shouldNotComeBack_whileItIsDead() {
            final Item collar = hold(WOLF, 80);
            WorldLoopExtension.runInPass(() -> collar.setPet(PetEntity.builder()
                    .name("Rex")
                    .level(80)
                    .exp(80_990)
                    .diedAt(Instant.EPOCH)
                    .build()));

            restore();

            assertThat(List.of(count(WOLF), count(GREAT_WOLF))).containsExactly(1L, 0L);
            verify(player, never()).setPet(any());
        }

        @Test
        void pet_shouldNotComeBack_withoutItsCollar() {
            restore();

            assertThat(count(GREAT_WOLF)).isZero();
            verify(player, never()).setPet(any());
        }

        private void restore() {
            WorldLoopExtension.runInPass(() -> PetManager.doRestore(player, manager, WOLF, GREAT_WOLF, 55));
        }
    }

    @ParameterizedTest(name = "with {0} coupons: {2} collars and {1} coupons")
    @CsvSource({"2, 1, 1", "0, 0, 0"})
    void coupon_shouldBuyOneCollar(int held, long left, long bought) {
        items.template(6_650);
        final var coupon = items.template(7_585, "is_stackable", true);
        if (held > 0) {
            WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), coupon, held));
        }

        ask("exchange 1");

        assertThat(List.of(count(7_585), count(6_650))).containsExactly(left, bought);
    }
}

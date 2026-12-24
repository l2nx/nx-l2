/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PetStat;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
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
class PetReturnTest {
    private static final int EVOLVED = 10_307;
    private static final int GREAT_WOLF = 9_882;

    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000_000);

    @AfterEach
    void close() {
        items.close();
    }

    @ParameterizedTest(name = "a summon out: {0}, mounted: {1}")
    @CsvSource({"false, false, 0, 1", "true, false, 1, 0", "false, true, 1, 0"})
    void doRestore_shouldAskWhatAnySummoningAsks(boolean summon, boolean mounted, long evolved, long returned) {
        when(player.hasSummon()).thenReturn(summon);
        when(player.isMounted()).thenReturn(mounted);
        items.template(GREAT_WOLF);
        final PetData data = mock(PetData.class);
        when(data.getNpcId()).thenReturn(16_025);
        final PetDataTable table = mock(PetDataTable.class);
        when(table.getPetDataByItemId(anyInt())).thenReturn(data);
        final Pet pet = mock(Pet.class);
        final PetStat stat = mock(PetStat.class);
        when(pet.getStat()).thenReturn(stat);

        final List<Long> held;
        try (MockedStatic<PetDataTable> pets = mockStatic(PetDataTable.class);
                MockedStatic<NpcData> npcs = mockStatic(NpcData.class);
                MockedStatic<Pet> spawns = mockStatic(Pet.class);
                MockedStatic<Health> _ = mockStatic(Health.class)) {
            pets.when(PetDataTable::getInstance).thenReturn(table);
            npcs.when(NpcData::getInstance).thenReturn(mock(NpcData.class));
            spawns.when(() -> Pet.spawnPet(any(), any(), any())).thenReturn(pet);
            held = WorldLoopExtension.callInPass(() -> {
                items.hold(player.getInventory(), items.template(EVOLVED), 1);
                PetManager.doRestore(player, mock(PetManager.class), EVOLVED, GREAT_WOLF, 55);
                return List.of(
                        player.getInventory().getInventoryItemCount(EVOLVED, -1),
                        player.getInventory().getInventoryItemCount(GREAT_WOLF, -1));
            });
        }

        assertThat(held).containsExactly(evolved, returned);
    }
}

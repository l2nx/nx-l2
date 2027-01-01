/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.conditions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.teleport.ArrivalProtection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ConditionPlayerCanSummonTest {
    private static final int PLAYER = 268_480_001;
    private static final int COLLAR = 268_480_002;

    private final Player player = mock(Player.class);
    private CharSummonTable table;

    @BeforeEach
    void enter() {
        when(player.getObjectId()).thenReturn(PLAYER);
        when(player.controller()).thenReturn(player);
        table = new CharSummonTable(mock(PetRepository.class), mock(CharacterSummonRepository.class));
    }

    @Test
    void servitorThatMissedItsReturn_shouldNotKeepThePlayerFromCallingAnother() {
        final Servitor servitor = mock(Servitor.class);
        when(servitor.getOwner()).thenReturn(player);
        when(servitor.getReferenceSkill()).thenReturn(1129);
        when(servitor.getLifeTimeRemaining()).thenReturn(60_000);
        WorldLoopExtension.runInPass(() -> table.saveSummon(servitor));

        assertThat(maySummon()).isTrue();
    }

    @Test
    void petThatMissedItsReturn_shouldNotKeepThePlayerFromCallingAnother() {
        WorldLoopExtension.runInPass(() -> table.setPetRestored(player, COLLAR, true));

        assertThat(maySummon()).isTrue();
    }

    @Test
    void player_shouldNotSummon_duringTheProtectionAfterTheLogin() {
        WorldLoopExtension.runInPass(() -> ArrivalProtection.SPAWN.begin(player));

        assertThat(maySummon()).isFalse();
    }

    @ParameterizedTest(name = "a summon out: {0}, mounted: {1}, on a flying mount: {2}")
    @CsvSource({"true, false, false", "false, true, false", "false, false, true"})
    void player_shouldNotSummon_besideASummonOrOnAMount(boolean summon, boolean mounted, boolean flying) {
        when(player.hasSummon()).thenReturn(summon);
        when(player.isMounted()).thenReturn(mounted);
        when(player.isFlyingMounted()).thenReturn(flying);

        assertThat(maySummon()).isFalse();
    }

    private boolean maySummon() {
        return WorldLoopExtension.callInPass(
                () -> new ConditionPlayerCanSummon(true).testImpl(player, null, null, null));
    }
}

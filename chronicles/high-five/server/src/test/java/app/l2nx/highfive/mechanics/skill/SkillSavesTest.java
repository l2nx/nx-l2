/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({WorldLoopExtension.class, ClockBridgeExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock(ClockBridgeExtension.LOCK)
class SkillSavesTest {
    @Test
    void dropWaiting_shouldDropTheSkillFromTheSavesOfEveryClass() {
        final Player player = mock(Player.class);
        final CharacterSkillSave kept = reuse(1, 1324);

        final List<CharacterSkillSave> actual = WorldLoopExtension.callInPass(() -> {
            SkillSaves.load(player, Map.of(0, List.of(reuse(0, 2510)), 1, List.of(reuse(1, 2510), kept)), null);
            SkillSaves.dropWaiting(player, 2510);
            return SkillSaves.rows(player, 0);
        });

        assertThat(actual).containsExactly(kept);
    }

    private static CharacterSkillSave reuse(int classIndex, int skillId) {
        return CharacterSkillSave.builder()
                .id(new CharacterSkillSave.Key(UUID.randomUUID(), classIndex, skillId, 1))
                .restoreType(SkillRestoreType.REUSE)
                .reuseDelayMs(86_400_000)
                .buffOrder(1)
                .build();
    }
}

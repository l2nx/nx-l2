/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.repository.pet.model.CharacterSummonSkillSave;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SummonEffectTableTest {
    @Test
    void forgetClass_shouldForgetTheServitorEffectsOfThatClassOnly() {
        final SummonEffectTable table = new SummonEffectTable();
        final Player owner = mock(Player.class);
        final Skill buff = mock(Skill.class);

        final List<CharacterSummonSkillSave> actual = WorldLoopExtension.callInPass(() -> {
            for (int classIndex : new int[] {0, 1}) {
                PlayerClasses.setIndex(owner, classIndex);
                table.addServitorEffect(owner, 1129, buff, new StoredEffect(30_000L, 0));
            }
            table.forgetClass(owner, 1);
            return table.rows(owner, UUID.randomUUID());
        });

        assertThat(actual).extracting(row -> row.id().classIndex()).containsExactly(0);
    }
}

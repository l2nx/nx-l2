/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.inventory.view.StorageLimitsShown;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.skill.SkillTaught;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class StorageSkillsTest {
    @ParameterizedTest(name = "the skill {0}: {1}")
    @CsvSource({"1367, 0", "1368, 1", "1372, 1", "1373, 0"})
    void on_shouldTellTheLimits_afterASkillThatRaisesThem(int skillId, int told) {
        final Player player = mock(Player.class);
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(skillId);

        final StorageLimitsShown shown = StorageLimitsShown.builder().build();
        try (MockedStatic<StorageLimitsShown> limits = mockStatic(StorageLimitsShown.class)) {
            limits.when(() -> StorageLimitsShown.of(player)).thenReturn(shown);
            new StorageSkills().on(new SkillTaught(player, skill));
        }

        verify(player, times(told)).tell(shown);
    }
}

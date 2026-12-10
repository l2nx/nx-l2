/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class RebirthManagerTest {
    private final RebirthManager manager = new RebirthManager();

    @Nested
    class GetSelectedSkills {
        @Test
        void getSelectedSkills_shouldReturnChangeableList_whenNothingIsStored() {
            final Player player = mock(Player.class);
            when(player.getRebirthSkillIds()).thenReturn(List.of());

            final List<Integer> actual = manager.getSelectedSkills(player);
            actual.add(1204);

            assertThat(actual).containsExactly(1204);
        }
    }
}

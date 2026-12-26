/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.instance.Monster;
import org.junit.jupiter.api.Test;

class MonstersTest {
    @Test
    void needed_shouldNameTheNpcAndItsType_whenTheDataMakeItNoMonster() {
        final Npc keeper = mock(Npc.class, RETURNS_DEEP_STUBS);
        when(keeper.getId()).thenReturn(20_767);
        when(keeper.getTemplate().getType()).thenReturn("Folk");

        assertThatThrownBy(() -> Monsters.<Monster>needed(keeper, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The NPC 20767 has the type Folk in the data, the script needs a monster there");
    }
}

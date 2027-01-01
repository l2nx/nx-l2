/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.casting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PressedSkillsTest {
    private final Player player = StandIns.withVitals(mock(Player.class));
    private final PlayerAI mind = mock(PlayerAI.class);
    private final Skill massResurrection = mock(Skill.class);

    @BeforeEach
    void setUp() {
        when(player.getAI()).thenReturn(mind);
        when(player.isPlayable()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(mock(AccessLevel.class));
        when(massResurrection.getTargetType()).thenReturn(TargetType.CORPSE_CLAN);
        when(massResurrection.checkCondition(any(), any(), anyBoolean())).thenReturn(true);
    }

    @Test
    void use_shouldLetTheClientGoOfTheButton_whenTheSkillFindsNobody() {
        assertThat(use()).isFalse();

        verify(player).tell(ActionCancelled.INSTANCE);
        verifyNoInteractions(mind);
    }

    @Test
    void use_shouldGoToWhomTheSkillFinds_whenNobodyIsSelected() {
        final Player dead = mock(Player.class);
        when(massResurrection.getFirstOfTargetList(player)).thenReturn(dead);

        assertThat(use()).isTrue();

        verify(mind).setIntentionCast(massResurrection, dead);
        verify(player, never()).tell(ActionCancelled.INSTANCE);
    }

    private boolean use() {
        return WorldLoopExtension.<Boolean>callInPass(() -> PressedSkills.use(player, massResurrection, false, false));
    }
}

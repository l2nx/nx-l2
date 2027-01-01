/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.casting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.siege.Gates;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CastRulesTest {
    private final Player player = StandIns.withVitals(mock(Player.class));

    private static Stream<Arguments> selected() {
        final Monster monster = mock(Monster.class);
        when(monster.isMonster()).thenReturn(true);
        return Stream.of(
                argumentSet("nobody", (WorldObject) null),
                argumentSet("an item", mock(WorldObject.class)),
                argumentSet("a gate without a siege", mock(Door.class)),
                argumentSet("a monster", monster));
    }

    @ParameterizedTest
    @MethodSource("selected")
    void allow_shouldNotAskWhoIsSelected_whenTheSkillFindsTheDeadOfTheClan(WorldObject selected) {
        when(player.getTarget()).thenReturn(selected);

        assertThat(allows(TargetType.CORPSE_CLAN)).isTrue();
        verify(player, never()).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void allow_shouldRefuse_whenNobodyIsSelectedForASkillThatNeedsATarget() {
        assertThat(allows(TargetType.ONE)).isFalse();
        verify(player).tell(ActionCancelled.INSTANCE);
    }

    private boolean allows(TargetType type) {
        final Skill skill = mock(Skill.class);
        when(skill.getTargetType()).thenReturn(type);
        when(skill.getEffectPoint()).thenReturn(600);
        when(skill.checkCondition(any(), any(), anyBoolean())).thenReturn(true);
        when(player.isPlayable()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(mock(AccessLevel.class));
        try (MockedStatic<Gates> gates = mockStatic(Gates.class)) {
            gates.when(() -> Gates.isUnderSiege(any())).thenReturn(false);
            return WorldLoopExtension.<Boolean>callInPass(() -> CastRules.allow(player, skill, false, false));
        }
    }
}

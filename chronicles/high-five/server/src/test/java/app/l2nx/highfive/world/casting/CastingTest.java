/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.casting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.stat.NpcStat;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.teleport.ArrivalProtection;
import java.time.Duration;
import java.util.List;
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
class CastingTest {
    private final Casting casting = new Casting();
    private final Monster monster = mock(Monster.class);

    @BeforeEach
    void setUp() {
        when(monster.isAttackable()).thenReturn(true);
        when(monster.checkDoCastConditions(any())).thenReturn(true);
        when(monster.getStat()).thenReturn(mock(NpcStat.class));
        when(monster.asCreature()).thenReturn(monster);
    }

    private SkillHolder skillOnItself(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getTargetType()).thenReturn(TargetType.SELF);
        when(skill.getTargetList(monster)).thenReturn(List.of(monster));
        when(skill.getHitTime()).thenReturn(1_000);
        final SkillHolder holder = mock(SkillHolder.class);
        when(holder.getSkillId()).thenReturn(id);
        when(holder.getSkill()).thenReturn(skill);
        return holder;
    }

    @Test
    void strike_shouldLastAsLongAsAsked() {
        final Monster target = mock(Monster.class);
        final SkillHolder skill = skillOnItself(1);

        WorldLoopExtension.runInPass(() -> casting.strike(monster, target, skill, Duration.ofMinutes(10)));

        verify(skill.getSkill()).applyEffects(monster, target, true, 600);
    }

    @ParameterizedTest(name = "walks {0}: begins {1}")
    @CsvSource({"true, false", "false, true"})
    void cast_shouldTellWhetherItHasBegun(boolean walks, boolean begins) {
        when(monster.isMoving()).thenReturn(walks);
        final SkillHolder skill = skillOnItself(1);

        final boolean hasBegun = WorldLoopExtension.<Boolean>callInPass(() -> casting.cast(monster, skill));

        assertThat(hasBegun).isEqualTo(begins);
    }

    @Test
    void endKind_shouldEndWhatIsOnTheTarget() {
        final EffectList effects = mock(EffectList.class);
        when(monster.getEffectList()).thenReturn(effects);

        casting.endKind(monster, AbnormalType.SPEED_UP);

        verify(effects).stopSkillEffects(SkillFinishType.REMOVED, AbnormalType.SPEED_UP);
        verifyNoMoreInteractions(effects);
    }

    @Test
    void isCasting_shouldBeTrue_onlyOfTheSkillWhoseCastRuns() {
        final SkillHolder skill = skillOnItself(1);
        final SkillHolder other = skillOnItself(2);

        WorldLoopExtension.runInPass(() -> {
            assertThat(casting.isCasting(monster, skill)).isFalse();
            casting.cast(monster, skill);

            assertThat(casting.isCasting(monster, skill)).isTrue();
            assertThat(casting.isCasting(monster, other)).isFalse();
        });
    }

    @ParameterizedTest(name = "has just entered {0}, harmful {1}: begins {2}")
    @CsvSource({"true, true, false", "true, false, true", "false, true, true"})
    void cast_shouldNotHarmWhoHasJustEntered(boolean justEntered, boolean harmful, boolean begins) {
        final Player player = WorldTestObjects.player(7);
        when(player.isCreature()).thenReturn(true);
        final SkillHolder skill = skillOnItself(1);
        when(skill.getSkill().getTargetType()).thenReturn(TargetType.ONE);
        when(skill.getSkill().getTargetList(monster)).thenReturn(List.of(player));
        when(skill.getSkill().hasNegativeEffect()).thenReturn(harmful);
        when(monster.getTarget()).thenReturn(player);
        when(monster.isLeavingAlone(any())).thenCallRealMethod();

        final boolean hasBegun = WorldLoopExtension.<Boolean>callInPass(() -> {
            if (justEntered) {
                ArrivalProtection.SPAWN.begin(player);
            }
            return casting.cast(monster, skill);
        });

        assertThat(hasBegun).isEqualTo(begins);
    }
}

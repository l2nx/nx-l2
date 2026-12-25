/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RAID_BOSS_SUPPORT")
class HitsTest {
    private final Player caster = WorldTestObjects.player(1);
    private final ChangedSetting<RaidBossSupportSettings> bosses =
            ChangedSetting.of(GameSettings.RAID_BOSS_SUPPORT, new String[0]);

    @AfterEach
    void restore() {
        bosses.close();
    }

    /** A skill at a target would be a free buff of its caster without one. */
    @ParameterizedTest(name = "{0}, with an effect at the caster {1}: {2}")
    @CsvSource({"AURA, true, 1", "AURA, false, 0", "ONE, true, 0"})
    void hit_shouldWorkAtTheCaster_onlyWhenItIsABlowAroundIt(TargetType type, boolean atSelf, int times) {
        final Skill skill = skill(type, atSelf);

        hit(skill, List.of());

        verify(skill, times(times)).activateAtSelf(caster);
        verify(skill, never()).activateSkill(any(Creature.class), any());
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"AURA, 1", "ONE, 0"})
    void hit_shouldTreatABossThatMayNotBeHelpedLikeNobody(TargetType type, int times) {
        bosses.to("buffs-refused=true");
        final Skill skill = skill(type, true);
        when(skill.hasEffectType(
                        EffectType.BUFF, EffectType.NOBLESSE_BLESSING, EffectType.CHARM_OF_LUCK, EffectType.RELAXING))
                .thenReturn(true);

        hit(skill, List.of(mock(RaidBoss.class)));

        verify(skill, times(times)).activateAtSelf(caster);
        verify(skill, never()).activateSkill(any(Creature.class), any());
    }

    private void hit(Skill skill, List<WorldObject> targets) {
        WorldLoopExtension.runInPass(() -> Hits.hit(caster, skill, new ArrayList<>(targets)));
    }

    private static Skill skill(TargetType type, boolean atSelf) {
        final Skill skill = mock(Skill.class);
        when(skill.getTargetType()).thenReturn(type);
        when(skill.hasEffects(EffectScope.SELF)).thenReturn(atSelf);
        return skill;
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.TerritoryStructure;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LethalTest {
    private final Servitor attacker = mock(Servitor.class);
    private final TerritoryStructure catapult = mock(TerritoryStructure.class);
    private final Skill skill = mock(Skill.class);

    /** The same blow may have felled it: a tower of the Coliseum belongs to no team any more then. */
    @Test
    void lethal_shouldLeaveAFallenTargetAlone_withoutAskingItsRule() {
        when(catapult.isLethalable()).thenReturn(true);
        when(catapult.isDead()).thenReturn(true);
        when(catapult.canBeHurtBy(any(), anyBoolean(), any())).thenThrow(new IllegalStateException("asked"));
        final Lethal effect = new Lethal(
                new StatSet(Map.of("name", "Lethal")), new StatSet(Map.of("fullLethal", 100, "halfLethal", 0)));

        WorldLoopExtension.runInPass(() -> effect.onStart(attacker, catapult, skill));

        verify(attacker, never()).tell(any(MessageKey.class));
    }

    @ParameterizedTest(name = "full {0}, half {1}, its rule lets the attacker hurt it: {2}")
    @CsvSource({
        "100, 0, true, 1, YOUR_LETHAL_STRIKE_WAS_SUCCESSFUL",
        "0, 100, true, 500, HALF_KILL",
        "100, 0, false, , ",
        "0, 100, false, , "
    })
    void lethal_shouldAskTheRuleOfTheTarget(int full, int half, boolean allowed, Double left, MessageKey told) {
        when(catapult.isMonster()).thenReturn(true);
        when(catapult.isLethalable()).thenReturn(true);
        when(catapult.getCurrentHp()).thenReturn(1_000.0);
        when(catapult.canBeHurtBy(attacker, false, skill)).thenReturn(allowed);
        final Lethal effect = new Lethal(
                new StatSet(Map.of("name", "Lethal")), new StatSet(Map.of("fullLethal", full, "halfLethal", half)));

        try (MockedStatic<Formulas> formulas = mockStatic(Formulas.class);
                MockedStatic<Damage> damage = mockStatic(Damage.class);
                MockedStatic<Health> health = mockStatic(Health.class)) {
            formulas.when(() -> Formulas.calcAttributeBonus(any(), any(), any()))
                    .thenReturn(1.0);
            formulas.when(() -> Formulas.calcGeneralTraitBonus(any(), any(), any(), anyBoolean()))
                    .thenReturn(1.0);

            WorldLoopExtension.runInPass(() -> effect.onStart(attacker, catapult, skill));

            if (allowed) {
                health.verify(() -> Health.setHp(catapult, left));
                damage.verify(() -> Damage.announce(
                        eq(catapult), anyDouble(), eq(attacker), eq(skill), anyBoolean(), anyBoolean()));
                verify(attacker).tell(told);
            } else {
                health.verifyNoInteractions();
                damage.verifyNoInteractions();
                verify(attacker, never()).tell(any(MessageKey.class));
            }
        }
    }
}

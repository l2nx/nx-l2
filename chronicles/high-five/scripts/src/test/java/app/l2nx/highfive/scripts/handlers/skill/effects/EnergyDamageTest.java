/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.stubbing.Answer;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EnergyDamageTest {
    private final Map<Stat, Double> bonuses = new EnumMap<>(Stat.class);
    private final Player attacker = fighter(Player.class);
    private final Weapon weapon = mock(Weapon.class);
    private double dealt;

    @BeforeEach
    void setUp() {
        final Answer<Double> multiplied =
                call -> call.<Double>getArgument(1) * bonuses.getOrDefault(call.<Stat>getArgument(0), 1.0);
        when(attacker.calcStat(any(), anyDouble())).thenAnswer(multiplied);
        when(attacker.calcStat(any(), anyDouble(), any(), any())).thenAnswer(multiplied);
        when(attacker.getPAtk(any())).thenReturn(1_000.0);
        when(attacker.getActiveWeaponItem()).thenReturn(weapon);
        when(weapon.getItemType()).thenReturn(WeaponType.FIST);
    }

    private static <T extends Creature> T fighter(Class<T> kind) {
        final T fighter = mock(kind);
        final Player controller = (fighter instanceof Player self) ? self : mock(Player.class);
        when(controller.getPlayerClass()).thenReturn(PlayerClass.TYRANT);
        final boolean playable = kind != Monster.class;
        when(fighter.isPlayer()).thenReturn(kind == Player.class);
        when(fighter.isPlayable()).thenReturn(playable);
        when(fighter.isAttackable()).thenReturn(!playable);
        when(fighter.asPlayer()).thenReturn(playable ? controller : null);
        when(fighter.getPDef(any())).thenReturn(100.0);
        when(fighter.calcStat(any(), anyDouble(), any(), any())).thenAnswer(call -> call.getArgument(1));
        return fighter;
    }

    @ParameterizedTest
    @ValueSource(classes = {Monster.class, Servitor.class, Player.class})
    void bonusOfPhysicalSkills_shouldCountAgainstEverybody(Class<? extends Creature> kind) {
        assertThat(timesAsMuch(kind, Stat.PHYSICAL_SKILL_POWER, 1.2)).isCloseTo(1.2, within(0.001));
    }

    @ParameterizedTest(name = "{0}, with a {1}: {2} times as much")
    @CsvSource({
        "app.l2nx.highfive.entity.actor.instance.Monster, FIST, 2",
        "app.l2nx.highfive.entity.actor.instance.Monster, BOW, 1",
        "app.l2nx.highfive.entity.actor.Player, FIST, 1"
    })
    void bonusOfSkillsAtMonsters_shouldCountOnlyAgainstThem_andForNoBow(
            Class<? extends Creature> kind, WeaponType type, double expected) {
        when(weapon.getItemType()).thenReturn(type);

        assertThat(timesAsMuch(kind, Stat.PVE_PHYS_SKILL_DMG, 2)).isCloseTo(expected, within(0.001));
    }

    private double timesAsMuch(Class<? extends Creature> kind, Stat stat, double bonus) {
        final Creature target = fighter(kind);
        final double usual = damageTo(target);
        assertThat(usual).isPositive();
        bonuses.put(stat, bonus);
        return damageTo(target) / usual;
    }

    private double damageTo(Creature target) {
        final EnergyDamage effect =
                new EnergyDamage(new StatSet(Map.of("name", "EnergyDamage")), new StatSet(Map.of("power", 500)));
        try (MockedStatic<Formulas> formulas = mockStatic(Formulas.class);
                MockedStatic<Damage> damage = mockStatic(Damage.class)) {
            formulas.when(() -> Formulas.calcWeaponTraitBonus(any(), any())).thenReturn(1.0);
            formulas.when(() -> Formulas.calcAttributeBonus(any(), any(), any()))
                    .thenReturn(1.0);
            formulas.when(() -> Formulas.calcGeneralTraitBonus(any(), any(), any(), anyBoolean()))
                    .thenReturn(1.0);
            damage.when(() -> Damage.strike(any(), anyDouble(), any(), any())).thenAnswer(call -> {
                dealt = call.getArgument(1);
                return null;
            });
            WorldLoopExtension.runInPass(() -> effect.onStart(attacker, target, mock(Skill.class)));
        }
        return dealt;
    }
}

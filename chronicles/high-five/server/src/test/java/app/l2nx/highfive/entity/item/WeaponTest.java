/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.atMost;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class WeaponTest {

    private static Weapon weaponOfRange(String damageRange) {
        return weapon(Map.of("damage_range", damageRange));
    }

    private static Weapon weapon(Map<String, Object> own) {
        final Map<String, Object> values = new HashMap<>(own);
        values.put("item_id", 1);
        values.put("name", "Test Sword");
        return new Weapon(new StatSet(values));
    }

    /** The data call {@code set} again only for a weapon with stats or conditions. */
    @Nested
    @ExtendWith(WorldLoopExtension.class)
    @ResourceLock(WorldLoopExtension.LOCK)
    class Construct {
        private final Skill skill = mock(Skill.class);
        private final SkillData skills = mock(SkillData.class);

        @BeforeEach
        void knowTheSkill() {
            when(skills.getSkill(3_000, 1)).thenReturn(skill);
        }

        @Test
        void weapon_shouldKeepItsEnchantSkill() {
            final Weapon weapon = weapon(Map.of("enchant4_skill", "3000-1"));

            try (MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
                data.when(SkillData::getInstance).thenReturn(skills);

                assertThat(weapon.getEnchant4Skill()).isSameAs(skill);
            }
        }

        @Test
        void weapon_shouldKeepTheChanceOfItsCriticalSkill() {
            final Weapon weapon = weapon(Map.of("oncrit_skill", "3000-1", "oncrit_chance", 1));

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
                    data.when(SkillData::getInstance).thenReturn(skills);
                    for (int hit = 0; hit < 100; hit++) {
                        weapon.castOnCriticalSkill(null, null);
                    }
                }
            });

            verify(skill, atMost(20)).checkCondition(any(), any(), anyBoolean());
        }

        @Test
        void weapon_shouldKeepTheChanceOfItsMagicSkill() {
            final Weapon weapon = weapon(Map.of("onmagic_skill", "3000-1", "onmagic_chance", 1));
            when(skill.isMagic()).thenReturn(true);
            final Creature caster = mock(Creature.class);
            final Creature target = mock(Creature.class);
            final CreatureAI ai = mock(CreatureAI.class);
            when(caster.getAI()).thenReturn(ai);
            when(ai.getCastTarget()).thenReturn(target);

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
                    data.when(SkillData::getInstance).thenReturn(skills);
                    for (int cast = 0; cast < 100; cast++) {
                        weapon.castOnMagicSkill(caster, target, skill);
                    }
                }
            });

            verify(skill, atMost(20)).checkCondition(any(), any(), anyBoolean());
        }
    }

    @Nested
    @ExtendWith(WorldLoopExtension.class)
    @ResourceLock(WorldLoopExtension.LOCK)
    class CastOnMagicSkill {
        private final Creature caster = mock(Creature.class);
        private final Creature target = mock(Creature.class);

        @ParameterizedTest(name = "ability magic: {0}, skill magic: {1}")
        @CsvSource({"true,true", "false,true", "true,false", "false,false"})
        void castOnMagicSkill_shouldAnswerAMagicSkillAlone(boolean magicAbility, boolean magicSkill) {
            final Weapon weapon = weapon(Map.of("onmagic_skill", "3000-1", "onmagic_chance", 100));
            final Skill ability = mock(Skill.class);
            when(ability.isMagic()).thenReturn(magicAbility);
            when(ability.checkCondition(caster, target, false)).thenReturn(true);
            final Skill trigger = mock(Skill.class);
            when(trigger.isMagic()).thenReturn(magicSkill);
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(3_000, 1)).thenReturn(ability);
            final CreatureAI ai = mock(CreatureAI.class);
            when(caster.getAI()).thenReturn(ai);
            when(ai.getCastTarget()).thenReturn(target);

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
                    data.when(SkillData::getInstance).thenReturn(skills);
                    weapon.castOnMagicSkill(caster, target, trigger);
                }
            });

            verify(ability, times(magicSkill ? 1 : 0)).activateSkill(caster, List.of(target));
        }
    }

    @Nested
    class Set {

        @ParameterizedTest(name = "damage_range={0}")
        @ValueSource(strings = {"0", "0;0", "0;0;120", "0;0;120;"})
        void set_shouldKeepDefaultAttackShape_whenDamageRangeIsIncomplete(String damageRange) {
            final Weapon weapon = weaponOfRange(damageRange);

            assertThat(weapon.getBaseAttackRadius()).isEqualTo(40);
            assertThat(weapon.getBaseAttackAngle()).isZero();
        }

        @Test
        void set_shouldKeepDefaultAttackShape_whenDamageRangeIsMissing() {
            final Weapon weapon = weapon(Map.of());

            assertThat(weapon.getBaseAttackRadius()).isEqualTo(40);
            assertThat(weapon.getBaseAttackAngle()).isZero();
        }

        @Test
        void set_shouldReadRadiusAndAngle_whenDamageRangeHasFourParts() {
            final Weapon weapon = weaponOfRange("0;0;120;90");

            assertThat(weapon.getBaseAttackRadius()).isEqualTo(120);
            assertThat(weapon.getBaseAttackAngle()).isEqualTo(90);
        }
    }
}

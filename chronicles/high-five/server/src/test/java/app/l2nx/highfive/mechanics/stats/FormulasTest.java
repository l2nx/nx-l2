/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.CombatSettings;
import app.l2nx.highfive.combat.HigherMonsterSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.HitConditionBonusData;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.stat.CreatureStat;
import app.l2nx.highfive.entity.actor.stat.NpcStat;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.type.ArmorType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.mechanics.skill.Skill;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ResourceLock("GameSettings.CLASS_BALANCE")
@ResourceLock("GameSettings.COMBAT")
@ResourceLock("GameSettings.HIGHER_MONSTERS")
// The first use of BaseStat reads statBonus.xml under ServerConfig.DATAPACK_ROOT.
@ResourceLock(value = "ServerConfig", mode = ResourceAccessMode.READ)
class FormulasTest {

    @BeforeEach
    void enable() {}

    @AfterEach
    void restore() {}

    @Nested
    class CalcAttributeBonus {
        /** Without an elemental weapon every {@code getAttackElement()} recalculates all six element stats. */
        @Test
        void calcAttributeBonus_shouldAskForTheElementOnce() {
            final Creature attacker = mock(Creature.class);
            final Creature target = mock(Creature.class);
            when(attacker.getAttackElement()).thenReturn(Elementals.WATER);
            when(attacker.getAttackElementValue(Elementals.WATER)).thenReturn(300);
            when(target.getDefenseElementValue(Elementals.WATER)).thenReturn(300);

            assertThat(Formulas.calcAttributeBonus(attacker, target, null)).isEqualTo(1);
            verify(attacker).getAttackElement();
        }
    }

    @Nested
    class CalcHitMiss {
        /** Of equals 800 blows of a thousand hit. */
        @ParameterizedTest(name = "a roll of {0}: misses {1}")
        @CsvSource({"799, false", "800, true"})
        void calcHitMiss_shouldHitByTheChance(int roll, boolean misses) {
            final HitConditionBonusData bonuses = mock(HitConditionBonusData.class);
            when(bonuses.getConditionBonus(any(), any())).thenReturn(1.0);
            final RandomGenerator dice = mock(RandomGenerator.class);
            when(dice.nextInt(1000)).thenReturn(roll);

            try (MockedStatic<HitConditionBonusData> data = mockStatic(HitConditionBonusData.class);
                    MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                data.when(HitConditionBonusData::getInstance).thenReturn(bonuses);
                clock.when(ClockBridge::random).thenReturn(dice);

                assertThat(Formulas.calcHitMiss(mock(Creature.class), mock(Creature.class)))
                        .isEqualTo(misses);
            }
        }
    }

    @Nested
    class CalcShldUse {
        @ParameterizedTest(name = "a roll of {0}: {1}")
        @CsvSource({"9, true", "10, false"})
        void calcShldUse_shouldStopTenBlowsOfAHundredAltogether(int roll, boolean expected) {
            final Creature attacker = mock(Creature.class);
            final Creature target = mock(Creature.class);
            final Armor shield = mock(Armor.class);
            when(shield.getItemType()).thenReturn(ArmorType.SHIELD);
            when(target.getSecondaryWeaponItem()).thenReturn(shield);
            when(target.getDEX()).thenReturn(30);
            when(target.calcStat(eq(Stat.SHIELD_RATE), anyDouble(), any(), any()))
                    .thenReturn(20.0);
            when(target.calcStat(eq(Stat.SHIELD_DEFENCE_ANGLE), anyDouble(), any(), any()))
                    .thenReturn(240.0);
            final RandomGenerator dice = mock(RandomGenerator.class);
            when(dice.nextInt(100)).thenReturn(roll);

            try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.COMBAT, "perfect-block=10");
                    MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                clock.when(ClockBridge::random).thenReturn(dice);

                assertThat(Formulas.calcShldUse(attacker, target, null, false) == Formulas.SHIELD_DEFENSE_PERFECT_BLOCK)
                        .isEqualTo(expected);
            }
        }
    }

    @Nested
    class AgainstHigherMonsters {
        private static Attackable monster(int level) {
            final Attackable monster = mock(Attackable.class);
            when(monster.getLevel()).thenReturn(level);
            return monster;
        }

        private static Player player(int level) {
            final Player player = mock(Player.class);
            when(player.getLevel()).thenReturn(level);
            return player;
        }

        private static double[] damage(Attackable monster, Player player) {
            return new double[] {
                Formulas.penaltyOfDamage(player, monster, HigherMonsterSettings::damage),
                Formulas.penaltyOfDamage(player, monster, HigherMonsterSettings::criticalDamage),
                Formulas.penaltyOfDamage(player, monster, HigherMonsterSettings::skillDamage)
            };
        }

        @ParameterizedTest(name = "{0} levels: {1} of a blow, {2} of a critical one, {3} of a skill")
        @CsvSource({
            "-3, 1, 1, 1",
            "1, 1, 1, 1",
            "2, 0.7, 0.75, 0.8",
            "3, 0.6, 0.65, 0.7",
            "4, 0.6, 0.6, 0.65",
            "5, 0.55, 0.58, 0.62",
            "6, 0.55, 0.58, 0.62",
            "40, 0.55, 0.58, 0.62"
        })
        void penaltyOfDamage_shouldFollowTheGapOfLevels(int gap, double blow, double critical, double skill) {
            assertThat(damage(monster(80), player(80 - gap))).containsExactly(blow, critical, skill);
        }

        @ParameterizedTest(name = "{0} levels: {1} times as often")
        @CsvSource({"2, 1", "3, 2.5", "4, 3.0", "5, 3.25", "6, 3.5", "7, 3.5", "40, 3.5"})
        void penaltyOfResistance_shouldFollowTheGapOfLevels(int gap, double expected) {
            assertThat(Formulas.penaltyOfResistance(player(80 - gap), monster(80)))
                    .isEqualTo(expected);
        }

        @Test
        void penalties_shouldBeOnlyForPlayers_againstCommonMonstersOfTheUpperLevels() {
            final Attackable boss = monster(80);
            when(boss.isRaid()).thenReturn(true);
            final Attackable minion = monster(80);
            when(minion.isRaidMinion()).thenReturn(true);

            assertThat(damage(monster(77), player(60))).containsOnly(1);
            assertThat(damage(monster(78), player(60))).doesNotContain(1);
            assertThat(damage(boss, player(60))).containsOnly(1);
            assertThat(damage(minion, player(60))).containsOnly(1);
            assertThat(damage(monster(80), null)).containsOnly(1);
            assertThat(Formulas.penaltyOfResistance(player(60), monster(77))).isEqualTo(1);
        }
    }

    @Nested
    class BalanceOfTheClasses {
        private static final List<String> SETTINGS = List.of(
                "pvp.attack", "pvp.physical-skill", "pvp.magic", "pve.attack", "pve.physical-skill", "pve.magic");

        private final Player victim = creature(Player.class);
        private ChangedSetting<CombatSettings> spellsHit;

        @BeforeEach
        void noSpellFails() {
            spellsHit = ChangedSetting.of(GameSettings.COMBAT, "magic-can-fail=false");
            when(victim.isPlayable()).thenReturn(true);
            when(victim.controller()).thenReturn(victim);
            when(victim.getPlayerClass()).thenReturn(PlayerClass.ARCHMAGE);
            when(victim.getPDef(any())).thenReturn(100.0);
            when(victim.getMDef(any(), any())).thenReturn(100.0);
        }

        @AfterEach
        void restore() {
            spellsHit.close();
        }

        private static <T extends Creature> T creature(Class<T> kind) {
            final T creature = mock(kind);
            final CreatureStat stat = kind == Player.class ? mock(PlayerStat.class) : mock(NpcStat.class);
            doReturn(stat).when(creature).getStat();
            when(creature.calcStat(any(), anyDouble(), any(), any())).thenAnswer(call -> call.getArgument(1));
            return creature;
        }

        private static Creature attacker(boolean player) {
            final Creature attacker = player ? creature(Player.class) : creature(Attackable.class);
            if (player) {
                when(attacker.isPlayable()).thenReturn(true);
                when(attacker.controller()).thenReturn((Player) attacker);
                when(((Player) attacker).getPlayerClass()).thenReturn(PlayerClass.DUELIST);
            }
            when(attacker.getAttackType()).thenReturn(WeaponType.SWORD);
            when(attacker.getRandomDamageMultiplier()).thenReturn(1.0);
            when(attacker.getPAtk(any())).thenReturn(1_000.0);
            when(attacker.getMAtk(any(), any())).thenReturn(1_000.0);
            return attacker;
        }

        private double damage(Creature attacker, String hit) {
            return damage(attacker, victim, hit);
        }

        private static double damage(Creature attacker, Creature target, String hit) {
            final Skill skill = mock(Skill.class);
            when(skill.getPower(any(), any(), anyBoolean(), anyBoolean())).thenReturn(100.0);
            when(skill.getPower(anyBoolean(), anyBoolean())).thenReturn(100.0);
            when(skill.getTraitType()).thenReturn(TraitType.NONE);
            when(skill.isMagic()).thenReturn(hit.equals("spell"));
            return switch (hit) {
                case "blow" -> Formulas.calcPhysDam(attacker, target, null, (byte) 0, false, false);
                case "skill" -> Formulas.calcPhysDam(attacker, target, skill, (byte) 0, false, false);
                case "deadly blow" -> Formulas.calcBlowDamage(attacker, target, skill, (byte) 0, false);
                case "backstab" -> Formulas.calcBackstabDamage(attacker, target, skill, (byte) 0, false);
                default -> Formulas.calcMagicDam(attacker, target, skill, (byte) 0, false, false, false);
            };
        }

        @Test
        void backstab_shouldBeOneOfTheSkills_againstMonstersToo() {
            final Attackable monster = monster();
            final Creature attacker = attacker(true);
            final double usual = damage(attacker, monster, "backstab");

            try (ChangedSetting<?> _ =
                    ChangedSetting.of(GameSettings.CLASS_BALANCE, "pve.physical-skill.damage.duelist=2")) {
                assertThat(damage(attacker, monster, "backstab")).isCloseTo(2 * usual, within(0.001));
            }
        }

        @ParameterizedTest(name = "a {1} with a {0}: {2}")
        @CsvSource({
            "SWORD, blow, pve.attack",
            "SWORD, skill, pve.physical-skill",
            "BOW, blow, pve.attack",
            "BOW, skill, pve.physical-skill"
        })
        void damageAtAMonster_shouldFollowTheClass_withEveryWeapon(WeaponType type, String hit, String setting) {
            final Attackable monster = monster();
            final Creature attacker = armed(type);
            final double usual = damage(attacker, monster, hit);

            try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.CLASS_BALANCE, setting + ".damage.duelist=2")) {
                assertThat(damage(attacker, monster, hit)).isCloseTo(2 * usual, within(0.001));
            }
        }

        @ParameterizedTest(name = "a {1} with a {0}: {3} times as much by {2}")
        @CsvSource({
            "SWORD, blow, PVE_PHYSICAL_DMG, 2",
            "SWORD, skill, PVE_PHYSICAL_DMG, 1",
            "SWORD, skill, PVE_PHYS_SKILL_DMG, 2",
            "SWORD, blow, PVE_PHYS_SKILL_DMG, 1",
            "DAGGER, deadly blow, PVE_PHYS_SKILL_DMG, 2",
            "DAGGER, backstab, PVE_PHYS_SKILL_DMG, 2",
            "BOW, skill, PVE_PHYS_SKILL_DMG, 1",
            "BOW, skill, PVE_BOW_SKILL_DMG, 2"
        })
        void damageAtAMonster_shouldGrowByTheBonusOfItsKind(WeaponType type, String hit, Stat bonus, int times) {
            final Attackable monster = monster();
            final Creature attacker = armed(type);
            final double usual = damage(attacker, monster, hit);

            when(attacker.calcStat(eq(bonus), anyDouble(), any(), any()))
                    .thenAnswer(call -> call.<Double>getArgument(1) * 2);

            assertThat(damage(attacker, monster, hit)).isCloseTo(times * usual, within(0.001));
        }

        private static Creature armed(WeaponType type) {
            final Creature attacker = attacker(true);
            final Weapon weapon = mock(Weapon.class);
            when(weapon.getItemType()).thenReturn(type);
            when(attacker.getActiveWeaponItem()).thenReturn(weapon);
            return attacker;
        }

        private static Attackable monster() {
            final Attackable monster = creature(Attackable.class);
            when(monster.isAttackable()).thenReturn(true);
            when(monster.getPDef(any())).thenReturn(100.0);
            return monster;
        }

        @ParameterizedTest(name = "a {1}, from a player: {0}, only by {2}")
        @CsvSource({
            "true, blow, pvp.attack",
            "true, skill, pvp.physical-skill",
            "true, spell, pvp.magic",
            "true, skill of magic attack, pvp.physical-skill",
            "false, blow, pve.attack",
            "false, skill, pve.physical-skill",
            "false, spell, pve.magic",
            "false, skill of magic attack, pve.physical-skill"
        })
        void damage_shouldBeHalf_whenTheClassHasTwiceTheDefenceAgainstIt(boolean player, String hit, String setting) {
            final Creature attacker = attacker(player);
            final double whole = damage(attacker, hit);
            assertThat(whole).isPositive();

            for (String each : SETTINGS) {
                try (ChangedSetting<?> _ =
                        ChangedSetting.of(GameSettings.CLASS_BALANCE, each + ".defence.archmage=2")) {
                    assertThat(damage(attacker, hit))
                            .as(each)
                            .isCloseTo(each.equals(setting) ? whole / 2 : whole, within(0.001));
                }
            }
        }
    }

    @Nested
    class CalcFallDam {
        @ParameterizedTest(name = "{0} units with {1} HP: {2}")
        @CsvSource({
            "-1,5000,0",
            "0,5000,0",
            "999,5001,4995",
            "32000,67108,2147456",
            "32000,67109,2147488",
            "40000,200000,8000000"
        })
        void calcFallDam_shouldGrowWithTheHeightAndTheHp(int height, int maxHp, double expected) {
            final Creature creature = mock(Creature.class);
            when(creature.getMaxHp()).thenReturn(maxHp);
            when(creature.calcStat(eq(Stat.FALL), anyDouble(), any(), any())).thenAnswer(call -> call.getArgument(1));

            assertThat(Formulas.calcFallDam(creature, height)).isEqualTo(expected);
        }
    }
}

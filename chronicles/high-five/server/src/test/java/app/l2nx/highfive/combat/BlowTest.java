/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.stat.NpcStat;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.combat.Disposition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BlowTest {
    private final Monster attacker = mock(Monster.class);
    private final Folk target = mock(Folk.class);
    private MockedStatic<Damage> damage;

    @BeforeEach
    void bothStandSideBySide() {
        damage = mockStatic(Damage.class);
        when(attacker.getAI()).thenReturn(mock(CreatureAI.class));
        when(attacker.getStat()).thenReturn(mock(NpcStat.class));
        when(attacker.isSpawned()).thenReturn(true);
        when(attacker.isInWorldWith(target)).thenReturn(true);
        when(attacker.isInSurroundingRegion(target)).thenReturn(true);
        when(target.getDisposition()).thenReturn(Disposition.MONSTER);
        when(target.isRaid()).thenReturn(true);
    }

    @AfterEach
    void release() {
        damage.close();
    }

    @ParameterizedTest
    @EnumSource(
            value = Disposition.class,
            names = {"PEACEFUL", "MONSTER"})
    void run_shouldHaveNoConsequence_whenTheTargetTakesNoDamage(Disposition disposition) {
        when(target.getDisposition()).thenReturn(disposition);

        land();

        damage.verify(() -> Damage.strike(target, 100, attacker, null), times(disposition.isHarmed() ? 1 : 0));
        verify(attacker).sendDamageMessage(target, disposition.isHarmed() ? 100 : 0, false, false, false);
    }

    @Test
    void run_shouldBeLost_whenTheTwoAreSentAwayTogether() {
        try (MockedStatic<Parting> parting = mockStatic(Parting.class)) {
            parting.when(() -> Parting.haveParted(attacker, target)).thenReturn(true);

            land();
        }

        damage.verifyNoInteractions();
    }

    @ParameterizedTest(name = "the attacker is still there: {0}")
    @ValueSource(booleans = {true, false})
    void run_shouldBeLost_whenOneOfTheTwoLeftTheWorld(boolean attackerIsThere) {
        when(attacker.isSpawned()).thenReturn(attackerIsThere);
        when(attacker.isInWorldWith(target)).thenReturn(!attackerIsThere);

        land();

        damage.verifyNoInteractions();
    }

    @Test
    void run_shouldTurnTheAttackerToStone_whenTheRaidIsFarBelowIt() {
        when(target.giveRaidCurse()).thenReturn(true);
        when(attacker.getLevel()).thenReturn(80);
        when(target.getLevel()).thenReturn(71);
        final Skill curse = mock(Skill.class);

        try (MockedStatic<SkillData> skills = mockStatic(SkillData.class)) {
            final SkillData data = mock(SkillData.class);
            skills.when(SkillData::getInstance).thenReturn(data);
            when(data.getSkill(CommonSkill.RAID_CURSE2.getId(), 1)).thenReturn(curse);
            land();
        }

        verify(curse).applyEffects(target, attacker);
        damage.verifyNoInteractions();
    }

    @ParameterizedTest(name = "{0} % reflected, {1} HP at most: {2}")
    @CsvSource({"10, 1000, 10", "50, 30, 30", "0, 1000, 0"})
    void run_shouldReflectAShareOfTheDamage(double percent, int maxHp, int reflected) {
        when(target.calcStat(Stat.REFLECT_DAMAGE_PERCENT, 0, null, null)).thenReturn(percent);
        when(target.getMaxHp()).thenReturn(maxHp);

        land();

        verify(attacker, times(reflected > 0 ? 1 : 0)).reduceCurrentHp(reflected, target, true, false, null);
    }

    @Test
    void run_shouldReflectNothing_whenTheBlowComesFromAfar() {
        final Weapon bow = mock(Weapon.class);
        when(bow.getItemType()).thenReturn(WeaponType.BOW);
        when(attacker.getActiveWeaponItem()).thenReturn(bow);
        when(target.calcStat(Stat.REFLECT_DAMAGE_PERCENT, 0, null, null)).thenReturn(50.0);
        when(target.getMaxHp()).thenReturn(1_000);

        land();

        verify(attacker, never()).reduceCurrentHp(anyDouble(), any(), anyBoolean(), anyBoolean(), any());
    }

    @ParameterizedTest(name = "{0} of 200 HP: {1}")
    @CsvSource({"100, 120", "190, 200"})
    void run_shouldAbsorbUpToTheLimit(double hp, double after) {
        when(attacker.calcStat(Stat.ABSORB_DAMAGE_PERCENT, 0, null, null)).thenReturn(20.0);
        when(attacker.getStat().getMaxRecoverableHp()).thenReturn(200);
        when(attacker.getCurrentHp()).thenReturn(hp);
        when(attacker.getMaxHp()).thenReturn(1_000);
        final Vitals vitals = StandIns.withVitals(attacker).vitals();
        WorldLoopExtension.runInPass(() -> vitals.setHp(hp, 1_000));

        land();

        assertThat(WorldLoopExtension.<Double>callInPass(vitals::hp)).isEqualTo(after);
    }

    @Test
    void run_shouldRechargeTheShots_whenTheTargetDiedBefore() {
        when(target.isDead()).thenReturn(true);

        land();

        damage.verifyNoInteractions();
        verify(attacker).rechargeShots(true, false);
    }

    private void land() {
        WorldLoopExtension.runInPass(() -> new Blow(attacker, target, 100, false, false, true).run());
    }
}

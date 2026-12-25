/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.entity.actor.stat;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.ClassBalanceSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.MoveType;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.stats.TraitType;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.shape.Shapes;
import java.util.Arrays;
import java.util.Map;

@SingleWriter
public class CreatureStat {
    private static final int DIVINE_INSPIRATION = 1405;

    private final Creature activeChar;

    private long exp = 0;

    private long sp = 0;

    private byte level = 1;

    private final float[] attackTraits = new float[TraitType.values().length];

    private final int[] attackTraitsCount = new int[TraitType.values().length];

    private final float[] defenceTraits = new float[TraitType.values().length];

    private final int[] defenceTraitsCount = new int[TraitType.values().length];

    private final int[] traitsInvul = new int[TraitType.values().length];
    // To what the settings allow everybody.
    private int moreBuffs;
    private double gmSpeedMultiplier = 1;

    public CreatureStat(Creature creature) {
        activeChar = creature;
        Arrays.fill(attackTraits, 1.0f);
        Arrays.fill(defenceTraits, 1.0f);
    }

    public Creature getActiveChar() {
        WorldPartition.assertOwner();
        return activeChar;
    }

    protected final CreatureTemplate template() {
        return activeChar.getTemplate();
    }

    public long getExp() {
        WorldPartition.assertOwner();
        return exp;
    }

    public void setExp(long value) {
        WorldPartition.assertOwner();
        exp = value;
    }

    public long getSp() {
        WorldPartition.assertOwner();
        return sp;
    }

    public void setSp(long value) {
        WorldPartition.assertOwner();
        sp = value;
    }

    public byte getLevel() {
        WorldPartition.assertOwner();
        return level;
    }

    public void setLevel(byte value) {
        WorldPartition.assertOwner();
        level = value;
    }

    public void addMaxBuffCount(int delta) {
        WorldPartition.assertOwner();
        moreBuffs += delta;
    }

    public void setGmSpeedMultiplier(double value) {
        WorldPartition.assertOwner();
        gmSpeedMultiplier = value;
    }

    protected final double calc(Stat stat, double initVal, Damageable target, Skill skill) {
        return activeChar.calcStat(stat, initVal, target, skill);
    }

    public int getAccuracy() {
        WorldPartition.assertOwner();
        return (int) Math.round(calc(Stat.ACCURACY_COMBAT, 0, null, null));
    }

    public float getAttackSpeedMultiplier() {
        WorldPartition.assertOwner();
        return (float) ((1.1 * getPAtkSpd()) / template().getBasePAtkSpd());
    }

    public double getCriticalDmg(Damageable target, double init) {
        WorldPartition.assertOwner();
        return calc(Stat.CRITICAL_DAMAGE, init, target, null);
    }

    public int getCriticalHit(Damageable target, Skill skill) {
        WorldPartition.assertOwner();
        double val = calc(Stat.CRITICAL_RATE, template().getBaseCritRate(), target, skill);

        val = Math.min(val, GameSettings.STAT.get().most().physicalCritical());

        return (int) (val + .5);
    }

    public int getEvasionRate(Damageable target) {
        WorldPartition.assertOwner();
        int val = (int) Math.round(calc(Stat.EVASION_RATE, 0, target, null));

        val = Math.min(val, GameSettings.STAT.get().most().evasion());

        return val;
    }

    public int getMagicalAttackRange(Skill skill) {
        WorldPartition.assertOwner();
        if (skill != null) {
            return (int) calc(Stat.MAGIC_ATTACK_RANGE, skill.getCastRange(), null, skill);
        }

        return template().getBaseAttackRange();
    }

    public int getMaxCp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_CP, template().getBaseCpMax(), null, null);
    }

    public int getMaxRecoverableCp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_RECOVERABLE_CP, getMaxCp(), null, null);
    }

    public int getMaxHp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_HP, template().getBaseHpMax(), null, null);
    }

    public int getMaxRecoverableHp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_RECOVERABLE_HP, getMaxHp(), null, null);
    }

    public int getMaxMp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_MP, template().getBaseMpMax(), null, null);
    }

    public int getMaxRecoverableMp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_RECOVERABLE_MP, getMaxMp(), null, null);
    }

    public double getMAtk(Damageable target, Skill skill) {
        WorldPartition.assertOwner();
        float bonusAtk = 1;
        if (GameSettings.CHAMPION.get().enabled() && activeChar.isChampion()) {
            bonusAtk = GameSettings.CHAMPION.get().strength().attack();
        }

        if (activeChar.isRaid()) {
            bonusAtk *= GameSettings.RAID_BOSS.get().strength().magicAttack() / 100;
        }

        return Math.min(
                calc(Stat.MAGIC_ATTACK, template().getBaseMAtk() * bonusAtk, target, skill),
                GameSettings.STAT.get().most().magicAttack());
    }

    public int getMAtkSpd() {
        WorldPartition.assertOwner();
        float bonusSpdAtk = 1;
        if (GameSettings.CHAMPION.get().enabled() && activeChar.isChampion()) {
            bonusSpdAtk = GameSettings.CHAMPION.get().strength().attackSpeed();
        }

        double val = calc(Stat.MAGIC_ATTACK_SPEED, template().getBaseMAtkSpd() * bonusSpdAtk, null, null);

        val = Math.min(val, GameSettings.STAT.get().most().castingSpeed());

        return (int) val;
    }

    /** Out of 1,000. */
    public int getMCriticalHit(Damageable target, Skill skill) {
        WorldPartition.assertOwner();
        double val = calc(Stat.MCRITICAL_RATE, 1, target, skill) * 10;

        if ((skill != null) && (target != null) && activeChar.isPlayable()) {
            if (target.isPlayable()) {
                val *= ClassBalanceSettings.factorOf(
                        GameSettings.CLASS_BALANCE.get().pvp().magic().criticalChance(),
                        activeChar.controller().getPlayerClass());
            } else {
                val *= ClassBalanceSettings.factorOf(
                        GameSettings.CLASS_BALANCE.get().pve().magic().criticalChance(),
                        activeChar.controller().getPlayerClass());
            }
        }

        val = Math.min(val, GameSettings.STAT.get().most().magicCritical());

        return (int) (val + .5);
    }

    /** What the class of a playable attacker makes of the magical defence of everybody but a player, 1 without a skill. */
    public static double defenceAgainst(Damageable attacker, Skill skill) {
        WorldPartition.assertOwner();
        if ((skill == null) || (attacker == null) || !attacker.isPlayable()) {
            return 1;
        }
        final Map<PlayerClass, Float> ofTheClasses = skill.isMagic()
                ? GameSettings.CLASS_BALANCE.get().pve().magic().defence()
                : GameSettings.CLASS_BALANCE.get().pve().physicalSkill().defence();
        return ClassBalanceSettings.factorOf(ofTheClasses, attacker.controller().getPlayerClass());
    }

    public double getMDef(Damageable target, Skill skill) {
        WorldPartition.assertOwner();
        double defence = template().getBaseMDef();

        if (activeChar.isRaid()) {
            defence *= GameSettings.RAID_BOSS.get().strength().magicDefence() / 100;
        }

        defence *= defenceAgainst(target, skill);

        return calc(Stat.MAGIC_DEFENCE, defence, target, skill);
    }

    public int getCON() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.STAT_CON, template().getBaseCON(), null, null);
    }

    public int getDEX() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.STAT_DEX, template().getBaseDEX(), null, null);
    }

    public int getINT() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.STAT_INT, template().getBaseINT(), null, null);
    }

    public int getMEN() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.STAT_MEN, template().getBaseMEN(), null, null);
    }

    public int getSTR() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.STAT_STR, template().getBaseSTR(), null, null);
    }

    public int getWIT() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.STAT_WIT, template().getBaseWIT(), null, null);
    }

    public double getMovementSpeedMultiplier() {
        WorldPartition.assertOwner();
        double baseSpeed;
        if (activeChar.isInsideZone(ZoneId.WATER)) {
            baseSpeed = getBaseMoveSpeed(activeChar.isRunning() ? MoveType.FAST_SWIM : MoveType.SLOW_SWIM);
        } else {
            baseSpeed = getBaseMoveSpeed(activeChar.isRunning() ? MoveType.RUN : MoveType.WALK);
        }

        return getMoveSpeed() * (1. / baseSpeed);
    }

    public double getRunSpeed() {
        WorldPartition.assertOwner();
        final double baseRunSpd =
                activeChar.isInsideZone(ZoneId.WATER) ? getSwimRunSpeed() : getBaseMoveSpeed(MoveType.RUN);
        if (baseRunSpd <= 0) {
            return 0;
        }

        return calc(Stat.MOVE_SPEED, baseRunSpd * gmSpeedMultiplier, null, null);
    }

    public double getWalkSpeed() {
        WorldPartition.assertOwner();
        final double baseWalkSpd =
                activeChar.isInsideZone(ZoneId.WATER) ? getSwimWalkSpeed() : getBaseMoveSpeed(MoveType.WALK);
        if (baseWalkSpd <= 0) {
            return 0;
        }

        return calc(Stat.MOVE_SPEED, baseWalkSpd * gmSpeedMultiplier, null, null);
    }

    public double getSwimRunSpeed() {
        WorldPartition.assertOwner();
        final double baseRunSpd = getBaseMoveSpeed(MoveType.FAST_SWIM);
        if (baseRunSpd <= 0) {
            return 0;
        }

        return calc(Stat.MOVE_SPEED, baseRunSpd * gmSpeedMultiplier, null, null);
    }

    public double getSwimWalkSpeed() {
        WorldPartition.assertOwner();
        final double baseWalkSpd = getBaseMoveSpeed(MoveType.SLOW_SWIM);
        if (baseWalkSpd <= 0) {
            return 0;
        }

        return calc(Stat.MOVE_SPEED, baseWalkSpd * gmSpeedMultiplier, null, null);
    }

    public double getBaseMoveSpeed(MoveType type) {
        WorldPartition.assertOwner();
        return template().getBaseMoveSpeed(type);
    }

    public double getMoveSpeed() {
        WorldPartition.assertOwner();
        if (activeChar.isInsideZone(ZoneId.WATER)) {
            return activeChar.isRunning() ? getSwimRunSpeed() : getSwimWalkSpeed();
        }

        return activeChar.isRunning() ? getRunSpeed() : getWalkSpeed();
    }

    public double getMReuseRate(Skill skill) {
        WorldPartition.assertOwner();
        return calc(Stat.MAGIC_REUSE_RATE, 1, null, skill);
    }

    public double getPAtk(Damageable target) {
        WorldPartition.assertOwner();
        float bonusAtk = 1;
        if (GameSettings.CHAMPION.get().enabled() && activeChar.isChampion()) {
            bonusAtk = GameSettings.CHAMPION.get().strength().attack();
        }

        if (activeChar.isRaid()) {
            bonusAtk *= GameSettings.RAID_BOSS.get().strength().physicalAttack() / 100;
        }

        return Math.min(
                calc(Stat.POWER_ATTACK, template().getBasePAtk() * bonusAtk, target, null),
                GameSettings.STAT.get().most().physicalAttack());
    }

    public double getPAtkSpd() {
        WorldPartition.assertOwner();
        float bonusAtk = 1;
        if (GameSettings.CHAMPION.get().enabled() && activeChar.isChampion()) {
            bonusAtk = GameSettings.CHAMPION.get().strength().attackSpeed();
        }

        return Math.round(calc(Stat.POWER_ATTACK_SPEED, template().getBasePAtkSpd() * bonusAtk, null, null));
    }

    public double getPDef(Damageable target) {
        WorldPartition.assertOwner();
        final RaidBossSettings.Strength strength = GameSettings.RAID_BOSS.get().strength();
        if (activeChar.isPlayable() && (target != null)) {
            if (target.isPlayable()) {
                return ClassBalanceSettings.factorOf(
                                GameSettings.CLASS_BALANCE.get().pvp().attack().defence(),
                                activeChar.controller().getPlayerClass())
                        * calc(
                                Stat.POWER_DEFENCE,
                                activeChar.isRaid()
                                        ? template().getBasePDef() * (strength.physicalDefence() / 100)
                                        : template().getBasePDef(),
                                target,
                                null);
            }

            return ClassBalanceSettings.factorOf(
                            GameSettings.CLASS_BALANCE.get().pve().attack().defence(),
                            activeChar.controller().getPlayerClass())
                    * calc(
                            Stat.POWER_DEFENCE,
                            activeChar.isRaid()
                                    ? template().getBasePDef() * (strength.physicalDefence() / 100)
                                    : template().getBasePDef(),
                            target,
                            null);
        }

        return calc(
                Stat.POWER_DEFENCE,
                activeChar.isRaid()
                        ? template().getBasePDef() * (strength.physicalDefence() / 100)
                        : template().getBasePDef(),
                target,
                null);
    }

    public int getPhysicalAttackRange() {
        WorldPartition.assertOwner();
        final Transform transform = Shapes.of(activeChar);
        int baseAttackRange;
        if (transform != null) {
            baseAttackRange = transform.getBaseAttackRange(activeChar.controller());
        } else if (activeChar.getActiveWeaponItem() == null) {
            baseAttackRange = template().getBaseAttackRange();
        } else {
            baseAttackRange = 0;
        }

        return (int) calc(Stat.POWER_ATTACK_RANGE, baseAttackRange, null, null);
    }

    public int getPhysicalAttackAngle() {
        WorldPartition.assertOwner();
        return 0;
    }

    public double getWeaponReuseModifier(Damageable target) {
        WorldPartition.assertOwner();
        return calc(Stat.ATK_REUSE, 1, target, null);
    }

    public int getShldDef() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.SHIELD_DEFENCE, 0, null, null);
    }

    public int getMpConsume(Skill skill) {
        WorldPartition.assertOwner();
        if (skill == null) {
            return 1;
        }

        double mpConsume = skill.getMpConsume();
        final double nextDanceMpCost = Math.ceil(skill.getMpConsume() / 2.);
        if (skill.isDance()
                && GameSettings.EFFECTS.get().dancesCostMore()
                && (activeChar != null)
                && (activeChar.getDanceCount() > 0)) {
            mpConsume += activeChar.getDanceCount() * nextDanceMpCost;
        }

        mpConsume = calc(Stat.MP_CONSUME, mpConsume, null, skill);
        if (skill.isDance()) {
            return (int) calc(Stat.DANCE_MP_CONSUME_RATE, mpConsume, null, null);
        }

        if (skill.isMagic()) {
            return (int) calc(Stat.MAGICAL_MP_CONSUME_RATE, mpConsume, null, null);
        }

        return (int) calc(Stat.PHYSICAL_MP_CONSUME_RATE, mpConsume, null, null);
    }

    public int getMpInitialConsume(Skill skill) {
        WorldPartition.assertOwner();
        return skill == null ? 1 : (int) calc(Stat.MP_CONSUME, skill.getMpInitialConsume(), null, skill);
    }

    public byte getAttackElement() {
        WorldPartition.assertOwner();
        final Item weaponInstance = activeChar.getActiveWeaponInstance();

        if ((weaponInstance != null) && (weaponInstance.getAttackElementType() >= 0)) {
            return weaponInstance.getAttackElementType();
        }

        int tempVal = 0;
        final int[] stats = {0, 0, 0, 0, 0, 0};

        byte returnVal = -2;
        stats[0] = (int) calc(Stat.FIRE_POWER, template().getBaseFire(), null, null);
        stats[1] = (int) calc(Stat.WATER_POWER, template().getBaseWater(), null, null);
        stats[2] = (int) calc(Stat.WIND_POWER, template().getBaseWind(), null, null);
        stats[3] = (int) calc(Stat.EARTH_POWER, template().getBaseEarth(), null, null);
        stats[4] = (int) calc(Stat.HOLY_POWER, template().getBaseHoly(), null, null);
        stats[5] = (int) calc(Stat.DARK_POWER, template().getBaseDark(), null, null);
        for (byte x = 0; x < 6; x++) {
            if (stats[x] > tempVal) {
                returnVal = x;
                tempVal = stats[x];
            }
        }

        return returnVal;
    }

    public int getAttackElementValue(byte attackAttribute) {
        WorldPartition.assertOwner();
        switch (attackAttribute) {
            case Elementals.FIRE: {
                return (int) calc(Stat.FIRE_POWER, template().getBaseFire(), null, null);
            }
            case Elementals.WATER: {
                return (int) calc(Stat.WATER_POWER, template().getBaseWater(), null, null);
            }
            case Elementals.WIND: {
                return (int) calc(Stat.WIND_POWER, template().getBaseWind(), null, null);
            }
            case Elementals.EARTH: {
                return (int) calc(Stat.EARTH_POWER, template().getBaseEarth(), null, null);
            }
            case Elementals.HOLY: {
                return (int) calc(Stat.HOLY_POWER, template().getBaseHoly(), null, null);
            }
            case Elementals.DARK: {
                return (int) calc(Stat.DARK_POWER, template().getBaseDark(), null, null);
            }
            default: {
                return 0;
            }
        }
    }

    public int getDefenseElementValue(byte defenseAttribute) {
        WorldPartition.assertOwner();
        switch (defenseAttribute) {
            case Elementals.FIRE: {
                return (int) calc(Stat.FIRE_RES, template().getBaseFireRes(), null, null);
            }
            case Elementals.WATER: {
                return (int) calc(Stat.WATER_RES, template().getBaseWaterRes(), null, null);
            }
            case Elementals.WIND: {
                return (int) calc(Stat.WIND_RES, template().getBaseWindRes(), null, null);
            }
            case Elementals.EARTH: {
                return (int) calc(Stat.EARTH_RES, template().getBaseEarthRes(), null, null);
            }
            case Elementals.HOLY: {
                return (int) calc(Stat.HOLY_RES, template().getBaseHolyRes(), null, null);
            }
            case Elementals.DARK: {
                return (int) calc(Stat.DARK_RES, template().getBaseDarkRes(), null, null);
            }
            default: {
                return (int) template().getBaseElementRes();
            }
        }
    }

    public float getAttackTrait(TraitType traitType) {
        WorldPartition.assertOwner();
        return attackTraits[traitType.ordinal()];
    }

    public boolean hasAttackTrait(TraitType traitType) {
        WorldPartition.assertOwner();
        return attackTraitsCount[traitType.ordinal()] > 0;
    }

    public void addAttackTrait(TraitType traitType, float multiplier) {
        WorldPartition.assertOwner();
        attackTraits[traitType.ordinal()] *= multiplier;
        attackTraitsCount[traitType.ordinal()]++;
    }

    /** Undoes {@link #addAttackTrait}; a trait never added is left as is. */
    public void removeAttackTrait(TraitType traitType, float multiplier) {
        WorldPartition.assertOwner();
        if (attackTraitsCount[traitType.ordinal()] == 0) {
            return;
        }

        attackTraits[traitType.ordinal()] /= multiplier;
        attackTraitsCount[traitType.ordinal()]--;
    }

    public float getDefenceTrait(TraitType traitType) {
        WorldPartition.assertOwner();
        return defenceTraits[traitType.ordinal()];
    }

    public boolean hasDefenceTrait(TraitType traitType) {
        WorldPartition.assertOwner();
        return defenceTraitsCount[traitType.ordinal()] > 0;
    }

    public void addDefenceTrait(TraitType traitType, float multiplier) {
        WorldPartition.assertOwner();
        defenceTraits[traitType.ordinal()] *= multiplier;
        defenceTraitsCount[traitType.ordinal()]++;
    }

    /** Undoes {@link #addDefenceTrait}; a trait never added is left as is. */
    public void removeDefenceTrait(TraitType traitType, float multiplier) {
        WorldPartition.assertOwner();
        if (defenceTraitsCount[traitType.ordinal()] == 0) {
            return;
        }

        defenceTraits[traitType.ordinal()] /= multiplier;
        defenceTraitsCount[traitType.ordinal()]--;
    }

    public boolean isTraitInvul(TraitType traitType) {
        WorldPartition.assertOwner();
        return traitsInvul[traitType.ordinal()] > 0;
    }

    public void addTraitInvul(TraitType traitType) {
        WorldPartition.assertOwner();
        traitsInvul[traitType.ordinal()]++;
    }

    public void removeTraitInvul(TraitType traitType) {
        WorldPartition.assertOwner();
        if (traitsInvul[traitType.ordinal()] > 0) {
            traitsInvul[traitType.ordinal()]--;
        }
    }

    public int getMaxBuffCount() {
        WorldPartition.assertOwner();
        return Math.max(0, GameSettings.EFFECTS.get().buffs() + moreBuffs)
                + activeChar.getSkillLevel(DIVINE_INSPIRATION);
    }
}

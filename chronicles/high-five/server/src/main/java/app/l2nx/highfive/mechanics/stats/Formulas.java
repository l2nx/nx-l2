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
package app.l2nx.highfive.mechanics.stats;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.config.custom.ChampionMonstersConfig;
import app.l2nx.highfive.config.custom.ClassBalanceConfig;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.xml.HitConditionBonusData;
import app.l2nx.highfive.data.xml.KarmaLossData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Cubic;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.actor.stat.CreatureStat;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.item.type.ArmorType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.entity.zone.type.FortZone;
import app.l2nx.highfive.entity.zone.type.MotherTreeZone;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.util.MathUtil;
import java.util.ArrayList;
import java.util.List;

/**
 * Global calculations.
 */
public class Formulas {
    /** Without the copy that {@link TraitType#values} makes for every blow. */
    private static final TraitType[] TRAITS = TraitType.values();

    private static final int HP_REGENERATE_PERIOD = 3000; // 3 secs

    public static final byte SHIELD_DEFENSE_FAILED = 0;
    public static final byte SHIELD_DEFENSE_SUCCEED = 1;
    public static final byte SHIELD_DEFENSE_PERFECT_BLOCK = 2;

    private static final byte MELEE_ATTACK_RANGE = 40;

    /** 3 s for creatures, 5 min for doors. */
    public static int getRegeneratePeriod(Creature creature) {
        return creature.isDoor() ? HP_REGENERATE_PERIOD * 100 : HP_REGENERATE_PERIOD;
    }

    public static double calcHpRegen(Creature creature) {
        double init = (creature instanceof Player player)
                ? player.getTemplate().getBaseHpRegen(creature.getLevel())
                : creature.getTemplate().getBaseHpReg();
        double hpRegenMultiplier =
                creature.isRaid() ? NpcConfig.RAID_HP_REGEN_MULTIPLIER : PlayerConfig.HP_REGEN_MULTIPLIER;
        double hpRegenBonus = 0;

        if (ChampionMonstersConfig.CHAMPION_ENABLE && creature.isChampion()) {
            hpRegenMultiplier *= ChampionMonstersConfig.CHAMPION_HP_REGEN;
        }

        if (creature instanceof Player player) {
            if (SevenSignsFestival.getInstance().isFestivalInProgress() && player.isFestivalParticipant()) {
                hpRegenMultiplier *= calcFestivalRegenModifier(player);
            } else {
                final double siegeModifier = calcSiegeRegenModifier(player);
                if (siegeModifier > 0) {
                    hpRegenMultiplier *= siegeModifier;
                }
            }

            final Clan clan = player.getClan();
            if (player.isInsideZone(ZoneId.CLAN_HALL) && (clan != null) && (clan.getHideoutId() > 0)) {
                final ClanHallZone zone = ZoneManager.getInstance().getZone(player, ClanHallZone.class);
                final int posChIndex = zone == null ? -1 : zone.getResidenceId();
                final int clanHallIndex = clan.getHideoutId();
                if ((clanHallIndex > 0) && (clanHallIndex == posChIndex)) {
                    final ClanHall clansHall = ClanHallTable.getInstance().getClanHallById(clanHallIndex);
                    if ((clansHall != null) && (clansHall.getFunction(ClanHall.FUNC_RESTORE_HP) != null)) {
                        hpRegenMultiplier *= 1
                                + ((double) clansHall
                                                .getFunction(ClanHall.FUNC_RESTORE_HP)
                                                .getLevel()
                                        / 100);
                    }
                }
            }

            if (player.isInsideZone(ZoneId.CASTLE) && (clan != null) && (clan.getCastleId() > 0)) {
                final CastleZone zone = ZoneManager.getInstance().getZone(player, CastleZone.class);
                final int posCastleIndex = zone == null ? -1 : zone.getResidenceId();
                final int castleIndex = clan.getCastleId();
                if ((castleIndex > 0) && (castleIndex == posCastleIndex)) {
                    final Castle castle = CastleManager.getInstance().getCastleById(castleIndex);
                    if ((castle != null) && (castle.getFunction(Castle.FUNC_RESTORE_HP) != null)) {
                        hpRegenMultiplier *= 1
                                + ((double) castle.getFunction(Castle.FUNC_RESTORE_HP)
                                                .getLevel()
                                        / 100);
                    }
                }
            }

            if (player.isInsideZone(ZoneId.FORT) && (clan != null) && (clan.getFortId() > 0)) {
                final FortZone zone = ZoneManager.getInstance().getZone(player, FortZone.class);
                final int posFortIndex = zone == null ? -1 : zone.getResidenceId();
                final int fortIndex = clan.getFortId();
                if ((fortIndex > 0) && (fortIndex == posFortIndex)) {
                    final Fort fort = FortManager.getInstance().getFortById(fortIndex);
                    if ((fort != null) && (fort.getFunction(Fort.FUNC_RESTORE_HP) != null)) {
                        hpRegenMultiplier *= 1
                                + ((double) fort.getFunction(Fort.FUNC_RESTORE_HP)
                                                .getLevel()
                                        / 100);
                    }
                }
            }

            if (player.isInsideZone(ZoneId.MOTHER_TREE)) {
                final MotherTreeZone zone = ZoneManager.getInstance().getZone(player, MotherTreeZone.class);
                final int hpBonus = zone == null ? 0 : zone.getHpRegenBonus();
                hpRegenBonus += hpBonus;
            }

            if (player.isSitting()) {
                hpRegenMultiplier *= 1.5;
            } else if (!player.isMoving()) {
                hpRegenMultiplier *= 1.1;
            } else if (player.isRunning()) {
                hpRegenMultiplier *= 0.7;
            }

            init *= creature.getLevelMod() * BaseStat.CON.calcBonus(creature);
        } else if (creature.isPet()) {
            init = creature.asPet().getPetLevelData().getPetRegenHP() * NpcConfig.PET_HP_REGEN_MULTIPLIER;
        }

        return (creature.calcStat(Stat.REGENERATE_HP_RATE, Math.max(1, init), null, null) * hpRegenMultiplier)
                + hpRegenBonus;
    }

    public static double calcMpRegen(Creature creature) {
        double init = (creature instanceof Player player)
                ? player.getTemplate().getBaseMpRegen(creature.getLevel())
                : creature.getTemplate().getBaseMpReg();
        double mpRegenMultiplier =
                creature.isRaid() ? NpcConfig.RAID_MP_REGEN_MULTIPLIER : PlayerConfig.MP_REGEN_MULTIPLIER;
        double mpRegenBonus = 0;

        if (creature instanceof Player player) {
            if (SevenSignsFestival.getInstance().isFestivalInProgress() && player.isFestivalParticipant()) {
                mpRegenMultiplier *= calcFestivalRegenModifier(player);
            }

            if (player.isInsideZone(ZoneId.MOTHER_TREE)) {
                final MotherTreeZone zone = ZoneManager.getInstance().getZone(player, MotherTreeZone.class);
                final int mpBonus = zone == null ? 0 : zone.getMpRegenBonus();
                mpRegenBonus += mpBonus;
            }

            final Clan clan = player.getClan();
            if (player.isInsideZone(ZoneId.CLAN_HALL) && (clan != null) && (clan.getHideoutId() > 0)) {
                final ClanHallZone zone = ZoneManager.getInstance().getZone(player, ClanHallZone.class);
                final int posChIndex = zone == null ? -1 : zone.getResidenceId();
                final int clanHallIndex = clan.getHideoutId();
                if ((clanHallIndex > 0) && (clanHallIndex == posChIndex)) {
                    final ClanHall clansHall = ClanHallTable.getInstance().getClanHallById(clanHallIndex);
                    if ((clansHall != null) && (clansHall.getFunction(ClanHall.FUNC_RESTORE_MP) != null)) {
                        mpRegenMultiplier *= 1
                                + ((double) clansHall
                                                .getFunction(ClanHall.FUNC_RESTORE_MP)
                                                .getLevel()
                                        / 100);
                    }
                }
            }

            if (player.isInsideZone(ZoneId.CASTLE) && (clan != null) && (clan.getCastleId() > 0)) {
                final CastleZone zone = ZoneManager.getInstance().getZone(player, CastleZone.class);
                final int posCastleIndex = zone == null ? -1 : zone.getResidenceId();
                final int castleIndex = clan.getCastleId();
                if ((castleIndex > 0) && (castleIndex == posCastleIndex)) {
                    final Castle castle = CastleManager.getInstance().getCastleById(castleIndex);
                    if ((castle != null) && (castle.getFunction(Castle.FUNC_RESTORE_MP) != null)) {
                        mpRegenMultiplier *= 1
                                + ((double) castle.getFunction(Castle.FUNC_RESTORE_MP)
                                                .getLevel()
                                        / 100);
                    }
                }
            }

            if (player.isInsideZone(ZoneId.FORT) && (clan != null) && (clan.getFortId() > 0)) {
                final FortZone zone = ZoneManager.getInstance().getZone(player, FortZone.class);
                final int posFortIndex = zone == null ? -1 : zone.getResidenceId();
                final int fortIndex = clan.getFortId();
                if ((fortIndex > 0) && (fortIndex == posFortIndex)) {
                    final Fort fort = FortManager.getInstance().getFortById(fortIndex);
                    if ((fort != null) && (fort.getFunction(Fort.FUNC_RESTORE_MP) != null)) {
                        mpRegenMultiplier *= 1
                                + ((double) fort.getFunction(Fort.FUNC_RESTORE_MP)
                                                .getLevel()
                                        / 100);
                    }
                }
            }

            if (player.isSitting()) {
                mpRegenMultiplier *= 1.5;
            } else if (!player.isMoving()) {
                mpRegenMultiplier *= 1.1;
            } else if (player.isRunning()) {
                mpRegenMultiplier *= 0.7;
            }

            init *= creature.getLevelMod() * BaseStat.MEN.calcBonus(creature);
        } else if (creature.isPet()) {
            init = creature.asPet().getPetLevelData().getPetRegenMP() * NpcConfig.PET_MP_REGEN_MULTIPLIER;
        }

        return (creature.calcStat(Stat.REGENERATE_MP_RATE, Math.max(1, init), null, null) * mpRegenMultiplier)
                + mpRegenBonus;
    }

    public static double calcCpRegen(Player player) {
        final double init = player.controller().getTemplate().getBaseCpRegen(player.getLevel())
                * player.getLevelMod()
                * BaseStat.CON.calcBonus(player);
        double cpRegenMultiplier = PlayerConfig.CP_REGEN_MULTIPLIER;
        if (player.isSitting()) {
            cpRegenMultiplier *= 1.5;
        } else if (!player.isMoving()) {
            cpRegenMultiplier *= 1.1;
        } else if (player.isRunning()) {
            cpRegenMultiplier *= 0.7;
        }

        return player.calcStat(Stat.REGENERATE_CP_RATE, Math.max(1, init), null, null) * cpRegenMultiplier;
    }

    public static double calcFestivalRegenModifier(Player player) {
        final int[] festivalInfo = SevenSignsFestival.getInstance().getFestivalForPlayer(player);
        final int festivalId = festivalInfo[1];

        if (festivalId < 0) {
            return 0;
        }

        final int oracle = festivalInfo[0];
        int[] festivalCenter;

        if (oracle == SevenSigns.CABAL_DAWN) {
            festivalCenter = SevenSignsFestival.FESTIVAL_DAWN_PLAYER_SPAWNS[festivalId];
        } else {
            festivalCenter = SevenSignsFestival.FESTIVAL_DUSK_PLAYER_SPAWNS[festivalId];
        }

        final double distToCenter = player.calculateDistance2D(festivalCenter[0], festivalCenter[1], 0);

        return 1.0 - (distToCenter * 0.0005); // Maximum Decreased Regen of ~ -65%;
    }

    public static double calcSiegeRegenModifier(Player player) {
        if (player == null) {
            return 0;
        }

        final Clan clan = player.getClan();
        if (clan == null) {
            return 0;
        }

        final Siege siege = SiegeManager.getInstance().getSiege(player.getX(), player.getY(), player.getZ());
        if ((siege == null) || !siege.isInProgress()) {
            return 0;
        }

        final SiegeClan siegeClan = siege.getAttackerClan(clan.getId());
        final Npc flag = siegeClan == null ? null : siegeClan.getFirstFlag();
        if ((flag == null) || !LocationUtil.checkIfInRange(200, player, flag, true)) {
            return 0;
        }

        return 1.5;
    }

    private static boolean isACommonMonster(Damageable target) {
        return (target instanceof Attackable monster) && !monster.isRaid() && !monster.isRaidMinion();
    }

    public static double calcBlowDamage(Creature attacker, Damageable target, Skill skill, byte shld, boolean ss) {
        double defence = target.getPDef(attacker);

        switch (shld) {
            case SHIELD_DEFENSE_SUCCEED: {
                defence += target.getShldDef();
                break;
            }
            case SHIELD_DEFENSE_PERFECT_BLOCK: {
                return 1;
            }
        }

        final boolean isPvP = attacker.isPlayable() && target.isPlayable();
        final boolean isPvE = attacker.isPlayable() && target.isAttackable();
        final double power = skill.getPower(isPvP, isPvE);
        double damage = 0;
        final double proximityBonus = attacker.isBehind(target)
                ? 1.2
                : attacker.isInFrontOf(target)
                        ? 1
                        : 1.1; // TODO: bonus values are unconfirmed and possibly custom; verify against retail.
        final double ssboost = ss ? 1.458 : 1;
        double pvpBonus = 1;

        if (isPvP) {
            pvpBonus = attacker.calcStat(Stat.PVP_PHYS_SKILL_DMG, 1, null, null);
            pvpBonus *= ClassBalanceConfig.PVP_BLOW_SKILL_DAMAGE_MULTIPLIERS[
                    attacker.controller().getPlayerClass().getId()];

            defence *= target.calcStat(Stat.PVP_PHYS_SKILL_DEF, 1, null, null);
            defence *= ClassBalanceConfig.PVP_BLOW_SKILL_DEFENCE_MULTIPLIERS[
                    target.controller().getPlayerClass().getId()];
        }

        if (isPvE) {
            pvpBonus *= ClassBalanceConfig.PVE_BLOW_SKILL_DAMAGE_MULTIPLIERS[
                    attacker.controller().getPlayerClass().getId()];
        }

        if (attacker.isAttackable() && target.isPlayable()) {
            defence *= ClassBalanceConfig.PVE_BLOW_SKILL_DEFENCE_MULTIPLIERS[
                    target.controller().getPlayerClass().getId()];
        }

        final double baseMod = ((77 * (power + (attacker.getPAtk(target) * ssboost))) / defence);

        final double criticalMod = (attacker.calcStat(Stat.CRITICAL_DAMAGE, 1, target, skill));
        final double criticalModPos = (((attacker.calcStat(Stat.CRITICAL_DAMAGE_POS, 1, target, skill) - 1) / 2) + 1);
        final double criticalVulnMod = (target.calcStat(Stat.DEFENCE_CRITICAL_DAMAGE, 1, target, skill));
        final double criticalAddMod = ((attacker.calcStat(Stat.CRITICAL_DAMAGE_ADD, 0) * 6.1 * 77) / defence);
        final double criticalAddVuln = target.calcStat(Stat.DEFENCE_CRITICAL_DAMAGE_ADD, 0, target, skill);

        final double weaponTraitMod = calcWeaponTraitBonus(attacker, target);
        final double generalTraitMod = calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false);
        final double attributeMod = calcAttributeBonus(attacker, target, skill);

        final double weaponMod =
                PlayerConfig.RANDOMIZE_PHYSICAL_SKILL_DAMAGE ? attacker.getRandomDamageMultiplier() : 1.0;

        double penaltyMod = 1;
        if (isACommonMonster(target) && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY)) {
            final Player attackerPlayer = attacker.controller();
            if ((attackerPlayer != null) && ((target.getLevel() - attackerPlayer.getLevel()) >= 2)) {
                final int levelDiff = target.getLevel() - attackerPlayer.getLevel() - 1;
                if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length) {
                    penaltyMod *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
                } else {
                    penaltyMod *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
                }
            }
        }

        damage = (baseMod * criticalMod * criticalModPos * criticalVulnMod * proximityBonus * pvpBonus)
                + criticalAddMod
                + criticalAddVuln;
        damage *= weaponTraitMod;
        damage *= generalTraitMod;
        damage *= attributeMod;
        damage *= weaponMod;
        damage *= penaltyMod;

        return Math.max(damage, 1);
    }

    public static double calcBackstabDamage(Creature attacker, Damageable target, Skill skill, byte shld, boolean ss) {
        double defence = target.getPDef(attacker);

        switch (shld) {
            case SHIELD_DEFENSE_SUCCEED: {
                defence += target.getShldDef();
                break;
            }
            case SHIELD_DEFENSE_PERFECT_BLOCK: {
                return 1;
            }
        }

        final boolean isPvP = attacker.isPlayable() && target.isPlayer();
        final boolean isPvE = attacker.isPlayable() && target.isAttackable();
        double damage = 0;
        final double proximityBonus = attacker.isBehind(target) ? 1.2 : attacker.isInFrontOf(target) ? 1 : 1.1;
        final double ssboost = ss ? 1.458 : 1;
        double pvpBonus = 1;

        if (isPvP) {
            pvpBonus = attacker.calcStat(Stat.PVP_PHYS_SKILL_DMG, 1, null, null);
            pvpBonus *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DAMAGE_MULTIPLIERS[
                    attacker.controller().getPlayerClass().getId()];

            defence *= target.calcStat(Stat.PVP_PHYS_SKILL_DEF, 1, null, null);
            defence *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DEFENCE_MULTIPLIERS[
                    target.controller().getPlayerClass().getId()];
        }

        final double baseMod = ((77 * (skill.getPower(isPvP, isPvE) + attacker.getPAtk(target))) / defence) * ssboost;

        final double criticalMod = (attacker.calcStat(Stat.CRITICAL_DAMAGE, 1, target, skill));
        final double criticalModPos = (((attacker.calcStat(Stat.CRITICAL_DAMAGE_POS, 1, target, skill) - 1) / 2) + 1);
        final double criticalVulnMod = (target.calcStat(Stat.DEFENCE_CRITICAL_DAMAGE, 1, target, skill));
        final double criticalAddMod =
                ((attacker.calcStat(Stat.CRITICAL_DAMAGE_ADD, 0, target, skill) * 6.1 * 77) / defence);
        final double criticalAddVuln = target.calcStat(Stat.DEFENCE_CRITICAL_DAMAGE_ADD, 0, target, skill);

        final double generalTraitMod = calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false);
        final double attributeMod = calcAttributeBonus(attacker, target, skill);

        final double weaponMod =
                PlayerConfig.RANDOMIZE_PHYSICAL_SKILL_DAMAGE ? attacker.getRandomDamageMultiplier() : 1.0;

        double penaltyMod = 1;
        if (isACommonMonster(target) && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY)) {
            final Player attackerPlayer = attacker.controller();
            if ((attackerPlayer != null) && ((target.getLevel() - attackerPlayer.getLevel()) >= 2)) {
                final int levelDiff = target.getLevel() - attackerPlayer.getLevel() - 1;
                if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length) {
                    penaltyMod *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
                } else {
                    penaltyMod *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
                }
            }
        }

        damage = (baseMod * criticalMod * criticalModPos * criticalVulnMod * proximityBonus * pvpBonus)
                + criticalAddMod
                + criticalAddVuln;
        damage *= generalTraitMod;
        damage *= attributeMod;
        damage *= weaponMod;
        damage *= penaltyMod;

        return Math.max(damage, 1);
    }

    public static double calcPhysDam(
            Creature attacker, Damageable target, Skill skill, byte shld, boolean crit, boolean ss) {
        final boolean isPvP = attacker.isPlayable() && target.isPlayable();
        final boolean isPvE = attacker.isPlayable() && target.isAttackable();
        final double proximityBonus = attacker.isBehind(target) ? 1.2 : attacker.isInFrontOf(target) ? 1 : 1.1;
        double damage = attacker.getPAtk(target);
        double defence = target.getPDef(attacker);

        if (isPvP) {
            defence *= (skill == null)
                    ? target.calcStat(Stat.PVP_PHYSICAL_DEF, 1, null, null)
                    : target.calcStat(Stat.PVP_PHYS_SKILL_DEF, 1, null, null);
            defence *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DEFENCE_MULTIPLIERS[
                    target.controller().getPlayerClass().getId()];
        }

        switch (shld) {
            case SHIELD_DEFENSE_SUCCEED: {
                if (!PlayerConfig.ALT_GAME_SHIELD_BLOCKS) {
                    defence += target.getShldDef();
                }
                break;
            }
            case SHIELD_DEFENSE_PERFECT_BLOCK: {
                return 1;
            }
        }

        final int ssBoost = ss ? 2 : 1;
        damage = (skill != null)
                ? ((damage * ssBoost) + skill.getPower(attacker, target, isPvP, isPvE))
                : (damage * ssBoost);
        if (crit) {
            damage = 2
                    * attacker.calcStat(Stat.CRITICAL_DAMAGE, 1, target, skill)
                    * attacker.calcStat(Stat.CRITICAL_DAMAGE_POS, 1, target, skill)
                    * target.calcStat(Stat.DEFENCE_CRITICAL_DAMAGE, 1, target, null)
                    * ((76 * damage * proximityBonus) / defence);
            damage += ((attacker.calcStat(Stat.CRITICAL_DAMAGE_ADD, 0, target, skill) * 77) / defence);
            damage += target.calcStat(Stat.DEFENCE_CRITICAL_DAMAGE_ADD, 0, target, skill);

            if (skill == null) {
                if (isPvP) {
                    damage *= ClassBalanceConfig.PVP_PHYSICAL_ATTACK_CRITICAL_DAMAGE_MULTIPLIERS[
                            attacker.controller().getPlayerClass().getId()];
                } else if (isPvE) {
                    damage *= ClassBalanceConfig.PVE_PHYSICAL_ATTACK_CRITICAL_DAMAGE_MULTIPLIERS[
                            attacker.controller().getPlayerClass().getId()];
                }
            } else {
                if (isPvP) {
                    damage *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_CRITICAL_DAMAGE_MULTIPLIERS[
                            attacker.controller().getPlayerClass().getId()];
                } else if (isPvE) {
                    damage *= ClassBalanceConfig.PVE_PHYSICAL_SKILL_CRITICAL_DAMAGE_MULTIPLIERS[
                            attacker.controller().getPlayerClass().getId()];
                }
            }
        } else {
            damage = (76 * damage * proximityBonus) / defence;
        }

        damage *= calcAttackTraitBonus(attacker, target);

        if (((skill == null) && PlayerConfig.RANDOMIZE_AUTO_ATTACK_DAMAGE)
                || ((skill != null) && PlayerConfig.RANDOMIZE_PHYSICAL_SKILL_DAMAGE)) {
            damage *= attacker.getRandomDamageMultiplier();
        }

        if ((shld > 0) && PlayerConfig.ALT_GAME_SHIELD_BLOCKS) {
            damage -= target.getShldDef();
            if (damage < 0) {
                damage = 0;
            }
        }

        if ((damage > 0) && (damage < 1)) {
            damage = 1;
        } else if (damage < 0) {
            damage = 0;
        }

        if (isPvP) {
            if (skill == null) {
                damage *= attacker.calcStat(Stat.PVP_PHYSICAL_DMG, 1, null, null);
                damage *= ClassBalanceConfig.PVP_PHYSICAL_ATTACK_DAMAGE_MULTIPLIERS[
                        attacker.controller().getPlayerClass().getId()];
            } else {
                damage *= attacker.calcStat(Stat.PVP_PHYS_SKILL_DMG, 1, null, null);
                damage *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DAMAGE_MULTIPLIERS[
                        attacker.controller().getPlayerClass().getId()];
            }
        }

        if (skill != null) {
            damage = attacker.calcStat(Stat.PHYSICAL_SKILL_POWER, damage, null, null);
        }

        damage *= calcAttributeBonus(attacker, target, skill);
        if (target.isAttackable()) {
            final Weapon weapon = attacker.getActiveWeaponItem();
            if ((weapon != null)
                    && ((weapon.getItemType() == WeaponType.BOW) || (weapon.getItemType() == WeaponType.CROSSBOW))) {
                if (skill != null) {
                    damage *= attacker.calcStat(Stat.PVE_BOW_SKILL_DMG, 1, null, null);
                } else {
                    damage *= attacker.calcStat(Stat.PVE_BOW_DMG, 1, null, null);
                }
            } else {
                damage *= attacker.calcStat(Stat.PVE_PHYSICAL_DMG, 1, null, null);

                if (attacker.isPlayable()) {
                    if (skill == null) {
                        damage *= ClassBalanceConfig.PVE_PHYSICAL_ATTACK_DAMAGE_MULTIPLIERS[
                                attacker.controller().getPlayerClass().getId()];
                    } else {
                        damage *= ClassBalanceConfig.PVE_PHYSICAL_SKILL_DAMAGE_MULTIPLIERS[
                                attacker.controller().getPlayerClass().getId()];
                    }
                }
            }

            if (isACommonMonster(target) && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY)) {
                final Player attackerPlayer = attacker.controller();
                if ((attackerPlayer != null) && ((target.getLevel() - attackerPlayer.getLevel()) >= 2)) {
                    final int levelDiff = target.getLevel() - attackerPlayer.getLevel() - 1;
                    if (skill != null) {
                        if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length) {
                            damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
                        } else {
                            damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
                        }
                    } else if (crit) {
                        if (levelDiff >= NpcConfig.NPC_CRIT_DMG_PENALTY.length) {
                            damage *= NpcConfig.NPC_CRIT_DMG_PENALTY[NpcConfig.NPC_CRIT_DMG_PENALTY.length - 1];
                        } else {
                            damage *= NpcConfig.NPC_CRIT_DMG_PENALTY[levelDiff];
                        }
                    } else {
                        if (levelDiff >= NpcConfig.NPC_DMG_PENALTY.length) {
                            damage *= NpcConfig.NPC_DMG_PENALTY[NpcConfig.NPC_DMG_PENALTY.length - 1];
                        } else {
                            damage *= NpcConfig.NPC_DMG_PENALTY[levelDiff];
                        }
                    }
                }
            }
        }

        return damage;
    }

    public static double calcMagicDam(
            Creature attacker, Damageable target, Skill skill, byte shld, boolean sps, boolean bss, boolean mcrit) {
        double mDef = target.getMDef(attacker, skill);
        switch (shld) {
            case SHIELD_DEFENSE_SUCCEED: {
                mDef += target.getShldDef();
                break;
            }
            case SHIELD_DEFENSE_PERFECT_BLOCK: {
                return 1;
            }
        }

        double mAtk = attacker.getMAtk(target, skill);
        final boolean isPvP = attacker.isPlayable() && target.isPlayable();
        final boolean isPvE = attacker.isPlayable() && target.isAttackable();

        if (isPvP) {
            if (skill.isMagic()) {
                mDef *= target.calcStat(Stat.PVP_MAGICAL_DEF, 1, null, null);
                mDef *= ClassBalanceConfig.PVP_MAGICAL_SKILL_DEFENCE_MULTIPLIERS[
                        target.controller().getPlayerClass().getId()];
            } else {
                mDef *= target.calcStat(Stat.PVP_PHYS_SKILL_DEF, 1, null, null);
                mDef *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DEFENCE_MULTIPLIERS[
                        target.controller().getPlayerClass().getId()];
            }
        }

        mAtk *= bss ? 4 : sps ? 2 : 1;

        double damage = ((91 * Math.sqrt(mAtk)) / mDef) * skill.getPower(attacker, target, isPvP, isPvE);

        if (PlayerConfig.ALT_GAME_MAGICFAILURES && !calcMagicSuccess(attacker, target, skill)) {
            if (attacker.isPlayer()) {
                if (calcMagicSuccess(attacker, target, skill) && ((target.getLevel() - attacker.getLevel()) <= 9)) {
                    if (skill.hasEffectType(EffectType.HP_DRAIN)) {
                        attacker.tell(MessageKey.DRAIN_WAS_ONLY_50_PERCENT_SUCCESSFUL);
                    } else {
                        attacker.tell(MessageKey.YOUR_ATTACK_HAS_FAILED);
                    }

                    damage /= 2;
                } else {
                    final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_HAS_RESISTED_YOUR_S2);
                    sm.text(target.getName());
                    sm.skill(skill.getId(), skill.getLevel());
                    attacker.tell(sm.build());
                    damage = 1;
                }
            }

            if (target.isPlayer()) {
                final MessageShownBuilder sm = (skill.hasEffectType(EffectType.HP_DRAIN))
                        ? MessageShown.builder(MessageKey.YOU_RESISTED_C1_S_DRAIN)
                        : MessageShown.builder(MessageKey.YOU_RESISTED_C1_S_MAGIC);
                sm.text(attacker.getName());
                target.tell(sm.build());
            }
        } else if (mcrit) {
            damage *= attacker.isPlayer() && target.isPlayer() ? 2.5 : 3;
            damage *= attacker.calcStat(Stat.MAGIC_CRIT_DMG, 1, null, null);

            if (attacker.isPlayable()) {
                damage *= target.isPlayable()
                        ? ClassBalanceConfig.PVP_MAGICAL_SKILL_CRITICAL_DAMAGE_MULTIPLIERS[
                                attacker.controller().getPlayerClass().getId()]
                        : ClassBalanceConfig.PVE_MAGICAL_SKILL_CRITICAL_DAMAGE_MULTIPLIERS[
                                attacker.controller().getPlayerClass().getId()];
            }
        }

        if (PlayerConfig.RANDOMIZE_MAGICAL_SKILL_DAMAGE) {
            damage *= attacker.getRandomDamageMultiplier();
        }

        if (isPvP) {
            final Stat stat;
            if (skill.isMagic()) {
                stat = Stat.PVP_MAGICAL_DMG;
                damage *= ClassBalanceConfig.PVP_MAGICAL_SKILL_DAMAGE_MULTIPLIERS[
                        attacker.controller().getPlayerClass().getId()];
            } else {
                stat = Stat.PVP_PHYS_SKILL_DMG;
                damage *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_DAMAGE_MULTIPLIERS[
                        attacker.controller().getPlayerClass().getId()];
            }
            damage *= attacker.calcStat(stat, 1, null, null);
        }

        damage *= calcAttributeBonus(attacker, target, skill);

        if (target.isAttackable()) {
            damage *= attacker.calcStat(Stat.PVE_MAGICAL_DMG, 1, null, null);

            final Player attackerPlayer = attacker.controller();
            if (attackerPlayer != null) {
                damage *= ClassBalanceConfig.PVE_MAGICAL_SKILL_DAMAGE_MULTIPLIERS[
                        attackerPlayer.getPlayerClass().getId()];

                if (isACommonMonster(target)
                        && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY)
                        && ((target.getLevel() - attackerPlayer.getLevel()) >= 2)) {
                    final int levelDiff = target.getLevel() - attackerPlayer.getLevel() - 1;
                    if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length) {
                        damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
                    } else {
                        damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
                    }
                }
            }
        }

        return damage;
    }

    public static double calcMagicDam(Cubic attacker, Damageable target, Skill skill, boolean mcrit, byte shld) {
        double mDef = target.getMDef(attacker.getOwner(), skill);
        switch (shld) {
            case SHIELD_DEFENSE_SUCCEED: {
                mDef += target.getShldDef(); // kamael
                break;
            }
            case SHIELD_DEFENSE_PERFECT_BLOCK: {
                return 1;
            }
        }

        final int mAtk = attacker.getCubicPower();
        final boolean isPvP = target.isPlayable();
        final boolean isPvE = target.isAttackable();

        double damage = 91 * ((mAtk + skill.getPower(isPvP, isPvE)) / mDef);

        final Player owner = attacker.getOwner();
        if (PlayerConfig.ALT_GAME_MAGICFAILURES && !calcMagicSuccess(owner, target, skill)) {
            if (calcMagicSuccess(owner, target, skill) && ((target.getLevel() - skill.getMagicLevel()) <= 9)) {
                if (skill.hasEffectType(EffectType.HP_DRAIN)) {
                    owner.tell(MessageKey.DRAIN_WAS_ONLY_50_PERCENT_SUCCESSFUL);
                } else {
                    owner.tell(MessageKey.YOUR_ATTACK_HAS_FAILED);
                }

                damage /= 2;
            } else {
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_HAS_RESISTED_YOUR_S2);
                sm.text(target.getName());
                sm.skill(skill.getId(), skill.getLevel());
                owner.tell(sm.build());
                damage = 1;
            }

            if (target.isPlayer()) {
                if (skill.hasEffectType(EffectType.HP_DRAIN)) {
                    final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_RESISTED_C1_S_DRAIN);
                    sm.text(owner.getName());
                    target.tell(sm.build());
                } else {
                    final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_RESISTED_C1_S_MAGIC);
                    sm.text(owner.getName());
                    target.tell(sm.build());
                }
            }
        } else if (mcrit) {
            damage *= 3;
        }

        damage *= calcAttributeBonus(owner, target, skill);

        if (target.isAttackable()) {
            damage *= owner.calcStat(Stat.PVE_MAGICAL_DMG, 1, null, null);
            damage *= ClassBalanceConfig.PVE_MAGICAL_SKILL_DAMAGE_MULTIPLIERS[
                    owner.getPlayerClass().getId()];

            if (isACommonMonster(target)
                    && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY)
                    && ((target.getLevel() - owner.getLevel()) >= 2)) {
                final int levelDiff = target.getLevel() - attacker.getOwner().getLevel() - 1;
                if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length) {
                    damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
                } else {
                    damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
                }
            }
        }

        return damage;
    }

    public static boolean calcCrit(Creature attacker, Damageable target) {
        return calcCrit(attacker, target, null);
    }

    public static boolean calcCrit(Creature attacker, Damageable target, Skill skill) {
        double rate;
        if (skill != null) {
            rate = skill.getBaseCritRate() * 10 * BaseStat.STR.calcBonus(attacker);
        } else {
            rate = attacker.calcStat(
                    Stat.CRITICAL_RATE_POS, attacker.getStat().getCriticalHit(target, null), target, skill);
        }

        final boolean isPvP = attacker.isPlayable() && target.isPlayable();
        if (skill == null) {
            if (isPvP) {
                rate *= ClassBalanceConfig.PVP_PHYSICAL_ATTACK_CRITICAL_CHANCE_MULTIPLIERS[
                        attacker.controller().getPlayerClass().getId()];
            } else if (attacker.isPlayable() && target.isAttackable()) {
                rate *= ClassBalanceConfig.PVE_PHYSICAL_ATTACK_CRITICAL_CHANCE_MULTIPLIERS[
                        attacker.controller().getPlayerClass().getId()];
            }
        } else {
            if (isPvP) {
                rate *= ClassBalanceConfig.PVP_PHYSICAL_SKILL_CRITICAL_CHANCE_MULTIPLIERS[
                        attacker.controller().getPlayerClass().getId()];
            } else if (attacker.isPlayable() && target.isAttackable()) {
                rate *= ClassBalanceConfig.PVE_PHYSICAL_SKILL_CRITICAL_CHANCE_MULTIPLIERS[
                        attacker.controller().getPlayerClass().getId()];
            }
        }

        return (target.calcStat(Stat.DEFENCE_CRITICAL_RATE, rate, null, null)
                        + target.calcStat(Stat.DEFENCE_CRITICAL_RATE_ADD, 0, null, null))
                > ClockBridge.random().nextInt(1000);
    }

    public static boolean calcMCrit(double mRate) {
        return mRate > ClockBridge.random().nextInt(1000);
    }

    public static boolean calcAtkBreak(Creature target, double dmg) {
        if (target.isChanneling()) {
            return false;
        }

        double init = 0;

        if (PlayerConfig.ALT_GAME_CANCEL_CAST && target.isCastingNow()) {
            init = 15;
        }

        if (PlayerConfig.ALT_GAME_CANCEL_BOW && target.isAttackingNow()) {
            final Weapon wpn = target.getActiveWeaponItem();
            if ((wpn != null) && (wpn.getItemType() == WeaponType.BOW)) {
                init = 15;
            }
        }

        if (target.isRaid() || target.isInvul() || (init <= 0)) {
            return false;
        }

        init += Math.sqrt(13 * dmg);
        init -= ((BaseStat.MEN.calcBonus(target) * 100) - 100);
        double rate = target.calcStat(Stat.ATTACK_CANCEL, init, null, null);
        rate = Math.clamp(rate, 1, 99);

        return ClockBridge.random().nextInt(100) < rate;
    }

    public static int calcPAtkSpd(Creature attacker, Creature target, double rate) {
        // Attack speed 312 equals about 1500 ms delay.
        if (rate < 2) {
            return 2700;
        }

        return (int) (470000 / rate);
    }

    public static int calcAtkSpd(Creature attacker, Skill skill, double skillTime) {
        if (skill.isMagic()) {
            return (int) ((skillTime / attacker.getMAtkSpd()) * 333);
        }

        return (int) ((skillTime / attacker.getPAtkSpd()) * 300);
    }

    public static boolean calcHitMiss(Creature attacker, Damageable target) {
        int chance = (80 + (2 * (attacker.getAccuracy() - target.getEvasionRate(attacker)))) * 10;

        chance *= HitConditionBonusData.getInstance().getConditionBonus(attacker, target);

        chance = Math.max(chance, 200);
        chance = Math.min(chance, 980);

        return chance < ClockBridge.random().nextInt(1000);
    }

    public static byte calcShldUse(Creature attacker, Damageable target, Skill skill, boolean sendSysMsg) {
        if ((skill != null) && skill.ignoreShield()) {
            return 0;
        }

        if (!(target instanceof Creature defender)) {
            return 0;
        }
        final ItemTemplate item = defender.getSecondaryWeaponItem();
        if ((item == null) || !(item instanceof Armor) || (((Armor) item).getItemType() == ArmorType.SIGIL)) {
            return 0;
        }

        double shldRate = target.calcStat(Stat.SHIELD_RATE, 0, attacker, null) * BaseStat.DEX.calcBonus(defender);
        if (shldRate <= 1e-6) {
            return 0;
        }

        final int degreeside = (int) target.calcStat(Stat.SHIELD_DEFENCE_ANGLE, 0, null, null) + 120;
        if ((degreeside < 360)
                && (Math.abs(target.calculateDirectionTo(attacker)
                                - LocationUtil.convertHeadingToDegree(target.getHeading()))
                        > (degreeside / 2))) {
            return 0;
        }

        byte shldSuccess = SHIELD_DEFENSE_FAILED;

        // If attacker use bow and target wear shield, shield block rate is multiplied by 1.3 (30%).
        final Weapon atWeapon = attacker.getActiveWeaponItem();
        if ((atWeapon != null) && (atWeapon.getItemType() == WeaponType.BOW)) {
            shldRate *= 1.3;
        }

        if ((shldRate > 0)
                && ((100 - PlayerConfig.ALT_PERFECT_SHLD_BLOCK)
                        < ClockBridge.random().nextInt(100))) {
            shldSuccess = SHIELD_DEFENSE_PERFECT_BLOCK;
        } else if (shldRate > ClockBridge.random().nextInt(100)) {
            shldSuccess = SHIELD_DEFENSE_SUCCEED;
        }

        if (sendSysMsg && (target instanceof Player enemy)) {
            switch (shldSuccess) {
                case SHIELD_DEFENSE_SUCCEED: {
                    enemy.tell(MessageKey.YOUR_SHIELD_DEFENSE_HAS_SUCCEEDED);
                    break;
                }
                case SHIELD_DEFENSE_PERFECT_BLOCK: {
                    enemy.tell(MessageKey.YOUR_EXCELLENT_SHIELD_DEFENSE_WAS_A_SUCCESS);
                    break;
                }
            }
        }

        return shldSuccess;
    }

    public static byte calcShldUse(Creature attacker, Damageable target, Skill skill) {
        return calcShldUse(attacker, target, skill, true);
    }

    public static byte calcShldUse(Creature attacker, Damageable target) {
        return calcShldUse(attacker, target, null, true);
    }

    public static boolean calcMagicAffected(Creature actor, Creature target, Skill skill) {
        double defence = 0;
        if (skill.isActive() && skill.hasNegativeEffect()) {
            defence = target.getMDef(actor, skill);
        }

        final double attack =
                2 * actor.getMAtk(target, skill) * calcGeneralTraitBonus(actor, target, skill.getTraitType(), false);
        double d = (attack - defence) / (attack + defence);

        if (skill.isDebuff()) {
            if (target.calcStat(Stat.DEBUFF_IMMUNITY, 0, null, skill) > 0) {
                return false;
            }
        }

        d += 0.5 * ClockBridge.random().nextGaussian();
        return d > 0;
    }

    public static double calcLvlBonusMod(Creature attacker, Damageable target, Skill skill) {
        final int attackerLvl = skill.getMagicLevel() > 0 ? skill.getMagicLevel() : attacker.getLevel();
        final double skillLevelBonusRateMod = 1 + (skill.getLvlBonusRate() / 100.);
        final double lvlMod = 1 + ((attackerLvl - target.getLevel()) / 100.);
        return skillLevelBonusRateMod * lvlMod;
    }

    public static boolean calcEffectSuccess(Creature attacker, Creature target, Skill skill) {
        if (target.isDoor() || (target instanceof SiegeFlag)) {
            return false;
        }

        if (skill.isDebuff() && (target.calcStat(Stat.DEBUFF_IMMUNITY, 0, attacker, skill) > 0)) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_HAS_RESISTED_YOUR_S2);
            sm.text(target.getName());
            sm.skill(skill.getId(), skill.getLevel());
            attacker.tell(sm.build());
            return false;
        }

        final int activateRate = skill.getActivateRate();
        if ((activateRate == -1) || (activateRate > 99) || (skill.getBasicProperty() == BaseStat.NONE)) {
            return true;
        }

        int magicLevel = skill.getMagicLevel();
        if (magicLevel <= -1) {
            magicLevel = target.getLevel() + 3;
        }

        int targetBaseStat = 0;
        switch (skill.getBasicProperty()) {
            case STR: {
                targetBaseStat = target.getSTR();
                break;
            }
            case DEX: {
                targetBaseStat = target.getDEX();
                break;
            }
            case CON: {
                targetBaseStat = target.getCON();
                break;
            }
            case INT: {
                targetBaseStat = target.getINT();
                break;
            }
            case MEN: {
                targetBaseStat = target.getMEN();
                break;
            }
            case WIT: {
                targetBaseStat = target.getWIT();
                break;
            }
        }

        final double baseMod =
                ((((((magicLevel - target.getLevel()) + 3) * skill.getLvlBonusRate()) + activateRate) + 30.0)
                        - targetBaseStat);
        final double elementMod = calcAttributeBonus(attacker, target, skill);
        final double traitMod = calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false);
        final double buffDebuffMod =
                1 + (target.calcStat(skill.isDebuff() ? Stat.DEBUFF_VULN : Stat.BUFF_VULN, 1, null, null) / 100);
        double mAtkMod = 1;

        if (skill.isMagic()) {
            final double mAtk = attacker.getMAtk(null, null);
            double val = 0;
            if (attacker.isChargedShot(ShotType.BLESSED_SPIRITSHOTS)) {
                val = mAtk * 3.0;
            }

            val += mAtk;
            val = (Math.sqrt(val) / target.getMDef(null, null)) * 11.0;
            mAtkMod = val;
        }

        final double rate = baseMod * elementMod * traitMod * mAtkMod * buffDebuffMod;
        final double finalRate = traitMod > 0 ? Math.clamp(rate, skill.getMinChance(), skill.getMaxChance()) : 0;

        if (finalRate <= ClockBridge.random().nextInt(100)) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_HAS_RESISTED_YOUR_S2);
            sm.text(target.getName());
            sm.skill(skill.getId(), skill.getLevel());
            attacker.tell(sm.build());
            return false;
        }

        return true;
    }

    public static boolean calcCubicSkillSuccess(Cubic attacker, Creature target, Skill skill, byte shld) {
        if (skill.isDebuff()) {
            if (skill.getPower() == -1) {
                return true;
            } else if (target.calcStat(Stat.DEBUFF_IMMUNITY, 0, null, skill) > 0) {
                return false;
            }
        }

        if (shld == SHIELD_DEFENSE_PERFECT_BLOCK) {
            return false;
        }

        if (calcBuffDebuffReflection(target, skill)) {
            return false;
        }

        final int activateRate = skill.getActivateRate();
        if ((activateRate == -1) || (activateRate > 99) || (skill.getBasicProperty() == BaseStat.NONE)) {
            return true;
        }

        final double baseRate = activateRate > 0 ? activateRate : skill.getPower();
        final double statMod = skill.getBasicProperty().calcBonus(target);
        double rate = (baseRate / statMod);

        final double resMod = calcGeneralTraitBonus(attacker.getOwner(), target, skill.getTraitType(), false);
        rate *= resMod;

        final double lvlBonusMod = calcLvlBonusMod(attacker.getOwner(), target, skill);
        rate *= lvlBonusMod;

        final double elementMod = calcAttributeBonus(attacker.getOwner(), target, skill);
        rate *= elementMod;

        final double finalRate = Math.clamp(rate, skill.getMinChance(), skill.getMaxChance());

        return (ClockBridge.random().nextInt(100) < finalRate);
    }

    public static boolean calcMagicSuccess(Creature attacker, Damageable target, Skill skill) {
        if ((skill.getPower() == -1) || (skill.getActivateRate() > 99)) {
            return true;
        }

        final double lvlModifier = MathUtil.pow(
                1.3,
                target.getLevel()
                        - (PlayerConfig.CALCULATE_MAGIC_SUCCESS_BY_SKILL_MAGIC_LEVEL && (skill.getMagicLevel() > 0)
                                ? skill.getMagicLevel()
                                : attacker.getLevel()));
        float targetModifier = 1;
        if (isACommonMonster(target) && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_MAGIC_PENALTY)) {
            final Player attackerPlayer = attacker.controller();
            if ((attackerPlayer != null) && ((target.getLevel() - attackerPlayer.getLevel()) >= 3)) {
                final int levelDiff = target.getLevel() - attackerPlayer.getLevel() - 2;
                if (levelDiff >= NpcConfig.NPC_SKILL_CHANCE_PENALTY.length) {
                    targetModifier = NpcConfig.NPC_SKILL_CHANCE_PENALTY[NpcConfig.NPC_SKILL_CHANCE_PENALTY.length - 1];
                } else {
                    targetModifier = NpcConfig.NPC_SKILL_CHANCE_PENALTY[levelDiff];
                }
            }
        }

        final double resModifier = target.calcStat(Stat.MAGIC_SUCCESS_RES, 1, null, skill);
        final int rate = 100 - Math.round((float) (lvlModifier * targetModifier * resModifier));

        return (ClockBridge.random().nextInt(100) < rate);
    }

    public static double calcManaDam(
            Creature attacker, Creature target, Skill skill, byte shld, boolean sps, boolean bss, boolean mcrit) {
        double mAtk = attacker.getMAtk(target, skill);
        double mDef = target.getMDef(attacker, skill);
        final boolean isPvP = attacker.isPlayable() && target.isPlayable();
        final boolean isPvE = attacker.isPlayable() && target.isAttackable();
        final double mp = target.getMaxMp();

        switch (shld) {
            case SHIELD_DEFENSE_SUCCEED: {
                mDef += target.getShldDef();
                break;
            }
            case SHIELD_DEFENSE_PERFECT_BLOCK: {
                return 1;
            }
        }

        mAtk *= bss ? 4 : sps ? 2 : 1;

        double damage = (Math.sqrt(mAtk) * skill.getPower(attacker, target, isPvP, isPvE) * (mp / 97)) / mDef;
        damage *= calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false);

        if (target.isAttackable()) {
            damage *= attacker.calcStat(Stat.PVE_MAGICAL_DMG, 1, null, null);

            final Player attackerPlayer = attacker.controller();
            if (attackerPlayer != null) {
                damage *= ClassBalanceConfig.PVE_MAGICAL_SKILL_DAMAGE_MULTIPLIERS[
                        attackerPlayer.getPlayerClass().getId()];

                if (isACommonMonster(target)
                        && (target.getLevel() >= NpcConfig.MIN_NPC_LEVEL_DMG_PENALTY)
                        && ((target.getLevel() - attackerPlayer.getLevel()) >= 2)) {
                    final int levelDiff = target.getLevel() - attackerPlayer.getLevel() - 1;
                    if (levelDiff >= NpcConfig.NPC_SKILL_DMG_PENALTY.length) {
                        damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[NpcConfig.NPC_SKILL_DMG_PENALTY.length - 1];
                    } else {
                        damage *= NpcConfig.NPC_SKILL_DMG_PENALTY[levelDiff];
                    }
                }
            }
        }

        if (PlayerConfig.ALT_GAME_MAGICFAILURES && !calcMagicSuccess(attacker, target, skill)) {
            if (attacker.isPlayer()) {
                final MessageShownBuilder sm =
                        MessageShown.builder(MessageKey.DAMAGE_IS_DECREASED_BECAUSE_C1_RESISTED_C2_S_MAGIC);
                sm.text(target.getName());
                sm.text(attacker.getName());
                attacker.tell(sm.build());
                damage /= 2;
            }

            if (target.isPlayer()) {
                final MessageShownBuilder sm2 = MessageShown.builder(MessageKey.C1_WEAKLY_RESISTED_C2_S_MAGIC);
                sm2.text(target.getName());
                sm2.text(attacker.getName());
                target.tell(sm2.build());
            }
        }

        if (mcrit) {
            damage *= 3;
            attacker.tell(MessageKey.MAGIC_CRITICAL_HIT);
        }

        return damage;
    }

    public static double calculateSkillResurrectRestorePercent(double baseRestorePercent, Creature caster) {
        if ((baseRestorePercent == 0) || (baseRestorePercent == 100)) {
            return baseRestorePercent;
        }

        double restorePercent = baseRestorePercent * BaseStat.WIT.calcBonus(caster);
        if ((restorePercent - baseRestorePercent) > 20.0) {
            restorePercent += 20.0;
        }

        restorePercent = Math.max(restorePercent, baseRestorePercent);
        restorePercent = Math.min(restorePercent, 90.0);

        return restorePercent;
    }

    public static boolean calcPhysicalSkillEvasion(Creature creature, Damageable target, Skill skill) {
        if (skill.isMagic() || skill.isDebuff()) {
            return false;
        }

        if (ClockBridge.random().nextInt(100) < target.calcStat(Stat.P_SKILL_EVASION, 0, null, skill)) {
            if (creature instanceof Player player) {
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_DODGES_THE_ATTACK);
                sm.text(target.getName());
                player.tell(sm.build());
            }

            if (target instanceof Player targetPlayer) {
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_HAVE_AVOIDED_C1_S_ATTACK_2);
                sm.text(creature.getName());
                targetPlayer.tell(sm.build());
            }

            return true;
        }

        return false;
    }

    public static boolean calcSkillMastery(Creature actor, Skill sk) {
        if (!(actor instanceof Player player)) {
            return false;
        }

        if (sk.isStatic()) {
            return false;
        }

        final int val = (int) actor.calcStat(Stat.SKILL_MASTERY, 0, null, null);
        if (val == 0) {
            return false;
        }

        double chance = 0;
        switch (val) {
            case 1: {
                chance = (BaseStat.STR).calcBonus(actor);
                break;
            }
            case 4: {
                chance = (BaseStat.INT).calcBonus(actor);
                break;
            }
        }

        chance *= actor.calcStat(Stat.SKILL_MASTERY_RATE, 1, null, null);
        return (ClockBridge.random().nextInt(100)
                < (chance
                        * ClassBalanceConfig.SKILL_MASTERY_CHANCE_MULTIPLIERS[
                                player.getPlayerClass().getId()]));
    }

    /** {@code skill} may be null. Skills without an element still use the attacker's biggest attack attribute. */
    public static double calcAttributeBonus(Creature attacker, Damageable target, Skill skill) {
        int attackAttribute;
        int defenceAttribute;

        if ((skill != null) && (skill.getElement() != -1)) {
            attackAttribute = attacker.getAttackElementValue(skill.getElement()) + skill.getElementPower();
            defenceAttribute = target.getDefenseElementValue(skill.getElement());
        } else {
            attackAttribute = attacker.getAttackElementValue(attacker.getAttackElement());
            defenceAttribute = target.getDefenseElementValue(attacker.getAttackElement());
        }

        final int diff = attackAttribute - defenceAttribute;
        if (diff > 0) {
            return Math.min(1.025 + (Math.sqrt(MathUtil.pow(diff, 3) / 2) * 0.0001), 1.25);
        } else if (diff < 0) {
            return Math.max(0.975 - (Math.sqrt(MathUtil.pow(-diff, 3) / 2) * 0.0001), 0.75);
        }

        return 1;
    }

    public static void calcDamageReflected(Creature attacker, Damageable target, Skill skill, boolean crit) {
        if (skill.isMagic() || (skill.getCastRange() > MELEE_ATTACK_RANGE)) {
            return;
        }

        final double chance = target.calcStat(Stat.VENGEANCE_SKILL_PHYSICAL_DAMAGE, 0, target, skill);
        if ((ClockBridge.random().nextInt(100) < chance) && (target instanceof Creature defender)) {
            if (target.isPlayer()) {
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_COUNTERED_C1_S_ATTACK);
                sm.text(attacker.getName());
                target.tell(sm.build());
            }

            if (attacker.isPlayer()) {
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_IS_PERFORMING_A_COUNTERATTACK);
                sm.text(target.getName());
                attacker.tell(sm.build());
            }

            double counterdmg = (((defender.getPAtk(attacker) * 10.0) * 70.0) / attacker.getPDef(target));
            counterdmg *= calcWeaponTraitBonus(attacker, target);
            counterdmg *= calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false);
            counterdmg *= calcAttributeBonus(attacker, target, skill);
            attacker.reduceCurrentHp(counterdmg, defender, skill);
            if (crit) // TODO: retail may counter once per skill effect on a crit; unverified.
            {
                attacker.reduceCurrentHp(counterdmg, defender, skill);
            }
        }
    }

    public static boolean calcBuffDebuffReflection(Creature target, Skill skill) {
        if (!skill.isDebuff() || (skill.getActivateRate() == -1)) {
            return false;
        }

        final double reflectChance =
                target.calcStat(skill.isMagic() ? Stat.REFLECT_SKILL_MAGIC : Stat.REFLECT_SKILL_PHYSIC, 0, null, skill);
        return reflectChance > ClockBridge.random().nextInt(100);
    }

    public static double calcFallDam(Creature creature, int fallHeight) {
        if (!GeneralConfig.ENABLE_FALLING_DAMAGE || (fallHeight < 0)) {
            return 0;
        }

        return creature.calcStat(Stat.FALL, (fallHeight * creature.getMaxHp()) / 1000, null, null);
    }

    public static boolean calcBlowSuccess(Creature creature, Damageable target, Skill skill) {
        final double dexMod = BaseStat.DEX.calcBonus(creature);

        final double blowChance = skill.getBlowChance();

        // TODO: position bonus values are unconfirmed and possibly custom; verify against retail.
        final double sideMod = (creature.isInFrontOf(target)) ? 1 : (creature.isBehind(target)) ? 2 : 1.5;

        final double baseRate = blowChance * dexMod * sideMod;
        final double rate = creature.calcStat(Stat.BLOW_RATE, baseRate, target, null);
        return ClockBridge.random().nextInt(100) < rate;
    }

    public static List<BuffInfo> calcCancelStealEffects(
            Creature creature, Creature target, Skill skill, String slot, int rate, int max) {
        final List<BuffInfo> canceled = new ArrayList<>(max);
        switch (slot) {
            case "buff": {
                final int cancelMagicLvl = skill == null ? creature.getLevel() : skill.getMagicLevel();
                final double vuln = target.calcStat(Stat.CANCEL_VULN, 0, target, null);
                final double prof = creature.calcStat(Stat.CANCEL_PROF, 0, target, null);
                final double resMod = 1 + (((vuln + prof) * -1) / 100);
                final double finalRate = rate / resMod;

                try (Snapshot<BuffInfo> buffs = ScratchBuffers.empty()) {
                    target.getEffectList().collectStealable(buffs);
                    for (int i = buffs.size() - 1; i >= 0; i--) {
                        final BuffInfo info = buffs.get(i);
                        if (!info.getSkill().canBeStolen()
                                || (!calcCancelSuccess(info, cancelMagicLvl, (int) finalRate, skill))) {
                            continue;
                        }

                        canceled.add(info);
                        if (canceled.size() >= max) {
                            break;
                        }
                    }
                }

                break;
            }
            case "debuff": {
                try (Snapshot<BuffInfo> debuffs = ScratchBuffers.empty()) {
                    target.getEffectList().collectDebuffs(debuffs);
                    for (int i = debuffs.size() - 1; i >= 0; i--) {
                        final BuffInfo info = debuffs.get(i);
                        if (info.getSkill().isDebuff()
                                && info.getSkill().canBeDispeled()
                                && (ClockBridge.random().nextInt(100) <= rate)) {
                            canceled.add(info);
                            if (canceled.size() >= max) {
                                break;
                            }
                        }
                    }
                }

                break;
            }
        }

        return canceled;
    }

    public static boolean calcCancelSuccess(BuffInfo info, int cancelMagicLvl, int rate, Skill skill) {
        final int chance = (int) (rate
                * (info.getSkill().getMagicLevel() > 0
                        ? 1 + ((cancelMagicLvl - info.getSkill().getMagicLevel()) / 100.)
                        : 1));
        return ClockBridge.random().nextInt(100) < Math.clamp(chance, skill.getMinChance(), skill.getMaxChance());
    }

    /**
     * The abnormal time comes from the skill definition and is global for all effects of the skill.
     */
    public static int calcEffectAbnormalTime(Creature caster, Creature target, Skill skill) {
        int time = skill.isPassive() || skill.isToggle() ? -1 : skill.getAbnormalTime();

        // Herb buffs hit master and servitor; the servitor gets half the duration.
        if ((target != null) && target.isServitor() && skill.isAbnormalInstant()) {
            time /= 2;
        }

        if (calcSkillMastery(caster, skill)) {
            time *= 2;
        }

        if ((caster != null)
                && (target != null)
                && skill.isDebuff()
                && GeneralConfig.DEBUFF_DURATION_USES_RESISTS
                && (time > 0)) {
            final double statMod = skill.getBasicProperty().calcBonus(target);
            final double resMod = calcGeneralTraitBonus(caster, target, skill.getTraitType(), false);
            final double lvlBonusMod = calcLvlBonusMod(caster, target, skill);
            final double elementMod = calcAttributeBonus(caster, target, skill);
            time = (int)
                    Math.ceil(Math.clamp(((time * resMod * lvlBonusMod * elementMod) / statMod), (time * 0.5), time));
        }

        return time;
    }

    public static boolean calcProbability(double baseChance, Creature attacker, Creature target, Skill skill) {
        return ClockBridge.random().nextInt(100)
                < ((((((skill.getMagicLevel() + baseChance) - target.getLevel()) + 30) - target.getINT())
                                * calcAttributeBonus(attacker, target, skill))
                        * calcGeneralTraitBonus(attacker, target, skill.getTraitType(), false));
    }

    public static int calculateKarmaLost(Player player, long finalExp) {
        final double karmaLossMod = KarmaLossData.getInstance().getModifier(player.getLevel());
        if (finalExp > 0) {
            return (int) ((Math.abs(finalExp / RatesConfig.RATE_KARMA_LOST) / karmaLossMod) / 30);
        }

        return (int) ((Math.abs(finalExp) / karmaLossMod) / 30);
    }

    public static int calculateKarmaGain(int pkCount, boolean isSummon) {
        int result = 43200;
        if (isSummon) {
            result = (int) ((((pkCount * 0.375) + 1) * 60) * 4) - 150;
            if (result > 10800) {
                return 10800;
            }
        }

        if (pkCount < 99) {
            result = (int) ((((pkCount * 0.5) + 1) * 60) * 12);
        } else if (pkCount < 180) {
            result = (int) ((((pkCount * 0.125) + 37.75) * 60) * 12);
        }

        return result;
    }

    public static double calcGeneralTraitBonus(
            Creature attacker, Damageable target, TraitType traitType, boolean ignoreResistance) {
        if (traitType == TraitType.NONE) {
            return 1.0;
        }

        // Only a creature has traits against something.
        final CreatureStat defence = target instanceof Creature defender ? defender.getStat() : null;
        if ((defence != null) && defence.isTraitInvul(traitType)) {
            return 0;
        }

        switch (traitType.getType()) {
            case 2: {
                if (!attacker.getStat().hasAttackTrait(traitType)
                        || (defence == null)
                        || !defence.hasDefenceTrait(traitType)) {
                    return 1.0;
                }
                break;
            }
            case 3: {
                if (ignoreResistance) {
                    return 1.0;
                }
                break;
            }
            default: {
                return 1.0;
            }
        }

        final double result = (attacker.getStat().getAttackTrait(traitType)
                        - (defence == null ? 1 : defence.getDefenceTrait(traitType)))
                + 1.0;
        return Math.clamp(result, 0.05, 2.0);
    }

    public static double calcWeaponTraitBonus(Creature attacker, Damageable target) {
        final TraitType type = attacker.getAttackType().getTraitType();
        if (!(target instanceof Creature defender)) {
            return 1;
        }
        final double result = defender.getStat().getDefenceTrait(type) - 1.0;
        return 1.0 - result;
    }

    public static double calcAttackTraitBonus(Creature attacker, Damageable target) {
        final double weaponTraitBonus = calcWeaponTraitBonus(attacker, target);
        if (weaponTraitBonus == 0) {
            return 0;
        }

        double weaknessBonus = 1.0;
        for (TraitType traitType : TRAITS) {
            if (traitType.getType() == 2) {
                weaknessBonus *= calcGeneralTraitBonus(attacker, target, traitType, true);
                if (weaknessBonus == 0) {
                    return 0;
                }
            }
        }

        return Math.clamp((weaponTraitBonus * weaknessBonus), 0.05, 2.0);
    }
}

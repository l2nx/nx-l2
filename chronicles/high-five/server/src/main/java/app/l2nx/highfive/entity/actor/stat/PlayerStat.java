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
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.PetLevelData;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.SubClassHolder;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.actor.transform.TransformTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLevelChanged;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.MoveType;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.vitality.Nevit;
import app.l2nx.highfive.vitality.Recommendations;
import app.l2nx.highfive.vitality.Vitality;

@SingleWriter
public class PlayerStat extends PlayableStat {

    private long startingExp;
    private int maxCubicCount = 1;
    private int talismanSlots;

    private boolean cloakSlot = false;

    public PlayerStat(Player player) {
        super(player);
    }

    @Override
    public boolean addExp(long value) {
        WorldPartition.assertOwner();
        final Player player = getActiveChar();

        if (!player.getAccessLevel().canGainExp()) {
            return false;
        }

        if (!super.addExp(value)) {
            return false;
        }

        if (!player.isCursedWeaponEquipped() && (player.getKarma() > 0) && !player.isInsideZone(ZoneId.PVP)) {
            final int karmaLost = Formulas.calculateKarmaLost(player, value);
            if (karmaLost > 0) {
                player.setKarma(player.getKarma() - karmaLost);
                final MessageShownBuilder msg = MessageShown.builder(MessageKey.YOUR_KARMA_HAS_BEEN_CHANGED_TO_S1);
                msg.number(player.getKarma());
                player.tell(msg.build());
            }
        }

        player.updateUserInfo();
        return true;
    }

    public boolean addExpAndSp(double addToExpValue, double addToSpValue, boolean useBonuses) {
        WorldPartition.assertOwner();
        final Player player = getActiveChar();

        if (!player.getAccessLevel().canGainExp()) {
            return false;
        }

        double addToExp = addToExpValue;
        double addToSp = addToSpValue;

        final double baseExp = addToExp;
        final double baseSp = addToSp;
        double bonusExp = 1;
        double bonusSp = 1;

        if (PlayerConfig.NEVIT_ENABLED && (addToExp > 0) && !player.isInsideZone(ZoneId.PEACE)) {
            if (player.getEffectList().getFirstEffect(EffectType.NEVITS_HOURGLASS) == null) {
                Recommendations.endPause(player);
            }

            Recommendations.startBonus(player);
        }

        if (useBonuses) {
            bonusExp = getExpBonusMultiplier();
            bonusSp = getSpBonusMultiplier();
        }

        if (PlayerConfig.NEVIT_ENABLED && (addToExp > 0) && !player.isInsideZone(ZoneId.PEACE)) {
            Nevit.hunt(player);
        }

        addToExp *= bonusExp;
        addToSp *= bonusSp;
        double ratioTakenByPlayer = 0;

        if (player.hasPet() && (player.calculateDistance3D(player.getSummon()) < PlayerConfig.ALT_PARTY_RANGE)) {
            final Pet pet = player.getSummon().asPet();
            ratioTakenByPlayer = pet.getPetLevelData().getOwnerExpTaken() / 100f;

            // Cap at 100%: a customized pet ratio above it would leave the owner negative exp/sp.
            if (ratioTakenByPlayer > 1) {
                ratioTakenByPlayer = 1;
            }

            if (!pet.isDead()) {
                pet.addExpAndSp(addToExp * (1 - ratioTakenByPlayer), addToSp * (1 - ratioTakenByPlayer));
            }

            addToExp *= ratioTakenByPlayer;
            addToSp *= ratioTakenByPlayer;
        }

        final long finalExp = Math.round(addToExp);
        final long finalSp = Math.round(addToSp);
        final boolean expAdded = addExp(finalExp);
        final boolean spAdded = addSp(finalSp);
        if (!expAdded && spAdded) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_SP);
            sm.number(finalSp);
            player.tell(sm.build());
        } else if (expAdded && !spAdded) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_HAVE_EARNED_S1_EXPERIENCE);
            sm.number(finalExp);
            player.tell(sm.build());
        } else if ((finalExp > 0) || (finalSp > 0)) {
            final MessageShownBuilder sm;
            if ((addToExp - baseExp) > 0) {
                sm = MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_EXP_BONUS_S2_AND_S3_SP_BONUS_S4);
                sm.number(finalExp);
                sm.number(Math.round(addToExp - baseExp));
                sm.number(finalSp);
                sm.number(Math.round(addToSp - baseSp));
            } else {
                sm = MessageShown.builder(MessageKey.YOU_HAVE_EARNED_S1_EXPERIENCE_AND_S2_SP);
                sm.number((long) addToExp);
                sm.number((long) addToSp);
            }

            player.tell(sm.build());
        }

        return true;
    }

    @Override
    public boolean removeExpAndSp(long addToExp, long addToSp) {
        WorldPartition.assertOwner();
        return removeExpAndSp(addToExp, addToSp, true);
    }

    public boolean removeExpAndSp(long addToExp, long addToSp, boolean sendMessage) {
        WorldPartition.assertOwner();
        final int level = getLevel();
        if (!super.removeExpAndSp(addToExp, addToSp)) {
            return false;
        }

        if (sendMessage) {
            MessageShownBuilder sm = MessageShown.builder(MessageKey.YOUR_EXPERIENCE_HAS_DECREASED_BY_S1);
            sm.number(addToExp);
            final Player player = getActiveChar();
            player.tell(sm.build());
            sm = MessageShown.builder(MessageKey.YOUR_SP_HAS_DECREASED_BY_S1);
            sm.number(addToSp);
            player.tell(sm.build());
            if (getLevel() < level) {
                player.broadcastStatusUpdate();
            }
        }

        return true;
    }

    @Override
    public boolean addLevel(byte value) {
        WorldPartition.assertOwner();
        if ((getLevel() + value) > (ExperienceData.getInstance().getMaxLevel() - 1)) {
            return false;
        }

        final Player player = getActiveChar();
        if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_LEVEL_CHANGED, player)) {
            EventDispatcher.getInstance()
                    .notifyEventAsync(
                            OnPlayerLevelChanged.builder()
                                    .player(player)
                                    .oldLevel(getLevel())
                                    .newLevel(getLevel() + value)
                                    .build(),
                            player);
        }

        final boolean levelIncreased = super.addLevel(value);
        if (levelIncreased) {
            if (!PlayerConfig.DISABLE_TUTORIAL) {
                final QuestState qs = player.getQuestState("Q00255_Tutorial");
                if (qs != null) {
                    qs.getQuest().notifyEvent("CE40", null, player);
                }
            }

            player.setCurrentCp(getMaxCp());
            Replication.emit(player, GestureShown.of(player, GestureShown.LEVEL_UP));
            player.tell(MessageKey.YOUR_LEVEL_HAS_INCREASED);
        }

        player.rewardSkills();

        final Clan clan = player.getClan();
        if (clan != null) {
            clan.broadcastToOnlineMembers(new PledgeShowMemberListUpdate(player));
        }

        if (player.isInParty()) {
            player.getParty().recalculatePartyLevel();
        }

        if (player.isTransformed() || player.isInStance()) {
            player.getTransformation().onLevelUp(player);
        }

        if (player.hasPet()) {
            final Pet pet = player.getSummon().asPet();
            if (pet.getPetData().isSynchLevel() && (pet.getLevel() != getLevel())) {
                final byte availableLevel = (byte) Math.min(pet.getPetData().getMaxLevel(), getLevel());
                pet.getStat().setLevel(availableLevel);
                pet.getStat().getExpForLevel(availableLevel);
                pet.setCurrentHp(pet.getMaxHp());
                pet.setCurrentMp(pet.getMaxMp());
                Replication.emit(pet, GestureShown.of(player, GestureShown.LEVEL_UP));
                pet.updateAndBroadcastStatus();
            }
        }

        final StatusUpdate su = new StatusUpdate(player);
        su.addAttribute(StatusUpdate.LEVEL, getLevel());
        su.addAttribute(StatusUpdate.MAX_CP, getMaxCp());
        su.addAttribute(StatusUpdate.MAX_HP, getMaxHp());
        su.addAttribute(StatusUpdate.MAX_MP, getMaxMp());
        player.sendPacket(su);

        player.refreshOverloaded();

        player.refreshExpertisePenalty();

        player.updateUserInfo();

        if (PlayerConfig.NEVIT_ENABLED) {
            Recommendations.show(player);
            Nevit.addPoints(player, 2000);
        }

        return levelIncreased;
    }

    @Override
    public boolean addSp(long value) {
        WorldPartition.assertOwner();
        if (!super.addSp(value)) {
            return false;
        }

        final Player player = getActiveChar();
        final StatusUpdate su = new StatusUpdate(player);
        su.addAttribute(StatusUpdate.SP, (int) getSp());
        player.sendPacket(su);

        return true;
    }

    @Override
    public long getExpForLevel(int level) {
        WorldPartition.assertOwner();
        return ExperienceData.getInstance().getExpForLevel(level);
    }

    @Override
    public Player getActiveChar() {
        WorldPartition.assertOwner();
        return (Player) super.getActiveChar();
    }

    @Override
    public long getExp() {
        WorldPartition.assertOwner();
        final Player player = getActiveChar();
        if (player.isSubClassActive()) {
            return player.getSubClass(player.getClassIndex()).getExp();
        }

        return super.getExp();
    }

    public long getBaseExp() {
        WorldPartition.assertOwner();
        return super.getExp();
    }

    @Override
    public void setExp(long value) {
        WorldPartition.assertOwner();
        final Player player = getActiveChar();
        if (player.isSubClassActive()) {
            player.getSubClass(player.getClassIndex()).setExp(value);
        } else {
            super.setExp(value);
        }
    }

    public long getStartingExp() {
        WorldPartition.assertOwner();
        return startingExp;
    }

    public void setStartingExp(long value) {
        WorldPartition.assertOwner();
        if (GeneralConfig.BOTREPORT_ENABLE) {
            startingExp = value;
        }
    }

    public int getMaxCubicCount() {
        WorldPartition.assertOwner();
        return maxCubicCount;
    }

    public void setMaxCubicCount(int value) {
        WorldPartition.assertOwner();
        maxCubicCount = value;
    }

    public int getTalismanSlots() {
        WorldPartition.assertOwner();
        return talismanSlots;
    }

    public void addTalismanSlots(int count) {
        WorldPartition.assertOwner();
        talismanSlots += count;
    }

    public boolean canEquipCloak() {
        WorldPartition.assertOwner();
        if (!getActiveChar().hasEnteredWorld()) {
            return true;
        }

        return cloakSlot;
    }

    public void setCloakSlotStatus(boolean cloakSlot) {
        WorldPartition.assertOwner();
        this.cloakSlot = cloakSlot;
    }

    @Override
    public byte getLevel() {
        WorldPartition.assertOwner();
        final Player player = getActiveChar();
        if (player.isSubClassActive()) {
            final SubClassHolder holder = player.getSubClass(player.getClassIndex());
            if (holder != null) {
                return holder.getLevel();
            }
        }

        return super.getLevel();
    }

    public byte getBaseLevel() {
        WorldPartition.assertOwner();
        return super.getLevel();
    }

    @Override
    public void setLevel(byte value) {
        WorldPartition.assertOwner();
        byte level = value;
        if (level > (ExperienceData.getInstance().getMaxLevel() - 1)) {
            level = (byte) (ExperienceData.getInstance().getMaxLevel() - 1);
        }

        final Player player = getActiveChar();
        if (player.isSubClassActive()) {
            player.getSubClass(player.getClassIndex()).setLevel(value);
        } else {
            super.setLevel(level);
        }
        StatChanges.maximumsChanged(player);
    }

    @Override
    public int getMaxCp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_CP, ((PlayerTemplate) template()).getBaseCpMax(getLevel()), null, null);
    }

    @Override
    public int getMaxHp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_HP, ((PlayerTemplate) template()).getBaseHpMax(getLevel()), null, null);
    }

    @Override
    public int getMaxMp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_MP, ((PlayerTemplate) template()).getBaseMpMax(getLevel()), null, null);
    }

    @Override
    public long getSp() {
        WorldPartition.assertOwner();
        final Player player = getActiveChar();
        if (player.isSubClassActive()) {
            return player.getSubClass(player.getClassIndex()).getSp();
        }

        return super.getSp();
    }

    public long getBaseSp() {
        WorldPartition.assertOwner();
        return super.getSp();
    }

    @Override
    public void setSp(long value) {
        WorldPartition.assertOwner();
        final Player player = getActiveChar();
        if (player.isSubClassActive()) {
            player.getSubClass(player.getClassIndex()).setSp(value);
        } else {
            super.setSp(value);
        }
    }

    /**
     * @param type movement type
     * @return the base move speed of given movement type.
     */
    @Override
    public double getBaseMoveSpeed(MoveType type) {
        WorldPartition.assertOwner();
        final Player player = getActiveChar();
        if (player.isTransformed()) {
            final TransformTemplate template = player.getTransformation().getTemplate(player);
            if (template != null) {
                return template.getBaseMoveSpeed(type);
            }
        } else if (player.isMounted()) {
            final PetLevelData data =
                    PetDataTable.getInstance().getPetLevelData(player.getMountNpcId(), player.getMountLevel());
            if (data != null) {
                return data.getSpeedOnRide(type);
            }
        }

        return super.getBaseMoveSpeed(type);
    }

    @Override
    public double getRunSpeed() {
        WorldPartition.assertOwner();
        double val = super.getRunSpeed() + PlayerConfig.RUN_SPD_BOOST;

        // Apply max run speed cap.
        final Player player = getActiveChar();
        if ((val > PlayerConfig.MAX_RUN_SPEED) && !player.isGM()) {
            return PlayerConfig.MAX_RUN_SPEED;
        }

        // Check for mount penalties.
        if (player.isMounted()) {
            // if level diff with mount >= 10, it decreases move speed by 50%
            if ((player.getMountLevel() - player.getLevel()) >= 10) {
                val /= 2;
            }

            // if mount is hungry, it decreases move speed by 50%
            if (player.isHungry()) {
                val /= 2;
            }
        }

        return val;
    }

    @Override
    public double getWalkSpeed() {
        WorldPartition.assertOwner();
        double val = super.getWalkSpeed() + PlayerConfig.RUN_SPD_BOOST;

        // Apply max run speed cap.
        final Player player = getActiveChar();
        if ((val > PlayerConfig.MAX_RUN_SPEED) && !player.isGM()) {
            return PlayerConfig.MAX_RUN_SPEED;
        }

        if (player.isMounted()) {
            // if level diff with mount >= 10, it decreases move speed by 50%
            if ((player.getMountLevel() - player.getLevel()) >= 10) {
                val /= 2;
            }

            // if mount is hungry, it decreases move speed by 50%
            if (player.isHungry()) {
                val /= 2;
            }
        }

        return val;
    }

    @Override
    public double getPAtkSpd() {
        WorldPartition.assertOwner();
        final double val = super.getPAtkSpd();
        if ((val > PlayerConfig.MAX_PATK_SPEED) && !getActiveChar().isGM()) {
            return PlayerConfig.MAX_PATK_SPEED;
        }

        return val;
    }

    public double getExpBonusMultiplier() {
        WorldPartition.assertOwner();
        double bonus = 1.0;
        double vitality = 1.0;
        double nevits = 1.0;
        double hunting = 1.0;
        double bonusExp = 1.0;

        // Bonus from Vitality System.
        vitality = Vitality.multiplierOf(getActiveChar());

        // Bonus from Nevit's Blessing
        nevits = Recommendations.multiplierOf(getActiveChar());

        // Bonus from Nevit's Hunting
        // TODO: Nevit's hunting bonus

        // Bonus exp from skills.
        bonusExp = 1 + (calc(Stat.BONUS_EXP, 0, null, null) / 100);
        if (vitality > 1.0) {
            bonus += (vitality - 1);
        }

        if (nevits > 1.0) {
            bonus += (nevits - 1);
        }

        if (hunting > 1.0) {
            bonus += (hunting - 1);
        }

        if (bonusExp > 1) {
            bonus += (bonusExp - 1);
        }

        // Check for abnormal bonuses.
        bonus = Math.max(bonus, 1);
        if (PlayerConfig.MAX_BONUS_EXP > 0) {
            bonus = Math.min(bonus, PlayerConfig.MAX_BONUS_EXP);
        }

        return bonus;
    }

    public double getSpBonusMultiplier() {
        WorldPartition.assertOwner();
        double bonus = 1.0;
        double vitality = 1.0;
        double nevits = 1.0;
        double hunting = 1.0;
        double bonusSp = 1.0;

        // Bonus from Vitality System.
        vitality = Vitality.multiplierOf(getActiveChar());

        // Bonus from Nevit's Blessing
        nevits = Recommendations.multiplierOf(getActiveChar());

        // Bonus from Nevit's Hunting
        // TODO: Nevit's hunting bonus

        // Bonus sp from skills.
        bonusSp = 1 + (calc(Stat.BONUS_SP, 0, null, null) / 100);
        if (vitality > 1.0) {
            bonus += (vitality - 1);
        }

        if (nevits > 1.0) {
            bonus += (nevits - 1);
        }

        if (hunting > 1.0) {
            bonus += (hunting - 1);
        }

        if (bonusSp > 1) {
            bonus += (bonusSp - 1);
        }

        // Check for abnormal bonuses.
        bonus = Math.max(bonus, 1);
        if (PlayerConfig.MAX_BONUS_SP > 0) {
            bonus = Math.min(bonus, PlayerConfig.MAX_BONUS_SP);
        }

        return bonus;
    }

    public double getBonusDropAdenaMultiplier() {
        WorldPartition.assertOwner();
        return 1 + (calc(Stat.BONUS_DROP_ADENA, 0, null, null) / 100);
    }

    public double getBonusDropAmountMultiplier() {
        WorldPartition.assertOwner();
        return 1 + (calc(Stat.BONUS_DROP_AMOUNT, 0, null, null) / 100);
    }

    public double getBonusDropRateMultiplier() {
        WorldPartition.assertOwner();
        return 1 + (calc(Stat.BONUS_DROP_RATE, 0, null, null) / 100);
    }

    public double getBonusSpoilRateMultiplier() {
        WorldPartition.assertOwner();
        return 1 + (calc(Stat.BONUS_SPOIL_RATE, 0, null, null) / 100);
    }
}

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
import app.l2nx.highfive.config.custom.ClassBalanceConfig;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SocialAction;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class PetStat extends SummonStat {
    public PetStat(Pet activeChar) {
        super(activeChar);
    }

    public boolean addExp(int value) {
        WorldPartition.assertOwner();
        final Pet pet = getActiveChar();
        if (pet.isUncontrollable() || !super.addExp(value)) {
            return false;
        }

        pet.updateAndBroadcastStatus(1);

        // The PetInfo packet wipes the PartySpelled (list of active spells' icons). Re-add them.
        pet.updateEffectIcons(true);

        return true;
    }

    public boolean addExpAndSp(double addToExp, double addToSp) {
        WorldPartition.assertOwner();
        final long finalExp = Math.round(addToExp);
        final Pet pet = getActiveChar();
        if (pet.isUncontrollable() || !addExp(finalExp)) {
            return false;
        }

        final SystemMessage sm = new SystemMessage(SystemMessageId.YOUR_PET_GAINED_S1_EXPERIENCE_POINTS);
        sm.addLong(finalExp);
        pet.updateAndBroadcastStatus(1);
        pet.sendPacket(sm);
        return true;
    }

    @Override
    public boolean addLevel(byte value) {
        WorldPartition.assertOwner();
        if ((getLevel() + value) > (getMaxLevel() - 1)) {
            return false;
        }

        final boolean levelIncreased = super.addLevel(value);

        final Pet pet = getActiveChar();
        final StatusUpdate su = new StatusUpdate(pet);
        su.addAttribute(StatusUpdate.LEVEL, getLevel());
        su.addAttribute(StatusUpdate.MAX_HP, getMaxHp());
        su.addAttribute(StatusUpdate.MAX_MP, getMaxMp());
        pet.broadcastPacket(su);
        if (levelIncreased) {
            pet.broadcastPacket(new SocialAction(pet.getObjectId(), SocialAction.LEVEL_UP));
        }

        pet.updateAndBroadcastStatus(1);

        if (pet.getControlItem() != null) {
            pet.getControlItem().setEnchantLevel(getLevel());
        }

        return levelIncreased;
    }

    @Override
    public long getExpForLevel(int level) {
        WorldPartition.assertOwner();
        final Pet pet = getActiveChar();
        try {
            return PetDataTable.getInstance()
                    .getPetLevelData(pet.getId(), level)
                    .getPetMaxExp();
        } catch (NullPointerException e) {
            if (pet != null) {
                log.warn(
                        "Pet objectId:{}, NpcId:{}, level:{} is missing data from pets_stats table!",
                        pet.getObjectId(),
                        pet.getId(),
                        level);
            }

            throw e;
        }
    }

    @Override
    public Pet getActiveChar() {
        WorldPartition.assertOwner();
        return (Pet) super.getActiveChar();
    }

    public int getFeedBattle() {
        WorldPartition.assertOwner();
        return getActiveChar().getPetLevelData().getPetFeedBattle();
    }

    public int getFeedNormal() {
        WorldPartition.assertOwner();
        return getActiveChar().getPetLevelData().getPetFeedNormal();
    }

    @Override
    public void setLevel(byte value) {
        WorldPartition.assertOwner();
        final Pet pet = getActiveChar();
        pet.setPetData(
                PetDataTable.getInstance().getPetLevelData(pet.getTemplate().getId(), value));
        if (pet.getPetLevelData() == null) {
            throw new IllegalArgumentException(
                    "No pet data for npc: " + pet.getTemplate().getId() + " level: " + value);
        }

        pet.stopFeed();
        super.setLevel(value);

        pet.startFeed();

        if (pet.getControlItem() != null) {
            pet.getControlItem().setEnchantLevel(getLevel());
        }
    }

    public int getMaxFeed() {
        WorldPartition.assertOwner();
        return getActiveChar().getPetLevelData().getPetMaxFeed();
    }

    @Override
    public int getMaxHp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_HP, getActiveChar().getPetLevelData().getPetMaxHP(), null, null);
    }

    @Override
    public int getMaxMp() {
        WorldPartition.assertOwner();
        return (int) calc(Stat.MAX_MP, getActiveChar().getPetLevelData().getPetMaxMP(), null, null);
    }

    @Override
    public double getMAtk(Creature target, Skill skill) {
        WorldPartition.assertOwner();
        return calc(Stat.MAGIC_ATTACK, getActiveChar().getPetLevelData().getPetMAtk(), target, skill);
    }

    @Override
    public double getMDef(Creature target, Skill skill) {
        WorldPartition.assertOwner();
        return calc(Stat.MAGIC_DEFENCE, getActiveChar().getPetLevelData().getPetMDef(), target, skill);
    }

    @Override
    public double getPAtk(Creature target) {
        WorldPartition.assertOwner();
        return calc(Stat.POWER_ATTACK, getActiveChar().getPetLevelData().getPetPAtk(), target, null);
    }

    @Override
    public double getPDef(Creature target) {
        WorldPartition.assertOwner();
        final Pet pet = getActiveChar();
        if (target != null) {
            if (target.isPlayable()) {
                return ClassBalanceConfig.PVP_PHYSICAL_ATTACK_DEFENCE_MULTIPLIERS[
                                pet.asPlayer().getPlayerClass().getId()]
                        * calc(Stat.POWER_DEFENCE, pet.getPetLevelData().getPetPDef(), target, null);
            }

            return ClassBalanceConfig.PVE_PHYSICAL_ATTACK_DEFENCE_MULTIPLIERS[
                            pet.asPlayer().getPlayerClass().getId()]
                    * calc(Stat.POWER_DEFENCE, pet.getPetLevelData().getPetPDef(), target, null);
        }

        return calc(Stat.POWER_DEFENCE, pet.getPetLevelData().getPetPDef(), target, null);
    }

    @Override
    public double getPAtkSpd() {
        WorldPartition.assertOwner();
        return getActiveChar().isHungry() ? super.getPAtkSpd() / 2 : super.getPAtkSpd();
    }

    @Override
    public int getMAtkSpd() {
        WorldPartition.assertOwner();
        return getActiveChar().isHungry() ? super.getMAtkSpd() / 2 : super.getMAtkSpd();
    }

    @Override
    public int getMaxLevel() {
        WorldPartition.assertOwner();
        return ExperienceData.getInstance().getMaxPetLevel();
    }
}

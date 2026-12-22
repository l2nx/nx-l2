/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.entity.actor.holders.player;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.PartyMessageType;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Earthquake;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExRedSky;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class CursedWeapon {

    private final String name;
    private final int itemId;
    private final int skillId;

    private final int skillMaxLevel;

    private int dropRate;

    private int duration;

    private int durationLost;

    private int disapearChance;

    private int stageKills;

    private boolean dropped = false;

    private boolean activated = false;

    private ScheduledFuture<?> removeTask;

    private int nbKills = 0;

    private long endTime = 0;

    private int playerId = 0;

    private Player player = null;

    private Item item = null;

    private int playerKarma = 0;

    private int playerPkKills = 0;

    private int transformationId = 0;

    public CursedWeapon(int itemId, int skillId, String name) {
        this.name = name;
        this.itemId = itemId;
        this.skillId = skillId;
        skillMaxLevel = SkillData.getInstance().getMaxLevel(this.skillId);
    }

    public String getName() {
        WorldPartition.assertOwner();
        return name;
    }

    public int getItemId() {
        WorldPartition.assertOwner();
        return itemId;
    }

    public int getSkillId() {
        WorldPartition.assertOwner();
        return skillId;
    }

    public void setDropRate(int dropRate) {
        WorldPartition.assertOwner();
        this.dropRate = dropRate;
    }

    public void setDuration(int duration) {
        WorldPartition.assertOwner();
        this.duration = duration;
    }

    public void setDurationLost(int durationLost) {
        WorldPartition.assertOwner();
        this.durationLost = durationLost;
    }

    public void setDisapearChance(int disapearChance) {
        WorldPartition.assertOwner();
        this.disapearChance = disapearChance;
    }

    public int getStageKills() {
        WorldPartition.assertOwner();
        return stageKills;
    }

    public void setStageKills(int stageKills) {
        WorldPartition.assertOwner();
        this.stageKills = stageKills;
    }

    public boolean isDropped() {
        WorldPartition.assertOwner();
        return dropped;
    }

    public void setDropped(boolean dropped) {
        WorldPartition.assertOwner();
        this.dropped = dropped;
    }

    public boolean isActivated() {
        WorldPartition.assertOwner();
        return activated;
    }

    public void setActivated(boolean activated) {
        WorldPartition.assertOwner();
        this.activated = activated;
    }

    public int getNbKills() {
        WorldPartition.assertOwner();
        return nbKills;
    }

    public void setNbKills(int nbKills) {
        WorldPartition.assertOwner();
        this.nbKills = nbKills;
    }

    public long getEndTime() {
        WorldPartition.assertOwner();
        return endTime;
    }

    public void setEndTime(long endTime) {
        WorldPartition.assertOwner();
        this.endTime = endTime;
    }

    public int getPlayerId() {
        WorldPartition.assertOwner();
        return playerId;
    }

    public void setPlayerId(int playerId) {
        WorldPartition.assertOwner();
        this.playerId = playerId;
    }

    public Player getPlayer() {
        WorldPartition.assertOwner();
        return player;
    }

    public void setPlayer(Player player) {
        WorldPartition.assertOwner();
        this.player = player;
    }

    public void setItem(Item item) {
        WorldPartition.assertOwner();
        this.item = item;
    }

    public int getPlayerKarma() {
        WorldPartition.assertOwner();
        return playerKarma;
    }

    public void setPlayerKarma(int playerKarma) {
        WorldPartition.assertOwner();
        this.playerKarma = playerKarma;
    }

    public int getPlayerPkKills() {
        WorldPartition.assertOwner();
        return playerPkKills;
    }

    public void setPlayerPkKills(int playerPkKills) {
        WorldPartition.assertOwner();
        this.playerPkKills = playerPkKills;
    }

    public void endOfLife() {
        WorldPartition.assertOwner();
        if (activated && OfflineRows.isBusy(playerId)) {
            OfflineRows.whenSettled(playerId, () -> {
                if (activated) {
                    endOfLife();
                }
            });
            return;
        }

        WorldPartition.writeBehind().move(this::end);
    }

    // One move: the weapon leaves its holder and its row goes in the same commit.
    private void end() {
        if (activated) {
            if ((player != null) && player.isOnline()) {
                log.info("{} being removed online.", name);
                player.abortAttack();

                player.setKarma(playerKarma);
                player.setPkKills(playerPkKills);
                player.setCursedWeaponEquippedId(0);
                removeSkill();

                player.getInventory().unEquipItemInBodySlot(BodyPart.LR_HAND);

                player.getInventory().destroyItemByItemId(ItemProcessType.NONE, itemId, 1, player, null);
                player.getInventory().show(true);
                player.broadcastUserInfo();
            } else {
                log.info("{} being removed offline.", name);

                CursedWeaponsManager.getInstance().removeFromOfflinePlayer(this, playerId);
            }
        }

        // Held by someone with another cursed weapon equipped, or lying on the ground.
        else if ((player != null) && (player.getInventory().getItemByItemId(itemId) != null)) {
            player.getInventory().destroyItemByItemId(ItemProcessType.NONE, itemId, 1, player, null);
            player.getInventory().show(true);
            player.broadcastUserInfo();
        } else if (item != null) {
            item.decayMe();
            log.info("{} item has been removed from World.", name);
        }

        CursedWeaponsManager.getInstance().joinMove();

        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_HAS_DISAPPEARED);
        sm.item(itemId);
        CursedWeaponsManager.announce(sm.build());

        reset();
    }

    /** The holder was deleted: the weapon leaves play without touching it, its rows are gone already. */
    public void release() {
        WorldPartition.assertOwner();
        reset();
    }

    private void reset() {
        cancelTask();
        activated = false;
        dropped = false;
        endTime = 0;
        player = null;
        playerId = 0;
        playerKarma = 0;
        playerPkKills = 0;
        item = null;
        nbKills = 0;
    }

    private void cancelTask() {
        if (removeTask != null) {
            removeTask.cancel(true);
            removeTask = null;
        }
    }

    @SingleWriter
    private class RemoveTask implements Runnable {
        protected RemoveTask() {}

        @Override
        public void run() {
            WorldPartition.assertOwner();
            if (ClockBridge.wallMillis() >= endTime) {
                endOfLife();
            }
        }
    }

    private void dropIt(Attackable attackable, Player player) {
        dropIt(attackable, player, null, true);
    }

    private void dropIt(Attackable attackable, Player player, Creature killer, boolean fromMonster) {
        activated = false;
        if (fromMonster) {
            item = attackable.dropItem(player, itemId, 1);
            item.setDropTime(0); // Prevent item from being removed by ItemsAutoDestroy.

            final ExRedSky rs = new ExRedSky(10);
            final Earthquake eq = new Earthquake(player.getX(), player.getY(), player.getZ(), 14, 3);
            World.broadcastToAllOnlinePlayers(rs);
            World.broadcastToAllOnlinePlayers(eq);
        } else {
            item = this.player.getInventory().getItemByItemId(itemId);
            this.player.dropItem(ItemProcessType.DEATH, item, killer, true);
            this.player.setKarma(playerKarma);
            this.player.setPkKills(playerPkKills);
            this.player.setCursedWeaponEquippedId(0);
            removeSkill();
            this.player.abortAttack();
        }

        dropped = true;
        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S2_WAS_DROPPED_IN_THE_S1_REGION);
        if (player != null) {
            sm.place(player.getX(), player.getY(), player.getZ());
        } else if (this.player != null) {
            sm.place(this.player.getX(), this.player.getY(), this.player.getZ());
        } else {
            sm.place(killer.getX(), killer.getY(), killer.getZ());
        }

        sm.item(itemId);
        CursedWeaponsManager.announce(sm.build());
    }

    public void cursedOnLogin() {
        WorldPartition.assertOwner();
        doTransform();
        giveSkill();

        final MessageShownBuilder msg = MessageShown.builder(MessageKey.S2_S_OWNER_HAS_LOGGED_INTO_THE_S1_REGION);
        msg.place(player.getX(), player.getY(), player.getZ());
        msg.item(player.getCursedWeaponEquippedId());
        CursedWeaponsManager.announce(msg.build());

        final CursedWeapon cw = CursedWeaponsManager.getInstance().getCursedWeapon(player.getCursedWeaponEquippedId());
        final MessageShownBuilder msg2 = MessageShown.builder(MessageKey.S1_HAS_S2_MINUTE_S_OF_USAGE_TIME_REMAINING);
        final int timeLeft = (int) (cw.getTimeLeft() / 60000);
        msg2.item(player.getCursedWeaponEquippedId());
        msg2.number(timeLeft);
        player.tell(msg2.build());
    }

    /** Rebinds the passive skill; call it when the owner switches subclass. */
    public void giveSkill() {
        WorldPartition.assertOwner();
        int level = 1 + (nbKills / stageKills);
        if (level > skillMaxLevel) {
            level = skillMaxLevel;
        }

        final Skill skill = SkillData.getInstance().getSkill(skillId, level);
        player.addSkill(skill, false);

        player.addSkill(CommonSkill.VOID_BURST.getSkill(), false);
        player.addTransformSkill(CommonSkill.VOID_BURST.getSkill());
        player.addSkill(CommonSkill.VOID_FLOW.getSkill(), false);
        player.addTransformSkill(CommonSkill.VOID_FLOW.getSkill());
        player.sendSkillList();
    }

    public void doTransform() {
        WorldPartition.assertOwner();
        if (itemId == 8689) {
            transformationId = 302;
        } else if (itemId == 8190) {
            transformationId = 301;
        }

        if (player.isTransformed() || player.isInStance()) {
            player.stopTransformation(true);

            WorldPartition.loop()
                    .schedule(
                            () -> TransformData.getInstance().transformPlayer(transformationId, player),
                            500,
                            TimeUnit.MILLISECONDS);
        } else {
            TransformData.getInstance().transformPlayer(transformationId, player);
        }
    }

    public void removeSkill() {
        WorldPartition.assertOwner();
        player.removeSkill(skillId);
        player.removeSkill(CommonSkill.VOID_BURST.getSkill().getId());
        player.removeSkill(CommonSkill.VOID_FLOW.getSkill().getId());
        player.untransform();
        player.sendSkillList();
    }

    public void reActivate() {
        WorldPartition.assertOwner();
        activated = true;
        if ((endTime - ClockBridge.wallMillis()) <= 0) {
            endOfLife();
        } else {
            removeTask = WorldPartition.loop()
                    .scheduleAtFixedRate(
                            new RemoveTask(), durationLost * 12000, durationLost * 12000, TimeUnit.MILLISECONDS);
        }
    }

    public boolean checkDrop(Attackable attackable, Player player) {
        WorldPartition.assertOwner();
        if (ClockBridge.random().nextInt(100000) < dropRate) {
            dropIt(attackable, player);

            endTime = ClockBridge.wallMillis() + (duration * 60000);
            removeTask = WorldPartition.loop()
                    .scheduleAtFixedRate(
                            new RemoveTask(), durationLost * 12000, durationLost * 12000, TimeUnit.MILLISECONDS);
            return true;
        }

        return false;
    }

    public void activate(Player player, Item item) {
        WorldPartition.assertOwner();
        if (player.isMounted() && !player.dismount()) {
            // TODO: replace with the official system message when it is verified
            player.tell(MessageKey.YOU_HAVE_FAILED_TO_PICK_UP_S1);
            player.dropItem(ItemProcessType.DROP, item, null, true);
            return;
        }

        activated = true;

        this.player = player;
        playerId = this.player.getObjectId();
        playerKarma = this.player.getKarma();
        playerPkKills = this.player.getPkKills();
        saveData();

        this.player.setCursedWeaponEquippedId(itemId);
        this.player.setKarma(9999999);
        this.player.setPkKills(0);
        if (this.player.isInParty()) {
            this.player.getParty().removePartyMember(this.player, PartyMessageType.EXPELLED);
        }

        doTransform();

        giveSkill();

        this.item = item;
        this.player.getInventory().equipItem(this.item);
        MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_HAVE_EQUIPPED_YOUR_S1);
        sm.item(this.item.getId());
        this.player.tell(sm.build());

        this.player.setCurrentHpMp(this.player.getMaxHp(), this.player.getMaxMp());
        this.player.setCurrentCp(this.player.getMaxCp());

        this.player.getInventory().show(false);

        this.player.broadcastUserInfo();

        WorldPartition.loop()
                .schedule(
                        () -> Replication.emit(this.player, GestureShown.of(this.player, 17)),
                        300,
                        TimeUnit.MILLISECONDS);

        sm = MessageShown.builder(MessageKey.THE_OWNER_OF_S2_HAS_APPEARED_IN_THE_S1_REGION);
        sm.place(this.player.getX(), this.player.getY(), this.player.getZ());
        sm.item(this.item.getId());
        CursedWeaponsManager.announce(sm.build());
    }

    /** The row follows the weapon: inside a move it commits with the weapon's holder. */
    public void saveData() {
        WorldPartition.assertOwner();
        CursedWeaponsManager.getInstance().joinMove();
    }

    public void dropIt(Creature killer) {
        WorldPartition.assertOwner();
        if (ClockBridge.random().nextInt(100) <= disapearChance) {
            endOfLife();
        } else {
            dropIt(null, null, killer, false);

            player.setKarma(playerKarma);
            player.setPkKills(playerPkKills);
            player.setCursedWeaponEquippedId(0);
            removeSkill();

            player.abortAttack();

            player.broadcastUserInfo();
        }
    }

    public void increaseKills() {
        WorldPartition.assertOwner();
        nbKills++;

        if ((player != null) && player.isOnline()) {
            player.setPkKills(nbKills);
            player.updateUserInfo();
            if (((nbKills % stageKills) == 0) && (nbKills <= (stageKills * (skillMaxLevel - 1)))) {
                giveSkill();
            }
        }

        endTime -= durationLost * 60000;
        saveData();
    }

    public boolean isActive() {
        WorldPartition.assertOwner();
        return activated || dropped;
    }

    public int getLevel() {
        WorldPartition.assertOwner();
        if (nbKills > (stageKills * skillMaxLevel)) {
            return skillMaxLevel;
        }

        return (nbKills / stageKills);
    }

    public long getTimeLeft() {
        WorldPartition.assertOwner();
        return endTime - ClockBridge.wallMillis();
    }

    public void goTo(Player player) {
        WorldPartition.assertOwner();
        if (player == null) {
            return;
        }

        if (activated && (this.player != null)) {
            player.teleToLocation(this.player.getLocation(), true);
        } else if (dropped && (item != null)) {
            player.teleToLocation(item.getLocation(), true);
        } else {
            player.sendMessage(name + " isn't in the World.");
        }
    }

    public Location getWorldPosition() {
        WorldPartition.assertOwner();
        if (activated && (player != null)) {
            return player.getLocation();
        }

        if (dropped && (item != null)) {
            return item.getLocation();
        }

        return null;
    }

    public long getDuration() {
        WorldPartition.assertOwner();
        return duration;
    }
}

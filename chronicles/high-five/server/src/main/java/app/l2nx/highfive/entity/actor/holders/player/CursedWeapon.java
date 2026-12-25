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
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.entity.groups.PartyMessageType;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.RedSkyShown;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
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

    private GroundItem lying = null;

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

        if (activated && (playerId != 0) && (holder() == null)) {
            CursedWeaponsManager.getInstance().endWithoutHolder(this, playerId);
            return;
        }
        WorldPartition.writeBehind().move(this::end);
    }

    /** @return {@code null} when it is not in the world */
    private Player holder() {
        return (player != null) && player.isOnline() ? player : World.getPlayer(playerId);
    }

    // One move: the weapon leaves its holder and its row goes in the same commit.
    private void end() {
        // An administrator can put a weapon into play that nobody holds.
        if (activated && (playerId != 0)) {
            log.info("{} being removed online.", name);
            player = holder();
            player.abortAttack();

            Karma.set(player, playerKarma);
            Kills.setMurders(player, playerPkKills);
            CursedHolders.lose(player);
            removeSkill();

            ItemTransfers.take(ItemProcessType.NONE, player, itemId, 1, null);
            player.getInventory().show(true);
            player.broadcastUserInfo();
        }

        // Held by someone with another cursed weapon equipped, or lying on the ground.
        else if ((player != null) && (player.getInventory().getItemByItemId(itemId) != null)) {
            ItemTransfers.take(ItemProcessType.NONE, player, itemId, 1, null);
            player.getInventory().show(true);
            player.broadcastUserInfo();
        } else if (lying != null) {
            lying.decayMe();
            log.info("{} item has been removed from World.", name);
        }

        CursedWeaponsManager.getInstance().joinMove();
        vanish();
    }

    /** It is out of play; whoever calls this sees to the rows. */
    public void vanish() {
        WorldPartition.assertOwner();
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
        lying = null;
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
            lying = attackable.dropItem(player, itemId, 1);
            lying.neverAutoDestroy();

            World.broadcastToAllOnlinePlayers(new RedSkyShown(Duration.ofSeconds(10)));
            World.broadcastToAllOnlinePlayers(EarthquakeFelt.at(player, 14, Duration.ofSeconds(3)));
        } else {
            final Item held = this.player.getInventory().getItemByItemId(itemId);
            lying = held == null ? null : GroundItems.putAtTheFeet(this.player, held, killer);
            Karma.set(this.player, playerKarma);
            Kills.setMurders(this.player, playerPkKills);
            CursedHolders.lose(this.player);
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
        msg.item(CursedHolders.weaponOf(player));
        CursedWeaponsManager.announce(msg.build());

        final CursedWeapon cw = CursedWeaponsManager.getInstance().getCursedWeapon(CursedHolders.weaponOf(player));
        final MessageShownBuilder msg2 = MessageShown.builder(MessageKey.S1_HAS_S2_MINUTE_S_OF_USAGE_TIME_REMAINING);
        final int timeLeft = (int) (cw.getTimeLeft() / 60000);
        msg2.item(CursedHolders.weaponOf(player));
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
        Skills.grant(
                player,
                SkillSource.CURSED_WEAPON,
                List.of(skill, CommonSkill.VOID_BURST.getSkill(), CommonSkill.VOID_FLOW.getSkill()));
        SkillList.showSoon(player);
    }

    public void doTransform() {
        WorldPartition.assertOwner();
        if (itemId == 8689) {
            transformationId = 302;
        } else if (itemId == 8190) {
            transformationId = 301;
        }

        if (Shapes.isTransformed(player) || Shapes.isInStance(player)) {
            player.stopTransformation(true);

            whileHeldBy(player, 500, holder -> TransformData.getInstance().transformPlayer(transformationId, holder));
        } else {
            TransformData.getInstance().transformPlayer(transformationId, player);
        }
    }

    /** Later, unless the weapon has left the holder by then: it may be with somebody else already. */
    private void whileHeldBy(Player holder, long delayMs, Consumer<Player> work) {
        WorldPartition.loop()
                .schedule(
                        () -> {
                            if (activated && (player == holder)) {
                                work.accept(holder);
                            }
                        },
                        delayMs,
                        TimeUnit.MILLISECONDS);
    }

    public void removeSkill() {
        WorldPartition.assertOwner();
        Skills.revoke(player, SkillSource.CURSED_WEAPON);
        Transformations.end(player);
        SkillList.showSoon(player);
    }

    public void reActivate() {
        WorldPartition.assertOwner();
        activated = true;
        // An end that is refused is tried again by the timer.
        removeTask = WorldPartition.loop()
                .scheduleAtFixedRate(
                        new RemoveTask(), durationLost * 12000, durationLost * 12000, TimeUnit.MILLISECONDS);
        if ((endTime - ClockBridge.wallMillis()) <= 0) {
            endOfLife();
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
        activated = true;

        this.player = player;
        playerId = this.player.getObjectId();
        playerKarma = Karma.of(this.player);
        playerPkKills = Kills.murders(this.player);
        saveData();

        CursedHolders.take(this.player, itemId);
        Karma.set(this.player, 9999999);
        Kills.setMurders(this.player, 0);
        if (this.player.isInParty()) {
            this.player.getParty().removePartyMember(this.player, PartyMessageType.EXPELLED);
        }

        doTransform();

        giveSkill();

        lying = null;
        this.player.getInventory().equipItem(item);
        MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_HAVE_EQUIPPED_YOUR_S1);
        sm.item(item.getId());
        this.player.tell(sm.build());

        Health.fill(this.player);

        this.player.getInventory().show(false);

        this.player.broadcastUserInfo();

        whileHeldBy(player, 300, holder -> Replication.emit(holder, GestureShown.of(holder, 17)));

        sm = MessageShown.builder(MessageKey.THE_OWNER_OF_S2_HAS_APPEARED_IN_THE_S1_REGION);
        sm.place(this.player.getX(), this.player.getY(), this.player.getZ());
        sm.item(item.getId());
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
            WorldPartition.writeBehind().move(() -> fall(killer));
        }
    }

    // One move: the weapon's row goes in the commit in which its holder loses it and is as before.
    private void fall(Creature killer) {
        WorldPartition.writeBehind().join(player.getCharacterId());
        CursedWeaponsManager.getInstance().joinMove();
        dropIt(null, null, killer, false);
        player.broadcastUserInfo();
    }

    public void increaseKills() {
        WorldPartition.assertOwner();
        nbKills++;

        if ((player != null) && player.isOnline()) {
            Kills.setMurders(player, nbKills);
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
        } else if (dropped && (lying != null)) {
            player.teleToLocation(lying.getLocation(), true);
        } else {
            player.sendMessage(name + " isn't in the World.");
        }
    }

    public Location getWorldPosition() {
        WorldPartition.assertOwner();
        if (activated && (player != null)) {
            return player.getLocation();
        }

        if (dropped && (lying != null)) {
            return lying.getLocation();
        }

        return null;
    }

    public long getDuration() {
        WorldPartition.assertOwner();
        return duration;
    }
}

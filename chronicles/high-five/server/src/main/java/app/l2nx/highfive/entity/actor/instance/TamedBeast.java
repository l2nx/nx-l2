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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.SummonAnimation;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@SingleWriter
public class TamedBeast extends FeedableBeast {
    private int foodType;

    private static final int MAX_DISTANCE_FROM_OWNER = 2000;
    private static final int DURATION_CHECK_INTERVAL = 60000;
    private static final int PAUSE_BETWEEN_CASTS = 100;

    protected Player owner;

    private ScheduledFuture<?> durationCheckTask = null;

    protected boolean freyaBeast;

    private Collection<Skill> beastSkills = null;

    public TamedBeast(int npcTemplateId) {
        super(NpcData.getInstance().getTemplate(npcTemplateId));
        setInstanceType(InstanceType.TamedBeast);
    }

    public TamedBeast(int npcTemplateId, Player owner, int food, int x, int y, int z, boolean isFreyaBeast) {
        super(NpcData.getInstance().getTemplate(npcTemplateId));
        freyaBeast = isFreyaBeast;
        setInstanceType(InstanceType.TamedBeast);
        Health.fill(this);
        setFoodType(food);
        spawnMe(x, y, z);
        setOwner(owner);
        if (isFreyaBeast) {
            getAI().setIntentionFollow(this.owner);
        }
    }

    public int getFoodType() {
        WorldPartition.assertOwner();
        return foodType;
    }

    public Player getOwner() {
        WorldPartition.assertOwner();
        return owner;
    }

    public boolean isFreyaBeast() {
        WorldPartition.assertOwner();
        return freyaBeast;
    }

    public void setFoodType(int foodItemId) {
        WorldPartition.assertOwner();
        if (foodItemId > 0) {
            foodType = foodItemId;

            if (durationCheckTask != null) {
                durationCheckTask.cancel(true);
            }

            durationCheckTask = WorldPartition.loop()
                    .scheduleAtFixedRate(
                            new CheckDuration(this),
                            DURATION_CHECK_INTERVAL,
                            DURATION_CHECK_INTERVAL,
                            TimeUnit.MILLISECONDS);
        }
    }

    @Override
    protected boolean die(Creature killer) {
        WorldPartition.assertOwner();
        if (!super.die(killer)) {
            return false;
        }

        getAI().stopFollow();
        if (durationCheckTask != null) {
            durationCheckTask.cancel(true);
        }

        if (owner != null) {
            owner.removeTrainedBeast(this);
        }

        durationCheckTask = null;
        owner = null;
        foodType = 0;
        return true;
    }

    public void addBeastSkill(Skill skill) {
        WorldPartition.assertOwner();
        if (beastSkills == null) {
            // Skill has identity equality: insertion order keeps the cast sequence the same on every run.
            beastSkills = new LinkedHashSet<>();
        }

        beastSkills.add(skill);
    }

    /** @return {@code false} when this beast has no ability of its own */
    public boolean useAbility() {
        WorldPartition.assertOwner();
        if (beastSkills == null) {
            return false;
        }

        if (!isCastingNow()) {
            int delay = 0;
            for (Skill skill : beastSkills) {
                WorldPartition.loop()
                        .schedule(
                                () -> {
                                    if (owner != null) {
                                        sitCastAndFollow(skill);
                                    }
                                },
                                delay,
                                TimeUnit.MILLISECONDS);
                delay += PAUSE_BETWEEN_CASTS + skill.getHitTime();
            }
        }
        return true;
    }

    public void setOwner(Player owner) {
        WorldPartition.assertOwner();
        if (owner != null) {
            this.owner = owner;
            setTitle(owner.getName());

            SummonAnimation.show(this);
            broadcastInfo();
            owner.addTrainedBeast(this);

            getAI().startFollow(this.owner, 100);
        } else {
            deleteMe();
        }
    }

    @Override
    public boolean deleteMe() {
        WorldPartition.assertOwner();
        if (durationCheckTask != null) {
            durationCheckTask.cancel(true);
        }

        if (owner != null) {
            owner.removeTrainedBeast(this);
        }

        setTarget(null);
        durationCheckTask = null;
        owner = null;
        foodType = 0;

        return super.deleteMe();
    }

    public void onOwnerGotAttacked(Creature attacker) {
        WorldPartition.assertOwner();
        if ((owner == null) || !owner.isOnline()) {
            deleteMe();
            return;
        }

        if (!owner.isInsideRadius3D(this, MAX_DISTANCE_FROM_OWNER)) {
            getAI().startFollow(owner);
        }
    }

    protected void sitCastAndFollow(Skill skill) {
        stopMove(null);
        getAI().setIntentionIdle();

        setTarget(owner);
        doCast(skill);
        getAI().setIntentionFollow(owner);
    }

    private static class CheckDuration implements Runnable {
        private final TamedBeast tamedBeast;

        CheckDuration(TamedBeast tamedBeast) {
            this.tamedBeast = tamedBeast;
        }

        @Override
        public void run() {
            final Player owner = tamedBeast.getOwner();
            final Item food = owner.getInventory().getItemByItemId(tamedBeast.getFoodType());
            if ((food != null) && Items.charge(ItemProcessType.DESTROY, owner, food, 1, tamedBeast)) {
                Replication.emit(tamedBeast, GestureShown.of(tamedBeast, 3));
            } else {
                tamedBeast.deleteMe();
            }
        }
    }

    @Override
    public void onAction(Player player, boolean interact) {
        WorldPartition.assertOwner();
        if ((player == null) || !canTarget(player)) {
            return;
        }

        if (this != player.getTarget()) {
            player.setTarget(this);
        } else if (interact) {
            if (Hostility.attacksOnClick(player, this) && (Math.abs(player.getZ() - getZ()) < 100)) {
                player.getAI().setIntentionAttack(this);
            } else {
                player.getPort().emit(ActionCancelled.INSTANCE);
            }
        }
    }
}

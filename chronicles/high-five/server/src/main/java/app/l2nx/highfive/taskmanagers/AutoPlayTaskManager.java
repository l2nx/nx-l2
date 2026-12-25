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
package app.l2nx.highfive.taskmanagers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.autoplay.AutoPlayChoices;
import app.l2nx.highfive.autoplay.AutoPlayers;
import app.l2nx.highfive.character.OfflinePlays;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.AutoPlayConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.casting.PressedSkills;
import app.l2nx.highfive.world.combat.Hostility;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius
 */
@SingleWriter
public class AutoPlayTaskManager {
    private static final int POOL_SIZE = 200;
    private static final int TASK_DELAY = 700;
    private static final Integer AUTO_ATTACK_ACTION = 2;

    private final List<ObjectLinkedOpenHashSet<Player>> pools = new ArrayList<>();
    private final Object2IntOpenHashMap<Player> idleCounts = new Object2IntOpenHashMap<>();

    protected AutoPlayTaskManager() {}

    @SingleWriter
    private class AutoPlay implements Runnable {
        private final ObjectLinkedOpenHashSet<Player> players;

        public AutoPlay(ObjectLinkedOpenHashSet<Player> players) {
            this.players = players;
        }

        @Override
        public void run() {
            WorldPartition.assertOwner();
            if (players.isEmpty()) {
                return;
            }

            try (ScratchBuffers.Snapshot<Player> toPlay = ScratchBuffers.snapshot(players)) {
                PLAY:
                for (Player player : toPlay) {
                    // Stopping auto play, here or in a callback for another player, leaves the pool.
                    if (!players.contains(player)) {
                        continue PLAY;
                    }

                    if (!player.isOnline()
                            || (player.isInOfflineMode() && !OfflinePlays.isOn(player))
                            || !AutoPlayConfig.ENABLE_AUTO_PLAY) {
                        stopAutoPlay(player);
                        continue PLAY;
                    }

                    if (Seats.isSitting(player) || player.isCastingNow() || (PressedSkills.next(player) != null)) {
                        continue PLAY;
                    }

                    final int targetMode = AutoPlayChoices.huntOf(player).getNextTargetMode();

                    final WorldObject target = player.getTarget();
                    if (target instanceof Door) {
                        player.setTarget(null);
                    } else if ((target != null) && target.isCreature()) {
                        final Creature creature = target.asCreature();
                        if (creature.isAlikeDead() || !isTargetModeValid(targetMode, player, creature)) {
                            // Auto Spoil (254) also sweeps (42) the dead monster.
                            if (creature.isMonster()
                                    && creature.isDead()
                                    && AutoPlayChoices.useOf(player).isAutoSkill(254)) {
                                final Skill sweeper = player.getKnownSkill(42);
                                if (sweeper != null) {
                                    final Monster monster = target.asMonster();
                                    if (monster.checkSpoilOwner(player, false)) {
                                        if (player.calculateDistance2D(target) > 40) {
                                            if (!player.isMoving()) {
                                                player.getAI().setIntentionMoveTo(target);
                                            }

                                            continue PLAY;
                                        }

                                        player.doCast(sweeper);
                                        continue PLAY;
                                    }
                                }
                            }

                            player.setTarget(null);
                        } else if ((creature.getTarget() == player) || (creature.getTarget() == null)) {
                            if (!Geo.canSee(player, creature)) {
                                player.setTarget(null);
                                continue PLAY;
                            }

                            final Summon summon = player.getSummon();
                            if ((summon != null)
                                    && summon.hasAI()
                                    && !summon.isMoving()
                                    && !summon.isDisabled()
                                    && (summon.getAI().getIntention() != Intention.ATTACK)
                                    && (summon.getAI().getIntention() != Intention.CAST)
                                    && Hostility.attacksOnClick(player, creature)
                                    && Geo.canSee(player, creature)) {
                                summon.getAI().setIntentionAttack(creature);
                            }

                            if (isMageCaster(player)) {
                                // Out-of-range casters would otherwise cast forever without approaching.
                                if ((player.calculateDistance2D(creature) > 900)
                                        && !player.isMoving()
                                        && player.hasAI()
                                        && !player.isDisabled()) {
                                    player.getAI().setIntentionMoveTo(creature);
                                }

                                continue PLAY;
                            }

                            if (player.hasAI()
                                    && !player.isAttackingNow()
                                    && !player.isCastingNow()
                                    && !player.isMoving()
                                    && !player.isDisabled()) {
                                if (player.getAI().getIntention() != Intention.ATTACK) {
                                    if (Hostility.attacksOnClick(player, creature)) {
                                        if (!Geo.canSee(player, creature)) {
                                            player.setTarget(null);
                                            continue PLAY;
                                        }

                                        player.getAI().setIntentionAttack(creature);
                                    }
                                } else {
                                    // Re-submitting the same attack revalidates a move to target that stalled.
                                    player.getAI().setIntentionAttack(creature);
                                    if (player.isAttackingNow() || player.isCastingNow() || player.isMoving()) {
                                        idleCounts.removeInt(player);
                                        continue PLAY;
                                    }

                                    final Weapon weapon = player.getActiveWeaponItem();
                                    if (weapon != null) {
                                        final int idleCount = idleCounts.getInt(player);
                                        if (idleCount > 10) {
                                            final boolean ranged =
                                                    weapon.getItemType().isRanged();
                                            final double angle = LocationUtil.calculateHeadingFrom(player, creature);
                                            final double radian = Math.toRadians(angle);
                                            final double course = Math.toRadians(180);
                                            final double distance = (ranged
                                                            ? player.getCollisionRadius()
                                                            : player.getCollisionRadius()
                                                                    + creature.getTemplate()
                                                                            .getCollisionRadius())
                                                    * 2;
                                            final int x1 = (int) (Math.cos(Math.PI + radian + course) * distance);
                                            final int y1 = (int) (Math.sin(Math.PI + radian + course) * distance);
                                            final Location location;
                                            if (ranged) {
                                                location = new Location(
                                                        player.getX() + x1, player.getY() + y1, player.getZ());
                                            } else {
                                                location = new Location(
                                                        creature.getX() + x1, creature.getY() + y1, player.getZ());
                                            }

                                            player.getAI().setIntentionMoveTo(location);
                                            idleCounts.removeInt(player);
                                        } else {
                                            idleCounts.put(player, idleCount + 1);
                                        }
                                    }
                                }
                            }

                            continue PLAY;
                        }
                    }

                    idleCounts.removeInt(player);

                    if (AutoPlayChoices.huntOf(player).doPickup() && player.isInventoryUnder90(false)) {
                        final GroundItem droppedItem =
                                World.getFirstVisibleObjectInRange(player, GroundItem.class, 200, item -> {
                                    if (AutoPlayConfig.IGNORED_AUTO_PICK_ITEMS.contains(item.getId())
                                            || !Geo.canMove(player, item)) {
                                        return false;
                                    }
                                    if (player.calculateDistance2D(item) > 70) {
                                        return true;
                                    }
                                    return !item.isLaidDownByAPlayer() || (item.lootOwner() == player.getObjectId());
                                });

                        if (droppedItem != null) {
                            if (player.calculateDistance2D(droppedItem) > 70) {
                                if (!player.isMoving()) {
                                    player.getAI().setIntentionMoveTo(droppedItem);
                                }

                                continue PLAY;
                            }

                            GroundItems.take(player, droppedItem);
                            continue PLAY;
                        }
                    }

                    Creature creature = null;
                    final Party party = player.getParty();
                    final Player leader = party == null ? null : party.getLeader();
                    if (AutoPlayConfig.ENABLE_AUTO_ASSIST
                            && (party != null)
                            && (leader != null)
                            && (leader != player)
                            && !leader.isDead()) {
                        if (leader.calculateDistance3D(player)
                                < (GameSettings.PARTY.get().range() * 2)) {
                            final WorldObject leaderTarget = leader.getTarget();
                            if ((leaderTarget != null)
                                    && (leaderTarget.isAttackable()
                                            || (leaderTarget.isPlayable()
                                                    && !party.containsPlayer(leaderTarget.controller())))) {
                                creature = leaderTarget.asCreature();
                            } else if ((player.getAI().getIntention() != Intention.FOLLOW) && !player.isDisabled()) {
                                player.getAI().setIntentionFollow(leader);
                            }
                        }
                    } else {
                        creature = World.getNearestVisibleObjectInRange(
                                player,
                                Creature.class,
                                AutoPlayChoices.huntOf(player).isShortRange() && (targetMode != 2 /* Characters */)
                                        ? AutoPlayConfig.AUTO_PLAY_SHORT_RANGE
                                        : AutoPlayConfig.AUTO_PLAY_LONG_RANGE,
                                nearby -> {
                                    if (nearby.isAlikeDead()) {
                                        return false;
                                    }

                                    if (AutoPlayChoices.huntOf(player).isRespectfulHunting()
                                            && !nearby.isPlayable()
                                            && (nearby.getTarget() != null)
                                            && (nearby.getTarget() != player)
                                            && !(player.hasSummon()
                                                    && (player.getSummon().getObjectId()
                                                            == nearby.getTarget()
                                                                    .getObjectId()))) {
                                        return false;
                                    }

                                    if (!isTargetModeValid(targetMode, player, nearby)) {
                                        return false;
                                    }

                                    return (Math.abs(player.getZ() - nearby.getZ()) < 800)
                                            && Geo.canSee(player, nearby)
                                            && Geo.canMove(player, nearby);
                                });
                    }

                    if (creature != null) {
                        player.setTarget(creature);

                        if (isMageCaster(player)) {
                            // Out-of-range casters would otherwise cast forever without approaching.
                            if ((player.calculateDistance2D(creature) > 900)
                                    && !player.isMoving()
                                    && player.hasAI()
                                    && !player.isDisabled()) {
                                player.getAI().setIntentionMoveTo(creature);
                            }

                            continue PLAY;
                        }

                        player.getAI().setIntentionAttack(creature);
                    }
                }
            }
        }

        private boolean isMageCaster(Player player) {
            return !AutoPlayChoices.useOf(player).isAutoAction(AUTO_ATTACK_ACTION);
        }

        private boolean isTargetModeValid(int mode, Player player, Creature creature) {
            if (!creature.isTargetable()
                    || (creature.isNpc()
                            && (creature.isInvul() || !creature.asNpc().isShowName()))) {
                return false;
            }

            switch (mode) {
                case 1: // Monster
                {
                    return creature.isMonster() && !creature.isRaid() && Hostility.attacksOnClick(player, creature);
                }
                case 2: // Characters
                {
                    return creature.isPlayable() && Hostility.attacksOnClick(player, creature);
                }
                case 3: // NPC
                {
                    return creature.isNpc() && !creature.isMonster() && !creature.isInsideZone(ZoneId.PEACE);
                }
                default: // Any Target
                {
                    return (creature.isNpc() && !creature.isInsideZone(ZoneId.PEACE))
                            || (creature.isPlayable() && Hostility.attacksOnClick(player, creature));
                }
            }
        }
    }

    public void startAutoPlay(Player player) {
        WorldPartition.assertOwner();
        for (ObjectLinkedOpenHashSet<Player> pool : pools) {
            if (pool.contains(player)) {
                return;
            }
        }

        AutoPlayers.begin(player);

        for (ObjectLinkedOpenHashSet<Player> pool : pools) {
            if (pool.size() < POOL_SIZE) {
                player.onActionRequest();
                pool.add(player);
                return;
            }
        }

        final ObjectLinkedOpenHashSet<Player> pool = new ObjectLinkedOpenHashSet<>(POOL_SIZE);
        player.onActionRequest();
        pool.add(player);
        WorldPartition.loop().scheduleAtFixedRate(new AutoPlay(pool), TASK_DELAY, TASK_DELAY, TimeUnit.MILLISECONDS);
        pools.add(pool);
    }

    public void stopAutoPlay(Player player) {
        WorldPartition.assertOwner();
        for (ObjectLinkedOpenHashSet<Player> pool : pools) {
            if (pool.remove(player)) {
                AutoPlayers.end(player);

                if (player.hasServitor() || player.hasPet()) {
                    player.getSummon().followOwner();
                }

                idleCounts.removeInt(player);
                return;
            }
        }
    }

    public static AutoPlayTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AutoPlayTaskManager INSTANCE = new AutoPlayTaskManager();
    }
}

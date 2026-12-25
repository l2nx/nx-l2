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
package app.l2nx.highfive.entity.actor.holders.npc;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * @author luisantonioa, DS, Mobius
 */
@SingleWriter
public class MinionList {
    private static final int SPAWN_OFFSET_RADIUS = 200;
    private static final int MINIMUM_SPAWN_RADIUS = 30;
    private static final int BASE_AGGRO_AMOUNT = 1;
    private static final int MASTER_AGGRO_AMOUNT = 10;
    private static final int RAID_AGGRO_MULTIPLIER = 10;

    private final Monster master;

    private final ObjectLinkedOpenHashSet<Monster> spawnedMinions = new ObjectLinkedOpenHashSet<>();
    private final Set<Return> returns = new LinkedHashSet<>();
    /** Whom the leader brings by its data. Who is called by a script is not among them and does not come back. */
    private Collection<MinionHolder> escort = List.of();

    private final Map<Integer, IntSupplier> ownTimes = new HashMap<>(1);

    public MinionList(Monster master) {
        if (master == null) {
            throw new NullPointerException("MinionList: Master monster cannot be null!");
        }

        this.master = master;
    }

    public Collection<Monster> getSpawnedMinions() {
        WorldPartition.assertOwner();
        return spawnedMinions.isEmpty()
                ? ObjectLists.emptyList()
                : ObjectLists.unmodifiable(new ObjectArrayList<>(spawnedMinions));
    }

    public void spawnMinions(Collection<MinionHolder> minions) {
        WorldPartition.assertOwner();
        if (master.isAlikeDead() || (minions == null)) {
            return;
        }

        escort = minions;
        // Freed slaves leave the world alive.
        spawnedMinions.removeIf(minion -> !minion.isSpawned());
        int minionCount;
        int minionId;
        int minionsToSpawn;
        for (MinionHolder minion : minions) {
            minionCount = minion.getCount();
            minionId = minion.getId();
            minionsToSpawn = minionCount - countSpawnedMinionsById(minionId);
            if (minionsToSpawn > 0) {
                for (int i = 0; i < minionsToSpawn; i++) {
                    spawnMinion(minionId);
                }
            }
        }
    }

    public void onMinionSpawn(Monster minion) {
        WorldPartition.assertOwner();
        spawnedMinions.add(minion);
    }

    public void onMasterDie(boolean force) {
        WorldPartition.assertOwner();
        // It brings a full escort when it returns.
        returns.forEach(waited -> waited.timer.cancel(false));
        returns.clear();
        if (master.isRaid() || force || GameSettings.MONSTER.get().minions().goWithTheirLeader()) {
            if (!spawnedMinions.isEmpty()) {
                try (ScratchBuffers.Snapshot<Monster> walk = ScratchBuffers.snapshot(spawnedMinions)) {
                    for (Monster minion : walk) {
                        if (minion != null) {
                            minion.setLeader(null);
                            minion.deleteMe();
                        }
                    }
                }

                spawnedMinions.clear();
            }
        }
    }

    /** It comes back after the time of the data, as long as the leader lives. */
    public void onMinionDie(Monster minion) {
        WorldPartition.assertOwner();
        spawnedMinions.remove(minion);
        final long seconds = secondsUntilReturn(minion.getId());
        if ((seconds > 0) && !master.isAlikeDead()) {
            final Return comesBack = new Return(minion);
            returns.add(comesBack);
            comesBack.timer = WorldPartition.loop().schedule(comesBack, seconds, TimeUnit.SECONDS);
        }
    }

    /** The leader has it again, and nobody comes in its place. */
    public void onMinionRaised(Monster minion) {
        WorldPartition.assertOwner();
        returns.removeIf(waited -> (waited.fallen == minion) && waited.timer.cancel(false));
        spawnedMinions.add(minion);
    }

    /**
     * The script of a boss knows better than the data.
     *
     * @param seconds asked at each death
     */
    public void comesBackAfter(int minionId, IntSupplier seconds) {
        WorldPartition.assertOwner();
        ownTimes.put(minionId, seconds);
    }

    /** Taken out of the world: it does not come back, unless it had fallen before. */
    public void onMinionGone(Monster minion) {
        WorldPartition.assertOwner();
        minion.setLeader(null);
        spawnedMinions.remove(minion);
    }

    private long secondsUntilReturn(int minionId) {
        final Duration replaced = GameSettings.MONSTER.get().minions().respawn().get(minionId);
        if (replaced != null) {
            return replaced.toSeconds();
        }

        final IntSupplier own = ownTimes.get(minionId);
        if (own != null) {
            return own.getAsInt();
        }

        for (MinionHolder kind : escort) {
            if (kind.getId() == minionId) {
                return kind.getRespawnTime();
            }
        }
        return 0;
    }

    public void onAssist(Creature caller, Creature attacker) {
        WorldPartition.assertOwner();
        if (attacker == null) {
            return;
        }

        if (!master.isAlikeDead() && !master.isInCombat()) {
            master.addDamageHate(attacker, 0, BASE_AGGRO_AMOUNT);
        }

        final boolean callerIsMaster = caller == master;
        int aggroAmount = callerIsMaster ? MASTER_AGGRO_AMOUNT : BASE_AGGRO_AMOUNT;
        if (master.isRaid()) {
            aggroAmount *= RAID_AGGRO_MULTIPLIER;
        }

        try (ScratchBuffers.Snapshot<Monster> walk = ScratchBuffers.snapshot(spawnedMinions)) {
            for (Monster minion : walk) {
                if ((minion != null) && !minion.isDead() && (callerIsMaster || !minion.isInCombat())) {
                    minion.addDamageHate(attacker, 0, aggroAmount);
                }
            }
        }
    }

    public void onMasterTeleported() {
        WorldPartition.assertOwner();
        final int spawnRadius = SPAWN_OFFSET_RADIUS;
        final int minimumRadius = (int) master.getCollisionRadius() + MINIMUM_SPAWN_RADIUS;
        final RandomGenerator random = ClockBridge.random();
        try (ScratchBuffers.Snapshot<Monster> walk = ScratchBuffers.snapshot(spawnedMinions)) {
            for (Monster minion : walk) {
                if ((minion != null) && !minion.isDead() && !minion.isMovementDisabled()) {
                    int newX = minimumRadius < spawnRadius
                            ? random.nextInt(minimumRadius * 2, (spawnRadius * 2) + 1)
                            : minimumRadius * 2;
                    int newY = newX < (spawnRadius * 2) ? random.nextInt(newX, (spawnRadius * 2) + 1) : newX;
                    newY = (int) Math.sqrt((newY * newY) - (newX * newX));
                    if (newX > (spawnRadius + minimumRadius)) {
                        newX = (master.getX() + newX) - spawnRadius;
                    } else {
                        newX = (master.getX() - newX) + minimumRadius;
                    }

                    if (newY > (spawnRadius + minimumRadius)) {
                        newY = (master.getY() + newY) - spawnRadius;
                    } else {
                        newY = (master.getY() - newY) + minimumRadius;
                    }

                    minion.teleToLocation(new Location(newX, newY, master.getZ()));
                }
            }
        }
    }

    private void spawnMinion(int minionTemplateId) {
        if (minionTemplateId == 0) {
            return;
        }

        spawnMinion(master, minionTemplateId);
    }

    @SingleWriter
    @RequiredArgsConstructor
    private final class Return implements Runnable {
        private final Monster fallen;
        private ScheduledFuture<?> timer;

        /** Who fell together is due together, so they take turns. */
        @Override
        public void run() {
            WorldPartition.assertOwner();
            MassWork.run(Kind.CROWD, this::comeBack);
        }

        private void comeBack() {
            // The leader may have died while it waited for its turn.
            if (!returns.remove(this) || !master.isSpawned()) {
                return;
            }

            // A new one: the body of the former may still lie there.
            final Monster minion = spawnMinion(master, fallen.getId());
            if (!master.isAggroListEmpty()) {
                minion.addAggroFrom(master);
                final Creature mostHated = minion.getMostHated();
                if (mostHated != null) {
                    minion.getAI().setIntentionAttack(mostHated);
                }
            }
        }
    }

    public static Monster spawnMinion(Monster master, int minionTemplateId) {
        WorldPartition.assertOwner();
        final NpcTemplate minionTemplate = NpcData.getInstance().getTemplate(minionTemplateId);
        if (minionTemplate == null) {
            return null;
        }

        return initializeNpc(master, new Monster(minionTemplate));
    }

    private static Monster initializeNpc(Monster master, Monster minion) {
        Health.fillHpMp(minion);
        minion.setHeading(master.getHeading());

        minion.setLeader(master);

        minion.setInstanceId(master.getInstanceId());

        if (minion.getTemplate().isUsingServerSideName()) {
            minion.setName(minion.getTemplate().getName());
        }

        if (minion.getTemplate().isUsingServerSideTitle()) {
            minion.setTitle(minion.getTemplate().getTitle());
        }

        final int spawnRadius = SPAWN_OFFSET_RADIUS;
        final int minimumRadius = (int) master.getCollisionRadius() + MINIMUM_SPAWN_RADIUS;
        final RandomGenerator random = ClockBridge.random();
        int newX = minimumRadius < spawnRadius
                ? random.nextInt(minimumRadius * 2, (spawnRadius * 2) + 1)
                : minimumRadius * 2;
        int newY = newX < (spawnRadius * 2) ? random.nextInt(newX, (spawnRadius * 2) + 1) : newX;
        newY = (int) Math.sqrt((newY * newY) - (newX * newX));
        if (newX > (spawnRadius + minimumRadius)) {
            newX = (master.getX() + newX) - spawnRadius;
        } else {
            newX = (master.getX() - newX) + minimumRadius;
        }

        if (newY > (spawnRadius + minimumRadius)) {
            newY = (master.getY() + newY) - spawnRadius;
        } else {
            newY = (master.getY() - newY) + minimumRadius;
        }

        minion.spawnMe(newX, newY, master.getZ());

        if (minion.isInInstance()) {
            minion.broadcastInfo();
        }

        return minion;
    }

    private int countSpawnedMinionsById(int minionTemplateId) {
        int count = 0;
        for (Monster minion : spawnedMinions) {
            if ((minion != null) && (minion.getId() == minionTemplateId)) {
                count++;
            }
        }

        return count;
    }

    public int getSpawnedMinionCount() {
        WorldPartition.assertOwner();
        return spawnedMinions.size();
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.ai;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.entity.zone.type.NpcSpawnTerritory;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.npc.MonsterSettings;
import app.l2nx.highfive.util.LocationUtil;
import java.util.random.RandomGenerator;

/**
 * Where a monster belongs: the point or the area it has spawned in, or its leader. A spawn in an area holds the point that
 * was drawn for the last monster of the group, so only the area says whether this one is at home.
 */
final class Home {
    private static final int WANDER_ATTEMPTS = 3;
    private static final int LEADER_RANGE = 200;
    private static final int RAID_LEADER_RANGE = 500;
    private static final int NEAREST_TO_LEADER = 30;
    private static final int LEASH_INTERVAL = 120_000;
    private static final int LEASH_OFFSET = 100;

    private final Attackable npc;

    /** 0 until it has thought for the first time. */
    private long nextLeashCheck;

    Home(Attackable npc) {
        this.npc = npc;
    }

    /** Has to go back when it has nothing else to do. */
    boolean isAway() {
        final Spawn spawn = npc.getSpawn();
        if (spawn == null) {
            return false;
        }
        final NpcSpawnTerritory area = spawn.getSpawnTerritory();
        return area != null
                ? !area.isInsideZone(npc.getX(), npc.getY())
                : npc.calculateDistance2D(spawn)
                        > GameSettings.MONSTER.get().leash().drift();
    }

    /** So far that it goes back although nobody sees it. */
    boolean isFarAway() {
        final Spawn spawn = npc.getSpawn();
        if (spawn == null) {
            return false;
        }
        final NpcSpawnTerritory area = spawn.getSpawnTerritory();
        return area != null
                ? !area.isInsideZone(npc.getX(), npc.getY())
                : !npc.isInsideRadius3D(
                        spawn.getLocation(),
                        2 * GameSettings.MONSTER.get().leash().drift());
    }

    /** Has followed an enemy farther than it may. To leave its area alone is not too far. */
    boolean hasStrayed() {
        final Spawn spawn = npc.getSpawn();
        if (spawn == null) {
            return false;
        }
        final MonsterSettings.Leash leash = GameSettings.MONSTER.get().leash();
        final int range = spawn.getChaseRange() > 0
                ? Math.max(leash.drift(), spawn.getChaseRange())
                : npc.isRaid() ? leash.raidBossRange() : leash.range();
        final NpcSpawnTerritory area = spawn.getSpawnTerritory();
        return (npc.calculateDistance2D(spawn.getLocation()) > range)
                && ((area == null) || !area.isInsideZone(npc.getX(), npc.getY()));
    }

    /** A place to stroll to; {@code null} when it finds none. */
    Location wander() {
        final Spawn spawn = npc.getSpawn();
        final NpcSpawnTerritory area = spawn.getSpawnTerritory();
        if (area != null) {
            return wanderIn(area);
        }
        final MonsterSettings.Leash leash = GameSettings.MONSTER.get().leash();

        // Too far away it walks to the spawn itself.
        final boolean near = npc.isInsideRadius2D(spawn.getX(), spawn.getY(), 0, leash.drift());
        final Location goal = near
                ? reachable(drift(spawn.getX(), spawn.getY()))
                : reachable(new Location(spawn.getX(), spawn.getY(), spawn.getZ()));
        return LocationUtil.calculateDistance(spawn, goal, false, false) <= leash.drift() ? goal : null;
    }

    private Location wanderIn(NpcSpawnTerritory area) {
        // Near the border most places are outside.
        for (int i = 0; i < WANDER_ATTEMPTS; i++) {
            final Location wish = drift(npc.getX(), npc.getY());
            if (area.isInsideZone(wish.getX(), wish.getY())) {
                final Location goal = reachable(wish);
                if (area.isInsideZone(goal.getX(), goal.getY())) {
                    return goal;
                }
            }
        }
        return null;
    }

    private Location drift(int x, int y) {
        final int range = GameSettings.MONSTER.get().leash().drift();
        final int diameter = 2 * range;
        final RandomGenerator random = ClockBridge.random();
        final int deltaX = diameter > 0 ? random.nextInt(diameter) : 0;
        final int distance = deltaX < diameter ? random.nextInt(deltaX, diameter + 1) : deltaX;
        return new Location((x + deltaX) - range, (y + leg(distance, deltaX)) - range, npc.getZ());
    }

    private Location reachable(Location goal) {
        return npc.isFlying() ? goal : Geo.reachable(npc, goal.getX(), goal.getY(), goal.getZ());
    }

    /** A place beside the leader; {@code null} while it is near enough. */
    Location besideLeader(Attackable leader) {
        final int range = npc.isRaidMinion() ? RAID_LEADER_RANGE : LEADER_RANGE;
        if (npc.calculateDistance2D(leader) <= range) {
            return null;
        }

        final RandomGenerator random = ClockBridge.random();
        final int deltaX = random.nextInt(2 * NEAREST_TO_LEADER, (2 * range) + 1);
        final int distance = random.nextInt(deltaX, (2 * range) + 1);
        return new Location(
                beside(leader.getX(), deltaX, range),
                beside(leader.getY(), leg(distance, deltaX), range),
                leader.getZ());
    }

    private static int beside(int leader, int delta, int range) {
        return delta > (range + NEAREST_TO_LEADER) ? (leader + delta) - range : (leader - delta) + NEAREST_TO_LEADER;
    }

    private static int leg(int distance, int otherLeg) {
        return (int) Math.sqrt((distance * distance) - (otherLeg * otherLeg));
    }

    /** Every two minutes a minion of a raid that stands outside the area of its leader is put beside it and forgets its enemies. */
    void pullToLeader() {
        if (!npc.isRaidMinion() || npc.isDead() || npc.isMoving()) {
            return;
        }

        final long now = ClockBridge.gameMillis();
        if (nextLeashCheck > now) {
            return;
        }
        final boolean first = nextLeashCheck == 0;
        nextLeashCheck = now + LEASH_INTERVAL;
        if (first) {
            return;
        }

        final Attackable leader = npc.getLeader();
        if ((leader != null) && !leader.isDead() && !isInAreaOf(leader)) {
            npc.clearAggroList();
            npc.clearAttackByList();
            npc.teleToLocation(leader, LEASH_OFFSET);
        }
    }

    /** Also when the leader has none. */
    private boolean isInAreaOf(Attackable leader) {
        final Spawn spawn = leader.getSpawn();
        final NpcSpawnTerritory area = spawn == null ? null : spawn.getSpawnTerritory();
        if (area != null) {
            return area.isInsideZone(npc.getX(), npc.getY(), npc.getZ());
        }
        final BossZone zone = ZoneManager.getInstance().getZone(leader, BossZone.class);
        return (zone == null) || zone.isInsideZone(npc.getX(), npc.getY(), npc.getZ());
    }
}

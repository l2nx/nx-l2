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
package app.l2nx.highfive.world.spawn;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.custom.RandomSpawnsConfig;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.SummonAnimation;
import app.l2nx.highfive.entity.actor.holders.npc.MinionList;
import app.l2nx.highfive.entity.actor.instance.Boss;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.script.Monsters;
import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/** NPCs spawned here do not respawn; minions still return to a living leader after their respawn time. */
@Component
public class Spawns {
    // Of the offset along each axis: the NPC stands 71 to 141 units from the place.
    private static final int LEAST_OFFSET = 50;
    private static final int MOST_OFFSET = 100;

    /** In the open world, whatever reflection the place names. */
    public Npc spawn(int npcId, Location place) {
        return spawn(npcId, place, 0);
    }

    /** @param reflection 0 for the open world */
    public Npc spawn(int npcId, Location place, int reflection) {
        return spawn(npcId, place, reflection, false, false);
    }

    /** For a place whose height is only about right: the NPC stands on the ground there. */
    public Npc spawnOnTheGround(int npcId, Location place) {
        final int ground = Geo.height(place.getX(), place.getY(), place.getZ());
        return spawn(npcId, new Location(place.getX(), place.getY(), ground, place.getHeading()));
    }

    /** Beside the place, in the reflection that the place names. */
    public Npc spawnNear(int npcId, Location place) {
        return spawn(npcId, place, place.getInstanceId(), true, false);
    }

    /** As {@link #spawnNear}, with the animation of a summoning. */
    public Npc summonNear(int npcId, Location place) {
        return spawn(npcId, place, place.getInstanceId(), true, true);
    }

    public Npc spawn(int npcId, Location place, int reflection, boolean near, boolean animated) {
        if ((place.getX() == 0) && (place.getY() == 0)) {
            throw new IllegalArgumentException("No place for the NPC " + npcId);
        }
        if (NpcData.getInstance().getTemplate(npcId) == null) {
            throw new IllegalArgumentException("No template of the NPC " + npcId);
        }

        final int x = place.getX() + (near ? offset() : 0);
        final int y = place.getY() + (near ? offset() : 0);
        final Npc npc;
        try {
            final Spawn spawn = new Spawn(npcId);
            spawn.setInstanceId(reflection);
            spawn.setHeading(place.getHeading());
            spawn.setXYZ(x, y, place.getZ());
            spawn.stopRespawn();
            npc = spawn.doSpawn(animated);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("The NPC " + npcId + " has no class", e);
        }
        if (npc == null) {
            throw new IllegalStateException(
                    "The NPC " + npcId + " cannot appear at " + place + " in the reflection " + reflection);
        }

        // The random spawns of monsters move it; a script means the place it names.
        if (RandomSpawnsConfig.ENABLE_RANDOM_MONSTER_SPAWNS && !near && npc.isMonster()) {
            npc.getSpawn().setXYZ(x, y, place.getZ());
            npc.setXYZ(x, y, place.getZ());
        }

        // Without it the players around may not see the NPC.
        npc.broadcastInfo();
        return npc;
    }

    private static int offset() {
        final RandomGenerator random = ClockBridge.random();
        final int steps = random.nextInt(LEAST_OFFSET, MOST_OFFSET + 1);
        return random.nextBoolean() ? -steps : steps;
    }

    /**
     * A trap of nobody, which stays until it is disarmed or goes off.
     *
     * @param reflection 0 for the open world
     */
    public Trap layTrap(int npcId, Location place, int reflection) {
        final Trap trap = new Trap(NpcData.getInstance().getTemplate(npcId), reflection, -1);
        Health.fillHpMp(trap);
        trap.setInvul(true);
        trap.setHeading(place.getHeading());
        trap.spawnMe(place.getX(), place.getY(), place.getZ());
        return trap;
    }

    /**
     * With the animation of a summoning, in the reflection that the place names. It belongs to no place: after a fight it stays where it is,
     * and nothing holds it near the place it came at.
     */
    public Monster summonWithoutHome(int npcId, Location place) {
        final Monster monster = new Monster(NpcData.getInstance().getTemplate(npcId));
        Health.fillHpMp(monster);
        monster.setHeading(place.getHeading());
        monster.setInstanceId(place.getInstanceId());
        SummonAnimation.show(monster);
        monster.spawnMe(place.getX(), place.getY(), place.getZ());
        return monster;
    }

    /** @param group of minions, as the parameters of the leader in the datapack name it */
    public void spawnMinions(Npc leader, String group) {
        leader.getTemplate()
                .getParameters()
                .getMinionList(group)
                .forEach(minion -> spawnMinion(leader, minion.getId()));
    }

    /** @return of several the one that has come first; {@code null} when there is none */
    public Npc find(int npcId) {
        return World.getNpc(npcId);
    }

    public List<Npc> findAll(int npcId) {
        return World.getNpcs(npcId);
    }

    /** Those that stand around it now. */
    public List<? extends Npc> minionsOf(Npc leader) {
        return List.copyOf(
                Monsters.needed(leader, leader.asMonster()).getMinionList().getSpawnedMinions());
    }

    /** Overrides the respawn time of the data for these minions; {@code time} is asked at each death. */
    public void bringBackAfter(Npc leader, int minionId, Supplier<Duration> time) {
        Monsters.needed(leader, leader.asMonster()).getMinionList().comesBackAfter(minionId, () ->
                (int) time.get().toSeconds());
    }

    /** Who is far above its level may fight it like any other monster. */
    public void liftRaidCurse(Boss boss) {
        boss.setUseRaidCurse(false);
    }

    /** Counts as one of the guards of a raid without being led by its boss. */
    public void joinRaid(Npc npc) {
        Monsters.needed(npc, npc.asAttackable()).setIsRaidMinion(true);
    }

    /** It notices who moves silently, whatever its data say. */
    public void noticeSilentMove(Npc npc) {
        Monsters.needed(npc, npc.asAttackable()).setSeeThroughSilentMove(true);
    }

    /** They vanish without a death, and none returns to this leader before it appears again. */
    public void dismissMinions(Npc leader) {
        Monsters.needed(leader, leader.asMonster()).getMinionList().onMasterDie(true);
    }

    /** @return {@code null} for one that follows nobody */
    public Npc leaderOf(Npc minion) {
        return Monsters.needed(minion, minion.asMonster()).getLeader();
    }

    /** One more, whether the data give the leader any or not. */
    public Npc spawnMinion(Npc leader, int minionId) {
        return MinionList.spawnMinion(Monsters.needed(leader, leader.asMonster()), minionId);
    }

    /** Where it appears from now on; it stays where it stands. */
    public void moveSpawnPoint(Npc npc, Location place) {
        npc.getSpawn().setLocation(place);
    }

    public void neverBringBack(Npc npc) {
        npc.getSpawn().stopRespawn();
    }

    /** Does nothing for an NPC that is gone already. */
    public void despawn(Npc npc) {
        if (!npc.isDecayed()) {
            npc.deleteMe();
        }
    }

    public void dismiss(Summon summon) {
        summon.unSummon(summon.getOwner());
    }
}

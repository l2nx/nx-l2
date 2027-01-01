/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.entity.instancezone;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.IntSnapshot;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.entity.instancezone.InstanceTemplate.InstanceNpc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ArrayUtils;

/**
 * Main class for game instances.
 * @author evill33t, GodKratos
 */
@Slf4j
@SingleWriter
public class Instance {

    private static final int FIRST_CHECK_MILLIS = 15_000;

    private final int id;

    private InstanceTemplate template = InstanceTemplate.NONE;

    private int ejectTime = (int) GameSettings.REFLECTION.get().deadStayFor().toMillis();

    // Entry and spawn order: timer notices, ejections and NPC lookups follow it on every run.
    private final IntLinkedOpenHashSet players = new IntLinkedOpenHashSet();

    private final ObjectLinkedOpenHashSet<Npc> npcs = new ObjectLinkedOpenHashSet<>();

    // Who was called before the last time and has not come yet does not come any more.
    private int timesEmptied;

    private final Int2ObjectLinkedOpenHashMap<Door> doors = new Int2ObjectLinkedOpenHashMap<>();

    private final List<Location> enterLocs = new ObjectArrayList<>();

    // Of those who have left the game inside, by handle.
    private final Int2ObjectOpenHashMap<Location> rememberedPlaces = new Int2ObjectOpenHashMap<>();

    // Of those inside, by handle: a town has many places, and what is stored must not change with each question.
    private final Int2ObjectOpenHashMap<Location> towns = new Int2ObjectOpenHashMap<>();

    private Location exitLoc = null;

    private boolean summonAllowed = true;

    private long emptyDestroyTime = -1;

    private long lastLeft = -1;

    private long instanceStartTime = -1;

    private long instanceEndTime = -1;

    private boolean pvP = false;

    private InstanceReenterType reenterType = InstanceReenterType.NONE;

    protected ScheduledFuture<?> checkTimeUpTask = null;
    private final Int2ObjectOpenHashMap<ScheduledFuture<?>> ejectDeadTasks = new Int2ObjectOpenHashMap<>();

    public Instance(int id) {
        this.id = id;
        instanceStartTime = ClockBridge.gameMillis();
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public int getTemplateId() {
        WorldPartition.assertOwner();
        return template.id();
    }

    public void setEjectTime(int ejectTime) {
        WorldPartition.assertOwner();
        this.ejectTime = ejectTime;
    }

    /**
     * @return a copy of the exit location, {@code null} for none
     */
    public Location getExitLoc() {
        WorldPartition.assertOwner();
        return exitLoc == null ? null : exitLoc.clone();
    }

    public void setExitLoc(Location exitLoc) {
        WorldPartition.assertOwner();
        this.exitLoc = exitLoc == null ? null : exitLoc.clone();
    }

    public boolean isSummonAllowed() {
        WorldPartition.assertOwner();
        return summonAllowed;
    }

    public void setEmptyDestroyTime(long emptyDestroyTime) {
        WorldPartition.assertOwner();
        this.emptyDestroyTime = emptyDestroyTime;
    }

    public long getInstanceStartTime() {
        WorldPartition.assertOwner();
        return instanceStartTime;
    }

    public long getInstanceEndTime() {
        WorldPartition.assertOwner();
        return instanceEndTime;
    }

    public boolean isPvP() {
        WorldPartition.assertOwner();
        return pvP;
    }

    public boolean isShowTimer() {
        WorldPartition.assertOwner();
        return template.timerShown();
    }

    public boolean isTimerIncrease() {
        WorldPartition.assertOwner();
        return template.timerIncreases();
    }

    /**
     * @return the text shown with the timer, {@code null} when the template sets none
     */
    public String getTimerText() {
        WorldPartition.assertOwner();
        return template.timerText();
    }

    public InstanceReenterType getReenterType() {
        WorldPartition.assertOwner();
        return reenterType;
    }

    /**
     * @return the reset times in template order
     */
    public List<InstanceReenterTimeHolder> getReenterData() {
        WorldPartition.assertOwner();
        return template.reenterTimes();
    }

    public InstanceRemoveBuffType getRemoveBuffType() {
        WorldPartition.assertOwner();
        return template.removeBuffType();
    }

    /**
     * @return whether the template lists the skill for its remove buff type: kept by a whitelist, removed by a
     *     blacklist
     */
    public boolean isBuffException(int skillId) {
        WorldPartition.assertOwner();
        return template.buffExceptions().contains(skillId);
    }

    /**
     * Sets the status for the instance for summon friend type skills
     * @param value
     */
    public void setAllowSummon(boolean value) {
        WorldPartition.assertOwner();
        summonAllowed = value;
    }

    /**
     * Set the instance duration task
     * @param duration in milliseconds
     */
    public void setDuration(int duration) {
        WorldPartition.assertOwner();
        if (checkTimeUpTask != null) {
            checkTimeUpTask.cancel(true);
        }

        checkTimeUpTask = WorldPartition.loop().schedule(new CheckTimeUp(duration), 500, TimeUnit.MILLISECONDS);
        instanceEndTime = ClockBridge.gameMillis() + duration + 500;
    }

    /**
     * Checks if the player exists within this instance
     * @param objectId
     * @return true if player exists in instance
     */
    public boolean containsPlayer(int objectId) {
        WorldPartition.assertOwner();
        return players.contains(objectId);
    }

    /**
     * Adds the specified player to the instance
     * @param objectId Players object ID
     */
    public void addPlayer(int objectId) {
        WorldPartition.assertOwner();
        players.add(objectId);
    }

    /**
     * Removes the specified player from the instance list.
     * @param objectId the player's object Id
     */
    public void removePlayer(int objectId) {
        WorldPartition.assertOwner();
        players.remove(objectId);
        rememberedPlaces.remove(objectId);
        towns.remove(objectId);
        if (!players.isEmpty() || (emptyDestroyTime < 0)) {
            return;
        }

        lastLeft = ClockBridge.gameMillis();
        setDuration((int) (instanceEndTime - ClockBridge.gameMillis() - 500));
    }

    void rememberPlace(int objectId, ILocational place) {
        rememberedPlaces.put(objectId, new Location(place.getX(), place.getY(), place.getZ()));
    }

    Location rememberedPlace(int objectId) {
        return rememberedPlaces.get(objectId);
    }

    /** The exit, or the town the player is sent to from an instance without one. */
    Location placeOutside(Player player) {
        return exitLoc != null
                ? exitLoc
                : towns.computeIfAbsent(
                        player.getObjectId(), _ -> MapRegionData.getInstance().getNearestTownRespawn(player));
    }

    public int getPlayerCount() {
        WorldPartition.assertOwner();
        return players.size();
    }

    /**
     * Adds the object ids of the players inside to the target in entry order. A caller that walks them passes a
     * {@link ScratchBuffers#intEmpty()} lease.
     */
    public void collectPlayers(IntCollection target) {
        WorldPartition.assertOwner();
        target.addAll(players);
    }

    public void addNpc(Npc npc) {
        WorldPartition.assertOwner();
        npcs.add(npc);
    }

    public void removeNpc(Npc npc) {
        WorldPartition.assertOwner();
        if (npc.getSpawn() != null) {
            npc.getSpawn().stopRespawn();
        }

        npcs.remove(npc);
    }

    /**
     * @return a read-only snapshot of the NPCs in spawn order
     */
    public List<Npc> getNpcs() {
        WorldPartition.assertOwner();
        return ObjectLists.unmodifiable(new ObjectArrayList<>(npcs));
    }

    /**
     * @return the first NPC spawned with the template id, {@code null} for none
     */
    public Npc getNpc(int npcId) {
        WorldPartition.assertOwner();
        for (Npc npc : npcs) {
            if (npc.getId() == npcId) {
                return npc;
            }
        }

        return null;
    }

    /**
     * Adds the NPCs of the type with one of the template ids to the target in spawn order.
     * @param ids the template ids to match, none when empty
     * @param aliveOnly whether to skip NPCs without HP
     */
    public <T> void collectNpcs(Class<T> type, int[] ids, boolean aliveOnly, List<? super T> target) {
        WorldPartition.assertOwner();
        if (ids.length > 0) {
            collect(type, ids, aliveOnly, target);
        }
    }

    /**
     * Adds the NPCs of the type with any template id to the target in spawn order.
     * @param aliveOnly whether to skip NPCs without HP
     */
    public <T> void collectNpcs(Class<T> type, boolean aliveOnly, List<? super T> target) {
        WorldPartition.assertOwner();
        collect(type, null, aliveOnly, target);
    }

    private <T> void collect(Class<T> type, int[] ids, boolean aliveOnly, List<? super T> target) {
        for (Npc npc : npcs) {
            if (((ids == null) || ArrayUtils.contains(ids, npc.getId()))
                    && (!aliveOnly || (npc.getCurrentHp() > 0))
                    && type.isInstance(npc)) {
                target.add(type.cast(npc));
            }
        }
    }

    private void spawnDoors() {
        for (int doorId : template.doorIds()) {
            // A template may list a door twice.
            if (doors.containsKey(doorId)) {
                log.warn("Door ID {} already exists in instance {}", doorId, id);
                continue;
            }
            final StatSet doorTemplate = DoorData.getInstance().getDoorTemplate(doorId);
            final Door newdoor = new Door(new DoorTemplate(doorTemplate));
            newdoor.setInstanceId(id);
            Health.setHp(newdoor, newdoor.getMaxHp());
            newdoor.spawnMe(
                    newdoor.getTemplate().getX(),
                    newdoor.getTemplate().getY(),
                    newdoor.getTemplate().getZ());
            doors.put(doorId, newdoor);
        }
    }

    /**
     * @return a read-only snapshot of the doors in spawn order
     */
    public List<Door> getDoors() {
        WorldPartition.assertOwner();
        return ObjectLists.unmodifiable(new ObjectArrayList<>(doors.values()));
    }

    /**
     * Walks the live doors without a copy, since movement and line-of-sight checks ask on every step: the predicate
     * must be a pure filter that opens, closes, spawns or removes no door.
     */
    public boolean anyDoor(Predicate<Door> test) {
        WorldPartition.assertOwner();
        for (Door door : doors.values()) {
            if (test.test(door)) {
                return true;
            }
        }

        return false;
    }

    public Door getDoor(int id) {
        WorldPartition.assertOwner();
        return doors.get(id);
    }

    /**
     * Sets the spawn location for this instance to be used when enter in instance
     * @param loc
     */
    public void addEnterLoc(Location loc) {
        WorldPartition.assertOwner();
        enterLocs.add(loc.clone());
    }

    /**
     * @return a read-only list of copies of the enter locations in template order
     */
    public List<Location> getEnterLocs() {
        WorldPartition.assertOwner();
        return Location.copiesOf(enterLocs);
    }

    public void removePlayers() {
        WorldPartition.assertOwner();
        // A teleport out takes the player off the list through his instance id change.
        try (IntSnapshot walk = ScratchBuffers.intSnapshot(players)) {
            for (int i = 0; i < walk.size(); i++) {
                final int handle = walk.getInt(i);
                MassWork.run(Kind.CROWD, () -> {
                    final Player player = World.getPlayer(handle);
                    if (player != null) {
                        eject(player);
                    }
                });
            }
        }
        MassWork.run(Kind.CROWD, players::clear);
    }

    /** Takes the player out to the exit location, or to town without one; a player outside this instance stays. */
    public void eject(Player player) {
        WorldPartition.assertOwner();
        if (player.getInstanceId() != id) {
            return;
        }

        player.setInstanceId(0);
        if (exitLoc != null) {
            player.teleToLocation(exitLoc.clone(), true);
        } else {
            player.teleToLocation(TeleportWhereType.TOWN);
        }
    }

    /**
     * In portions, as each looks at everything around it. None comes back, who still waits for its turn in
     * {@link #spawnGroupInTurn} does not come, and who is spawned from now on stays.
     */
    public void removeNpcs() {
        WorldPartition.assertOwner();
        timesEmptied++;
        final List<Npc> leaving = List.copyOf(npcs);
        npcs.clear();
        for (Npc mob : leaving) {
            if (mob.getSpawn() != null) {
                mob.getSpawn().stopRespawn();
            }
            // For its script the run is over: the death of one that waits for its turn would still count.
            mob.setInvul(true);
            MassWork.run(Kind.CROWD, mob::deleteMe);
        }
    }

    public void removeDoors() {
        WorldPartition.assertOwner();
        try (Snapshot<Door> walk = ScratchBuffers.snapshot(doors.values())) {
            for (Door door : walk) {
                if (door != null) {
                    final WorldRegion region = door.getWorldRegion();
                    door.decayMe();

                    if (region != null) {
                        region.removeVisibleObject(door);
                    }

                    World.removeObject(door);
                }
            }
        }

        doors.clear();
    }

    /**
     * Spawns group of instance NPCs
     * @param groupName - name of group from XML definition to spawn
     * @return list of spawned NPCs
     */
    public List<Npc> spawnGroup(String groupName) {
        WorldPartition.assertOwner();
        final List<Npc> spawnedNpcs = new ArrayList<>();
        npcsOf(groupName).forEach(npc -> bring(npc, spawnedNpcs::add));
        return spawnedNpcs;
    }

    /**
     * As {@link #spawnGroup}, but each NPC is a piece of mass work: for more than a pass has time for.
     *
     * @param run with its end nobody comes any more
     * @param each gets each of them as soon as it stands
     */
    public void spawnGroupInTurn(String groupName, TimerScope run, Consumer<Npc> each) {
        WorldPartition.assertOwner();
        final int called = timesEmptied;
        npcsOf(groupName)
                .forEach(npc -> run.inTurn(each, () -> {
                    if (called == timesEmptied) {
                        bring(npc, each);
                    }
                }));
    }

    private List<InstanceNpc> npcsOf(String groupName) {
        return template.npcs().stream()
                .filter(npc -> npc.group().equals(groupName))
                .toList();
    }

    private void bring(InstanceNpc npc, Consumer<Npc> each) {
        final Npc spawned;
        try {
            spawned = spawn(npc);
        } catch (Exception e) {
            log.warn("Problem with Instance: {}", e.toString());
            return;
        }
        each.accept(spawned);
    }

    private Npc spawn(InstanceNpc npc) throws ReflectiveOperationException {
        final Spawn spawn = new Spawn(npc.npcId());
        spawn.setXYZ(npc.x(), npc.y(), npc.z());
        spawn.setAmount(1);
        spawn.setHeading(npc.heading());
        spawn.setRespawnDelay(npc.respawn(), npc.respawnRandom());
        spawn.setInstanceId(id);
        spawn.setRandomWalking(npc.randomWalk());
        final Npc spawned = spawn.doSpawn(false);
        if ((npc.killDelayMillis() >= 0) && spawned.isAttackable()) {
            spawned.asAttackable().setOnKillDelay(npc.killDelayMillis());
        }
        if (npc.respawn() == 0) {
            spawn.stopRespawn();
        } else {
            spawn.startRespawn();
        }
        return spawned;
    }

    /** Its doors and the npcs of the group {@code general} come too. */
    void apply(InstanceTemplate template) {
        WorldPartition.assertOwner();
        this.template = template;
        if (template.ejectMillis() != null) {
            ejectTime = template.ejectMillis();
        }
        if (template.activityMinutes() != null) {
            final int millis = template.activityMinutes() * 60_000;
            checkTimeUpTask =
                    WorldPartition.loop().schedule(new CheckTimeUp(millis), FIRST_CHECK_MILLIS, TimeUnit.MILLISECONDS);
            instanceEndTime = ClockBridge.gameMillis() + millis + FIRST_CHECK_MILLIS;
        }
        summonAllowed = template.summonAllowed();
        emptyDestroyTime = template.emptyMillis();
        pvP = template.pvP();
        reenterType = template.reenterType();
        setExitLoc(template.exit());
        template.entries().forEach(this::addEnterLoc);
        spawnDoors();
        spawnGroup("general");
    }

    protected void doCheckTimeUp(int value) {
        int timeLeft;
        int interval;
        int remaining = value;
        if (players.isEmpty() && (emptyDestroyTime == 0)) {
            remaining = 0;
            interval = 500;
        } else if (players.isEmpty() && (emptyDestroyTime > 0)) {
            final Long emptyTimeLeft = (lastLeft + emptyDestroyTime) - ClockBridge.gameMillis();
            if (emptyTimeLeft <= 0) {
                interval = 0;
                remaining = 0;
            } else if ((remaining > 300000) && (emptyTimeLeft > 300000)) {
                interval = 300000;
                remaining -= 300000;
            } else if ((remaining > 60000) && (emptyTimeLeft > 60000)) {
                interval = 60000;
                remaining -= 60000;
            } else if ((remaining > 30000) && (emptyTimeLeft > 30000)) {
                interval = 30000;
                remaining -= 30000;
            } else {
                interval = 10000;
                remaining -= 10000;
            }
        } else if (remaining > 300000) {
            timeLeft = remaining / 60000;
            interval = 300000;
            sendExpiryNotice(timeLeft);
            remaining -= 300000;
        } else if (remaining > 60000) {
            timeLeft = remaining / 60000;
            interval = 60000;
            sendExpiryNotice(timeLeft);
            remaining -= 60000;
        } else if (remaining > 30000) {
            timeLeft = remaining / 1000;
            interval = 30000;
            sendSecondsLeft(timeLeft);
            remaining -= 30000;
        } else {
            timeLeft = remaining / 1000;
            interval = 10000;
            sendSecondsLeft(timeLeft);
            remaining -= 10000;
        }

        cancelTimer();
        if (remaining >= 10000) {
            checkTimeUpTask =
                    WorldPartition.loop().schedule(new CheckTimeUp(remaining), interval, TimeUnit.MILLISECONDS);
        } else {
            checkTimeUpTask = WorldPartition.loop().schedule(new TimeUp(), interval, TimeUnit.MILLISECONDS);
        }
    }

    private void sendExpiryNotice(int minutesLeft) {
        final MessageShownBuilder sm = MessageShown.builder(
                MessageKey
                        .THIS_DUNGEON_WILL_EXPIRE_IN_S1_MINUTE_S_YOU_WILL_BE_FORCED_OUT_OF_THE_DUNGEON_WHEN_THE_TIME_EXPIRES);
        sm.text(Integer.toString(minutesLeft));
        Audience.emit(sm.build(), send -> forEachPlayerInside(true, player -> send.accept(player.getPort())));
    }

    private void sendSecondsLeft(int seconds) {
        final MessageShown message = MessageShown.builder(MessageKey.REMAINING_TIME_S1_SECOND_S)
                .number(seconds)
                .build();
        Audience.emit(message, send -> forEachPlayerInside(true, player -> send.accept(player.getPort())));
    }

    private void forEachPlayerInside(boolean onlineOnly, Consumer<Player> action) {
        try (IntSnapshot walk = ScratchBuffers.intSnapshot(players)) {
            for (int i = 0; i < walk.size(); i++) {
                final Player player = World.getPlayer(walk.getInt(i));
                if ((player != null) && (!onlineOnly || player.isOnline()) && (player.getInstanceId() == id)) {
                    action.accept(player);
                }
            }
        }
    }

    public void cancelTimer() {
        WorldPartition.assertOwner();
        if (checkTimeUpTask != null) {
            checkTimeUpTask.cancel(true);
        }
    }

    public void cancelEjectDeadPlayer(Player player) {
        WorldPartition.assertOwner();
        final ScheduledFuture<?> task = ejectDeadTasks.remove(player.getObjectId());
        if (task != null) {
            task.cancel(true);
        }
    }

    /**
     * This method is called when player dies inside instance.
     * @param player
     */
    public void notifyDeath(Player player) {
        WorldPartition.assertOwner();
        if (!EventPlayers.isOn(player) && (ejectTime > 0)) {
            // Send message
            final MessageShownBuilder sm = MessageShown.builder(
                    MessageKey.IF_YOU_ARE_NOT_RESURRECTED_WITHIN_S1_MINUTES_YOU_WILL_BE_EXPELLED_FROM_THE_INSTANT_ZONE);
            sm.number(ejectTime / 60 / 1000);
            player.tell(sm.build());

            // A second death before the first ejection keeps one ejection, timed from the last death.
            cancelEjectDeadPlayer(player);
            final int objectId = player.getObjectId();
            ejectDeadTasks.put(
                    objectId,
                    WorldPartition.loop()
                            .schedule(
                                    () -> {
                                        ejectDeadTasks.remove(objectId);
                                        if (player.isDead()) {
                                            eject(player);
                                        }
                                    },
                                    ejectTime,
                                    TimeUnit.MILLISECONDS));
        }
    }

    public class CheckTimeUp implements Runnable {
        private final int remaining;

        public CheckTimeUp(int remaining) {
            this.remaining = remaining;
        }

        @Override
        public void run() {
            doCheckTimeUp(remaining);
        }
    }

    public class TimeUp implements Runnable {
        @Override
        public void run() {
            InstanceManager.getInstance().destroyInstance(id);
        }
    }

    public boolean isRemoveBuffEnabled() {
        WorldPartition.assertOwner();
        return template.removeBuffType() != InstanceRemoveBuffType.NONE;
    }
}

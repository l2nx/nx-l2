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
package app.l2nx.highfive.mechanics.siege;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.FortCommander;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeAggregate;
import app.l2nx.highfive.managers.FortSiegeGuardManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.sieges.fort.OnFortSiegeFinish;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.FortSiegeCourse;
import app.l2nx.highfive.repository.siege.model.FortSiegeHeadquarters;
import app.l2nx.highfive.repository.siege.model.FortSiegeRuin;
import app.l2nx.highfive.siege.SiegeNews;
import app.l2nx.highfive.siege.SiegeSides;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class FortSiege implements Siegable {
    /** The first clan that registers pays it. */
    private static final long REGISTRATION_FEE = 250_000;

    /** Seconds before the siege, from the first registration on. */
    private static final int[] COUNTDOWN = {3_600, 600, 300, 60, 30, 10, 5, 1, 0};

    private static final long MERCHANT_LEAVES_BEFORE_MS = 600_000;

    public class ScheduleEndSiegeTask implements Runnable {
        @Override
        public void run() {
            if (!inProgress) {
                return;
            }

            try {
                siegeEnd = null;
                endSiege();
            } catch (Exception e) {
                log.warn("Exception: ScheduleEndSiegeTask() for Fort: {} {}", fort.getName(), e.getMessage(), e);
            }
        }
    }

    public class ScheduleSuspiciousMerchantSpawn implements Runnable {
        @Override
        public void run() {
            if (inProgress) {
                return;
            }

            try {
                fort.spawnSuspiciousMerchant();
            } catch (Exception e) {
                log.warn(
                        "Exception: ScheduleSuspicoiusMerchantSpawn() for Fort: {} {}",
                        fort.getName(),
                        e.getMessage(),
                        e);
            }
        }
    }

    public class ScheduleSiegeRestore implements Runnable {
        @Override
        public void run() {
            if (!inProgress) {
                return;
            }

            try {
                siegeRestore = null;
                resetSiege();
                announceToPlayer(MessageShown.of(MessageKey.THE_BARRACKS_FUNCTION_HAS_BEEN_RESTORED));
            } catch (Exception e) {
                log.warn("Exception: ScheduleSiegeRestore() for Fort: {} {}", fort.getName(), e.getMessage(), e);
            }
        }
    }

    // By clan id.
    private final Int2ObjectMap<SiegeClan> attackers = new Int2ObjectLinkedOpenHashMap<>();

    private final Set<Spawn> commanders = new LinkedHashSet<>();

    protected final Fort fort;

    boolean inProgress = false;
    // Those inside are on their way out.
    private boolean beginning;
    private long calledAt;
    private int sentAway;
    // Before it has begun: it ends as soon as it has.
    private boolean stopped;
    private boolean ending;

    private FortSiegeGuardManager siegeGuardManager;
    // The end is counted from it, null while no siege is under way.
    private Instant beganAt;
    ScheduledFuture<?> siegeEnd = null;
    ScheduledFuture<?> siegeRestore = null;
    ScheduledFuture<?> siegeStartTask = null;

    public FortSiege(Fort fort) {
        this.fort = fort;
        checkAutoTask();
        FortSiegeManager.getInstance().addSiege(this);
    }

    /**
     * When siege ends.
     */
    @Override
    public void endSiege() {
        WorldPartition.assertOwner();
        if (!inProgress) {
            return;
        }
        if (beginning) {
            stopped = true;
            return;
        }

        inProgress = false; // Flag so that siege instance can be started.
        ending = true;
        // With the new owner, if there is one: a siege that has been won does not go on after a restart.
        WorldPartition.writeBehind().join(AggregateIds.named(FortSiegeAggregate.TYPE, fort.getResidenceId()));
        removeFlags(); // Removes all flags. Note: Remove flag before teleporting players.
        unSpawnFlags();

        SiegeSides.ended(fort.getResidenceId());
        tellMembers();

        final int ownerId = fort.getOwnerClan() != null ? fort.getOwnerClan().getId() : -1;
        fort.getZone().banishForeigners(ownerId);
        WorldPartition.loop().schedule(this::finish, 3000, TimeUnit.MILLISECONDS);
    }

    private void finish() {
        ending = false;
        fort.getZone().setActive(false);
        fort.getZone().updateZoneStatusForCharactersInside();
        fort.getZone().setSiegeInstance(null);

        // One move: a date without the end of the old registrations would begin their siege again.
        WorldPartition.writeBehind().move(() -> {
            clearSiegeClan();
            setSiegeDateTime(true);
            WorldPartition.writeBehind().join(fort.getPersistentId());
        });
        removeCommanders(); // Remove commander from this fort.
        fort.spawnNpcCommanders(); // Spawn NPC commanders
        getSiegeGuardManager().unspawnSiegeGuard(); // Remove all spawned siege guard from this fort.
        fort.resetDoors(); // Respawn door to fort
        WorldPartition.loop()
                .schedule(
                        new ScheduleSuspiciousMerchantSpawn(),
                        FortSiegeManager.getInstance().getSuspiciousMerchantRespawnDelay() * 60 * 1000,
                        TimeUnit.MILLISECONDS); // Prepare 3hr task for suspicious merchant respawn.
        if (siegeEnd != null) {
            siegeEnd.cancel(true);
            siegeEnd = null;
        }

        if (siegeRestore != null) {
            siegeRestore.cancel(true);
            siegeRestore = null;
        }

        if ((fort.getOwnerClan() != null) && (fort.getFlagPole().getMeshIndex() == 0)) {
            fort.setVisibleFlag(true);
        }

        log.info("Siege of {} fort finished.", fort.getName());

        // Notify to scripts.
        if (EventDispatcher.getInstance().hasListener(EventType.ON_FORT_SIEGE_FINISH, getFort())) {
            EventDispatcher.getInstance().notifyEventAsync(new OnFortSiegeFinish(this), getFort());
        }
    }

    /**
     * When siege starts
     */
    @Override
    public void startSiege() {
        WorldPartition.assertOwner();
        if (inProgress || ending) {
            return;
        }

        if (siegeStartTask != null) // used admin command "admin_startfortsiege"
        {
            siegeStartTask.cancel(true);
            fort.despawnSuspiciousMerchant();
        }

        siegeStartTask = null;
        final InterruptedFortSiege interrupted = FortSiegeManager.getInstance().getInterrupted(fort.getResidenceId());
        if (attackers.isEmpty()) {
            if (interrupted != null) {
                endMissed();
            }
            return;
        }

        inProgress = true; // Flag so that same siege instance cannot be started again.
        beginning = true;
        beganAt = interrupted == null
                ? Instant.ofEpochMilli(ClockBridge.wallMillis())
                : interrupted.course().beganAt();
        calledAt = ClockBridge.gameMillis();
        sentAway = 0;
        loadSiegeClan();
        SiegeSides.begun(fort.getResidenceId(), this);
        tellMembers();
        teleportPlayer(FortTeleportWhoType.Attacker, TeleportWhereType.TOWN); // Teleport to the closest town.
        MassWork.run(Kind.CROWD, () -> beginWithoutEnemies(Siege.MOST_ROUNDS));
    }

    /** As at a castle: who walks in while the others are sent away goes too. */
    private void beginWithoutEnemies(int rounds) {
        final int sent = rounds == 0 ? 0 : teleportPlayer(FortTeleportWhoType.Attacker, TeleportWhereType.TOWN);
        sentAway += sent;
        if (sent > 0) {
            MassWork.run(Kind.CROWD, () -> beginWithoutEnemies(rounds - 1));
        } else {
            begin();
        }
    }

    private static Instant endOf(Instant begin) {
        return begin.plus(Duration.ofMinutes(FortSiegeManager.getInstance().getSiegeLength()));
    }

    /** What the server went down in goes on until its usual end; when that has passed meanwhile, it ends now. */
    private void takeUp(InterruptedFortSiege interrupted) {
        loadSiegeClan();
        final Instant began = interrupted.course().beganAt();
        final boolean goesOn = endOf(began).toEpochMilli() > ClockBridge.wallMillis();
        log.info(
                "Siege of {} fort: began at {} before the restart, {}.",
                fort.getName(),
                began,
                goesOn ? "goes on" : "is over by now");
        siegeStartTask = WorldPartition.loop()
                .schedule(goesOn ? this::startSiege : this::endMissed, 1000, TimeUnit.MILLISECONDS);
    }

    private void endMissed() {
        siegeStartTask = null;
        final int fortId = fort.getResidenceId();
        FortSiegeManager.getInstance().takeUpInterrupted(fortId);
        final List<Integer> clans = new ArrayList<>(attackers.keySet());
        final Clan owner = fort.getOwnerClan();
        final List<ViewEvent> messages = new ArrayList<>();
        messages.add(MessageShown.builder(MessageKey.THE_FORTRESS_BATTLE_OF_S1_HAS_FINISHED)
                .residence(fortId)
                .build());
        if (owner != null) {
            clans.add(owner.getId());
            messages.add(MessageShown.builder(MessageKey.S1_IS_VICTORIOUS_IN_THE_FORTRESS_BATTLE_OF_S2)
                    .text(owner.getName())
                    .residence(fortId)
                    .build());
        }
        inProgress = true;
        endSiege();
        DomainEvents.publish(
                SiegeNews.builder().clanIds(clans).messages(messages).build());
    }

    /** The gates that had fallen fall again, the headquarters stand; the commanders and what was only damaged are whole. */
    private void restoreInterrupted() {
        final int fortId = fort.getResidenceId();
        final InterruptedFortSiege interrupted = FortSiegeManager.getInstance().getInterrupted(fortId);
        if (interrupted == null) {
            return;
        }
        FortSiegeManager.getInstance().takeUpInterrupted(fortId);
        final Set<Integer> fallen =
                interrupted.ruins().stream().map(ruin -> ruin.id().doorId()).collect(Collectors.toSet());
        fort.getDoors().stream().filter(door -> fallen.contains(door.getId())).forEach(Door::destroy);
        for (FortSiegeHeadquarters headquarters : interrupted.headquarters()) {
            final FortSiegeHeadquarters.Key at = headquarters.id();
            final int clanId = IdManager.getInstance().handleOf(at.clanId());
            if (attackers.containsKey(clanId)) {
                SiegeFlag.stand(
                        this,
                        ClanTable.getInstance().getClan(clanId),
                        new Location(at.x(), at.y(), at.z(), headquarters.heading()),
                        headquarters.advanced());
            }
        }
    }

    /** Empty while none is under way. */
    public Optional<FortSiegeCourse> courseRow() {
        WorldPartition.assertOwner();
        return inProgress
                ? Optional.of(FortSiegeCourse.builder()
                        .fortId(fort.getResidenceId())
                        .beganAt(beganAt)
                        .build())
                : Optional.empty();
    }

    public List<FortSiegeRuin> ruinRows() {
        WorldPartition.assertOwner();
        return inProgress
                ? fort.getDoors().stream()
                        .filter(Door::isDead)
                        .map(door -> FortSiegeRuin.builder()
                                .id(new FortSiegeRuin.Key(fort.getResidenceId(), door.getId()))
                                .build())
                        .toList()
                : List.of();
    }

    public List<FortSiegeHeadquarters> headquartersRows() {
        WorldPartition.assertOwner();
        if (!inProgress) {
            return List.of();
        }
        final List<FortSiegeHeadquarters> rows = new ArrayList<>();
        for (SiegeClan attacker : attackers.values()) {
            ClanTable.getInstance()
                    .findPersistentId(attacker.getClanId())
                    .ifPresent(clanId -> attacker.getFlag().stream()
                            .filter(SiegeFlag.class::isInstance)
                            .map(SiegeFlag.class::cast)
                            .filter(flag -> !flag.isDead())
                            .map(flag -> FortSiegeHeadquarters.builder()
                                    .id(new FortSiegeHeadquarters.Key(
                                            fort.getResidenceId(), clanId, flag.getX(), flag.getY(), flag.getZ()))
                                    .heading(flag.getHeading())
                                    .advanced(flag.isAdvanced())
                                    .build())
                            .forEach(rows::add));
        }
        return rows;
    }

    private void begin() {
        beginning = false;
        fort.despawnNpcCommanders(); // Despawn NPC commanders
        spawnCommanders(); // Spawn commanders
        fort.resetDoors(); // Spawn door
        spawnSiegeGuard(); // Spawn siege guard
        restoreInterrupted();
        fort.setVisibleFlag(false);
        fort.getZone().setSiegeInstance(this);
        fort.getZone().setActive(true);
        fort.getZone().updateZoneStatusForCharactersInside();

        // Schedule a task to prepare auto siege end.
        siegeEnd = WorldPartition.loop()
                .schedule(
                        new ScheduleEndSiegeTask(),
                        Math.max(0, endOf(beganAt).toEpochMilli() - ClockBridge.wallMillis()),
                        TimeUnit.MILLISECONDS); // Prepare auto end task.

        final MessageShownBuilder sm = MessageShown.builder(MessageKey.THE_FORTRESS_BATTLE_S1_HAS_BEGUN);
        sm.residence(fort.getResidenceId());
        announceToPlayer(sm.build());
        clearSiegeDate();

        log.info(
                "Siege of {} fort opened {} ms after its call, once {} players were sent out.",
                fort.getName(),
                ClockBridge.gameMillis() - calledAt,
                sentAway);
        if (stopped) {
            stopped = false;
            endSiege();
        }
    }

    /**
     * Announce to player.
     * @param sm the system message to send to player
     */
    public void announceToPlayer(MessageShown sm) {
        WorldPartition.assertOwner();
        // Announce messages only for participants.
        Clan clan;
        try (ScratchBuffers.Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(attackers.values())) {
            for (SiegeClan siegeclan : registered) {
                clan = ClanTable.getInstance().getClan(siegeclan.getClanId());
                clan.broadcastToOnlineMembers(sm);
            }
        }

        if (fort.getOwnerClan() == null) {
            return;
        }

        clan = ClanTable.getInstance().getClan(getFort().getOwnerClan().getId());
        clan.broadcastToOnlineMembers(sm);
    }

    private void tellMembers() {
        final List<Player> members = new ArrayList<>();
        for (int clanId : attackers.keySet()) {
            members.addAll(ClanTable.getInstance().getClan(clanId).getOnlineMembers(0));
        }
        if (fort.getOwnerClan() != null) {
            members.addAll(fort.getOwnerClan().getOnlineMembers(0));
        }
        SiegeSides.tell(members);
    }

    /**
     * @param object
     * @return true if object is inside the zone
     */
    public boolean checkIfInZone(WorldObject object) {
        WorldPartition.assertOwner();
        return checkIfInZone(object.getX(), object.getY(), object.getZ());
    }

    /**
     * @param x
     * @param y
     * @param z
     * @return true if object is inside the zone
     */
    public boolean checkIfInZone(int x, int y, int z) {
        WorldPartition.assertOwner();
        return inProgress && fort.checkIfInZone(x, y, z); // Fort zone during siege
    }

    /**
     * @param clan The Clan of the player
     * @return true if clan is attacker
     */
    @Override
    public boolean checkIsAttacker(Clan clan) {
        WorldPartition.assertOwner();
        return getAttackerClan(clan) != null;
    }

    /**
     * @param clan The Clan of the player
     * @return true if clan is defender
     */
    @Override
    public boolean checkIsDefender(Clan clan) {
        WorldPartition.assertOwner();
        return (clan != null) && (fort.getOwnerClan() == clan);
    }

    /** Clear all registered siege clans of the fort */
    public void clearSiegeClan() {
        WorldPartition.assertOwner();
        FortSiegeManager.getInstance().deleteSiegeClans(fort.getResidenceId());
        attackers.clear();
        if (fort.getOwnerClan() != null) {
            withdrawElsewhere(fort.getOwnerClan().getId());
        }

        // if siege is in progress, end siege
        if (inProgress) {
            endSiege();
        }

        callOff();
    }

    /** The merchant, gone ten minutes before the siege, takes registrations again. */
    private void callOff() {
        if (siegeStartTask != null) {
            siegeStartTask.cancel(true);
            siegeStartTask = null;
            fort.spawnSuspiciousMerchant();
        }
    }

    /** The owner of a fort attacks no other one, unless that siege is on. */
    private static void withdrawElsewhere(int ownerId) {
        for (FortSiege other : FortSiegeManager.getInstance().getSieges()) {
            if (!other.inProgress && (other.getAttackerClan(ownerId) != null)) {
                other.removeSiegeClan(ownerId);
            }
        }
    }

    private void clearSiegeDate() {
        fort.setSiegeDate(0);
    }

    /**
     * @return list of Player registered as attacker in the zone.
     */
    @Override
    public List<Player> getAttackersInZone() {
        WorldPartition.assertOwner();
        final List<Player> players = new ArrayList<>();
        for (SiegeClan siegeclan : attackers.values()) {
            for (Player player :
                    ClanTable.getInstance().getClan(siegeclan.getClanId()).getOnlineMembers(0)) {
                if (fort.getZone().isCharacterInZone(player)) {
                    players.add(player);
                }
            }
        }

        return players;
    }

    /**
     * @return list of Player in the zone.
     */
    public List<Player> getPlayersInZone() {
        WorldPartition.assertOwner();
        return fort.getZone().getPlayersInside();
    }

    /**
     * @return list of Player owning the fort in the zone.
     */
    public List<Player> getOwnersInZone() {
        WorldPartition.assertOwner();
        final List<Player> players = new ArrayList<>();
        if (fort.getOwnerClan() != null) {
            final Clan clan =
                    ClanTable.getInstance().getClan(getFort().getOwnerClan().getId());
            if (clan != fort.getOwnerClan()) {
                return null;
            }

            for (Player player : clan.getOnlineMembers(0)) {
                if (fort.getZone().isCharacterInZone(player)) {
                    players.add(player);
                }
            }
        }

        return players;
    }

    /**
     * TODO: To DP AI<br>
     * Commander was killed
     * @param instance
     */
    public void killedCommander(FortCommander instance) {
        WorldPartition.assertOwner();
        if (this.commanders.isEmpty() || (fort == null)) {
            return;
        }

        final Spawn spawn = instance.getSpawn();
        if (spawn != null) {
            final List<FortSpawnHolder> commanders = FortSiegeManager.getInstance()
                    .getCommanderSpawnList(getFort().getResidenceId());
            for (FortSpawnHolder spawn2 : commanders) {
                if (spawn2.getId() == spawn.getId()) {
                    NpcStringId npcString = null;
                    switch (spawn2.getMessageId()) {
                        case 1: {
                            npcString =
                                    NpcStringId
                                            .YOU_MAY_HAVE_BROKEN_OUR_ARROWS_BUT_YOU_WILL_NEVER_BREAK_OUR_WILL_ARCHERS_RETREAT;
                            break;
                        }
                        case 2: {
                            npcString = NpcStringId.AIIEEEE_COMMAND_CENTER_THIS_IS_GUARD_UNIT_WE_NEED_BACKUP_RIGHT_AWAY;
                            break;
                        }
                        case 3: {
                            npcString =
                                    NpcStringId
                                            .AT_LAST_THE_MAGIC_FIELD_THAT_PROTECTS_THE_FORTRESS_HAS_WEAKENED_VOLUNTEERS_STAND_BACK;
                            break;
                        }
                        case 4: {
                            npcString = NpcStringId
                                    .I_FEEL_SO_MUCH_GRIEF_THAT_I_CAN_T_EVEN_TAKE_CARE_OF_MYSELF_THERE_ISN_T_ANY_REASON_FOR_ME_TO_STAY_HERE_ANY_LONGER;
                            break;
                        }
                    }

                    if (npcString != null) {
                        instance.say(ChatType.NPC_SHOUT, npcString);
                    }
                }
            }

            this.commanders.remove(spawn);
            if (this.commanders.isEmpty()) {
                // spawn fort flags
                spawnFlag(fort.getResidenceId());

                // cancel door/commanders respawn
                if (siegeRestore != null) {
                    siegeRestore.cancel(true);
                }

                // open doors in main building
                for (Door door : fort.getDoors()) {
                    if (door.isShowHp()) {
                        continue;
                    }

                    // TODO this also opens control room door at big fort
                    Doors.open(door);
                }

                fort.getSiege().announceToPlayer(MessageShown.of(MessageKey.ALL_BARRACKS_ARE_OCCUPIED));
            } else {
                fort.getSiege().announceToPlayer(MessageShown.of(MessageKey.THE_BARRACKS_HAVE_BEEN_SEIZED));
                if (siegeRestore == null) {
                    siegeRestore = WorldPartition.loop()
                            .schedule(
                                    new ScheduleSiegeRestore(),
                                    FortSiegeManager.getInstance().getCountDownLength() * 60 * 1000,
                                    TimeUnit.MILLISECONDS);
                }
            }
        } else {
            log.warn(
                    "FortSiege.killedCommander(): killed commander, but commander not registered for fortress. NpcId:"
                            + " {} FortId: {}",
                    instance.getId(),
                    fort.getResidenceId());
        }
    }

    /**
     * Remove the flag that was killed
     * @param flag
     */
    public void killedFlag(Npc flag) {
        WorldPartition.assertOwner();
        if (flag == null) {
            return;
        }

        try (ScratchBuffers.Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(attackers.values())) {
            for (SiegeClan clan : registered) {
                if (clan.removeFlag(flag)) {
                    return;
                }
            }
        }
    }

    /**
     * Register clan as attacker.
     * @param player The Player of the player trying to register.
     * @param checkConditions True if should be checked conditions, false otherwise
     * @return Number that defines what happened.<br>
     *         0 - Player don't have clan.<br>
     *         1 - Player don't have enough adena to register.<br>
     *         2 - Is not right time to register Fortress now.<br>
     *         3 - Players clan is already registered to siege, or the registration failed.<br>
     *         4 - Players clan is successfully registered to siege.
     */
    public int addAttacker(Player player, boolean checkConditions) {
        WorldPartition.assertOwner();
        final Clan clan = player.getClan();
        if (clan == null) {
            return 0; // Player does not have clan.
        }

        if (checkConditions) {
            if (attackers.isEmpty() && (player.getInventory().getAdena() < REGISTRATION_FEE)) {
                return 1; // Player does not havee enough adena to register.
            } else if ((ClockBridge.wallMillis()
                            < TerritoryWarManager.getInstance().getTWStartTimeInMillis())
                    && TerritoryWarManager.getInstance().isRegistrationOver()) {
                return 2; // Is not right time to register Fortress now.
            }

            if ((ClockBridge.wallMillis() > TerritoryWarManager.getInstance().getTWStartTimeInMillis())
                    && TerritoryWarManager.getInstance().isTWChannelOpen()) {
                return 2; // Is not right time to register Fortress now.
            }

            for (Fort fort : FortManager.getInstance().getForts()) {
                if (fort.getSiege().getAttackerClan(player.getClanId()) != null) {
                    return 3; // Players clan is already registred to siege.
                }

                if ((fort.getOwnerClan() == clan)
                        && (fort.getSiege().isInProgress() || (fort.getSiege().siegeStartTask != null))) {
                    return 3; // Players clan is already registred to siege.
                }
            }
        }

        return WorldPartition.writeBehind().move(() -> payAndRegister(player, clan, checkConditions));
    }

    private int payAndRegister(Player player, Clan clan, boolean checkConditions) {
        // The first attacker pays before registering, so a fee that cannot be taken registers nothing.
        final boolean paid = checkConditions && attackers.isEmpty();
        if (paid && !Items.charge(ItemProcessType.FEE, player, Inventory.ADENA_ID, REGISTRATION_FEE, null)) {
            return 1;
        }

        saveSiegeClan(clan);
        if (getAttackerClan(clan.getId()) == null) {
            if (paid) {
                Items.grant(ItemProcessType.REFUND, player, Inventory.ADENA_ID, REGISTRATION_FEE, null);
            }

            return 3;
        }

        if (attackers.size() == 1) {
            startAutoTask(true);
            // Without the date a restart drops the registration.
            WorldPartition.writeBehind().join(fort.getPersistentId());
        }

        return 4; // Players clan is successfully registered to siege.
    }

    /**
     * Remove clan from siege
     * @param clan The clan being removed
     */
    public void removeAttacker(Clan clan) {
        WorldPartition.assertOwner();
        if ((clan == null)
                || (clan.getFortId() == getFort().getResidenceId())
                || !FortSiegeManager.getInstance()
                        .checkIsRegistered(clan, getFort().getResidenceId())) {
            return;
        }

        removeSiegeClan(clan.getId());
    }

    /**
     * This function does not do any checks and should not be called from bypass !
     * @param clanId
     */
    private void removeSiegeClan(int clanId) {
        FortSiegeManager.getInstance().deleteSiegeClan(fort.getResidenceId(), clanId);
        dropUnregisteredClans();
        if (attackers.isEmpty()) {
            if (inProgress) {
                endSiege();
            } else {
                clearSiegeDate();
            }

            callOff();
        }
    }

    /**
     * Start the auto tasks
     */
    public void checkAutoTask() {
        WorldPartition.assertOwner();
        if (siegeStartTask != null) {
            return;
        }

        final InterruptedFortSiege interrupted = FortSiegeManager.getInstance().getInterrupted(fort.getResidenceId());
        if (interrupted != null) {
            takeUp(interrupted);
            return;
        }

        loadSiegeClan();
        final long now = ClockBridge.wallMillis();
        long date = fort.getSiegeDate().getTimeInMillis();
        if (date == 0) {
            // The siege has ended: its clans are not saved together with every step of its end.
            FortSiegeManager.getInstance().deleteSiegeClans(fort.getResidenceId());
            attackers.clear();
        } else if ((date < now) && !attackers.isEmpty()) {
            // The server was down at the hour of the siege: the clans that have paid get a new one.
            date = nextHour(now);
            fort.setSiegeDate(date);
        }

        final long delay = date - now;
        if (attackers.isEmpty()) {
            if (delay < 0) {
                clearSiegeDate();
            }
            // no attackers - waiting for suspicious merchant spawn
            WorldPartition.loop()
                    .schedule(new ScheduleSuspiciousMerchantSpawn(), Math.max(delay, 0), TimeUnit.MILLISECONDS);
            return;
        }

        if (delay > MERCHANT_LEAVES_BEFORE_MS) {
            WorldPartition.loop().execute(new ScheduleSuspiciousMerchantSpawn());
        }
        resumeCountdown(delay);
        log.info("Siege of {} fort: {}", fort.getName(), fort.getSiegeDate().getTime());
    }

    /** An hour from now, or the end of the territory war the siege would run into: both use the zone of the fort. */
    private static long nextHour(long now) {
        final long begin = now + (COUNTDOWN[0] * 1_000L);
        final long end = begin + (FortSiegeManager.getInstance().getSiegeLength() * 60_000L);
        final TerritoryWarManager war = TerritoryWarManager.getInstance();
        final long warBegin = war.getTWStartTimeInMillis();
        final long warEnd = warBegin + war.getWarLength();
        return (begin < warEnd) && (warBegin < end) ? warEnd : begin;
    }

    /**
     * Start the auto task
     * @param setTime
     */
    public void startAutoTask(boolean setTime) {
        WorldPartition.assertOwner();
        if (inProgress || (siegeStartTask != null)) {
            return;
        }

        if (setTime) {
            setSiegeDateTime(false);
        }

        if (fort.getOwnerClan() != null) {
            fort.getOwnerClan().broadcastToOnlineMembers(MessageShown.of(MessageKey.A_FORTRESS_IS_UNDER_ATTACK));
        }

        schedule(COUNTDOWN[0], 0);
    }

    /** From the first step that is still ahead; the last minute is always counted in full. */
    private void resumeCountdown(long untilTheSiege) {
        for (int step : COUNTDOWN) {
            if ((step >= 60) && (untilTheSiege > (step * 1_000L))) {
                schedule(step, untilTheSiege - (step * 1_000L));
                return;
            }
        }
        schedule(60, 0);
    }

    /** The only step that is ahead: whoever ends the countdown cancels it. */
    private void schedule(int step, long delay) {
        siegeStartTask = WorldPartition.loop().schedule(() -> countDown(step), delay, TimeUnit.MILLISECONDS);
    }

    private void countDown(int secondsLeft) {
        if (secondsLeft == 0) {
            startSiege();
            return;
        }
        if (secondsLeft == (MERCHANT_LEAVES_BEFORE_MS / 1_000)) {
            fort.despawnSuspiciousMerchant();
        }
        if (secondsLeft < COUNTDOWN[0]) {
            announceToPlayer(
                    secondsLeft >= 60
                            ? MessageShown.builder(MessageKey.S1_MINUTE_S_UNTIL_THE_FORTRESS_BATTLE_STARTS)
                                    .number(secondsLeft / 60)
                                    .build()
                            : MessageShown.builder(MessageKey.S1_SECOND_S_UNTIL_THE_FORTRESS_BATTLE_STARTS)
                                    .number(secondsLeft)
                                    .build());
        }
        for (int next : COUNTDOWN) {
            if (next < secondsLeft) {
                schedule(next, (secondsLeft - next) * 1_000L);
                return;
            }
        }
    }

    /**
     * Teleport players
     * @param teleportWho
     * @param teleportWhere
     */
    /** @return how many are sent away */
    public int teleportPlayer(FortTeleportWhoType teleportWho, TeleportWhereType teleportWhere) {
        WorldPartition.assertOwner();
        List<Player> players;
        switch (teleportWho) {
            case Owner: {
                players = getOwnersInZone();
                break;
            }
            case Attacker: {
                players = getAttackersInZone();
                break;
            }
            default: {
                players = fort.getZone().getPlayersInside();
            }
        }

        final SiegeZone zone = fort.getZone();
        final Predicate<Player> isSentAway = player ->
                zone.isCharacterInZone(player) && !player.isTeleporting() && !player.isGM() && !player.isJailed();
        // Before they go: without a crowd they are out when this returns.
        final int sent = (int) players.stream().filter(isSentAway).count();
        Parting.sendAway(players, isSentAway, player -> player.teleToLocation(teleportWhere));
        return sent;
    }

    /**
     * Add clan as attacker<
     * @param clanId
     */
    private void addAttacker(int clanId) {
        attackers.put(
                clanId, new SiegeClan(clanId, SiegeClanType.ATTACKER)); // Add registered attacker to attacker list.
    }

    /**
     * @param clan
     * @return {@code true} if the clan has already registered to a siege for the same day, {@code false} otherwise.
     */
    public boolean checkIfAlreadyRegisteredForSameDay(Clan clan) {
        WorldPartition.assertOwner();
        for (FortSiege siege : FortSiegeManager.getInstance().getSieges()) {
            if (siege == this) {
                continue;
            }

            if (siege.getSiegeDate().get(Calendar.DAY_OF_WEEK) == getSiegeDate().get(Calendar.DAY_OF_WEEK)) {
                if (siege.checkIsAttacker(clan)) {
                    return true;
                }

                if (siege.checkIsDefender(clan)) {
                    return true;
                }
            }
        }

        return false;
    }

    private void setSiegeDateTime(boolean merchant) {
        final Calendar newDate = ClockBridge.calendar();
        if (merchant) {
            newDate.add(Calendar.MINUTE, FortSiegeManager.getInstance().getSuspiciousMerchantRespawnDelay());
        } else {
            newDate.add(Calendar.MINUTE, 60);
        }

        fort.setSiegeDate(newDate.getTimeInMillis());
    }

    /** Load siege clans. */
    private void loadSiegeClan() {
        attackers.clear();
        for (int clanId : FortSiegeManager.getInstance().findSiegeClanIds(fort.getResidenceId())) {
            addAttacker(clanId);
        }
    }

    /** Those who stay registered keep their flags. */
    private void dropUnregisteredClans() {
        final List<Integer> registered = FortSiegeManager.getInstance().findSiegeClanIds(fort.getResidenceId());
        try (ScratchBuffers.Snapshot<SiegeClan> clans = ScratchBuffers.snapshot(attackers.values())) {
            for (SiegeClan clan : clans) {
                if (!registered.contains(clan.getClanId())) {
                    clan.removeFlags();
                    attackers.remove(clan.getClanId());
                }
            }
        }
    }

    /** Remove commanders. */
    private void removeCommanders() {
        try (ScratchBuffers.Snapshot<Spawn> spawned = ScratchBuffers.snapshot(commanders)) {
            commanders.clear();
            for (Spawn spawn : spawned) {
                spawn.stopRespawn();
                if (spawn.getLastSpawn() != null) {
                    spawn.getLastSpawn().deleteMe();
                }
            }
        }
    }

    /** Remove all flags. */
    private void removeFlags() {
        try (ScratchBuffers.Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(attackers.values())) {
            for (SiegeClan sc : registered) {
                sc.removeFlags();
            }
        }
    }

    /**
     * Registers the clan.
     * @param clan
     */
    private void saveSiegeClan(Clan clan) {
        if (attackers.size() >= FortSiegeManager.getInstance().getAttackerMaxClans()) {
            return;
        }

        if (FortSiegeManager.getInstance().saveSiegeClan(fort.getResidenceId(), clan.getId())) {
            addAttacker(clan.getId());
        }
    }

    /** Spawn commanders. */
    private void spawnCommanders() {
        // Set commanders array size if one does not exist.
        try {
            commanders.clear();
            for (FortSpawnHolder sp : FortSiegeManager.getInstance()
                    .getCommanderSpawnList(getFort().getResidenceId())) {
                final Spawn spawnDat = new Spawn(sp.getId());
                spawnDat.setAmount(1);
                spawnDat.setXYZ(sp.getLocation());
                spawnDat.setHeading(sp.getLocation().getHeading());
                spawnDat.setRespawnDelay(60);
                spawnDat.doSpawn(false);
                spawnDat.stopRespawn();
                commanders.add(spawnDat);
            }
        } catch (Exception e) {
            // Problem with initializing spawn, go to next one.
            log.warn("FortSiege.spawnCommander: Spawn could not be initialized: {}", e.getMessage(), e);
        }
    }

    private void spawnFlag(int id) {
        for (CombatFlag cf : FortSiegeManager.getInstance().getFlagList(id)) {
            cf.spawnMe();
        }
    }

    private void unSpawnFlags() {
        if (FortSiegeManager.getInstance().getFlagList(getFort().getResidenceId()) == null) {
            return;
        }

        for (CombatFlag cf :
                FortSiegeManager.getInstance().getFlagList(getFort().getResidenceId())) {
            cf.unSpawnMe();
        }
    }

    /**
     * Spawn siege guard.
     */
    private void spawnSiegeGuard() {
        getSiegeGuardManager().spawnSiegeGuard();
    }

    @Override
    public SiegeClan getAttackerClan(Clan clan) {
        WorldPartition.assertOwner();
        return clan == null ? null : getAttackerClan(clan.getId());
    }

    @Override
    public Collection<SiegeClan> getAttackerClans() {
        WorldPartition.assertOwner();
        return List.copyOf(attackers.values());
    }

    public Collection<Spawn> getCommanders() {
        WorldPartition.assertOwner();
        return List.copyOf(commanders);
    }

    public int getCommanderCount() {
        WorldPartition.assertOwner();
        return commanders.size();
    }

    public Fort getFort() {
        WorldPartition.assertOwner();
        return fort;
    }

    public boolean isInProgress() {
        WorldPartition.assertOwner();
        return inProgress;
    }

    @Override
    public SiegeClan getAttackerClan(int clanId) {
        WorldPartition.assertOwner();
        return attackers.get(clanId);
    }

    @Override
    public Calendar getSiegeDate() {
        WorldPartition.assertOwner();
        return fort.getSiegeDate();
    }

    @Override
    public Set<Npc> getFlag(Clan clan) {
        WorldPartition.assertOwner();
        if (clan != null) {
            final SiegeClan sc = getAttackerClan(clan);
            if (sc != null) {
                return sc.getFlag();
            }
        }

        return null;
    }

    public FortSiegeGuardManager getSiegeGuardManager() {
        WorldPartition.assertOwner();
        if (siegeGuardManager == null) {
            siegeGuardManager = new FortSiegeGuardManager(fort);
        }

        return siegeGuardManager;
    }

    public void resetSiege() {
        WorldPartition.assertOwner();
        // Reload commanders and repair doors.
        removeCommanders();
        spawnCommanders();
        fort.resetDoors();
    }

    @Override
    public SiegeClan getDefenderClan(int clanId) {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public SiegeClan getDefenderClan(Clan clan) {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public List<SiegeClan> getDefenderClans() {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public boolean giveFame() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public int getFameFrequency() {
        WorldPartition.assertOwner();
        return PlayerConfig.FORTRESS_ZONE_FAME_TASK_FREQUENCY;
    }

    @Override
    public int getFameAmount() {
        WorldPartition.assertOwner();
        return PlayerConfig.FORTRESS_ZONE_FAME_AQUIRE_POINTS;
    }

    @Override
    public void updateSiege() {
        WorldPartition.assertOwner();
    }
}

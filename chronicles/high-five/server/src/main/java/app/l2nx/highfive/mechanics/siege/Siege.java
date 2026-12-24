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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SiegeScheduleData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Tower;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.ControlTower;
import app.l2nx.highfive.entity.actor.instance.FlameTower;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleSiegeAggregate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.MercTicketManager;
import app.l2nx.highfive.managers.SiegeGuardManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.sieges.castle.OnCastleSiegeFinish;
import app.l2nx.highfive.mechanics.events.holders.sieges.castle.OnCastleSiegeOwnerChange;
import app.l2nx.highfive.mechanics.events.holders.sieges.castle.OnCastleSiegeStart;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.CastleSiege;
import app.l2nx.highfive.repository.siege.model.CastleSiegeHeadquarters;
import app.l2nx.highfive.repository.siege.model.CastleSiegeRuin;
import app.l2nx.highfive.repository.siege.model.CastleSiegeRuin.Structure;
import app.l2nx.highfive.siege.SiegeNews;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.siege.SiegeWindows;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class Siege implements Siegable {
    /** Of sending enemies away before it begins: somebody may stand at the border and walk in again and again. */
    static final int MOST_ROUNDS = 3;

    // typeId's
    public static final byte OWNER = -1;
    public static final byte DEFENDER = 0;
    public static final byte ATTACKER = 1;
    public static final byte DEFENDER_NOT_APPROVED = 2;

    private int controlTowerCount;

    // By clan id.
    private final Int2ObjectMap<SiegeClan> attackers = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<SiegeClan> defenders = new Int2ObjectLinkedOpenHashMap<>();
    private final Set<SiegeClan> defenderWaitingClans = new LinkedHashSet<>();

    // Castle setting
    private final List<ControlTower> controlTowers = new ArrayList<>();
    private final List<FlameTower> flameTowers = new ArrayList<>();
    private final Castle castle;

    boolean inProgress = false;
    // Those inside are on their way out.
    private boolean beginning;
    private long calledAt;
    private int sentAway;
    // By a game master, before it has begun: it ends as soon as it has.
    private boolean stopped;
    private boolean ending;
    // A new owner has the gates and towers whole, though they stand again only when the attackers are out.
    private boolean rebuilding;

    protected boolean registrationOver = false;

    // The end is counted from it, null while no siege is under way.
    private Instant beganAt;
    private SiegeGuardManager siegeGuardManager;
    protected ScheduledFuture<?> scheduledStartSiegeTask = null;
    protected int firstOwnerClanId = -1;

    public Siege(Castle castle) {
        this.castle = castle;
        siegeGuardManager = new SiegeGuardManager(getCastle());
        final SiegeScheduleDate schedule =
                SiegeScheduleData.getInstance().getScheduleDateForCastleId(this.castle.getResidenceId());
        final InterruptedSiege interrupted = SiegeManager.getInstance().getInterrupted(castle.getResidenceId());
        if (interrupted != null) {
            takeUp(interrupted);
        } else if ((schedule != null) && schedule.siegeEnabled()) {
            if (isUnderWay(castle.getSiegeDate().toInstant())) {
                // The server was down at the hour of the siege: it begins late and ends at its time.
                loadSiegeClan();
                scheduledStartSiegeTask =
                        WorldPartition.loop().schedule(new ScheduleStartSiegeTask(castle), 1000, TimeUnit.MILLISECONDS);
            } else {
                startAutoTask();
            }
        }
    }

    /** What the server went down in goes on until its usual end; when that has passed meanwhile, it ends now. */
    private void takeUp(InterruptedSiege interrupted) {
        registrationOver = true;
        loadSiegeClan();
        final boolean goesOn = isUnderWay(interrupted.course().beganAt());
        log.info(
                "Siege of {}: began at {} before the restart, {}.",
                castle.getName(),
                interrupted.course().beganAt(),
                goesOn ? "goes on" : "is over by now");
        scheduledStartSiegeTask = WorldPartition.loop()
                .schedule(goesOn ? this::startSiege : this::endMissed, 1000, TimeUnit.MILLISECONDS);
    }

    private static Instant endOf(Instant begin) {
        return begin.plus(Duration.ofMinutes(SiegeManager.getInstance().getSiegeLength()));
    }

    private static boolean isUnderWay(Instant begin) {
        final Instant now = Instant.ofEpochMilli(ClockBridge.wallMillis());
        return !begin.isAfter(now) && endOf(begin).isAfter(now);
    }

    /** Its hour, also for one that begins late; a siege a game master calls begins now. */
    private Instant beginOfToday() {
        final Instant planned = castle.getSiegeDate().toInstant();
        return isUnderWay(planned) ? planned : Instant.ofEpochMilli(ClockBridge.wallMillis());
    }

    private static int firstOwnerOf(InterruptedSiege interrupted) {
        final UUID owner = interrupted.course().firstOwnerClanId();
        return owner == null ? 0 : IdManager.getInstance().handleOf(owner);
    }

    private void endMissed() {
        final InterruptedSiege interrupted = SiegeManager.getInstance().getInterrupted(castle.getResidenceId());
        firstOwnerClanId = firstOwnerOf(interrupted);
        beganAt = interrupted.course().beganAt();
        final List<Integer> clans = new ArrayList<>(attackers.keySet());
        clans.addAll(defenders.keySet());
        SiegeManager.getInstance().takeUpInterrupted(castle.getResidenceId());
        inProgress = true;
        endSiege();
        final Clan winner = castle.getOwner();
        final MessageShown result = winner == null
                ? MessageShown.builder(MessageKey.THE_SIEGE_OF_S1_HAS_ENDED_IN_A_DRAW)
                        .residence(castle.getResidenceId())
                        .build()
                : MessageShown.builder(MessageKey.CLAN_S1_IS_VICTORIOUS_OVER_S2_S_CASTLE_SIEGE)
                        .text(winner.getName())
                        .residence(castle.getResidenceId())
                        .build();
        DomainEvents.publish(SiegeNews.builder()
                .clanIds(clans)
                .messages(List.of(
                        MessageShown.builder(MessageKey.THE_S1_SIEGE_HAS_FINISHED)
                                .residence(castle.getResidenceId())
                                .build(),
                        result))
                .build());
    }

    public class ScheduleEndSiegeTask implements Runnable {
        private final Castle castleInst;

        public ScheduleEndSiegeTask(Castle pCastle) {
            castleInst = pCastle;
        }

        @Override
        public void run() {
            if (!inProgress) {
                return;
            }

            try {
                final long timeRemaining = endOf(beganAt).toEpochMilli() - ClockBridge.wallMillis();
                if (timeRemaining > 3600000) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.S1_HOUR_S_UNTIL_CASTLE_SIEGE_CONCLUSION);
                    sm.number(2);
                    announceToPlayer(sm.build(), true);
                    WorldPartition.loop()
                            .schedule(
                                    new ScheduleEndSiegeTask(castleInst),
                                    timeRemaining - 3600000,
                                    TimeUnit.MILLISECONDS); // Prepare task for 1 hr left.
                } else if ((timeRemaining <= 3600000) && (timeRemaining > 600000)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION);
                    sm.number((int) timeRemaining / 60000);
                    announceToPlayer(sm.build(), true);
                    WorldPartition.loop()
                            .schedule(
                                    new ScheduleEndSiegeTask(castleInst),
                                    timeRemaining - 600000,
                                    TimeUnit.MILLISECONDS); // Prepare task for 10 minute left.
                } else if ((timeRemaining <= 600000) && (timeRemaining > 300000)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION);
                    sm.number((int) timeRemaining / 60000);
                    announceToPlayer(sm.build(), true);
                    WorldPartition.loop()
                            .schedule(
                                    new ScheduleEndSiegeTask(castleInst),
                                    timeRemaining - 300000,
                                    TimeUnit.MILLISECONDS); // Prepare task for 5 minute left.
                } else if ((timeRemaining <= 300000) && (timeRemaining > 10000)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION);
                    sm.number((int) timeRemaining / 60000);
                    announceToPlayer(sm.build(), true);
                    WorldPartition.loop()
                            .schedule(
                                    new ScheduleEndSiegeTask(castleInst),
                                    timeRemaining - 10000,
                                    TimeUnit.MILLISECONDS); // Prepare task for 10 seconds count down.
                } else if ((timeRemaining <= 10000) && (timeRemaining > 0)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THIS_CASTLE_SIEGE_WILL_END_IN_S1_SECOND_S);
                    sm.number((int) timeRemaining / 1000);
                    announceToPlayer(sm.build(), true);
                    WorldPartition.loop()
                            .schedule(
                                    new ScheduleEndSiegeTask(castleInst),
                                    timeRemaining,
                                    TimeUnit.MILLISECONDS); // Prepare task for second count down.
                } else {
                    castleInst.getSiege().endSiege();
                }
            } catch (Exception e) {
                log.error("", e);
            }
        }
    }

    public class ScheduleStartSiegeTask implements Runnable {
        private final Castle castleInst;

        public ScheduleStartSiegeTask(Castle pCastle) {
            castleInst = pCastle;
        }

        @Override
        public void run() {
            scheduledStartSiegeTask.cancel(false);
            if (inProgress) {
                return;
            }

            try {
                final long currentTime = ClockBridge.wallMillis();
                if (!isTimeRegistrationOver()) {
                    final long regTimeRemaining = getTimeRegistrationOverDate().getTimeInMillis() - currentTime;
                    if (regTimeRemaining > 0) {
                        scheduledStartSiegeTask = WorldPartition.loop()
                                .schedule(
                                        new ScheduleStartSiegeTask(castleInst),
                                        regTimeRemaining,
                                        TimeUnit.MILLISECONDS);
                        return;
                    }

                    endTimeRegistration(true);
                }

                final long timeRemaining = getSiegeDate().getTimeInMillis() - currentTime;
                // Also after a restart in the last hours before the siege.
                if ((timeRemaining <= 86400000) && !registrationOver) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_REGISTRATION_TERM_FOR_S1_HAS_ENDED);
                    sm.residence(getCastle().getResidenceId());
                    World.broadcastToAllOnlinePlayers(sm.build());
                    registrationOver = true;
                    clearSiegeWaitingClan();
                }

                if (timeRemaining > 86400000) {
                    scheduledStartSiegeTask = WorldPartition.loop()
                            .schedule(
                                    new ScheduleStartSiegeTask(castleInst),
                                    timeRemaining - 86400000,
                                    TimeUnit.MILLISECONDS); // Prepare task for 24 before siege start to end
                    // registration.
                } else if (timeRemaining > 13600000) {
                    scheduledStartSiegeTask = WorldPartition.loop()
                            .schedule(
                                    new ScheduleStartSiegeTask(castleInst),
                                    timeRemaining - 13600000,
                                    TimeUnit.MILLISECONDS); // Prepare task for 1 hr left before siege start.
                } else if ((timeRemaining <= 13600000) && (timeRemaining > 600000)) {
                    scheduledStartSiegeTask = WorldPartition.loop()
                            .schedule(
                                    new ScheduleStartSiegeTask(castleInst),
                                    timeRemaining - 600000,
                                    TimeUnit.MILLISECONDS); // Prepare task for 10 minute left.
                } else if ((timeRemaining <= 600000) && (timeRemaining > 300000)) {
                    scheduledStartSiegeTask = WorldPartition.loop()
                            .schedule(
                                    new ScheduleStartSiegeTask(castleInst),
                                    timeRemaining - 300000,
                                    TimeUnit.MILLISECONDS); // Prepare task for 5 minute left.
                } else if ((timeRemaining <= 300000) && (timeRemaining > 10000)) {
                    scheduledStartSiegeTask = WorldPartition.loop()
                            .schedule(
                                    new ScheduleStartSiegeTask(castleInst),
                                    timeRemaining - 10000,
                                    TimeUnit.MILLISECONDS); // Prepare task for 10 seconds count down.
                } else if ((timeRemaining <= 10000) && (timeRemaining > 0)) {
                    scheduledStartSiegeTask = WorldPartition.loop()
                            .schedule(
                                    new ScheduleStartSiegeTask(castleInst),
                                    timeRemaining,
                                    TimeUnit.MILLISECONDS); // Prepare task for second count down.
                } else {
                    castleInst.getSiege().startSiege();
                }
            } catch (Exception e) {
                log.error("", e);
            }
        }
    }

    @Override
    public void endSiege() {
        WorldPartition.assertOwner();
        if (beginning) {
            stopped = true;
            return;
        }
        if (inProgress && !ending) {
            // Together: a server that dies in it gives the reward once, and plans one next siege.
            WorldPartition.writeBehind().move(this::settle);
            removeFlags(); // Removes all flags. Note: Remove flag before teleporting players.
            teleportPlayer(
                    SiegeTeleportWhoType.NotOwner, TeleportWhereType.TOWN); // Teleport to the second closest town.
            MassWork.run(Kind.CROWD, this::finish);
        }
    }

    private void settle() {
        ending = true;
        MessageShownBuilder sm = MessageShown.builder(MessageKey.THE_S1_SIEGE_HAS_FINISHED);
        sm.residence(castle.getResidenceId());
        World.broadcastToAllOnlinePlayers(sm.build());
        if (castle.getOwnerId() > 0) {
            final Clan clan = ClanTable.getInstance().getClan(castle.getOwnerId());
            sm = MessageShown.builder(MessageKey.CLAN_S1_IS_VICTORIOUS_OVER_S2_S_CASTLE_SIEGE);
            sm.text(clan.getName());
            sm.text(castle.getName());
            World.broadcastToAllOnlinePlayers(sm.build());

            if (clan.getId() == firstOwnerClanId) {
                // Owner is unchanged
                clan.increaseBloodAllianceCount();
            } else {
                castle.setTicketBuyCount(0);
                try (Snapshot<ClanMember> members = ScratchBuffers.empty()) {
                    clan.collectMembers(members);
                    for (ClanMember member : members) {
                        if (member != null) {
                            final Player player = member.getPlayer();
                            if ((player != null) && player.isNoble()) {
                                Hero.getInstance().setCastleTaken(player.getObjectId(), castle.getResidenceId());
                            }
                        }
                    }
                }
            }
        } else {
            sm = MessageShown.builder(MessageKey.THE_SIEGE_OF_S1_HAS_ENDED_IN_A_DRAW);
            sm.residence(castle.getResidenceId());
            World.broadcastToAllOnlinePlayers(sm.build());
        }

        for (SiegeClan attackerClan : attackers.values()) {
            final Clan clan = ClanTable.getInstance().getClan(attackerClan.getClanId());
            if (clan == null) {
                continue;
            }

            clan.clearSiegeKills();
            clan.clearSiegeDeaths();
        }

        for (SiegeClan defenderClan : defenders.values()) {
            final Clan clan = ClanTable.getInstance().getClan(defenderClan.getClanId());
            if (clan == null) {
                continue;
            }

            clan.clearSiegeKills();
            clan.clearSiegeDeaths();
        }

        castle.updateClansReputation(firstOwnerClanId);
        planNextSiege();
        SiegeManager.getInstance().deleteSiegeClans(castle.getResidenceId(), castle.getOwnerId());
        WorldPartition.writeBehind().join(AggregateIds.named(CastleSiegeAggregate.TYPE, castle.getResidenceId()));
    }

    private void finish() {
        ending = false;
        inProgress = false; // Flag so that siege instance can be started.
        SiegeSides.ended(castle.getResidenceId());
        tellMembers();
        startAutoTask(); // Prepare auto start siege and end registration.
        forgetClans();
        removeTowers(); // Remove all towers from this castle.
        siegeGuardManager.unspawnSiegeGuard(); // Remove all spawned siege guard from this castle.
        if (castle.getOwnerId() > 0) {
            siegeGuardManager.removeMercs();
        }

        castle.spawnDoor(); // Respawn door to castle.
        castle.setFirstMidVictory(false);
        castle.getZone().setActive(false);
        castle.getZone().updateZoneStatusForCharactersInside();
        castle.getZone().setSiegeInstance(null);

        // Notify to scripts.
        if (EventDispatcher.getInstance().hasListener(EventType.ON_CASTLE_SIEGE_FINISH, castle)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnCastleSiegeFinish(this), castle);
        }
    }

    private void removeDefender(SiegeClan sc) {
        if (sc != null) {
            defenders.remove(sc.getClanId());
        }
    }

    private void removeAttacker(SiegeClan sc) {
        if (sc != null) {
            attackers.remove(sc.getClanId());
        }
    }

    private void addDefender(SiegeClan sc, SiegeClanType type) {
        if (sc == null) {
            return;
        }

        sc.setType(type);
        defenders.put(sc.getClanId(), sc);
    }

    private void addAttacker(SiegeClan sc) {
        if (sc == null) {
            return;
        }

        sc.setType(SiegeClanType.ATTACKER);
        attackers.put(sc.getClanId(), sc);
    }

    /**
     * When control of castle changed during siege.
     */
    public void midVictory() {
        WorldPartition.assertOwner();
        if (inProgress && !ending) // Siege still in progress.
        {
            if (castle.getOwnerId() > 0) {
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().join(castle.getPersistentId());
                    siegeGuardManager.removeMercs();
                });
            }

            if (defenders.isEmpty()
                    && // If defender doesn't exist (Pc vs Npc).
                    (attackers.size() == 1)) {
                final SiegeClan scNewOwner = getAttackerClan(castle.getOwnerId());
                removeAttacker(scNewOwner);
                addDefender(scNewOwner, SiegeClanType.OWNER);
                endSiege();
                return;
            }

            if (castle.getOwnerId() > 0) {
                final int allyId =
                        ClanTable.getInstance().getClan(castle.getOwnerId()).getAllyId();

                // If defender doesn't exist (Pc vs Npc) and only an alliance attacks and the player's clan is in an
                // alliance.
                if (defenders.isEmpty() && (allyId != 0)) {
                    boolean allinsamealliance = true;
                    for (SiegeClan sc : attackers.values()) {
                        if ((sc != null)
                                && (ClanTable.getInstance()
                                                .getClan(sc.getClanId())
                                                .getAllyId()
                                        != allyId)) {
                            allinsamealliance = false;
                        }
                    }

                    if (allinsamealliance) {
                        final SiegeClan scNewOwner = getAttackerClan(castle.getOwnerId());
                        removeAttacker(scNewOwner);
                        addDefender(scNewOwner, SiegeClanType.OWNER);
                        endSiege();
                        return;
                    }
                }

                try (Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(defenders.values())) {
                    for (SiegeClan sc : registered) {
                        if (sc != null) {
                            removeDefender(sc);
                            addAttacker(sc);
                        }
                    }
                }

                final SiegeClan scNewOwner = getAttackerClan(castle.getOwnerId());
                removeAttacker(scNewOwner);
                addDefender(scNewOwner, SiegeClanType.OWNER);

                // The player's clan is in an alliance.
                for (Clan clan : ClanTable.getInstance().getClanAllies(allyId)) {
                    final SiegeClan sc = getAttackerClan(clan.getId());
                    if (sc != null) {
                        removeAttacker(sc);
                        addDefender(sc, SiegeClanType.DEFENDER);
                    }
                }

                // Saved apart from the new owner, a crash would leave the castle to the old one and the siege without
                // its ruins.
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().join(castle.getPersistentId());
                    WorldPartition.writeBehind()
                            .join(AggregateIds.named(CastleSiegeAggregate.TYPE, castle.getResidenceId()));
                    castle.removeUpgrade();
                });
                rebuilding = true;
                castle.setFirstMidVictory(true);
                final List<Player> leaving = new ArrayList<>(getAttackersInZone());
                final Set<Player> enemies = new ReferenceOpenHashSet<>(leaving);
                leaving.addAll(getSpectatorsInZone());
                sendAway(
                        leaving,
                        player -> enemies.contains(player) ? TeleportWhereType.SIEGEFLAG : TeleportWhereType.TOWN);
                MassWork.run(Kind.CROWD, this::continueWithNewOwner);
            }
        }
    }

    private void continueWithNewOwner() {
        removeDefenderFlags(); // Removes defenders' flags
        castle.spawnDoor(true); // Respawn door to castle but make them weaker (50% hp).
        removeTowers(); // Remove all towers from this castle.
        controlTowerCount = 0; // Each new siege midvictory CT are completely respawned.
        spawnControlTower();
        spawnFlameTower();
        rebuilding = false;
        tellMembers();

        // Notify to scripts.
        if (EventDispatcher.getInstance().hasListener(EventType.ON_CASTLE_SIEGE_OWNER_CHANGE, castle)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnCastleSiegeOwnerChange(this), castle);
        }
    }

    /**
     * When siege starts.
     */
    @Override
    public void startSiege() {
        WorldPartition.assertOwner();
        if (!inProgress) {
            final InterruptedSiege interrupted = SiegeManager.getInstance().getInterrupted(castle.getResidenceId());
            firstOwnerClanId = interrupted == null ? castle.getOwnerId() : firstOwnerOf(interrupted);
            if (attackers.isEmpty() && (interrupted == null)) {
                MessageShownBuilder sm;
                if (firstOwnerClanId <= 0) {
                    sm = MessageShown.builder(MessageKey.THE_SIEGE_OF_S1_HAS_BEEN_CANCELED_DUE_TO_LACK_OF_INTEREST);
                } else {
                    sm = MessageShown.builder(
                            MessageKey.S1_S_SIEGE_WAS_CANCELED_BECAUSE_THERE_WERE_NO_CLANS_THAT_PARTICIPATED);
                }

                sm.residence(castle.getResidenceId());
                World.broadcastToAllOnlinePlayers(sm.build());
                WorldPartition.writeBehind().move(() -> {
                    if (firstOwnerClanId > 0) {
                        ClanTable.getInstance().getClan(firstOwnerClanId).increaseBloodAllianceCount();
                    }
                    planNextSiege();
                });
                startAutoTask();
                return;
            }

            inProgress = true; // Flag so that same siege instance cannot be started again.
            beginning = true;
            beganAt =
                    interrupted == null ? beginOfToday() : interrupted.course().beganAt();
            calledAt = ClockBridge.gameMillis();
            sentAway = 0;
            loadSiegeClan();
            SiegeSides.begun(castle.getResidenceId(), this);
            tellMembers();
            teleportPlayer(SiegeTeleportWhoType.NotOwner, TeleportWhereType.TOWN); // Teleport to the closest town.
            MassWork.run(Kind.CROWD, () -> beginWithoutEnemies(MOST_ROUNDS));
        }
    }

    /** Its winner has been announced, and the last of its enemies are not out yet. */
    public boolean isEnding() {
        WorldPartition.assertOwner();
        return ending;
    }

    /** Whoever stayed inside, or walked in while the others were sent away, would have a start over them. */
    private void beginWithoutEnemies(int rounds) {
        final int sent = rounds == 0 ? 0 : teleportPlayer(SiegeTeleportWhoType.NotOwner, TeleportWhereType.TOWN);
        sentAway += sent;
        if (sent > 0) {
            MassWork.run(Kind.CROWD, () -> beginWithoutEnemies(rounds - 1));
        } else {
            begin();
        }
    }

    private void begin() {
        try {
            controlTowerCount = 0;
            spawnControlTower(); // Spawn control tower
            spawnFlameTower(); // Spawn control tower
            castle.spawnDoor(); // Spawn door
            spawnSiegeGuard(); // Spawn siege guard
            restoreInterrupted();
            MercTicketManager.getInstance()
                    .deleteTickets(castle.getResidenceId()); // remove the tickets from the ground
        } finally {
            // Behind its guards.
            MassWork.run(Kind.CROWD, this::open);
        }
    }

    /** What had fallen falls again, the headquarters stand; what was only damaged is whole. */
    private void restoreInterrupted() {
        final int castleId = castle.getResidenceId();
        final InterruptedSiege interrupted = SiegeManager.getInstance().getInterrupted(castleId);
        if (interrupted == null) {
            return;
        }
        SiegeManager.getInstance().takeUpInterrupted(castleId);
        if (castle.getOwnerId() != firstOwnerClanId) {
            castle.getDoors().forEach(door -> Health.setHp(door, door.getMaxHp() / 2.0));
        }
        for (CastleSiegeRuin ruin : interrupted.ruins()) {
            final int id = ruin.id().structureId();
            switch (ruin.id().structure()) {
                case DOOR ->
                    castle.getDoors().stream()
                            .filter(door -> door.getId() == id)
                            .forEach(Door::destroy);
                case CONTROL_TOWER -> controlTowers.stream().skip(id).limit(1).forEach(tower -> tower.doDie(null));
                case FLAME_TOWER -> flameTowers.stream().skip(id).limit(1).forEach(tower -> tower.doDie(null));
            }
        }
        for (CastleSiegeHeadquarters headquarters : interrupted.headquarters()) {
            final int clanId =
                    IdManager.getInstance().handleOf(headquarters.id().clanId());
            if (attackers.containsKey(clanId)) {
                final CastleSiegeHeadquarters.Key at = headquarters.id();
                SiegeFlag.stand(
                        this,
                        ClanTable.getInstance().getClan(clanId),
                        new Location(at.x(), at.y(), at.z(), headquarters.heading()),
                        headquarters.advanced());
            }
        }
    }

    /** Empty while none is under way: its reward has been given with the end. */
    public Optional<CastleSiege> courseRow() {
        WorldPartition.assertOwner();
        return isStored()
                ? Optional.of(CastleSiege.builder()
                        .castleId(castle.getResidenceId())
                        .beganAt(beganAt)
                        .firstOwnerClanId(ClanTable.getInstance()
                                .findPersistentId(firstOwnerClanId)
                                .orElse(null))
                        .build())
                : Optional.empty();
    }

    public List<CastleSiegeRuin> ruinRows() {
        WorldPartition.assertOwner();
        if (!isStored() || rebuilding) {
            return List.of();
        }
        final List<CastleSiegeRuin> ruins = new ArrayList<>();
        for (Door door : castle.getDoors()) {
            if (door.isDead()) {
                ruins.add(ruin(Structure.DOOR, door.getId()));
            }
        }
        addFallen(controlTowers, Structure.CONTROL_TOWER, ruins);
        addFallen(flameTowers, Structure.FLAME_TOWER, ruins);
        return ruins;
    }

    private void addFallen(List<? extends Tower> towers, Structure structure, List<CastleSiegeRuin> ruins) {
        for (int i = 0; i < towers.size(); i++) {
            if (towers.get(i).isDead()) {
                ruins.add(ruin(structure, i));
            }
        }
    }

    private CastleSiegeRuin ruin(Structure structure, int id) {
        return CastleSiegeRuin.builder()
                .id(new CastleSiegeRuin.Key(castle.getResidenceId(), structure, id))
                .build();
    }

    public List<CastleSiegeHeadquarters> headquartersRows() {
        WorldPartition.assertOwner();
        if (!isStored()) {
            return List.of();
        }
        final List<CastleSiegeHeadquarters> rows = new ArrayList<>();
        for (SiegeClan attacker : attackers.values()) {
            ClanTable.getInstance()
                    .findPersistentId(attacker.getClanId())
                    .ifPresent(clanId -> attacker.getFlag().stream()
                            .filter(SiegeFlag.class::isInstance)
                            .map(SiegeFlag.class::cast)
                            .filter(flag -> !flag.isDead())
                            .map(flag -> CastleSiegeHeadquarters.builder()
                                    .id(new CastleSiegeHeadquarters.Key(
                                            castle.getResidenceId(), clanId, flag.getX(), flag.getY(), flag.getZ()))
                                    .heading(flag.getHeading())
                                    .advanced(flag.isAdvanced())
                                    .build())
                            .forEach(rows::add));
        }
        return rows;
    }

    private boolean isStored() {
        return inProgress && !ending;
    }

    private void open() {
        beginning = false;
        castle.getZone().setSiegeInstance(this);
        castle.getZone().setActive(true);
        castle.getZone().updateZoneStatusForCharactersInside();

        // Schedule a task to prepare auto siege end.
        WorldPartition.loop()
                .schedule(new ScheduleEndSiegeTask(castle), 1000, TimeUnit.MILLISECONDS); // Prepare auto end task.

        final MessageShownBuilder sm = MessageShown.builder(MessageKey.THE_S1_SIEGE_HAS_STARTED);
        sm.residence(castle.getResidenceId());
        World.broadcastToAllOnlinePlayers(sm.build());

        log.info(
                "Siege of {} opened {} ms after its call, once {} players were sent out.",
                castle.getName(),
                ClockBridge.gameMillis() - calledAt,
                sentAway);

        // Notify to scripts.
        if (EventDispatcher.getInstance().hasListener(EventType.ON_CASTLE_SIEGE_START, castle)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnCastleSiegeStart(this), castle);
        }
        if (stopped) {
            stopped = false;
            endSiege();
        }
    }

    /**
     * Announce to player.
     * @param message The SystemMessage to send to player
     * @param bothSides True - broadcast to both attackers and defenders. False - only to defenders.
     */
    public void announceToPlayer(MessageShown message, boolean bothSides) {
        WorldPartition.assertOwner();
        try (Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(defenders.values())) {
            for (SiegeClan siegeClans : registered) {
                ClanTable.getInstance().getClan(siegeClans.getClanId()).broadcastToOnlineMembers(message);
            }
        }

        if (bothSides) {
            try (Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(attackers.values())) {
                for (SiegeClan siegeClans : registered) {
                    ClanTable.getInstance().getClan(siegeClans.getClanId()).broadcastToOnlineMembers(message);
                }
            }
        }
    }

    private void tellMembers() {
        final List<Player> members = new ArrayList<>();
        for (Int2ObjectMap<SiegeClan> side : List.of(attackers, defenders)) {
            for (int clanId : side.keySet()) {
                members.addAll(ClanTable.getInstance().getClan(clanId).getOnlineMembers(0));
            }
        }
        SiegeSides.tell(members);
    }

    /**
     * Approve clan as defender for siege
     * @param clanId The int of player's clan id
     */
    public void approveSiegeDefenderClan(int clanId) {
        WorldPartition.assertOwner();
        if (clanId <= 0) {
            return;
        }

        saveSiegeClan(ClanTable.getInstance().getClan(clanId), DEFENDER, true);
        loadSiegeClan();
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
        return inProgress && getCastle().checkIfInZone(x, y, z); // Castle zone during siege.
    }

    /**
     * Return true if clan is attacker
     * @param clan The Clan of the player
     */
    @Override
    public boolean checkIsAttacker(Clan clan) {
        WorldPartition.assertOwner();
        return getAttackerClan(clan) != null;
    }

    /**
     * Return true if clan is defender
     * @param clan The Clan of the player
     */
    @Override
    public boolean checkIsDefender(Clan clan) {
        WorldPartition.assertOwner();
        return getDefenderClan(clan) != null;
    }

    /**
     * @param clan The Clan of the player
     * @return true if clan is defender waiting approval
     */
    public boolean checkIsDefenderWaiting(Clan clan) {
        WorldPartition.assertOwner();
        return getDefenderWaitingClan(clan) != null;
    }

    /** Clear all registered siege clans of the castle */
    public void clearSiegeClan() {
        WorldPartition.assertOwner();
        SiegeManager.getInstance()
                .deleteSiegeClans(getCastle().getResidenceId(), getCastle().getOwnerId());
        forgetClans();
    }

    private void forgetClans() {
        attackers.clear();
        defenders.clear();
        defenderWaitingClans.clear();
    }

    /** Clear all siege clans of the castle waiting for approval */
    public void clearSiegeWaitingClan() {
        WorldPartition.assertOwner();
        SiegeManager.getInstance().deleteSiegeClans(getCastle().getResidenceId(), SiegeClanType.DEFENDER_PENDING);
        defenderWaitingClans.clear();
    }

    /** Return list of Player registered as attacker in the zone. */
    @Override
    public List<Player> getAttackersInZone() {
        WorldPartition.assertOwner();
        final List<Player> players = new ArrayList<>();
        Clan clan;
        for (SiegeClan siegeclan : attackers.values()) {
            clan = ClanTable.getInstance().getClan(siegeclan.getClanId());
            for (Player player : clan.getOnlineMembers(0)) {
                if (getCastle().getZone().isCharacterInZone(player)) {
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
        return getCastle().getZone().getPlayersInside();
    }

    /**
     * @return list of Player owning the castle in the zone.
     */
    public List<Player> getOwnersInZone() {
        WorldPartition.assertOwner();
        final List<Player> players = new ArrayList<>();
        Clan clan;
        for (SiegeClan siegeclan : defenders.values()) {
            clan = ClanTable.getInstance().getClan(siegeclan.getClanId());
            if (clan.getId() != getCastle().getOwnerId()) {
                continue;
            }

            for (Player player : clan.getOnlineMembers(0)) {
                if (getCastle().getZone().isCharacterInZone(player)) {
                    players.add(player);
                }
            }
        }

        return players;
    }

    /**
     * @return list of Player not registered as attacker or defender in the zone.
     */
    public List<Player> getSpectatorsInZone() {
        WorldPartition.assertOwner();
        final List<Player> players = new ArrayList<>();
        for (Player player : getCastle().getZone().getPlayersInside()) {
            if (player == null) {
                continue;
            }

            if (!checkIsAttacker(player.getClan()) && !checkIsDefender(player.getClan())) {
                players.add(player);
            }
        }

        return players;
    }

    /**
     * Control Tower was killed
     */
    public void killedCT() {
        WorldPartition.assertOwner();
        controlTowerCount--;
        if (controlTowerCount < 0) {
            controlTowerCount = 0;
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

        try (Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(attackers.values())) {
            for (SiegeClan clan : registered) {
                if (clan.removeFlag(flag)) {
                    return;
                }
            }
        }
    }

    /**
     * Display list of registered clans
     * @param player
     */
    public void listRegisterClan(Player player) {
        WorldPartition.assertOwner();
        player.tell(SiegeWindows.of(getCastle(), player));
    }

    /**
     * Register clan as attacker
     * @param player The Player of the player trying to register
     */
    public void registerAttacker(Player player) {
        WorldPartition.assertOwner();
        registerAttacker(player, false);
    }

    public void registerAttacker(Player player, boolean force) {
        WorldPartition.assertOwner();
        final Clan clan = player.getClan();
        if (clan == null) {
            return;
        }

        final int allyId = getCastle().getOwnerId() != 0
                ? ClanTable.getInstance().getClan(getCastle().getOwnerId()).getAllyId()
                : 0;
        if ((allyId != 0) && (clan.getAllyId() == allyId) && !force) {
            player.tell(
                    MessageKey
                            .YOU_CANNOT_REGISTER_AS_AN_ATTACKER_BECAUSE_YOU_ARE_IN_AN_ALLIANCE_WITH_THE_CASTLE_OWNING_CLAN);
            return;
        }

        if (force) {
            if (SiegeManager.getInstance().checkIsRegistered(clan, getCastle().getResidenceId())) {
                player.tell(MessageKey.YOU_HAVE_ALREADY_REQUESTED_A_CASTLE_SIEGE);
            } else {
                saveSiegeClan(clan, ATTACKER, false);
            }
            return;
        }

        if (checkIfCanRegister(player, ATTACKER)) {
            saveSiegeClan(clan, ATTACKER, false);
        }
    }

    /**
     * Register a clan as defender.
     * @param player the player to register
     */
    public void registerDefender(Player player) {
        WorldPartition.assertOwner();
        registerDefender(player, false);
    }

    /** @param force by a game master: the clan defends at once, without the word of the owner */
    public void registerDefender(Player player, boolean force) {
        WorldPartition.assertOwner();
        if (getCastle().getOwnerId() <= 0) {
            player.tell(ServerTextShown.builder(ServerText.CASTLE_OWNED_BY_NPC)
                    .text(getCastle().getName())
                    .build());
            return;
        }

        final Clan clan = player.getClan();
        if (force) {
            if (checkIsDefenderWaiting(clan)) {
                approveSiegeDefenderClan(clan.getId());
            } else if (SiegeManager.getInstance()
                    .checkIsRegistered(clan, getCastle().getResidenceId())) {
                player.tell(MessageKey.YOU_HAVE_ALREADY_REQUESTED_A_CASTLE_SIEGE);
            } else {
                saveSiegeClan(clan, DEFENDER, false);
            }
            return;
        }

        if (checkIfCanRegister(player, DEFENDER_NOT_APPROVED)) {
            saveSiegeClan(clan, DEFENDER_NOT_APPROVED, false);
        }
    }

    /**
     * Remove clan from siege
     * @param clanId The int of player's clan id
     */
    public void removeSiegeClan(int clanId) {
        WorldPartition.assertOwner();
        if (clanId <= 0) {
            return;
        }

        SiegeManager.getInstance().deleteSiegeClan(getCastle().getResidenceId(), clanId);
        loadSiegeClan();
    }

    /**
     * Drops a dissolved clan from whichever side it holds, the castle owner's entry included. Unlike
     * {@link #removeSiegeClan(int)} it does not reload the sides, so a mid-victory's rearrangement survives.
     */
    public void removeDissolvedClan(int clanId) {
        WorldPartition.assertOwner();
        SiegeManager.getInstance().deleteSiegeClan(getCastle().getResidenceId(), clanId);
        final SiegeClan attacker = getAttackerClan(clanId);
        if (attacker != null) {
            attacker.removeFlags();
            removeAttacker(attacker);
        }

        final SiegeClan defender = getDefenderClan(clanId);
        if (defender != null) {
            defender.removeFlags();
            removeDefender(defender);
        }

        final SiegeClan waiting = getDefenderWaitingClan(clanId);
        if (waiting != null) {
            defenderWaitingClans.remove(waiting);
        }
    }

    /**
     * Remove clan from siege
     * @param clan clan being removed
     */
    public void removeSiegeClan(Clan clan) {
        WorldPartition.assertOwner();
        if ((clan == null)
                || (clan.getCastleId() == getCastle().getResidenceId())
                || !SiegeManager.getInstance()
                        .checkIsRegistered(clan, getCastle().getResidenceId())) {
            return;
        }

        removeSiegeClan(clan.getId());
    }

    /**
     * Remove clan from siege
     * @param player The Player of player/clan being removed
     */
    public void removeSiegeClan(Player player) {
        WorldPartition.assertOwner();
        if (registrationOver || inProgress) {
            player.tell(
                    MessageKey
                            .THIS_IS_NOT_THE_TIME_FOR_SIEGE_REGISTRATION_AND_SO_REGISTRATION_AND_CANCELLATION_CANNOT_BE_DONE);
            return;
        }

        removeSiegeClan(player.getClan());
    }

    /**
     * Start the auto tasks.
     */
    public void startAutoTask() {
        WorldPartition.assertOwner();
        correctSiegeDateTime();

        log.info(
                "Siege of {}: {}",
                getCastle().getName(),
                getCastle().getSiegeDate().getTime());
        loadSiegeClan();

        // Schedule siege auto start.
        if (scheduledStartSiegeTask != null) {
            scheduledStartSiegeTask.cancel(false);
        }

        scheduledStartSiegeTask =
                WorldPartition.loop().schedule(new ScheduleStartSiegeTask(getCastle()), 1000, TimeUnit.MILLISECONDS);
    }

    private boolean isOfTheOwner(Player player) {
        return (player.getClanId() > 0) && (player.getClanId() == getCastle().getOwnerId());
    }

    /**
     * Teleport players
     * @param teleportWho
     * @param teleportWhere
     */
    /** @return how many are sent away */
    public int teleportPlayer(SiegeTeleportWhoType teleportWho, TeleportWhereType teleportWhere) {
        WorldPartition.assertOwner();
        final List<Player> players;
        switch (teleportWho) {
            case Owner: {
                players = getOwnersInZone();
                break;
            }
            case NotOwner: {
                players = getPlayersInZone().stream()
                        .filter(player -> !isOfTheOwner(player))
                        .toList();
                break;
            }
            case Attacker: {
                players = getAttackersInZone();
                break;
            }
            case Spectator: {
                players = getSpectatorsInZone();
                break;
            }
            default: {
                players = Collections.emptyList();
            }
        }

        return sendAway(players, _ -> teleportWhere);
    }

    /** @return how many are sent */
    private int sendAway(List<Player> players, Function<Player, TeleportWhereType> where) {
        final SiegeZone zone = castle.getZone();
        // An observer returns to where it came from when it stops watching.
        final Predicate<Player> isSentAway = player -> zone.isCharacterInZone(player)
                && !player.isTeleporting()
                && !player.isGM()
                && !player.isJailed()
                && !player.inObserverMode();
        // Before they go: without a crowd they are out when this returns.
        final int sent = (int) players.stream().filter(isSentAway).count();
        Parting.sendAway(players, isSentAway, player -> player.teleToLocation(where.apply(player)));
        return sent;
    }

    /**
     * Add clan as attacker
     * @param clanId The int of clan's id
     */
    private void addAttacker(int clanId) {
        attackers.put(clanId, new SiegeClan(clanId, SiegeClanType.ATTACKER));
    }

    /**
     * Add clan as defender
     * @param clanId The int of clan's id
     */
    private void addDefender(int clanId) {
        defenders.put(clanId, new SiegeClan(clanId, SiegeClanType.DEFENDER));
    }

    /**
     * <p>
     * Add clan as defender with the specified type
     * </p>
     * @param clanId The int of clan's id
     * @param type the type of the clan
     */
    private void addDefender(int clanId, SiegeClanType type) {
        defenders.put(clanId, new SiegeClan(clanId, type));
    }

    /**
     * Add clan as defender waiting approval
     * @param clanId The int of clan's id
     */
    private void addDefenderWaiting(int clanId) {
        defenderWaitingClans.add(new SiegeClan(clanId, SiegeClanType.DEFENDER_PENDING));
    }

    /**
     * @param player The Player of the player trying to register
     * @param typeId -1 = owner 0 = defender, 1 = attacker, 2 = defender waiting
     * @return true if the player can register.
     */
    private boolean checkIfCanRegister(Player player, byte typeId) {
        final Clan clan = player.getClan();
        if (registrationOver) {
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.THE_DEADLINE_TO_REGISTER_FOR_THE_SIEGE_OF_S1_HAS_PASSED);
            sm.residence(getCastle().getResidenceId());
            player.tell(sm.build());
        } else if (inProgress) {
            player.tell(
                    MessageKey
                            .THIS_IS_NOT_THE_TIME_FOR_SIEGE_REGISTRATION_AND_SO_REGISTRATION_AND_CANCELLATION_CANNOT_BE_DONE);
        } else if ((clan == null)
                || (clan.getLevel() < SiegeManager.getInstance().getSiegeClanMinLevel())) {
            player.tell(MessageKey.ONLY_CLANS_OF_LEVEL_5_OR_HIGHER_MAY_REGISTER_FOR_A_CASTLE_SIEGE);
        } else if (clan.getId() == getCastle().getOwnerId()) {
            player.tell(MessageKey.CASTLE_OWNING_CLANS_ARE_AUTOMATICALLY_REGISTERED_ON_THE_DEFENDING_SIDE);
        } else if (clan.getCastleId() > 0) {
            player.tell(MessageKey.A_CLAN_THAT_OWNS_A_CASTLE_CANNOT_PARTICIPATE_IN_ANOTHER_SIEGE);
        } else if (SiegeManager.getInstance()
                .checkIsRegistered(clan, getCastle().getResidenceId())) {
            player.tell(MessageKey.YOU_HAVE_ALREADY_REQUESTED_A_CASTLE_SIEGE);
        } else if (checkIfAlreadyRegisteredForSameDay(clan)) {
            player.tell(
                    MessageKey
                            .YOUR_APPLICATION_HAS_BEEN_DENIED_BECAUSE_YOU_HAVE_ALREADY_SUBMITTED_A_REQUEST_FOR_ANOTHER_CASTLE_SIEGE);
        } else if ((typeId == ATTACKER)
                && (attackers.size() >= SiegeManager.getInstance().getAttackerMaxClans())) {
            player.tell(MessageKey.NO_MORE_REGISTRATIONS_MAY_BE_ACCEPTED_FOR_THE_ATTACKER_SIDE);
        } else if (((typeId == DEFENDER) || (typeId == DEFENDER_NOT_APPROVED) || (typeId == OWNER))
                && ((defenders.size() + defenderWaitingClans.size())
                        >= SiegeManager.getInstance().getDefenderMaxClans())) {
            player.tell(MessageKey.NO_MORE_REGISTRATIONS_MAY_BE_ACCEPTED_FOR_THE_DEFENDER_SIDE);
        } else {
            return true;
        }

        return false;
    }

    /**
     * @param clan The Clan of the player trying to register
     * @return true if the clan has already registered to a siege for the same day.
     */
    public boolean checkIfAlreadyRegisteredForSameDay(Clan clan) {
        WorldPartition.assertOwner();
        for (Siege siege : SiegeManager.getInstance().getSieges()) {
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

                if (siege.checkIsDefenderWaiting(clan)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Return the correct siege date as Calendar.
     */
    public void correctSiegeDateTime() {
        WorldPartition.assertOwner();
        boolean corrected = false;
        if (getCastle().getSiegeDate().getTimeInMillis() < ClockBridge.wallMillis()) {
            // Since siege has past reschedule it to the next one.
            // This is usually caused by server being down.
            corrected = true;
            setNextSiegeDate();
        }

        if (corrected) {
            saveSiegeDate();
        }
    }

    /** Load siege clans. */
    private void loadSiegeClan() {
        attackers.clear();
        defenders.clear();
        defenderWaitingClans.clear();

        // Add castle owner as defender (add owner first so that they are on the top of the defender list).
        if (getCastle().getOwnerId() > 0) {
            addDefender(getCastle().getOwnerId(), SiegeClanType.OWNER);
        }

        SiegeManager.getInstance().getSiegeClans(getCastle().getResidenceId()).forEach((clanId, side) -> {
            switch (side) {
                case DEFENDER -> addDefender(clanId);
                case ATTACKER -> addAttacker(clanId);
                case DEFENDER_PENDING -> addDefenderWaiting(clanId);
                case OWNER -> {
                    // The owner is added above from the castle itself.
                }
            }
        });
        final InterruptedSiege interrupted = SiegeManager.getInstance().getInterrupted(castle.getResidenceId());
        if ((interrupted != null) && (castle.getOwnerId() > 0) && (firstOwnerOf(interrupted) != castle.getOwnerId())) {
            takeSidesAgain(firstOwnerOf(interrupted));
        }
    }

    /** Remove all spawned towers. */
    private void removeTowers() {
        for (FlameTower ct : flameTowers) {
            ct.deleteMe();
        }

        for (ControlTower ct : controlTowers) {
            ct.deleteMe();
        }

        flameTowers.clear();
        controlTowers.clear();
    }

    /** Remove all flags. */
    private void removeFlags() {
        try (Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(attackers.values())) {
            for (SiegeClan sc : registered) {
                if (sc != null) {
                    sc.removeFlags();
                }
            }
        }

        removeDefenderFlags();
    }

    /** Remove flags from defenders. */
    private void removeDefenderFlags() {
        try (Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(defenders.values())) {
            for (SiegeClan sc : registered) {
                if (sc != null) {
                    sc.removeFlags();
                }
            }
        }
    }

    /** The registration knows the sides of the begin only: the owner of now and its allies defend, all others attack. */
    private void takeSidesAgain(int firstOwner) {
        final Set<Integer> clans = new LinkedHashSet<>(defenders.keySet());
        clans.addAll(attackers.keySet());
        if (firstOwner > 0) {
            clans.add(firstOwner);
        }
        clans.remove(castle.getOwnerId());
        final int allyId = ClanTable.getInstance().getClan(castle.getOwnerId()).getAllyId();
        attackers.clear();
        defenders.clear();
        addDefender(castle.getOwnerId(), SiegeClanType.OWNER);
        for (int clanId : clans) {
            final Clan clan = ClanTable.getInstance().getClan(clanId);
            if ((allyId != 0) && (clan != null) && (clan.getAllyId() == allyId)) {
                addDefender(clanId);
            } else {
                addAttacker(clanId);
            }
        }
    }

    /** The date of the next siege and the end of the registration for it. */
    private void planNextSiege() {
        setNextSiegeDate(); // Set the next set date for 2 weeks from now.

        // Schedule Time registration end.
        final Calendar registrationEnd = ClockBridge.calendar();
        registrationEnd.add(Calendar.DAY_OF_MONTH, 1);
        getCastle().setTimeRegistrationOverDate(registrationEnd.getTimeInMillis());
        getCastle().setTimeRegistrationOver(false);
        WorldPartition.writeBehind().join(castle.getPersistentId());
    }

    /** Reschedules the start for a changed siege date; the castle's state holds the date. */
    public void saveSiegeDate() {
        WorldPartition.assertOwner();
        if (scheduledStartSiegeTask != null) {
            scheduledStartSiegeTask.cancel(true);
            scheduledStartSiegeTask = WorldPartition.loop()
                    .schedule(new ScheduleStartSiegeTask(getCastle()), 1000, TimeUnit.MILLISECONDS);
        }
    }

    /**
     * Registers the clan.
     * @param clan The Clan of player
     * @param typeId -1 = owner 0 = defender, 1 = attacker, 2 = defender waiting
     * @param isUpdateRegistration
     */
    private void saveSiegeClan(Clan clan, byte typeId, boolean isUpdateRegistration) {
        if (clan.getCastleId() > 0) {
            return;
        }

        if ((typeId == DEFENDER) || (typeId == DEFENDER_NOT_APPROVED) || (typeId == OWNER)) {
            if ((defenders.size() + defenderWaitingClans.size())
                    >= SiegeManager.getInstance().getDefenderMaxClans()) {
                return;
            }
        } else if (attackers.size() >= SiegeManager.getInstance().getAttackerMaxClans()) {
            return;
        }

        final SiegeClanType side = sideOf(typeId);
        final boolean saved = isUpdateRegistration
                ? SiegeManager.getInstance().updateSiegeClanSide(getCastle().getResidenceId(), clan.getId(), side)
                : SiegeManager.getInstance().saveSiegeClan(getCastle().getResidenceId(), clan.getId(), side);
        if (!saved) {
            return;
        }

        if ((typeId == DEFENDER) || (typeId == OWNER)) {
            addDefender(clan.getId());
        } else if (typeId == ATTACKER) {
            addAttacker(clan.getId());
        } else if (typeId == DEFENDER_NOT_APPROVED) {
            addDefenderWaiting(clan.getId());
        }
    }

    private static SiegeClanType sideOf(byte typeId) {
        return switch (typeId) {
            case OWNER -> SiegeClanType.OWNER;
            case DEFENDER -> SiegeClanType.DEFENDER;
            case ATTACKER -> SiegeClanType.ATTACKER;
            case DEFENDER_NOT_APPROVED -> SiegeClanType.DEFENDER_PENDING;
            default -> throw new IllegalArgumentException("Unknown siege clan type " + typeId);
        };
    }

    /** Set the date for the next siege. */
    private void setNextSiegeDate() {
        final SiegeScheduleDate holder =
                SiegeScheduleData.getInstance().getScheduleDateForCastleId(castle.getResidenceId());
        if ((holder == null) || !holder.siegeEnabled()) {
            return;
        }

        final Calendar calendar = castle.getSiegeDate();
        if (calendar.getTimeInMillis() < ClockBridge.wallMillis()) {
            calendar.setTimeInMillis(ClockBridge.wallMillis());
        }

        calendar.set(Calendar.DAY_OF_WEEK, holder.getDay());
        calendar.set(Calendar.HOUR_OF_DAY, holder.getHour());
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);

        if (calendar.before(ClockBridge.calendar())) {
            calendar.add(Calendar.WEEK_OF_YEAR, SiegeManager.getInstance().getSiegeCycle());
        }

        castle.setSiegeDate(calendar.getTimeInMillis());

        if (CastleManager.getInstance().getSiegeDates(calendar.getTimeInMillis()) < holder.getMaxConcurrent()) {
            CastleManager.getInstance().registerSiegeDate(getCastle().getResidenceId(), calendar.getTimeInMillis());

            World.broadcastToAllOnlinePlayers(
                    MessageShown.builder(MessageKey.S1_HAS_ANNOUNCED_THE_NEXT_CASTLE_SIEGE_TIME)
                            .residence(castle.getResidenceId())
                            .build());

            // Allow registration for next siege.
            registrationOver = false;
        } else {
            // Deny registration for next siege.
            registrationOver = true;
        }
    }

    /**
     * Spawn control tower.
     */
    private void spawnControlTower() {
        for (TowerSpawn ts :
                SiegeManager.getInstance().getControlTowers(getCastle().getResidenceId())) {
            try {
                final Spawn spawn = new Spawn(ts.getId());
                spawn.setLocation(ts.getLocation());
                controlTowers.add((ControlTower) spawn.doSpawn(false));
            } catch (Exception e) {
                log.warn("{}: Cannot spawn control tower!", getClass().getName(), e);
            }
        }

        controlTowerCount = controlTowers.size();
    }

    /**
     * Spawn flame tower.
     */
    private void spawnFlameTower() {
        for (TowerSpawn ts :
                SiegeManager.getInstance().getFlameTowers(getCastle().getResidenceId())) {
            try {
                final Spawn spawn = new Spawn(ts.getId());
                spawn.setLocation(ts.getLocation());
                final FlameTower tower = (FlameTower) spawn.doSpawn(false);
                tower.setUpgradeLevel(ts.getUpgradeLevel());
                tower.setZoneList(ts.getZoneList());
                flameTowers.add(tower);
            } catch (Exception e) {
                log.warn("{}: Cannot spawn flame tower!", getClass().getName(), e);
            }
        }
    }

    /**
     * Spawn siege guard.
     */
    private void spawnSiegeGuard() {
        getSiegeGuardManager().spawnSiegeGuard();

        // Register guard to the closest Control Tower.
        // When CT dies, so do all the guards that it controls.
        for (Spawn spawn : getSiegeGuardManager().getSiegeGuardSpawn()) {
            if (spawn == null) {
                continue;
            }

            ControlTower closestCt = null;
            double distanceClosest = Integer.MAX_VALUE;
            for (ControlTower ct : controlTowers) {
                if (ct == null) {
                    continue;
                }

                final double distance = ct.calculateDistance3D(spawn);
                if (distance < distanceClosest) {
                    closestCt = ct;
                    distanceClosest = distance;
                }
            }

            if (closestCt != null) {
                closestCt.registerGuard(spawn);
            }
        }
    }

    @Override
    public SiegeClan getAttackerClan(Clan clan) {
        WorldPartition.assertOwner();
        return clan == null ? null : getAttackerClan(clan.getId());
    }

    @Override
    public SiegeClan getAttackerClan(int clanId) {
        WorldPartition.assertOwner();
        return attackers.get(clanId);
    }

    @Override
    public Collection<SiegeClan> getAttackerClans() {
        WorldPartition.assertOwner();
        return List.copyOf(attackers.values());
    }

    public int getAttackerRespawnDelay() {
        WorldPartition.assertOwner();
        return SiegeManager.getInstance().getAttackerRespawnDelay();
    }

    public Castle getCastle() {
        WorldPartition.assertOwner();
        return castle;
    }

    @Override
    public SiegeClan getDefenderClan(Clan clan) {
        WorldPartition.assertOwner();
        return clan == null ? null : getDefenderClan(clan.getId());
    }

    @Override
    public SiegeClan getDefenderClan(int clanId) {
        WorldPartition.assertOwner();
        return defenders.get(clanId);
    }

    @Override
    public Collection<SiegeClan> getDefenderClans() {
        WorldPartition.assertOwner();
        return List.copyOf(defenders.values());
    }

    public Collection<SiegeClan> getDefenderWaitingClans() {
        WorldPartition.assertOwner();
        return List.copyOf(defenderWaitingClans);
    }

    public int getControlTowerCount() {
        WorldPartition.assertOwner();
        return controlTowerCount;
    }

    public boolean isInProgress() {
        WorldPartition.assertOwner();
        return inProgress;
    }

    public boolean isRegistrationOver() {
        WorldPartition.assertOwner();
        return registrationOver;
    }

    public SiegeClan getDefenderWaitingClan(Clan clan) {
        WorldPartition.assertOwner();
        return clan == null ? null : getDefenderWaitingClan(clan.getId());
    }

    public SiegeClan getDefenderWaitingClan(int clanId) {
        WorldPartition.assertOwner();
        for (SiegeClan sc : defenderWaitingClans) {
            if ((sc != null) && (sc.getClanId() == clanId)) {
                return sc;
            }
        }

        return null;
    }

    public boolean isTimeRegistrationOver() {
        WorldPartition.assertOwner();
        return getCastle().isTimeRegistrationOver();
    }

    @Override
    public Calendar getSiegeDate() {
        WorldPartition.assertOwner();
        return getCastle().getSiegeDate();
    }

    public Calendar getTimeRegistrationOverDate() {
        WorldPartition.assertOwner();
        return getCastle().getTimeRegistrationOverDate();
    }

    public void endTimeRegistration(boolean automatic) {
        WorldPartition.assertOwner();
        getCastle().setTimeRegistrationOver(true);
        if (!automatic) {
            saveSiegeDate();
        }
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

    public SiegeGuardManager getSiegeGuardManager() {
        WorldPartition.assertOwner();
        if (siegeGuardManager == null) {
            siegeGuardManager = new SiegeGuardManager(getCastle());
        }

        return siegeGuardManager;
    }

    @Override
    public boolean giveFame() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public int getFameFrequency() {
        WorldPartition.assertOwner();
        return PlayerConfig.CASTLE_ZONE_FAME_TASK_FREQUENCY;
    }

    @Override
    public int getFameAmount() {
        WorldPartition.assertOwner();
        return PlayerConfig.CASTLE_ZONE_FAME_AQUIRE_POINTS;
    }

    @Override
    public void updateSiege() {
        WorldPartition.assertOwner();
    }
}

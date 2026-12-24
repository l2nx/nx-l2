/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.mechanics.siege.clanhalls;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.ConquerableHallSiegeConfig;
import app.l2nx.highfive.data.holders.SiegeGuardSpawn;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SiegableHallData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.ClanHallSiegeAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import app.l2nx.highfive.siege.SiegeNews;
import app.l2nx.highfive.siege.SiegeSides;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;

/**
 * The course of the siege of a clan hall that is the same for every hall: its date, the registration, the guards, begin, end
 * and what a restart leaves of it. What is fought for in one hall is its battle, which its script makes.
 *
 * @param <B> the battle: made when a siege begins, gone with its end
 * @author BiggBoss
 */
@Slf4j
@SingleWriter
public class ClanHallSiege<B> implements Siegable {
    public static final int FORTRESS_RESSISTANCE = 21;
    public static final int DEVASTATED_CASTLE = 34;
    public static final int BANDIT_STRONGHOLD = 35;
    public static final int RAINBOW_SPRINGS = 62;
    public static final int BEAST_FARM = 63;
    public static final int FORTRESS_OF_DEAD = 64;

    private static final Duration REGISTRATION_ENDS_BEFORE = Duration.ofHours(1);

    /** After a start of the server, before a siege that is due: its clans have to come into the game first. */
    static final Duration TIME_TO_GET_READY = Duration.ofMinutes(5);

    private final Map<Integer, SiegeClan> attackers = new LinkedHashMap<>();

    private List<Spawn> guards;
    private final InTurns turnsOfGuards = new InTurns();

    private final SiegableHall hall;
    private final Supplier<B> battles;
    /** {@code null} while no siege is under way. */
    private B battle;

    /** {@code null} until somebody has won. */
    private Clan winner;

    private ScheduledFuture<?> siegeTask;

    ClanHallSiege(SiegableHall hall, Supplier<B> battles) {
        this.hall = hall;
        this.battles = battles;
    }

    /** Runs the code with the battle; nothing happens while no siege is under way. */
    public void inBattle(Consumer<B> code) {
        WorldPartition.assertOwner();
        if (battle != null) {
            code.accept(battle);
        }
    }

    /** Ends the siege. The hall goes to the clan, unless it has got another one meanwhile. */
    public void wonBy(Clan clan) {
        WorldPartition.assertOwner();
        winner = Objects.requireNonNull(clan);
        cancelSiegeTask();
        endSiege();
    }

    /** Ends the siege before its time. */
    public void endInADraw() {
        WorldPartition.assertOwner();
        cancelSiegeTask();
        endSiege();
    }

    void setWinner(Clan clan) {
        winner = clan;
    }

    /** To call once, when the scripts are loaded: from then on this is the siege of the hall. */
    public void load() {
        WorldPartition.assertOwner();
        // Before the hall takes this siege: until then the stored rows answer for its attackers.
        loadAttackers();
        hall.setSiege(this);

        if (hall.getSiegeBeganAt() != null) {
            WorldPartition.loop().schedule(this::takeUp, 0, TimeUnit.MILLISECONDS);
            return;
        }
        scheduleNextSiege();
        log.info(
                "{} siege scheduled for {}.",
                hall.getName(),
                hall.getSiegeDate().getTime());
    }

    /** The siege the server went down in begins anew and lasts until its usual end, or is over now. */
    private void takeUp() {
        final boolean goesOn = hall.getSiegeTimeLeft().compareTo(leastTimeToGoOn()) > 0;
        log.info(
                "Siege of {}: began at {} before the restart, {}.",
                hall.getName(),
                hall.getSiegeBeganAt(),
                goesOn ? "goes on" : "is over by now");
        final List<Integer> clans = new ArrayList<>(attackers.keySet());
        if (hall.getOwnerId() > 0) {
            clans.add(hall.getOwnerId());
        }
        DomainEvents.publish(SiegeNews.builder()
                .clanIds(clans)
                .messages(goesOn ? newsOfTheBeginning() : newsOfTheEnd())
                .build());
        if (goesOn) {
            beginAnew();
        } else {
            finish();
        }
    }

    private List<ViewEvent> newsOfTheBeginning() {
        return List.of(ServerTextShown.builder(ServerText.CLAN_HALL_SIEGE_BEGINS_ANEW)
                .text(hall.getName())
                .build());
    }

    private List<ViewEvent> newsOfTheEnd() {
        return List.of(
                MessageShown.builder(MessageKey.THE_S1_SIEGE_HAS_FINISHED)
                        .text(hall.getName())
                        .build(),
                MessageShown.builder(MessageKey.THE_SIEGE_OF_S1_HAS_ENDED_IN_A_DRAW)
                        .text(hall.getName())
                        .build());
    }

    /** With less than this left after a restart nobody could win any more: the siege is over then. */
    protected Duration leastTimeToGoOn() {
        return Duration.ZERO;
    }

    /** What the clans have done before the restart is not stored: who guards the hall stands whole again. */
    protected void beginAnew() {
        begin();
    }

    public int getAttackerCount() {
        WorldPartition.assertOwner();
        return attackers.size();
    }

    /** Registers the clan as an attacker, replacing its earlier registration. */
    public void addAttacker(SiegeClan clan) {
        WorldPartition.assertOwner();
        attackers.put(clan.getClanId(), clan);
    }

    public void removeAttacker(int clanId) {
        WorldPartition.assertOwner();
        attackers.remove(clanId);
    }

    public void clearAttackers() {
        WorldPartition.assertOwner();
        attackers.clear();
    }

    public void loadAttackers() {
        WorldPartition.assertOwner();
        for (int id : CHSiegeManager.getInstance().findSiegeAttackers(hall.getId())) {
            attackers.put(id, new SiegeClan(id, SiegeClanType.ATTACKER));
        }
    }

    /** A clan no longer in the clan table has no row: its rows go with the clan's. */
    public List<ClanHallSiegeAttacker> attackerRows() {
        WorldPartition.assertOwner();
        final List<ClanHallSiegeAttacker> rows = new ArrayList<>(attackers.size());
        attackers
                .keySet()
                .forEach(clanId -> ClanTable.getInstance()
                        .findPersistentId(clanId)
                        .ifPresent(id ->
                                rows.add(new ClanHallSiegeAttacker(new ClanHallSiegeAttacker.Key(hall.getId(), id)))));
        return rows;
    }

    /** The attackers of a flag war siege; a siege of another kind has none. */
    public List<FlagWarAttacker> flagWarAttackerRows() {
        WorldPartition.assertOwner();
        return List.of();
    }

    /** The members the attackers of a flag war siege send; a siege of another kind has none. */
    public List<FlagWarAttackerMember> flagWarMemberRows() {
        WorldPartition.assertOwner();
        return List.of();
    }

    /** The attackers of the Rainbow Springs Chateau siege; a siege of another hall has none. */
    public List<RainbowSpringsAttacker> rainbowSpringsAttackerRows() {
        WorldPartition.assertOwner();
        return List.of();
    }

    public void loadGuards() {
        WorldPartition.assertOwner();
        if (guards != null) {
            guards.forEach(Spawn::startRespawn);
            return;
        }

        guards = new ArrayList<>();
        try {
            for (SiegeGuardSpawn guard :
                    SiegableHallData.getInstance().getHall(hall.getId()).siegeGuards()) {
                final Spawn spawn = new Spawn(guard.npcId());
                spawn.setXYZ(
                        guard.spawnPoint().x(),
                        guard.spawnPoint().y(),
                        guard.spawnPoint().z());
                spawn.setHeading(guard.spawnPoint().heading());
                spawn.setRespawnDelay(guard.respawnDelay());
                spawn.setAmount(1);
                guards.add(spawn);
            }
        } catch (Exception e) {
            log.warn("Could not load siege guards!");
        }
    }

    private void spawnSiegeGuards() {
        turnsOfGuards.bring(guards, guard -> {
            guard.init();
            if (guard.getRespawnDelay() == 0) {
                guard.stopRespawn();
            }
        });
    }

    private void unSpawnSiegeGuards() {
        if (guards != null) {
            turnsOfGuards.sendAwaySpawned(guards, Npc::deleteMe);
        }
    }

    @Override
    public Set<Npc> getFlag(Clan clan) {
        WorldPartition.assertOwner();
        Set<Npc> result = null;
        final SiegeClan sClan = getAttackerClan(clan);
        if (sClan != null) {
            result = sClan.getFlag();
        }

        return result;
    }

    @Override
    public boolean checkIsAttacker(Clan clan) {
        WorldPartition.assertOwner();
        if (clan == null) {
            return false;
        }

        return attackers.containsKey(clan.getId());
    }

    @Override
    public boolean checkIsDefender(Clan clan) {
        WorldPartition.assertOwner();
        return false;
    }

    @Override
    public SiegeClan getAttackerClan(int clanId) {
        WorldPartition.assertOwner();
        return attackers.get(clanId);
    }

    @Override
    public SiegeClan getAttackerClan(Clan clan) {
        WorldPartition.assertOwner();
        return getAttackerClan(clan.getId());
    }

    @Override
    public Collection<SiegeClan> getAttackerClans() {
        WorldPartition.assertOwner();
        return List.copyOf(attackers.values());
    }

    @Override
    public List<Player> getAttackersInZone() {
        WorldPartition.assertOwner();
        final List<Player> attackers = new ArrayList<>();
        for (Player pc : hall.getSiegeZone().getPlayersInside()) {
            final Clan clan = pc.getClan();
            if ((clan != null) && this.attackers.containsKey(clan.getId())) {
                attackers.add(pc);
            }
        }

        return attackers;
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

    /** It fights for its hall as one of the attackers, and has none until it has won. */
    public void enlistOwner() {
        WorldPartition.assertOwner();
        if (hall.getOwnerId() > 0) {
            attackers.put(hall.getOwnerId(), new SiegeClan(hall.getOwnerId(), SiegeClanType.ATTACKER));
            hall.free();
        }
    }

    public void prepareOwner() {
        WorldPartition.assertOwner();
        enlistOwner();
        hall.banishForeigners();
        final MessageShownBuilder msg = MessageShown.builder(MessageKey.THE_REGISTRATION_TERM_FOR_S1_HAS_ENDED);
        msg.text(hall.getName());
        World.broadcastToAllOnlinePlayers(msg.build());
        hall.updateSiegeStatus(SiegeStatus.WAITING_BATTLE);

        final Duration untilTheSiege = Duration.ofMillis(hall.getNextSiegeTime() - ClockBridge.wallMillis());
        scheduleSiegeStart(ObjectUtils.min(REGISTRATION_ENDS_BEFORE, ObjectUtils.max(TIME_TO_GET_READY, untilTheSiege))
                .toMillis());
    }

    @Override
    public void startSiege() {
        WorldPartition.assertOwner();
        begin();
    }

    private void begin() {
        if ((attackers.isEmpty()) && (hall.getId() != 21)) // Fortress of resistance don't have attacker list.
        {
            cancelSiege();
            return;
        }

        hall.spawnDoor();
        loadGuards();
        spawnSiegeGuards();

        SiegeSides.begun(hall.getId(), this);
        tellMembers();
        hall.updateSiegeZone(true);
        hall.updateSiegeStatus(SiegeStatus.RUNNING);
        onSiegeStarts();
        scheduleSiegeEnd();
    }

    private void tellMembers() {
        final List<Player> members = new ArrayList<>();
        for (int clanId : attackers.keySet()) {
            final Clan clan = ClanTable.getInstance().getClan(clanId);
            if (clan != null) {
                members.addAll(clan.getOnlineMembers(0));
            }
        }
        SiegeSides.tell(members);
    }

    /** For lack of attackers: the registration for the next siege opens. */
    protected void cancelSiege() {
        onSiegeEnds();
        clearAttackers();
        hall.updateNextSiege();
        scheduleNextSiege();
        hall.updateSiegeStatus(SiegeStatus.REGISTERING);
        final MessageShownBuilder sm =
                MessageShown.builder(MessageKey.THE_SIEGE_OF_S1_HAS_BEEN_CANCELED_DUE_TO_LACK_OF_INTEREST);
        sm.text(hall.getName());
        World.broadcastToAllOnlinePlayers(sm.build());
    }

    @Override
    public void endSiege() {
        WorldPartition.assertOwner();
        finish();
    }

    /** Without a winner the hall stays with the owner it has now. */
    private void finish() {
        final MessageShownBuilder end = MessageShown.builder(MessageKey.THE_S1_SIEGE_HAS_FINISHED);
        end.text(hall.getName());
        World.broadcastToAllOnlinePlayers(end.build());

        MessageShownBuilder finalMsg = null;
        if ((winner != null) && !ownsAnotherHall(winner)) {
            hall.setOwner(winner);
            winner.setHideoutId(hall.getId());
            finalMsg = MessageShown.builder(MessageKey.CLAN_S1_IS_VICTORIOUS_OVER_S2_S_CASTLE_SIEGE);
            finalMsg.text(winner.getName());
        } else {
            finalMsg = MessageShown.builder(MessageKey.THE_SIEGE_OF_S1_HAS_ENDED_IN_A_DRAW);
        }

        finalMsg.text(hall.getName());
        World.broadcastToAllOnlinePlayers(finalMsg.build());
        winner = null;
        hall.updateSiegeZone(false);
        hall.updateNextSiege();
        hall.spawnDoor(false);
        hall.banishForeigners();

        SiegeSides.ended(hall.getId());
        tellMembers();

        // Update pvp flag for winners when siege zone becomes inactive.
        for (Creature chr : hall.getSiegeZone().getCharactersInside()) {
            if (chr instanceof Player chrPlayer) {
                chrPlayer.startPvPFlag();
            }
        }

        attackers.clear();

        onSiegeEnds();

        scheduleNextSiege();
        log.info(
                "Siege of {} scheduled for {}.",
                hall.getName(),
                hall.getSiegeDate().getTime());
        hall.updateSiegeStatus(SiegeStatus.REGISTERING);
        unSpawnSiegeGuards();
    }

    /** A clan may have bought one at the auction since it registered; some sieges have no registration at all. */
    protected boolean ownsAnotherHall(Clan clan) {
        return (clan.getHideoutId() > 0) && (clan.getHideoutId() != hall.getId());
    }

    @Override
    public void updateSiege() {
        WorldPartition.assertOwner();
        cancelSiegeTask();
        scheduleNextSiege();
        log.info(
                "{} siege scheduled for {}.",
                hall.getName(),
                hall.getSiegeDate().getTime());
    }

    /** The owner is prepared an hour before the hall's next siege date. */
    protected void scheduleNextSiege() {
        siegeTask = WorldPartition.loop()
                .schedule(
                        new PrepareOwner(),
                        hall.getNextSiegeTime() - ClockBridge.wallMillis() - REGISTRATION_ENDS_BEFORE.toMillis(),
                        TimeUnit.MILLISECONDS);
    }

    protected void scheduleSiegeStart(long delay) {
        siegeTask = WorldPartition.loop().schedule(new SiegeStarts(), delay, TimeUnit.MILLISECONDS);
    }

    protected void scheduleSiegeEnd() {
        siegeTask = WorldPartition.loop()
                .schedule(new SiegeEnds(), hall.getSiegeTimeLeft().toMillis(), TimeUnit.MILLISECONDS);
    }

    public void cancelSiegeTask() {
        WorldPartition.assertOwner();
        if (siegeTask != null) {
            siegeTask.cancel(false);
        }
    }

    @Override
    public Calendar getSiegeDate() {
        WorldPartition.assertOwner();
        return hall.getSiegeDate();
    }

    @Override
    public boolean giveFame() {
        WorldPartition.assertOwner();
        return ConquerableHallSiegeConfig.CHS_ENABLE_FAME;
    }

    @Override
    public int getFameAmount() {
        WorldPartition.assertOwner();
        return ConquerableHallSiegeConfig.CHS_FAME_AMOUNT;
    }

    @Override
    public int getFameFrequency() {
        WorldPartition.assertOwner();
        return ConquerableHallSiegeConfig.CHS_FAME_FREQUENCY;
    }

    public Location getInnerSpawnLoc(Player player) {
        WorldPartition.assertOwner();
        return null;
    }

    public boolean canPlantFlag() {
        WorldPartition.assertOwner();
        return true;
    }

    public boolean doorIsAutoAttackable() {
        WorldPartition.assertOwner();
        return true;
    }

    protected void onSiegeStarts() {
        battle = battles.get();
    }

    protected void onSiegeEnds() {
        battle = null;
    }

    private class PrepareOwner implements Runnable {
        @Override
        public void run() {
            prepareOwner();
        }
    }

    private class SiegeStarts implements Runnable {
        @Override
        public void run() {
            startSiege();
        }
    }

    private class SiegeEnds implements Runnable {
        @Override
        public void run() {
            endSiege();
        }
    }
}

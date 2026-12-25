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
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.SiegeGuardSpawn;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SiegableHallData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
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
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.siege.SiegeNews;
import app.l2nx.highfive.siege.SiegeSides;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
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
public class ClanHallSiege<B extends HallBattle> implements Siegable {
    public static final int FORTRESS_OF_RESISTANCE = 21;
    public static final int DEVASTATED_CASTLE = 34;
    public static final int BANDIT_STRONGHOLD = 35;
    public static final int RAINBOW_SPRINGS = 62;
    public static final int BEAST_FARM = 63;
    public static final int FORTRESS_OF_DEAD = 64;

    private static final Duration REGISTRATION_ENDS_BEFORE = Duration.ofHours(1);

    /** After a start of the server, before a siege that is due: its clans have to come into the game first. */
    public static final Duration TIME_TO_GET_READY = Duration.ofMinutes(5);

    private List<Spawn> guards;
    private final InTurns turnsOfGuards = new InTurns();

    private final SiegableHall hall;
    private final HallSiegeKind kind;
    private final SiegeRegistrations registrations;
    private final Supplier<B> battles;
    /** {@code null} while no siege is under way. */
    private B battle;

    /** {@code null} until somebody has won. */
    private Clan winner;

    private ScheduledFuture<?> siegeTask;

    ClanHallSiege(SiegableHall hall, HallSiegeKind kind, SiegeRegistrations registrations, Supplier<B> battles) {
        this.hall = hall;
        this.kind = kind;
        this.registrations = registrations;
        this.battles = battles;
    }

    /** Empty while no siege is under way. */
    public Optional<B> battle() {
        WorldPartition.assertOwner();
        return Optional.ofNullable(battle);
    }

    public SiegeRegistrations registrations() {
        WorldPartition.assertOwner();
        return registrations;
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

    /** To call once, when the scripts are loaded: from then on this is the siege of the hall. */
    public void load() {
        WorldPartition.assertOwner();
        // Before the hall takes this siege: until then the stored rows answer for its attackers.
        registrations.load(CHSiegeManager.getInstance().registrationRows(hall.getId()));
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
        final boolean goesOn = hall.getSiegeTimeLeft().compareTo(kind.leastTimeToGoOn()) > 0;
        log.info(
                "Siege of {}: began at {} before the restart, {}.",
                hall.getName(),
                hall.getSiegeBeganAt(),
                goesOn ? "goes on" : "is over by now");
        final List<Integer> clans = new ArrayList<>(
                registrations.attackers().stream().map(SiegeClan::getClanId).toList());
        if (hall.getOwnerId() > 0) {
            clans.add(hall.getOwnerId());
        }
        DomainEvents.publish(SiegeNews.builder()
                .clanIds(clans)
                .messages(goesOn ? newsOfTheBeginning() : newsOfTheEnd())
                .build());
        if (goesOn) {
            // What the clans have done before the restart is not stored: the fight begins anew.
            if (kind.owner() == OwnerInSiege.KEEPS_THE_HALL) {
                enlistOwner();
                hall.updateSiegeStatus(SiegeStatus.WAITING_BATTLE);
            }
            if (kind.readyAfterRestart().isZero()) {
                start();
            } else {
                scheduleSiegeStart(kind.readyAfterRestart().toMillis());
            }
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

    public int getAttackerCount() {
        WorldPartition.assertOwner();
        return registrations.attackers().size();
    }

    /** Registers the clan as an attacker, replacing its earlier registration. */
    public void addAttacker(SiegeClan clan) {
        WorldPartition.assertOwner();
        registrations.add(clan);
    }

    public void removeAttacker(int clanId) {
        WorldPartition.assertOwner();
        final SiegeClan gone = registrations.attacker(clanId);
        if (gone != null) {
            gone.removeFlags();
        }
        registrations.remove(clanId);
        if (battle != null) {
            battle.left(clanId);
        }
    }

    public void clearAttackers() {
        WorldPartition.assertOwner();
        registrations.clear();
    }

    /**
     * The clan joins when it has paid, and both are saved together.
     *
     * @param payment says whether it was taken
     */
    public boolean joinFor(Clan clan, BooleanSupplier payment) {
        WorldPartition.assertOwner();
        return WorldPartition.writeBehind().move(() -> {
            final boolean paid = payment.getAsBoolean();
            if (paid) {
                addAttacker(new SiegeClan(clan.getId(), SiegeClanType.ATTACKER));
                WorldPartition.writeBehind().join(hall.getPersistentId());
            }
            return paid;
        });
    }

    /** The clan withdraws, and what it gets back is saved together with that. */
    public void withdraw(Clan clan, Runnable refund) {
        WorldPartition.assertOwner();
        WorldPartition.writeBehind().move(() -> {
            refund.run();
            removeAttacker(clan.getId());
            WorldPartition.writeBehind().join(hall.getPersistentId());
        });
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

        return registrations.attacker(clan.getId()) != null;
    }

    @Override
    public boolean checkIsDefender(Clan clan) {
        WorldPartition.assertOwner();
        return false;
    }

    @Override
    public SiegeClan getAttackerClan(int clanId) {
        WorldPartition.assertOwner();
        return registrations.attacker(clanId);
    }

    @Override
    public SiegeClan getAttackerClan(Clan clan) {
        WorldPartition.assertOwner();
        return getAttackerClan(clan.getId());
    }

    @Override
    public Collection<SiegeClan> getAttackerClans() {
        WorldPartition.assertOwner();
        return registrations.attackers();
    }

    @Override
    public List<Player> getAttackersInZone() {
        WorldPartition.assertOwner();
        return hall.getSiegeZone().getPlayersInside().stream()
                .filter(player -> checkIsAttacker(player.getClan()))
                .toList();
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
        return List.of();
    }

    /** It fights for its hall as one of the attackers. */
    public void enlistOwner() {
        WorldPartition.assertOwner();
        if (hall.getOwnerId() > 0) {
            registrations.add(new SiegeClan(hall.getOwnerId(), SiegeClanType.ATTACKER));
            if (kind.owner() == OwnerInSiege.LEAVES_THE_HALL) {
                hall.free();
            }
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

    /** A game master may start it early, while its own hour is still to come. */
    @Override
    public void startSiege() {
        WorldPartition.assertOwner();
        final Duration untilTheNight = kind.onlyAtNight() ? untilTheNight() : Duration.ZERO;
        if (untilTheNight.isZero()) {
            start();
            return;
        }
        cancelSiegeTask();
        // A restart until then does not lose the siege.
        hall.setNextSiegeDate(ClockBridge.wallMillis() + untilTheNight.toMillis());
        scheduleSiegeStart(untilTheNight.toMillis());
    }

    /** Zero from midnight until seven. An hour of the game is ten minutes. */
    private static Duration untilTheNight() {
        final int hour = GameTime.hour();
        return hour <= 6 ? Duration.ZERO : Duration.ofMinutes((24 - hour) * 10L);
    }

    private void start() {
        if (hall.isInSiege()) {
            return;
        }
        cancelSiegeTask();
        if (isCalledOff()) {
            return;
        }
        final Gathering gathering = kind.gathering();
        if (gathering == null) {
            begin();
            return;
        }
        gathering.begins().run();
        WorldPartition.loop()
                .schedule(() -> endGathering(gathering), gathering.time().toMillis(), TimeUnit.MILLISECONDS);
    }

    private void endGathering(Gathering gathering) {
        gathering.ends().run();
        // A game master may have started the siege twice, and a clan may have been dissolved meanwhile.
        if (hall.isInSiege() || isCalledOff()) {
            return;
        }
        hall.getZone().banishNonParticipants(this);
        MassWork.run(Kind.CROWD, () -> {
            if (!hall.isInSiege()) {
                begin();
            }
        });
    }

    private boolean isCalledOff() {
        final boolean tooFew = getAttackerCount() < kind.leastClans();
        if (tooFew) {
            cancelSiege();
        }
        return tooFew;
    }

    private void begin() {
        if (!kind.contest()) {
            openTheBattlefield();
        }
        hall.updateSiegeStatus(SiegeStatus.RUNNING);
        battle = battles.get();
        battle.begins();
        scheduleSiegeEnd();
    }

    private void openTheBattlefield() {
        hall.spawnDoor();
        loadGuards();
        spawnSiegeGuards();

        SiegeSides.begun(hall.getId(), this);
        tellMembers();
        hall.updateSiegeZone(true);
    }

    private void tellMembers() {
        final List<Player> members = new ArrayList<>();
        for (SiegeClan attacker : registrations.attackers()) {
            final Clan clan = ClanTable.getInstance().getClan(attacker.getClanId());
            if (clan != null) {
                members.addAll(clan.getOnlineMembers(0));
            }
        }
        SiegeSides.tell(members);
    }

    /** For lack of attackers: the registration for the next siege opens. */
    private void cancelSiege() {
        endBattle();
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
        if ((kind.owner() == OwnerInSiege.KEEPS_THE_HALL) && (hall.getOwnerId() > 0)) {
            hall.free();
        }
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
        registrations.attackers().forEach(SiegeClan::removeFlags);
        // Each before the zone lets it go, which waits for its turn as well.
        for (Player player : hall.getSiegeZone().getPlayersInside()) {
            MassWork.run(
                    Kind.CROWD,
                    player,
                    () -> PvpFlag.raiseFor(player, GameSettings.PVP.get().flag().afterInnocent()));
        }
        hall.updateSiegeZone(false);
        hall.updateNextSiege();
        hall.spawnDoor(false);
        hall.banishForeigners();

        SiegeSides.ended(hall.getId());
        tellMembers();

        endBattle();
        registrations.clear();

        scheduleNextSiege();
        log.info(
                "Siege of {} scheduled for {}.",
                hall.getName(),
                hall.getSiegeDate().getTime());
        hall.updateSiegeStatus(SiegeStatus.REGISTERING);
        unSpawnSiegeGuards();
    }

    /** A clan may have bought one at the auction since it registered; some sieges have no registration at all. */
    public boolean ownsAnotherHall(Clan clan) {
        WorldPartition.assertOwner();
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
    private void scheduleNextSiege() {
        siegeTask = WorldPartition.loop()
                .schedule(
                        new PrepareOwner(),
                        hall.getNextSiegeTime() - ClockBridge.wallMillis() - REGISTRATION_ENDS_BEFORE.toMillis(),
                        TimeUnit.MILLISECONDS);
    }

    private void scheduleSiegeStart(long delay) {
        siegeTask = WorldPartition.loop().schedule(new SiegeStarts(), delay, TimeUnit.MILLISECONDS);
    }

    private void scheduleSiegeEnd() {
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
        return GameSettings.CLAN_HALL_SIEGE.get().fame().enabled();
    }

    @Override
    public int getFameAmount() {
        WorldPartition.assertOwner();
        return GameSettings.CLAN_HALL_SIEGE.get().fame().amount();
    }

    @Override
    public int getFameFrequency() {
        WorldPartition.assertOwner();
        return Math.toIntExact(
                GameSettings.CLAN_HALL_SIEGE.get().fame().interval().toSeconds());
    }

    /** @return where one who has died comes back to, {@code null} for no place of the battle */
    public Location getInnerSpawnLoc(Player player) {
        WorldPartition.assertOwner();
        return battle == null ? null : battle.placeOf(player);
    }

    public boolean doorIsAutoAttackable() {
        WorldPartition.assertOwner();
        return kind.gatesCanBeAttacked();
    }

    private void endBattle() {
        if (battle != null) {
            battle.ends();
            battle = null;
        }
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

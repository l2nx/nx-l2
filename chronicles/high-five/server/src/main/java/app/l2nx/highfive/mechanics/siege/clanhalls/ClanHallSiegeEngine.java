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
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.ConquerableHallSiegeConfig;
import app.l2nx.highfive.data.holders.SiegeGuardSpawn;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.data.xml.SiegableHallData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.network.NpcStringId;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.NpcSay;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.ClanHallSiegeAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.LoggerFactory;

/**
 * @author BiggBoss
 */
@Slf4j
@SingleWriter
public abstract class ClanHallSiegeEngine extends Script implements Siegable {
    public static final int FORTRESS_RESSISTANCE = 21;
    public static final int DEVASTATED_CASTLE = 34;
    public static final int BANDIT_STRONGHOLD = 35;
    public static final int RAINBOW_SPRINGS = 62;
    public static final int BEAST_FARM = 63;
    public static final int FORTRESS_OF_DEAD = 64;

    private final Map<Integer, SiegeClan> attackers = new LinkedHashMap<>();

    private Collection<Spawn> guards;

    protected final SiegableHall hall;
    private ScheduledFuture<?> siegeTask;
    protected boolean missionAccomplished = false;

    public ClanHallSiegeEngine(int hallId) {
        hall = CHSiegeManager.getInstance().getSiegableHall(hallId);
        if (hall.getSiegeStatus() != SiegeStatus.REGISTERING) {
            throw new IllegalStateException(hall.getName() + ": clan hall siege in progress, reload after it ends");
        }
    }

    @Override
    public void onActivate() {
        WorldPartition.assertOwner();
        // Before the hall takes this siege: the attackers come from the siege it replaces, or the stored rows.
        loadAttackers();
        hall.setSiege(this);

        siegeTask = WorldPartition.loop()
                .schedule(
                        new PrepareOwner(),
                        hall.getNextSiegeTime() - ClockBridge.wallMillis() - 3600000,
                        TimeUnit.MILLISECONDS);
        log.info(
                "{} siege scheduled for {}.",
                hall.getName(),
                hall.getSiegeDate().getTime());
    }

    @Override
    public void unload(boolean removeFromList) {
        WorldPartition.assertOwner();
        cancelSiegeTask();
        super.unload(removeFromList);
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
            LoggerFactory.getLogger(getClass()).warn("Could not load siege guards!");
        }
    }

    private void spawnSiegeGuards() {
        for (Spawn guard : guards) {
            guard.init();
            if (guard.getRespawnDelay() == 0) {
                guard.stopRespawn();
            }
        }
    }

    private void unSpawnSiegeGuards() {
        if (guards != null) {
            for (Spawn guard : guards) {
                guard.stopRespawn();
                if (guard.getLastSpawn() != null) {
                    guard.getLastSpawn().deleteMe();
                }
            }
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

    public void prepareOwner() {
        WorldPartition.assertOwner();
        if (hall.getOwnerId() > 0) {
            final SiegeClan clan = new SiegeClan(hall.getOwnerId(), SiegeClanType.ATTACKER);
            attackers.put(clan.getClanId(), new SiegeClan(clan.getClanId(), SiegeClanType.ATTACKER));
        }

        hall.free();
        hall.banishForeigners();
        final SystemMessage msg = new SystemMessage(SystemMessageId.THE_REGISTRATION_TERM_FOR_S1_HAS_ENDED);
        msg.addString(getName());
        World.broadcastToAllOnlinePlayers(msg);
        hall.updateSiegeStatus(SiegeStatus.WAITING_BATTLE);

        siegeTask = WorldPartition.loop().schedule(new SiegeStarts(), 3600000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void startSiege() {
        WorldPartition.assertOwner();
        if ((attackers.isEmpty()) && (hall.getId() != 21)) // Fortress of resistance don't have attacker list.
        {
            onSiegeEnds();
            attackers.clear();
            hall.updateNextSiege();
            siegeTask = WorldPartition.loop()
                    .schedule(new PrepareOwner(), hall.getSiegeDate().getTimeInMillis(), TimeUnit.MILLISECONDS);
            hall.updateSiegeStatus(SiegeStatus.WAITING_BATTLE);
            final SystemMessage sm =
                    new SystemMessage(SystemMessageId.THE_SIEGE_OF_S1_HAS_BEEN_CANCELED_DUE_TO_LACK_OF_INTEREST);
            sm.addString(hall.getName());
            World.broadcastToAllOnlinePlayers(sm);
            return;
        }

        hall.spawnDoor();
        loadGuards();
        spawnSiegeGuards();
        hall.updateSiegeZone(true);

        final byte state = 1;
        try (ScratchBuffers.Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(attackers.values())) {
            for (SiegeClan sClan : registered) {
                final Clan clan = ClanTable.getInstance().getClan(sClan.getClanId());
                if (clan == null) {
                    continue;
                }

                for (Player pc : clan.getOnlineMembers(0)) {
                    pc.setSiegeState(state);
                    pc.broadcastUserInfo();
                    pc.setInHideoutSiege(true);
                }
            }
        }

        hall.updateSiegeStatus(SiegeStatus.RUNNING);
        onSiegeStarts();
        siegeTask = WorldPartition.loop().schedule(new SiegeEnds(), hall.getSiegeLength(), TimeUnit.MILLISECONDS);
    }

    @Override
    public void endSiege() {
        WorldPartition.assertOwner();
        final SystemMessage end = new SystemMessage(SystemMessageId.THE_S1_SIEGE_HAS_FINISHED);
        end.addString(hall.getName());
        World.broadcastToAllOnlinePlayers(end);

        final Clan winner = getWinner();
        SystemMessage finalMsg = null;
        if (missionAccomplished && (winner != null)) {
            hall.setOwner(winner);
            winner.setHideoutId(hall.getId());
            finalMsg = new SystemMessage(SystemMessageId.CLAN_S1_IS_VICTORIOUS_OVER_S2_S_CASTLE_SIEGE);
            finalMsg.addString(winner.getName());
        } else {
            finalMsg = new SystemMessage(SystemMessageId.THE_SIEGE_OF_S1_HAS_ENDED_IN_A_DRAW);
        }

        finalMsg.addString(hall.getName());
        World.broadcastToAllOnlinePlayers(finalMsg);
        missionAccomplished = false;
        hall.updateSiegeZone(false);
        hall.updateNextSiege();
        hall.spawnDoor(false);
        hall.banishForeigners();

        final byte state = 0;
        try (ScratchBuffers.Snapshot<SiegeClan> registered = ScratchBuffers.snapshot(attackers.values())) {
            for (SiegeClan sClan : registered) {
                final Clan clan = ClanTable.getInstance().getClan(sClan.getClanId());
                if (clan == null) {
                    continue;
                }

                for (Player player : clan.getOnlineMembers(0)) {
                    player.setSiegeState(state);
                    player.broadcastUserInfo();
                    player.setInHideoutSiege(false);
                }
            }
        }

        // Update pvp flag for winners when siege zone becomes inactive.
        for (Creature chr : hall.getSiegeZone().getCharactersInside()) {
            if ((chr != null) && chr.isPlayer()) {
                chr.asPlayer().startPvPFlag();
            }
        }

        attackers.clear();

        onSiegeEnds();

        siegeTask = WorldPartition.loop()
                .schedule(
                        new PrepareOwner(),
                        hall.getNextSiegeTime() - ClockBridge.wallMillis() - 3600000,
                        TimeUnit.MILLISECONDS);
        log.info(
                "Siege of {} scheduled for {}.",
                hall.getName(),
                hall.getSiegeDate().getTime());
        hall.updateSiegeStatus(SiegeStatus.REGISTERING);
        unSpawnSiegeGuards();
    }

    @Override
    public void updateSiege() {
        WorldPartition.assertOwner();
        cancelSiegeTask();
        siegeTask = WorldPartition.loop()
                .schedule(new PrepareOwner(), hall.getNextSiegeTime() - 3600000, TimeUnit.MILLISECONDS);
        log.info(
                "{} siege scheduled for {}.",
                hall.getName(),
                hall.getSiegeDate().getTime());
    }

    protected void scheduleSiegeStart(long delay) {
        siegeTask = WorldPartition.loop().schedule(new SiegeStarts(), delay, TimeUnit.MILLISECONDS);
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

    public void broadcastNpcSay(Npc npc, ChatType type, NpcStringId messageId) {
        WorldPartition.assertOwner();
        final NpcSay npcSay = new NpcSay(npc.getObjectId(), type, npc.getId(), messageId);
        final int sourceRegion = MapRegionData.getInstance().getMapRegionLocId(npc);
        for (Player pc : World.getPlayers()) {
            if ((pc != null) && (MapRegionData.getInstance().getMapRegionLocId(pc) == sourceRegion)) {
                pc.sendPacket(npcSay);
            }
        }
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

    protected void onSiegeStarts() {}

    protected void onSiegeEnds() {}

    public abstract Clan getWinner();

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

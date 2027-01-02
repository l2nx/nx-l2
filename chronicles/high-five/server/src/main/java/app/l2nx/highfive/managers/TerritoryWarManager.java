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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.TerritorySpawn;
import app.l2nx.highfive.data.holders.TerritoryTemplate;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.TerritoryData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.TerritoryWard;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.territory.TerritoryRegistrationRepository;
import app.l2nx.highfive.repository.territory.TerritoryStateRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarHeadquartersRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRuinRepository;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistrantType;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistration;
import app.l2nx.highfive.repository.territory.model.TerritoryState;
import app.l2nx.highfive.repository.territory.model.TerritoryWar;
import app.l2nx.highfive.repository.territory.model.TerritoryWar.Course;
import app.l2nx.highfive.repository.territory.model.TerritoryWarHeadquarters;
import app.l2nx.highfive.repository.territory.model.TerritoryWarRuin;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.territory.TerritoryFighters;
import app.l2nx.highfive.territory.TerritoryWarBegan;
import app.l2nx.highfive.territory.TerritoryWarEnded;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import app.l2nx.highfive.territory.WarPoint;
import app.l2nx.highfive.territory.WarPointsOfPlayers;
import app.l2nx.highfive.util.LocationUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.DependsOn;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@DependsOn("app.l2nx.highfive.clock.ClockBridgeBinding")
@SingleWriter
public class TerritoryWarManager implements Siegable {
    // The types of the NPCs in Territories.xml.
    private static final int OF_THE_TOWN = 0;
    private static final int OF_THE_FORT = 1;
    private static final int OF_THE_CASTLE = 2;

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static TerritoryWarManager instance;

    public static final Map<Integer, Integer> TERRITORY_ITEM_IDS =
            Map.of(81, 13757, 82, 13758, 83, 13759, 84, 13760, 85, 13761, 86, 13762, 87, 13763, 88, 13764, 89, 13765);

    private static final String qn = "TerritoryWarSuperClass";

    // For the coming war or the one that runs.
    private TerritoryRegistrations registered = new TerritoryRegistrations();
    // Open channel: from 20 minutes before a war to 10 after it, while others may already register for the next.
    private TerritoryRegistrations fighting;
    private final Int2ObjectMap<Territory> territoryList = new Int2ObjectLinkedOpenHashMap<>();
    // Those the running war began with, whoever owns their castles by now.
    private List<Territory> atWar = List.of();

    private final Set<TerritoryWard> allTerritoryWards = new ObjectLinkedOpenHashSet<>();

    private final Map<Clan, SiegeFlag> clanFlags = new LinkedHashMap<>();
    protected Calendar twStart = ClockBridge.calendar();

    protected boolean registrationOver = true;

    boolean twInProgress = false;
    protected ScheduledFuture<?> scheduledStartTWTask = null;
    protected ScheduledFuture<?> scheduledEndTWTask = null;
    protected ScheduledFuture<?> scheduledRewardOnlineTask = null;

    private final TerritoryRegistrationRepository registrationRepository;
    private final TerritoryStateRepository stateRepository;
    private final TerritoryWarRepository warRepository;
    private final TerritoryWarRuinRepository ruinRepository;
    private final TerritoryWarHeadquartersRepository headquartersRepository;
    // Null when the server did not go down in a war, or the war stands again.
    private InterruptedWar interrupted;
    // The war that runs, or the last one; null before the first.
    private Instant lastWar;
    // Null until it is planned.
    private Instant nextWar;
    private final JdbcAggregateOperations template;
    private final TerritoryWarSettings settings;

    public TerritoryWarManager(
            TerritoryRegistrationRepository registrationRepository,
            TerritoryStateRepository stateRepository,
            TerritoryWarRepository warRepository,
            TerritoryWarRuinRepository ruinRepository,
            TerritoryWarHeadquartersRepository headquartersRepository,
            JdbcAggregateOperations template,
            TerritoryWarSettings settings) {
        this.registrationRepository = registrationRepository;
        this.stateRepository = stateRepository;
        this.warRepository = warRepository;
        this.ruinRepository = ruinRepository;
        this.headquartersRepository = headquartersRepository;
        this.template = template;
        this.settings = settings;
        instance = this;
    }

    public int getRegisteredTerritoryId(Player player) {
        WorldPartition.assertOwner();
        if ((fighting == null) || (player == null) || !TerritoryFighters.admit(player)) {
            return 0;
        }

        final Clan clan = player.getClan();
        if (clan != null) {
            if (clan.getCastleId() > 0) {
                return clan.getCastleId() + 80;
            }

            final int castleId = fighting.castleOf(clan);
            if (castleId > 0) {
                return castleId + 80;
            }
        }

        final int castleId = fighting.castleOfMercenary(player.getObjectId());
        return castleId == 0 ? 0 : castleId + 80;
    }

    public boolean isAllyField(Player player, int fieldId) {
        WorldPartition.assertOwner();
        final int territoryId = getRegisteredTerritoryId(player);
        if (territoryId == 0) {
            return false;
        }
        final int castleId = territoryId - 80;
        final Territory territory = territoryList.get(castleId);
        return (castleId == fieldId) || ((fieldId > 100) && (territory != null) && (territory.getFortId() == fieldId));
    }

    public boolean checkIsRegistered(int castleId, Clan clan) {
        WorldPartition.assertOwner();
        if (clan == null) {
            return false;
        }

        if (clan.getCastleId() > 0) {
            return (castleId == -1 ? true : (clan.getCastleId() == castleId));
        }

        final int registeredFor = registered.castleOf(clan);
        return castleId == -1 ? registeredFor > 0 : registeredFor == castleId;
    }

    public boolean checkIsRegistered(int castleId, int objId) {
        WorldPartition.assertOwner();
        final int registeredFor = registered.castleOfMercenary(objId);
        return castleId == -1 ? registeredFor > 0 : registeredFor == castleId;
    }

    public Territory getTerritory(int castleId) {
        WorldPartition.assertOwner();
        return territoryList.get(castleId);
    }

    public List<Territory> getAllTerritories() {
        WorldPartition.assertOwner();
        final List<Territory> ret = new ArrayList<>();
        for (Territory t : territoryList.values()) {
            if (t.getOwnerClan() != null) {
                ret.add(t);
            }
        }

        return ret;
    }

    /** A read-only copy. */
    public List<Clan> getRegisteredClans(int castleId) {
        WorldPartition.assertOwner();
        return registered.clansOf(castleId);
    }

    /** A read-only copy. */
    public List<Integer> getRegisteredMercenaries(int castleId) {
        WorldPartition.assertOwner();
        return registered.mercenariesOf(castleId);
    }

    public long getTWStartTimeInMillis() {
        WorldPartition.assertOwner();
        return twStart.getTimeInMillis();
    }

    public Calendar getTWStart() {
        WorldPartition.assertOwner();
        return (Calendar) twStart.clone();
    }

    /** While a war runs, the date of the next one; the beginning of the running war when none is planned. */
    public Instant getPlannedStart() {
        WorldPartition.assertOwner();
        return nextWar == null ? twStart.toInstant() : nextWar;
    }

    public Collection<TerritoryWard> getAllTerritoryWards() {
        WorldPartition.assertOwner();
        return List.copyOf(allTerritoryWards);
    }

    public boolean isRegistrationOver() {
        WorldPartition.assertOwner();
        return registrationOver;
    }

    public int getMinTwBadgeForNobless() {
        WorldPartition.assertOwner();
        return settings.badges().noblesse();
    }

    public int getMinTwBadgeForStriders() {
        WorldPartition.assertOwner();
        return settings.badges().strider();
    }

    public int getMinTwBadgeForBigStrider() {
        WorldPartition.assertOwner();
        return settings.badges().guardianStrider();
    }

    public Duration getWarLength() {
        WorldPartition.assertOwner();
        return settings.length();
    }

    public boolean canPlayerWithWardBeKilledInPeaceZone() {
        WorldPartition.assertOwner();
        return settings.wardCarrierVulnerableInPeaceZone();
    }

    public void setTWStartTimeInMillis(long time) {
        WorldPartition.assertOwner();
        twStart.setTimeInMillis(time);
        if (twInProgress) {
            if (scheduledEndTWTask != null) {
                scheduledEndTWTask.cancel(false);
            }

            scheduledEndTWTask = WorldPartition.loop().schedule(new ScheduleEndTWTask(), 1000, TimeUnit.MILLISECONDS);
        } else {
            if (scheduledStartTWTask != null) {
                scheduledStartTWTask.cancel(false);
            }

            scheduledStartTWTask =
                    WorldPartition.loop().schedule(new ScheduleStartTWTask(), 1000, TimeUnit.MILLISECONDS);
        }
    }

    public boolean isTWChannelOpen() {
        WorldPartition.assertOwner();
        return fighting != null;
    }

    public void registerClan(int castleId, Clan clan) {
        WorldPartition.assertOwner();
        if (clan != null) {
            registered.register(castleId, clan);
        }
    }

    public void registerMerc(int castleId, Player player) {
        WorldPartition.assertOwner();
        if ((player != null) && TerritoryFighters.admit(player)) {
            registered.registerMercenary(castleId, player.getObjectId());
        }
    }

    public void removeClan(int castleId, Clan clan) {
        WorldPartition.assertOwner();
        if (clan != null) {
            registered.remove(castleId, clan);
        }
    }

    public void removeMerc(int castleId, Player player) {
        WorldPartition.assertOwner();
        if (player != null) {
            registered.removeMercenary(castleId, player.getObjectId());
        }
    }

    public boolean isTWInProgress() {
        WorldPartition.assertOwner();
        return twInProgress;
    }

    public void territoryCatapultDestroyed(int castleId) {
        WorldPartition.assertOwner();
        if (territoryList.get(castleId) != null) {
            territoryList.get(castleId).catapultDestroyed = true;
            territoryList.get(castleId).sendNpcsAway(OF_THE_CASTLE);
        }

        final Castle castle = CastleManager.getInstance().getCastleById(castleId);
        if (!castle.getSiege().isUnderWay()) {
            castle.getDoors().forEach(Doors::open);
        }
    }

    public Npc addTerritoryWard(int territoryId, int newOwnerId, int oldOwnerId, boolean broadcastMessage) {
        WorldPartition.assertOwner();
        Npc ret = null;
        final Territory terNew = territoryList.get(newOwnerId);
        if (terNew != null) {
            final TerritoryNPCSpawn ward = terNew.getFreeWardSpawnPlace();
            if (ward != null) {
                ward.id = territoryId;
                ret = spawnNPC(36491 + territoryId, ward.getLocation());
                ward.setNPC(ret);
                if (!twInProgress && !settings.wardsStandBetweenWars()) {
                    ret.decayMe();
                }

                renewSkills(terNew, newOwnerId);
            }

            final Territory terOld = territoryList.get(oldOwnerId);
            if (terOld != null) {
                terOld.removeWard(territoryId);
                if (broadcastMessage) {
                    announceCapture(terNew, territoryId);
                }

                renewSkills(terOld, oldOwnerId);
            }
        } else {
            log.warn("Missing territory for new Ward owner: {};{}", newOwnerId, territoryId);
        }

        return ret;
    }

    private void announceCapture(Territory captor, int wardId) {
        final MessageShownBuilder sm =
                MessageShown.builder(MessageKey.CLAN_S1_HAS_SUCCEEDED_IN_CAPTURING_S2_S_TERRITORY_WARD);
        // A territory can lose its clan in the middle of a war.
        if (captor.getOwnerClan() == null) {
            sm.residence(captor.getTerritoryId());
        } else {
            sm.text(captor.getOwnerClan().getName());
        }
        sm.residence(wardId);
        announceToParticipants(sm.build(), 135000, 13500);
    }

    /** Which skills the castle gives depends on the wards its territory holds. */
    private static void renewSkills(Territory territory, int castleId) {
        if (territory.getOwnerClan() == null) {
            return;
        }
        final Castle castle = CastleManager.getInstance().getCastleById(castleId);
        for (Player member : territory.getOwnerClan().getOnlineMembers(0)) {
            // Who plays an Olympiad game gets them after it.
            if (!OlympiadMatches.isInArena(member)) {
                castle.giveResidentialSkills(member);
            }
        }
    }

    public SiegeFlag getHQForClan(Clan clan) {
        WorldPartition.assertOwner();
        if (clan.getCastleId() > 0) {
            return territoryList.get(clan.getCastleId()).getHQ();
        }

        return null;
    }

    public SiegeFlag getHQForTerritory(int territoryId) {
        WorldPartition.assertOwner();
        return territoryList.get(territoryId - 80).getHQ();
    }

    public void setHQForClan(Clan clan, SiegeFlag hq) {
        WorldPartition.assertOwner();
        if (clan.getCastleId() > 0) {
            territoryList.get(clan.getCastleId()).setHQ(hq);
        }
    }

    public void addClanFlag(Clan clan, SiegeFlag flag) {
        WorldPartition.assertOwner();
        final SiegeFlag older = clanFlags.put(clan, flag);
        if (older != null) {
            older.deleteMe();
        }
    }

    public SiegeFlag getFlagForClan(Clan clan) {
        WorldPartition.assertOwner();
        return clanFlags.get(clan);
    }

    public void removeClanFlag(Clan clan, SiegeFlag flag) {
        WorldPartition.assertOwner();
        clanFlags.remove(clan, flag);
        // Else a game master could revive the body into one unknown to the war.
        flag.deleteMe();
        // Not by the castle of the clan: it can be lost in the war.
        for (Territory territory : territoryList.values()) {
            if (territory.getHQ() == flag) {
                territory.setHQ(null);
            }
        }
    }

    public TerritoryWard getTerritoryWard(int territoryId) {
        WorldPartition.assertOwner();
        for (TerritoryWard twWard : allTerritoryWards) {
            if (twWard.getTerritoryId() == territoryId) {
                return twWard;
            }
        }

        return null;
    }

    public TerritoryWard getTerritoryWard(Player player) {
        WorldPartition.assertOwner();
        for (TerritoryWard twWard : allTerritoryWards) {
            if (twWard.getPlayerId() == player.getObjectId()) {
                return twWard;
            }
        }

        return null;
    }

    public void dropCombatFlag(Player player, boolean isKilled, boolean isSpawnBack) {
        WorldPartition.assertOwner();
        try (Snapshot<TerritoryWard> wards = ScratchBuffers.snapshot(allTerritoryWards)) {
            for (TerritoryWard twWard : wards) {
                if (!allTerritoryWards.contains(twWard) || (twWard.getPlayerId() != player.getObjectId())) {
                    continue;
                }

                twWard.dropIt();
                if (twInProgress) {
                    if (isKilled) {
                        twWard.spawnMe();
                    } else if (isSpawnBack) {
                        twWard.spawnBack();
                    } else {
                        putBackToItsPlace(twWard);
                    }
                }

                if (isKilled) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_CHARACTER_THAT_ACQUIRED_S1_S_WARD_HAS_BEEN_KILLED);
                    sm.text(twWard.getNpc().getName().replace(" Ward", ""));
                    announceToParticipants(sm.build(), 0, 0);
                }
            }
        }
    }

    private void putBackToItsPlace(TerritoryWard ward) {
        for (TerritoryNPCSpawn place :
                territoryList.get(ward.getOwnerCastleId()).getOwnedWard()) {
            if (place.getId() == ward.getTerritoryId()) {
                place.setNPC(place.getNpc().getSpawn().doSpawn(false));
                ward.unSpawnMe();
                ward.setNpc(place.getNpc());
            }
        }
    }

    public void bringWardHome(Player carrier, Npc outpost) {
        WorldPartition.assertOwner();
        final int territoryId = getRegisteredTerritoryId(carrier);
        // A clan can lose its castle while one of it carries a ward.
        if (territoryId == 0) {
            carrier.tell(MessageKey.INVALID_TARGET);
            return;
        }

        final TerritoryWard ward = getTerritoryWard(carrier);
        if ((getHQForTerritory(territoryId) != outpost) || (ward == null)) {
            return;
        }

        final int castleId = territoryId - 80;
        if (ward.getOwnerCastleId() == castleId) {
            putBackToItsPlace(ward);
            return;
        }

        ward.unSpawnMe();
        ward.setNpc(addTerritoryWard(ward.getTerritoryId(), castleId, ward.getOwnerCastleId(), true));
        ward.setOwnerCastleId(castleId);
        territoryList.get(castleId).getQuestDone()[1]++;
    }

    public void countFallen(Player killer, int territoryId) {
        WorldPartition.assertOwner();
        final int ofTheKiller = getRegisteredTerritoryId(killer);
        if ((ofTheKiller != 0) && (ofTheKiller != territoryId)) {
            territoryList.get(ofTheKiller - 80).getQuestDone()[0]++;
        }
    }

    /** Only for who fights. */
    public void givePoint(Player player, WarPoint point) {
        WorldPartition.assertOwner();
        WarPointsOfPlayers.add(player, lastWar(), getRegisteredTerritoryId(player), point);
    }

    private Instant lastWar() {
        return lastWar == null ? Instant.EPOCH : lastWar;
    }

    public void giveTWQuestPoint(Player player) {
        WorldPartition.assertOwner();
        WarPointsOfPlayers.add(player, lastWar(), getRegisteredTerritoryId(player), WarPoint.QUEST);
    }

    public void giveTWPoint(Player killer, int victimSide, int type) {
        WorldPartition.assertOwner();
        if (victimSide == 0) {
            return;
        }

        if ((killer.getParty() != null) && (type < 5)) {
            try (Snapshot<Player> members = ScratchBuffers.empty()) {
                killer.getParty().collectMembers(members);
                for (Player pl : members) {
                    final int territoryId = getRegisteredTerritoryId(pl);
                    if ((territoryId == victimSide)
                            || (territoryId == 0)
                            || !LocationUtil.checkIfInRange(2000, killer, pl, false)) {
                        continue;
                    }

                    addPoint(pl, territoryId, type);
                }
            }
        } else {
            final int territoryId = getRegisteredTerritoryId(killer);
            if ((territoryId == victimSide) || (territoryId == 0)) {
                return;
            }

            addPoint(killer, territoryId, type);
        }
    }

    private void addPoint(Player player, int territoryId, int type) {
        WarPointsOfPlayers.add(
                player,
                lastWar(),
                territoryId,
                switch (type) {
                    case 1 -> WarPoint.PLAYER_KILL;
                    case 3 -> WarPoint.NPC_KILL;
                    case 4 -> WarPoint.CATAPULT_KILL;
                    case 5 -> WarPoint.WARD;
                    case 6 -> WarPoint.MINUTE_IN_THE_GAME;
                    default -> throw new IllegalArgumentException("No point of the type " + type);
                });
    }

    /** @return {@code {territory, badges}}; territory 0 means there is nothing to reward */
    public int[] calcReward(Player player) {
        WorldPartition.assertOwner();
        final int territoryId = WarPointsOfPlayers.territoryOf(player, lastWar());
        final int own = WarPointsOfPlayers.badgesOf(player, lastWar());
        if ((territoryId == 0) || (own == 0)) {
            return new int[] {territoryId, 0};
        }

        final Territory territory = territoryList.get(territoryId - 80);
        return new int[] {
            territoryId,
            own
                    + Math.min(territory.getQuestDone()[0], 10)
                    + territory.getQuestDone()[1]
                    + territory.getOwnedWardIds().size()
        };
    }

    public Npc spawnNPC(int npcId, Location loc) {
        WorldPartition.assertOwner();
        try {
            final Spawn spawnDat = new Spawn(npcId);
            spawnDat.setAmount(1);
            spawnDat.setXYZ(loc);
            spawnDat.setHeading(loc.getHeading());
            spawnDat.stopRespawn();
            return spawnDat.doSpawn(false);
        } catch (Exception e) {
            log.warn("{}", e.getMessage(), e);
        }

        return null;
    }

    public List<TerritoryWar> warRows() {
        WorldPartition.assertOwner();
        final List<TerritoryWar> rows = new ArrayList<>();
        if (lastWar != null) {
            final boolean underWay = twInProgress || (interrupted != null);
            rows.add(TerritoryWar.builder()
                    .beginsAt(lastWar)
                    .course(underWay ? Course.UNDER_WAY : Course.OVER)
                    .build());
        }
        if ((nextWar != null) && !nextWar.equals(lastWar)) {
            rows.add(TerritoryWar.builder()
                    .beginsAt(nextWar)
                    .course(Course.PLANNED)
                    .build());
        }
        return rows;
    }

    public List<TerritoryWarRuin> ruinRows() {
        WorldPartition.assertOwner();
        if (interrupted != null) {
            return interrupted.ruins();
        }
        return twInProgress
                ? territoryList.values().stream()
                        .flatMap(TerritoryWarManager::gatesOf)
                        .filter(Door::isDead)
                        .map(door ->
                                TerritoryWarRuin.builder().doorId(door.getId()).build())
                        .toList()
                : List.of();
    }

    public List<TerritoryWarHeadquarters> headquartersRows() {
        WorldPartition.assertOwner();
        if (interrupted != null) {
            return interrupted.headquarters();
        }
        if (!twInProgress) {
            return List.of();
        }
        final List<TerritoryWarHeadquarters> rows = new ArrayList<>();
        clanFlags.forEach((clan, flag) -> rows.add(row(clan, flag, false)));
        for (Territory territory : territoryList.values()) {
            if ((territory.getHQ() != null) && (territory.getOwnerClan() != null)) {
                rows.add(row(territory.getOwnerClan(), territory.getHQ(), true));
            }
        }
        return rows;
    }

    private static TerritoryWarHeadquarters row(Clan clan, SiegeFlag flag, boolean outpost) {
        return TerritoryWarHeadquarters.builder()
                .id(new TerritoryWarHeadquarters.Key(clan.getPersistentId(), outpost))
                .x(flag.getX())
                .y(flag.getY())
                .z(flag.getZ())
                .heading(flag.getHeading())
                .build();
    }

    private static Castle castleOf(Territory territory) {
        return CastleManager.getInstance().getCastleById(territory.getCastleId());
    }

    private static Fort fortOf(Territory territory) {
        return FortManager.getInstance().getFortById(territory.getFortId());
    }

    /** Those of a castle or a fort in its own siege are not of the war. */
    private static Stream<Door> gatesOf(Territory territory) {
        final Castle castle = castleOf(territory);
        final Fort fort = fortOf(territory);
        return Stream.concat(
                Stream.of(castle).filter(own -> !own.getSiege().isUnderWay()).flatMap(own -> own.getDoors().stream()),
                Stream.ofNullable(fort)
                        .filter(own -> !own.getSiege().isUnderWay())
                        .flatMap(own -> own.getDoors().stream()));
    }

    /** A mercenary whose character is no longer stored has no row. */
    public List<TerritoryRegistration> registrationRows() {
        WorldPartition.assertOwner();
        final List<TerritoryRegistration> rows = new ArrayList<>();
        for (Clan clan : registered.clans()) {
            rows.add(registration(registered.castleOf(clan), clan.getPersistentId(), TerritoryRegistrantType.CLAN));
        }
        for (int objectId : registered.mercenaries()) {
            IdManager.getInstance()
                    .findId(objectId)
                    .ifPresent(id -> rows.add(registration(
                            registered.castleOfMercenary(objectId), id, TerritoryRegistrantType.MERCENARY)));
        }
        return rows;
    }

    private static TerritoryRegistration registration(int castleId, UUID registrantId, TerritoryRegistrantType type) {
        return new TerritoryRegistration(new TerritoryRegistration.Key(castleId, registrantId), type);
    }

    public List<TerritoryState> stateRows() {
        WorldPartition.assertOwner();
        final List<TerritoryState> rows = new ArrayList<>(territoryList.size());
        territoryList
                .values()
                .forEach(territory -> rows.add(TerritoryState.builder()
                        .territoryId(territory.getTerritoryId())
                        .ownedWardTerritoryIds(territory.getOwnedWardIds())
                        .npcKillCount(territory.getQuestDone()[0])
                        .capturedWardCount(territory.getQuestDone()[1])
                        .catapultDestroyed(territory.catapultDestroyed)
                        .build()));
        return rows;
    }

    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        for (TerritoryTemplate template : TerritoryData.getInstance().getTerritories()) {
            final int castleId = template.castleId();
            final Territory territory = territoryList.computeIfAbsent(castleId, k -> new Territory(castleId));
            territory.fortId = template.fortId();
            for (TerritorySpawn spawn : template.spawns()) {
                final Location loc = spawn.spawnPoint().toLocation();
                switch (spawn.type()) {
                    case OF_THE_TOWN:
                    case OF_THE_FORT:
                    case OF_THE_CASTLE: {
                        territory
                                .getSpawnList()
                                .add(new TerritoryNPCSpawn(castleId, loc, spawn.npcId(), spawn.type(), null));
                        break;
                    }
                    case 3: {
                        territory.addWardSpawnPlace(loc);
                        break;
                    }
                    default: {
                        log.warn("Unknown npc type {} in territory {}", spawn.type(), template.id());
                    }
                }
            }
        }

        final List<TerritoryState> storedStates = stateRepository.findAll();
        for (TerritoryState state : storedStates) {
            final Territory territory = territoryList.get(state.territoryId() - 80);
            territory.getQuestDone()[0] = state.npcKillCount();
            territory.getQuestDone()[1] = state.capturedWardCount();
            territory.catapultDestroyed = state.catapultDestroyed();
        }

        final Map<Integer, List<Integer>> storedWards = storedStates.stream()
                .collect(Collectors.toMap(TerritoryState::territoryId, TerritoryState::ownedWardTerritoryIds));

        for (Territory t : territoryList.values()) {
            final int castleId = t.getCastleId();
            final int ownerId = castleOf(t).getOwnerId();
            if (ownerId > 0) {
                t.setOwnerClan(ClanTable.getInstance().getClan(ownerId));
            }

            // A territory without a stored state still holds its own ward.
            for (int wardId : storedWards.getOrDefault(t.getTerritoryId(), List.of(t.getTerritoryId()))) {
                if (wardId > 0) {
                    addTerritoryWard(wardId, castleId, 0, false);
                }
            }
        }

        final List<TerritoryRegistration> registrations = registrationRepository.findAll();
        for (TerritoryRegistration registration : registrations) {
            final int castleId = registration.id().castleId();
            final int registeredId =
                    IdManager.getInstance().handleOf(registration.id().registrantId());
            if (registration.registrantType() == TerritoryRegistrantType.CLAN) {
                final Clan clan = ClanTable.getInstance().getClan(registeredId);
                if (clan != null) {
                    registered.register(castleId, clan);
                }
            } else {
                registered.registerMercenary(castleId, registeredId);
            }
        }

        final List<TerritoryWar> wars = warRepository.findAll();
        final List<TerritoryWarRuin> ruins = ruinRepository.findAll();
        final List<TerritoryWarHeadquarters> headquarters = headquartersRepository.findAll();
        for (TerritoryWar war : wars) {
            switch (war.course()) {
                case PLANNED -> nextWar = war.beginsAt();
                case OVER -> lastWar = war.beginsAt();
                case UNDER_WAY -> {
                    lastWar = war.beginsAt();
                    interrupted = InterruptedWar.builder()
                            .ruins(ruins)
                            .headquarters(headquarters)
                            .build();
                }
            }
        }

        WorldPartition.writeBehind()
                .register(new TerritoryWarAggregate(
                        AggregateIds.named(TerritoryWarAggregate.TYPE),
                        List.of(
                                AggregatePart.keyed(
                                        "territory_states",
                                        storedStates,
                                        this::stateRows,
                                        TerritoryState::territoryId,
                                        new TemplatePartWriter<>(template),
                                        stateRepository::findAll),
                                AggregatePart.keyed(
                                        "territory_registrations",
                                        registrations,
                                        this::registrationRows,
                                        TerritoryRegistration::id,
                                        new TemplatePartWriter<>(template),
                                        registrationRepository::findAll),
                                AggregatePart.keyed(
                                        "territory_wars",
                                        wars,
                                        this::warRows,
                                        TerritoryWar::beginsAt,
                                        new TemplatePartWriter<>(template),
                                        warRepository::findAll),
                                AggregatePart.keyed(
                                        "territory_war_ruins",
                                        ruins,
                                        this::ruinRows,
                                        TerritoryWarRuin::doorId,
                                        new TemplatePartWriter<>(template),
                                        ruinRepository::findAll),
                                AggregatePart.keyed(
                                        "territory_war_headquarters",
                                        headquarters,
                                        this::headquartersRows,
                                        TerritoryWarHeadquarters::id,
                                        new TemplatePartWriter<>(template),
                                        headquartersRepository::findAll))));
    }

    protected void startTerritoryWar() {
        if (territoryList == null) {
            log.warn("TerritoryList is NULL!");
            return;
        }

        final List<Territory> activeTerritoryList = new ArrayList<>();
        for (Territory t : territoryList.values()) {
            final Castle castle = castleOf(t);
            if (castle != null) {
                if (castle.getOwnerId() > 0) {
                    activeTerritoryList.add(t);
                }
            } else {
                log.warn("Castle missing! CastleId: {}", t.getCastleId());
            }
        }

        final InterruptedWar goesOn = interrupted;
        interrupted = null;
        if ((goesOn == null) && (activeTerritoryList.size() < 2)) {
            return;
        }

        atWar = activeTerritoryList;
        twInProgress = true;
        SiegeSides.territoryWarBegun(this);
        tellFighters();

        for (Territory t : activeTerritoryList) {
            final Castle castle = castleOf(t);
            final Fort fort = fortOf(t);

            // One in the middle of its own siege stays out of the war, whose end that siege would not survive.
            if (castle == null) {
                log.warn("Castle missing! CastleId: {}", t.getCastleId());
            } else if (!castle.getSiege().isUnderWay()) {
                t.bringNpcs(OF_THE_CASTLE);
                castle.spawnDoor();
                castle.getZone().setSiegeInstance(this);
                castle.getZone().setActive(true);
                castle.getZone().updateZoneStatusForCharactersInside();
            }

            if (fort == null) {
                log.warn("Fort missing! FortId: {}", t.getFortId());
            } else if (!fort.getSiege().isUnderWay()) {
                t.bringNpcs(OF_THE_FORT);
                fort.resetDoors();
                fort.getZone().setSiegeInstance(this);
                fort.getZone().setActive(true);
                fort.getZone().updateZoneStatusForCharactersInside();
            }

            if (goesOn == null) {
                t.getQuestDone()[0] = 0; // killed npc
                t.getQuestDone()[1] = 0; // captured wards
                t.catapultDestroyed = false;
            }
        }
        territoryList.values().forEach(this::bringWards);

        // Points are keyed by this date: a new one voids all of them, a resumed war keeps its own.
        lastWar = twStart.toInstant();

        if (goesOn != null) {
            restore(goesOn);
        } else if (settings.wardsGoHomeAtTheStart()) {
            try (Snapshot<TerritoryWard> wards = ScratchBuffers.snapshot(allTerritoryWards)) {
                for (TerritoryWard ward : wards) {
                    if (allTerritoryWards.contains(ward) && (ward.getOwnerCastleId() != (ward.getTerritoryId() - 80))) {
                        ward.unSpawnMe();
                        ward.setNpc(addTerritoryWard(
                                ward.getTerritoryId(), ward.getTerritoryId() - 80, ward.getOwnerCastleId(), false));
                        ward.setOwnerCastleId(ward.getTerritoryId() - 80);
                    }
                }
            }
        }

        World.broadcastToAllOnlinePlayers(MessageShown.of(MessageKey.TERRITORY_WAR_HAS_BEGUN));
    }

    private void bringWards(Territory territory) {
        for (TerritoryNPCSpawn ward : territory.getOwnedWard()) {
            if (ward.getNpc() == null) {
                continue;
            }
            if (!ward.getNpc().isSpawned()) {
                if (territory.getOwnerClan() == null) {
                    continue;
                }
                ward.setNPC(ward.getNpc().getSpawn().doSpawn(false));
            }

            allTerritoryWards.add(new TerritoryWard(
                    ward.getId(),
                    ward.getLocation().getX(),
                    ward.getLocation().getY(),
                    ward.getLocation().getZ(),
                    0,
                    ward.getId() + 13479,
                    territory.getCastleId(),
                    ward.getNpc()));
        }
    }

    /**
     * Damage is not stored: what had fallen falls again, what was only damaged is whole. A territory that lost its owner
     * before the restart is left out: the end of the war would not repair its castle.
     */
    private void restore(InterruptedWar war) {
        final Set<Integer> fallen =
                war.ruins().stream().map(TerritoryWarRuin::doorId).collect(Collectors.toSet());
        for (Territory territory : atWar) {
            gatesOf(territory).filter(door -> fallen.contains(door.getId())).forEach(Door::destroy);
            if (territory.catapultDestroyed) {
                territoryCatapultDestroyed(territory.getCastleId());
            }
        }
        for (TerritoryWarHeadquarters headquarters : war.headquarters()) {
            final Clan clan = ClanTable.getInstance()
                    .getClan(IdManager.getInstance().handleOf(headquarters.id().clanId()));
            if (clan == null) {
                continue;
            }
            final boolean outpost = headquarters.id().outpost();
            final SiegeFlag flag = SiegeFlag.standInWar(clan, outpost, headquarters);
            if (outpost) {
                setHQForClan(clan, flag);
            } else {
                addClanFlag(clan, flag);
            }
        }
    }

    /** For the server start: takes up the war it went down in or one still within its time, else plans the next. */
    public void takeUp() {
        WorldPartition.assertOwner();
        if (interrupted != null) {
            final long began = lastWar.toEpochMilli();
            log.info(
                    "Territory war: began at {} before the restart, {}.",
                    lastWar,
                    isUnderWay(began) ? "goes on" : "is over by now");
            if (isUnderWay(began)) {
                setTWStartTimeInMillis(began);
            } else {
                twStart.setTimeInMillis(began);
                WorldPartition.loop().schedule(this::endMissed, 1000, TimeUnit.MILLISECONDS);
            }
        } else if ((nextWar != null) && isUnderWay(nextWar.toEpochMilli())) {
            // The server was down at its hour: it begins late and ends at its time.
            setTWStartTimeInMillis(nextWar.toEpochMilli());
        } else if ((nextWar != null) && isOver(nextWar.toEpochMilli())) {
            planTheNextWar();
        } else {
            setNextTWDate();
        }
    }

    private boolean isUnderWay(long begin) {
        final long now = ClockBridge.wallMillis();
        return (begin <= now) && (now < (begin + settings.length().toMillis()));
    }

    private boolean isOver(long begin) {
        return (begin + settings.length().toMillis()) <= ClockBridge.wallMillis();
    }

    private void endMissed() {
        interrupted = null;
        fighting = registered;
        endTerritoryWar();
    }

    protected void endTerritoryWar() {
        WorldPartition.loop().schedule(new closeTerritoryChannelTask(), 600000, TimeUnit.MILLISECONDS);
        // One save: a server that dies in it does not take up a war that is over, nor keep its registrations.
        WorldPartition.writeBehind().move(() -> {
            WorldPartition.writeBehind().join(AggregateIds.named(TerritoryWarAggregate.TYPE));
            end();
        });
    }

    private void end() {
        twInProgress = false;
        SiegeSides.territoryWarEnded();
        if (territoryList == null) {
            log.warn("TerritoryList is NULL!");
            return;
        }

        tellFighters();

        try (Snapshot<TerritoryWard> wards = ScratchBuffers.snapshot(allTerritoryWards)) {
            for (TerritoryWard twWard : wards) {
                if (allTerritoryWards.remove(twWard)) {
                    twWard.unSpawnMe();
                }
            }
        }

        for (Territory t : atWar) {
            final Castle castle = castleOf(t);
            final Fort fort = fortOf(t);
            t.sendNpcsAway(OF_THE_CASTLE);
            t.sendNpcsAway(OF_THE_FORT);

            // Its own siege can have begun in the middle of the war.
            if (castle == null) {
                log.warn("Castle missing! CastleId: {}", t.getCastleId());
            } else if (!castle.getSiege().isUnderWay()) {
                castle.spawnDoor();
                castle.getZone().setActive(false);
                castle.getZone().updateZoneStatusForCharactersInside();
                castle.getZone().setSiegeInstance(null);
            } else {
                leaveToItsOwnSiege(castle.getZone());
            }

            if (fort == null) {
                log.warn("Fort missing! FortId: {}", t.getFortId());
            } else if (!fort.getSiege().isUnderWay()) {
                fort.resetDoors();
                fort.getZone().setActive(false);
                fort.getZone().updateZoneStatusForCharactersInside();
                fort.getZone().setSiegeInstance(null);
            } else {
                leaveToItsOwnSiege(fort.getZone());
            }
        }
        atWar = List.of();

        // A clan that got its castle in the war may have a headquarters and wards too.
        for (Territory t : territoryList.values()) {
            if (t.getHQ() != null) {
                t.getHQ().deleteMe();
                t.setHQ(null);
            }

            for (TerritoryNPCSpawn ward : t.getOwnedWard()) {
                if (ward.getNpc() != null) {
                    if (!ward.getNpc().isSpawned() && settings.wardsStandBetweenWars()) {
                        ward.setNPC(ward.getNpc().getSpawn().doSpawn(false));
                    } else if (ward.getNpc().isSpawned() && !settings.wardsStandBetweenWars()) {
                        ward.getNpc().decayMe();
                    }
                }
            }
        }

        for (SiegeFlag flag : clanFlags.values()) {
            flag.deleteMe();
        }

        clanFlags.clear();

        planTheNextWar();
        World.broadcastToAllOnlinePlayers(MessageShown.of(MessageKey.TERRITORY_WAR_HAS_ENDED));
    }

    /** Whoever stands there has had the side of the war until now. */
    private static void leaveToItsOwnSiege(SiegeZone zone) {
        for (Player player : zone.getPlayersInside()) {
            MassWork.run(Kind.CROWD, () -> SiegeSides.sideChanged(player));
        }
    }

    private void planTheNextWar() {
        registered = new TerritoryRegistrations();
        setNextTWDate();
    }

    public void setNextTWDate() {
        WorldPartition.assertOwner();
        final Calendar cal = ClockBridge.calendar();
        if ((nextWar != null) && (nextWar.toEpochMilli() > ClockBridge.wallMillis())) {
            cal.setTimeInMillis(nextWar.toEpochMilli());
        } else {
            if (cal.before(ClockBridge.calendar())) {
                cal.setTimeInMillis(ClockBridge.wallMillis());
            }

            final boolean hasOwnedCastle = CastleManager.getInstance().hasOwnedCastle();
            cal.set(Calendar.DAY_OF_WEEK, hasOwnedCastle ? Calendar.SATURDAY : Calendar.SUNDAY);
            cal.set(Calendar.HOUR_OF_DAY, hasOwnedCastle ? 20 : 22);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (!cal.after(ClockBridge.calendar())) {
                cal.add(Calendar.WEEK_OF_YEAR, 2);
            }
        }

        planWar(cal.getTimeInMillis());
    }

    public void planWar(long time) {
        WorldPartition.assertOwner();
        nextWar = Instant.ofEpochMilli(time);
        if (!twInProgress) {
            setTWStartTimeInMillis(time);
        }
    }

    private void tellFighters() {
        final Quest twQuest = ScriptManager.getInstance().getScript(qn);
        if (twQuest != null) {
            twQuest.setOnEnterWorld(twInProgress);
        }
        DomainEvents.publish(twInProgress ? new TerritoryWarBegan() : new TerritoryWarEnded());
        final List<Player> fighters = new ArrayList<>();
        forEachParticipant(fighters::add);
        SiegeSides.tell(fighters);
    }

    protected class RewardOnlineParticipants implements Runnable {
        @Override
        public void run() {
            if (twInProgress) {
                for (Player player : World.getPlayers()) {
                    if (getRegisteredTerritoryId(player) > 0) {
                        giveTWPoint(player, 1000, 6);
                    }
                }
            } else {
                scheduledRewardOnlineTask.cancel(false);
            }
        }
    }

    protected class ScheduleStartTWTask implements Runnable {

        @Override
        public void run() {
            scheduledStartTWTask.cancel(false);
            try {
                final long timeRemaining = twStart.getTimeInMillis() - ClockBridge.wallMillis();
                final long secondsRemaining = nearestSecond(timeRemaining);
                // The war was moved away after its channel had opened; that of an ended war has its own ten minutes.
                if ((secondsRemaining > 1200) && (fighting == registered)) {
                    fighting = null;
                }

                if (secondsRemaining > 7200) {
                    registrationOver = false;
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining - 7200000, TimeUnit.MILLISECONDS);
                } else if (secondsRemaining > 1200) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_REQUEST_PERIOD_HAS_ENDED);
                    World.broadcastToAllOnlinePlayers(sm.build());
                    registrationOver = true;
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining - 1200000, TimeUnit.MILLISECONDS);
                } else if (secondsRemaining > 600) {
                    final MessageShownBuilder sm = MessageShown.builder(
                            MessageKey
                                    .THE_TERRITORY_WAR_WILL_BEGIN_IN_20_MINUTES_TERRITORY_RELATED_FUNCTIONS_I_E_BATTLEFIELD_CHANNEL_DISGUISE_SCROLLS_TRANSFORMATIONS_ETC_CAN_NOW_BE_USED);
                    World.broadcastToAllOnlinePlayers(sm.build());
                    fighting = registered;
                    registrationOver = true;
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining - 600000, TimeUnit.MILLISECONDS);
                } else if (secondsRemaining > 300) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_BEGINS_IN_10_MINUTES);
                    World.broadcastToAllOnlinePlayers(sm.build());
                    fighting = registered;
                    registrationOver = true;
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining - 300000, TimeUnit.MILLISECONDS);
                } else if (secondsRemaining > 60) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_BEGINS_IN_5_MINUTES);
                    World.broadcastToAllOnlinePlayers(sm.build());
                    fighting = registered;
                    registrationOver = true;
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining - 60000, TimeUnit.MILLISECONDS);
                } else if (secondsRemaining > 0) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_BEGINS_IN_1_MINUTE);
                    World.broadcastToAllOnlinePlayers(sm.build());
                    fighting = registered;
                    registrationOver = true;
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining, TimeUnit.MILLISECONDS);
                } else if (nearestSecond(timeRemaining + settings.length().toMillis()) > 0) {
                    beginOrPlanTheNext();
                } else if (interrupted != null) {
                    endMissed();
                } else {
                    planTheNextWar();
                }
            } catch (Exception e) {
                log.error("", e);
            }
        }
    }

    /** The timers count game time, the dates of a war the wall clock: a step may come a moment early or late. */
    private static long nearestSecond(long millis) {
        return Math.round(millis / 1000.0);
    }

    private void beginOrPlanTheNext() {
        fighting = registered;
        registrationOver = true;
        startTerritoryWar();
        if (!twInProgress) {
            fighting = null;
            planTheNextWar();
            return;
        }
        scheduledEndTWTask = WorldPartition.loop().schedule(new ScheduleEndTWTask(), 1000, TimeUnit.MILLISECONDS);
        scheduledRewardOnlineTask = WorldPartition.loop()
                .scheduleAtFixedRate(new RewardOnlineParticipants(), 60000, 60000, TimeUnit.MILLISECONDS);
    }

    private class ScheduleEndTWTask implements Runnable {
        private static final List<Integer> STEPS_IN_SECONDS = List.of(3600, 600, 300, 10, 0);

        protected ScheduleEndTWTask() {}

        @Override
        public void run() {
            try {
                scheduledEndTWTask.cancel(false);
                final long timeRemaining =
                        (twStart.getTimeInMillis() + settings.length().toMillis()) - ClockBridge.wallMillis();
                final long secondsRemaining = nearestSecond(timeRemaining);
                for (int step : STEPS_IN_SECONDS) {
                    if (secondsRemaining > step) {
                        announceToParticipants(timeLeft(secondsRemaining), 0, 0);
                        scheduledEndTWTask = WorldPartition.loop()
                                .schedule(new ScheduleEndTWTask(), timeRemaining - step * 1000L, TimeUnit.MILLISECONDS);
                        return;
                    }
                }
                endTerritoryWar();
            } catch (Exception e) {
                log.error("", e);
            }
        }

        private static MessageShown timeLeft(long seconds) {
            if (seconds <= 10) {
                return MessageShown.builder(MessageKey.S1_SECOND_S_TO_THE_END_OF_TERRITORY_WAR)
                        .number(seconds)
                        .build();
            }
            final long minutes = Math.ceilDiv(seconds, 60);
            return (minutes > 60) && (minutes % 60 == 0)
                    ? MessageShown.builder(MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_HOUR_S)
                            .number(minutes / 60)
                            .build()
                    : MessageShown.builder(MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S)
                            .number(minutes)
                            .build();
        }
    }

    private class closeTerritoryChannelTask implements Runnable {
        // The channel of the next war may open before this one closes.
        private final TerritoryRegistrations ended = fighting;

        @Override
        public void run() {
            if (fighting == ended) {
                fighting = null;
            }
        }
    }

    public void announceToParticipants(ViewEvent event, int exp, int sp) {
        WorldPartition.assertOwner();
        Audience.emit(event, send -> forEachParticipant(player -> send.accept(player.getPort())));
        if ((exp > 0) || (sp > 0)) {
            // Thousands fight, and each of them may reach a level by it.
            forEachParticipant(player -> MassWork.run(Kind.CROWD, player, () -> player.addExpAndSp(exp, sp)));
        }
    }

    /** Everybody in the game who fights, each once. */
    public List<Player> fighters() {
        WorldPartition.assertOwner();
        final Set<Player> fighters = new LinkedHashSet<>();
        forEachParticipant(player -> {
            if (getRegisteredTerritoryId(player) != 0) {
                fighters.add(player);
            }
        });
        return List.copyOf(fighters);
    }

    private void forEachParticipant(Consumer<Player> action) {
        for (Territory ter : territoryList.values()) {
            if (ter.getOwnerClan() != null) {
                for (Player member : ter.getOwnerClan().getOnlineMembers(0)) {
                    action.accept(member);
                }
            }
        }

        final TerritoryRegistrations registrations = fighting == null ? registered : fighting;
        for (Clan clan : registrations.clans()) {
            clan.getOnlineMembers(0).forEach(action);
        }

        for (int objId : registrations.mercenaries()) {
            final Player player = World.getPlayer(objId);
            if ((player != null) && ((player.getClan() == null) || (registrations.castleOf(player.getClan()) == 0))) {
                action.accept(player);
            }
        }
    }

    @SingleWriter
    public static class TerritoryNPCSpawn {
        private final Location location;

        protected int id;

        private final int castleId;

        private final int type;

        private Npc npc;

        public TerritoryNPCSpawn(int castleId, Location loc, int npcId, int type, Npc npc) {
            this.castleId = castleId;
            location = loc;
            id = npcId;
            this.type = type;
            this.npc = npc;
        }

        public Location getLocation() {
            WorldPartition.assertOwner();
            return location;
        }

        public int getId() {
            WorldPartition.assertOwner();
            return id;
        }

        public int getCastleId() {
            WorldPartition.assertOwner();
            return castleId;
        }

        public int getType() {
            WorldPartition.assertOwner();
            return type;
        }

        public Npc getNpc() {
            WorldPartition.assertOwner();
            return npc;
        }

        public void setNPC(Npc npc) {
            WorldPartition.assertOwner();
            if (this.npc != null) {
                this.npc.deleteMe();
            }

            this.npc = npc;
        }
    }

    @SingleWriter
    public class Territory {

        private final int territoryId;

        private final int castleId;

        protected int fortId;

        private Clan ownerClan;

        private final List<TerritoryNPCSpawn> spawnList = new ArrayList<>();

        // One each: sending the castle's NPCs away must not cancel those of the fort still coming.
        private final Map<Integer, InTurns> turns = Map.of(OF_THE_FORT, new InTurns(), OF_THE_CASTLE, new InTurns());

        private final TerritoryNPCSpawn[] ownedWard;

        private boolean inProgress = false;

        private SiegeFlag hq = null;

        private final int[] questDone;

        private boolean catapultDestroyed;

        public Territory(int castleId) {
            this.castleId = castleId;
            territoryId = castleId + 80;
            ownedWard = new TerritoryNPCSpawn[9];
            questDone = new int[2];
        }

        public int getTerritoryId() {
            WorldPartition.assertOwner();
            return territoryId;
        }

        public int getCastleId() {
            WorldPartition.assertOwner();
            return castleId;
        }

        public int getFortId() {
            WorldPartition.assertOwner();
            return fortId;
        }

        public Clan getOwnerClan() {
            WorldPartition.assertOwner();
            return ownerClan;
        }

        /** The managers and the captain in the town serve a castle that has an owner, whoever that is. */
        public void setOwnerClan(Clan ownerClan) {
            WorldPartition.assertOwner();
            final boolean hadOwner = this.ownerClan != null;
            this.ownerClan = ownerClan;
            if (!hadOwner && ownerClan != null) {
                npcsOf(OF_THE_TOWN).forEach(this::bring);
            } else if (hadOwner && ownerClan == null) {
                npcsOf(OF_THE_TOWN).forEach(npc -> npc.setNPC(null));
            }
        }

        public List<TerritoryNPCSpawn> getSpawnList() {
            WorldPartition.assertOwner();
            return spawnList;
        }

        public TerritoryNPCSpawn[] getOwnedWard() {
            WorldPartition.assertOwner();
            return ownedWard;
        }

        public boolean isInProgress() {
            WorldPartition.assertOwner();
            return inProgress;
        }

        public int[] getQuestDone() {
            WorldPartition.assertOwner();
            return questDone;
        }

        protected void addWardSpawnPlace(Location loc) {
            for (int i = 0; i < ownedWard.length; i++) {
                if (ownedWard[i] == null) {
                    ownedWard[i] = new TerritoryNPCSpawn(castleId, loc, 0, 4, null);
                    return;
                }
            }
        }

        protected TerritoryNPCSpawn getFreeWardSpawnPlace() {
            for (TerritoryNPCSpawn territoryWardSpawnPlace : ownedWard) {
                if ((territoryWardSpawnPlace != null) && (territoryWardSpawnPlace.getNpc() == null)) {
                    return territoryWardSpawnPlace;
                }
            }

            log.warn("No free Ward spawn found for territory: {}", territoryId);
            for (int i = 0; i < ownedWard.length; i++) {
                if (ownedWard[i] == null) {
                    log.warn("Territory ward spawn place {} is null!", i);
                } else if (ownedWard[i].getNpc() != null) {
                    log.warn(
                            "Territory ward spawn place {} has npc name: {}",
                            i,
                            ownedWard[i].getNpc().getName());
                } else {
                    log.warn("Territory ward spawn place {} is empty!", i);
                }
            }

            return null;
        }

        void bringNpcs(int type) {
            WorldPartition.assertOwner();
            turns.get(type).bring(npcsOf(type), this::bring);
        }

        void sendNpcsAway(int type) {
            WorldPartition.assertOwner();
            turns.get(type).sendAway(npcsOf(type), npc -> npc.setNPC(null));
        }

        private List<TerritoryNPCSpawn> npcsOf(int type) {
            return spawnList.stream().filter(npc -> npc.getType() == type).toList();
        }

        private void bring(TerritoryNPCSpawn npc) {
            npc.setNPC(spawnNPC(npc.getId(), npc.getLocation()));
        }

        protected void removeWard(int wardId) {
            for (TerritoryNPCSpawn wardSpawn : ownedWard) {
                if (wardSpawn.getId() == wardId) {
                    wardSpawn.getNpc().deleteMe();
                    wardSpawn.setNPC(null);
                    wardSpawn.id = 0;
                    return;
                }
            }

            log.warn("Can't delete wardId: {} for territory: {}", wardId, territoryId);
        }

        public void setHQ(SiegeFlag hq) {
            WorldPartition.assertOwner();
            this.hq = hq;
        }

        public SiegeFlag getHQ() {
            WorldPartition.assertOwner();
            return hq;
        }

        public List<Integer> getOwnedWardIds() {
            WorldPartition.assertOwner();
            final List<Integer> ret = new ArrayList<>();
            for (TerritoryNPCSpawn wardSpawn : ownedWard) {
                if (wardSpawn.getId() > 0) {
                    ret.add(wardSpawn.getId());
                }
            }

            return ret;
        }
    }

    @Override
    public void startSiege() {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public void endSiege() {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public SiegeClan getAttackerClan(int clanId) {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public SiegeClan getAttackerClan(Clan clan) {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public List<SiegeClan> getAttackerClans() {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public List<Player> getAttackersInZone() {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean checkIsAttacker(Clan clan) {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public SiegeClan getDefenderClan(int clanId) {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public SiegeClan getDefenderClan(Clan clan) {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public List<SiegeClan> getDefenderClans() {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean checkIsDefender(Clan clan) {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public Set<Npc> getFlag(Clan clan) {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public Calendar getSiegeDate() {
        WorldPartition.assertOwner();
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean giveFame() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public Duration getFameInterval() {
        WorldPartition.assertOwner();
        return GameSettings.FAME.get().castle().interval();
    }

    @Override
    public int getFameAmount() {
        WorldPartition.assertOwner();
        return GameSettings.FAME.get().castle().amount();
    }

    @Override
    public void updateSiege() {
        WorldPartition.assertOwner();
    }

    // TODO: callers receive the bean through their constructor once they are beans (#41).
    public static TerritoryWarManager getInstance() {
        WorldPartition.assertOwner();
        final TerritoryWarManager current = instance;
        if (current == null) {
            throw new IllegalStateException("TerritoryWarManager is used before the Spring context created it.");
        }
        return current;
    }
}

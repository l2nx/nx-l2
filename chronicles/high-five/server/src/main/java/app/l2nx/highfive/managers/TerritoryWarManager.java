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
import app.l2nx.highfive.config.ConfigReader;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.TerritorySpawn;
import app.l2nx.highfive.data.holders.TerritoryTemplate;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.data.xml.TerritoryData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.TerritoryWard;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.repository.territory.TerritoryRegistrationRepository;
import app.l2nx.highfive.repository.territory.TerritoryStateRepository;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistrantType;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistration;
import app.l2nx.highfive.repository.territory.model.TerritoryState;
import app.l2nx.highfive.util.LocationUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class TerritoryWarManager implements Siegable {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static TerritoryWarManager instance;

    private static final String TW_CONFIG_FILE = "./config/TerritoryWar.ini";

    public static final Map<Integer, Integer> TERRITORY_ITEM_IDS =
            Map.of(81, 13757, 82, 13758, 83, 13759, 84, 13760, 85, 13761, 86, 13762, 87, 13763, 88, 13764, 89, 13765);

    private static final String qn = "TerritoryWarSuperClass";
    public static final String GLOBAL_VARIABLE = "nextTWStartDate";

    private int playerMinLevel;
    private int minTwBadgeForNobless;
    private int minTwBadgeForStriders;
    private int minTwBadgeForBigStrider;
    private long warLength;
    private boolean playerWithWardCanBeKilledInPeaceZone;
    private boolean spawnWardsWhenTwIsNotInProgress;
    private boolean returnWardsWhenTwStarts;

    private final Int2ObjectMap<List<Clan>> registeredClans = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<List<Integer>> registeredMercenaries = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<Territory> territoryList = new Int2ObjectLinkedOpenHashMap<>();
    protected IntSet disguisedPlayers = new IntOpenHashSet();

    private final Set<TerritoryWard> allTerritoryWards = new ObjectLinkedOpenHashSet<>();

    private final Map<Clan, SiegeFlag> clanFlags = new LinkedHashMap<>();
    private final Int2ObjectMap<Integer[]> participantPoints = new Int2ObjectLinkedOpenHashMap<>();
    protected Calendar twStart = ClockBridge.calendar();

    protected boolean registrationOver = true;

    protected boolean twChannelOpen = false;
    boolean twInProgress = false;
    protected ScheduledFuture<?> scheduledStartTWTask = null;
    protected ScheduledFuture<?> scheduledEndTWTask = null;
    protected ScheduledFuture<?> scheduledRewardOnlineTask = null;

    private final TerritoryRegistrationRepository registrationRepository;
    private final TerritoryStateRepository stateRepository;
    private final JdbcAggregateOperations template;

    public TerritoryWarManager(
            TerritoryRegistrationRepository registrationRepository,
            TerritoryStateRepository stateRepository,
            JdbcAggregateOperations template) {
        this.registrationRepository = registrationRepository;
        this.stateRepository = stateRepository;
        this.template = template;
        instance = this;
    }

    public int getRegisteredTerritoryId(Player player) {
        WorldPartition.assertOwner();
        if ((player == null) || !twChannelOpen || (player.getLevel() < playerMinLevel)) {
            return 0;
        }

        final Clan clan = player.getClan();
        if (clan != null) {
            if (clan.getCastleId() > 0) {
                return clan.getCastleId() + 80;
            }

            for (int cId : registeredClans.keySet()) {
                if (registeredClans.get(cId).contains(clan)) {
                    return cId + 80;
                }
            }
        }

        for (int cId : registeredMercenaries.keySet()) {
            if (registeredMercenaries.get(cId).contains(player.getObjectId())) {
                return cId + 80;
            }
        }

        return 0;
    }

    public boolean isAllyField(Player player, int fieldId) {
        WorldPartition.assertOwner();
        if ((player == null) || (player.getSiegeSide() == 0)) {
            return false;
        } else if ((player.getSiegeSide() - 80) == fieldId) {
            return true;
        } else if ((fieldId > 100)
                && territoryList.containsKey((player.getSiegeSide() - 80))
                && (territoryList.get((player.getSiegeSide() - 80)).getFortId() == fieldId)) {
            return true;
        }

        return false;
    }

    public boolean checkIsRegistered(int castleId, Clan clan) {
        WorldPartition.assertOwner();
        if (clan == null) {
            return false;
        }

        if (clan.getCastleId() > 0) {
            return (castleId == -1 ? true : (clan.getCastleId() == castleId));
        }

        if (castleId == -1) {
            for (int cId : registeredClans.keySet()) {
                if (registeredClans.get(cId).contains(clan)) {
                    return true;
                }
            }

            return false;
        }

        return registeredClans.get(castleId).contains(clan);
    }

    public boolean checkIsRegistered(int castleId, int objId) {
        WorldPartition.assertOwner();
        if (castleId == -1) {
            for (int cId : registeredMercenaries.keySet()) {
                if (registeredMercenaries.get(cId).contains(objId)) {
                    return true;
                }
            }

            return false;
        }

        return registeredMercenaries.get(castleId).contains(objId);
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

    /**
     * @return a read-only copy, {@code null} when no clan ever registered for the castle
     */
    public List<Clan> getRegisteredClans(int castleId) {
        WorldPartition.assertOwner();
        final List<Clan> clans = registeredClans.get(castleId);
        return clans == null ? null : List.copyOf(clans);
    }

    public void addDisguisedPlayer(int playerObjId) {
        WorldPartition.assertOwner();
        disguisedPlayers.add(playerObjId);
    }

    public boolean isDisguised(int playerObjId) {
        WorldPartition.assertOwner();
        return disguisedPlayers.contains(playerObjId);
    }

    /**
     * @return a read-only copy, {@code null} when no mercenary ever registered for the castle
     */
    public List<Integer> getRegisteredMercenaries(int castleId) {
        WorldPartition.assertOwner();
        final List<Integer> mercenaries = registeredMercenaries.get(castleId);
        return mercenaries == null ? null : List.copyOf(mercenaries);
    }

    public long getTWStartTimeInMillis() {
        WorldPartition.assertOwner();
        return twStart.getTimeInMillis();
    }

    public Calendar getTWStart() {
        WorldPartition.assertOwner();
        return (Calendar) twStart.clone();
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
        return minTwBadgeForNobless;
    }

    public int getMinTwBadgeForStriders() {
        WorldPartition.assertOwner();
        return minTwBadgeForStriders;
    }

    public int getMinTwBadgeForBigStrider() {
        WorldPartition.assertOwner();
        return minTwBadgeForBigStrider;
    }

    public long getWarLength() {
        WorldPartition.assertOwner();
        return warLength;
    }

    public boolean canPlayerWithWardBeKilledInPeaceZone() {
        WorldPartition.assertOwner();
        return playerWithWardCanBeKilledInPeaceZone;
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
        return twChannelOpen;
    }

    public void registerClan(int castleId, Clan clan) {
        WorldPartition.assertOwner();
        if ((clan == null)
                || ((registeredClans.get(castleId) != null)
                        && registeredClans.get(castleId).contains(clan))) {
            return;
        }

        registeredClans.putIfAbsent(castleId, new ArrayList<>());
        registeredClans.get(castleId).add(clan);
    }

    public void registerMerc(int castleId, Player player) {
        WorldPartition.assertOwner();
        if ((player == null)
                || (player.getLevel() < playerMinLevel)
                || ((registeredMercenaries.get(castleId) != null)
                        && registeredMercenaries.get(castleId).contains(player.getObjectId()))) {
            return;
        }

        registeredMercenaries.putIfAbsent(castleId, new ArrayList<>());
        registeredMercenaries.get(castleId).add(player.getObjectId());
    }

    public void removeClan(int castleId, Clan clan) {
        WorldPartition.assertOwner();
        if ((clan != null) && (registeredClans.get(castleId) != null)) {
            registeredClans.get(castleId).remove(clan);
        }
    }

    public void removeMerc(int castleId, Player player) {
        WorldPartition.assertOwner();
        if ((player != null)
                && (registeredMercenaries.get(castleId) != null)
                && registeredMercenaries.get(castleId).contains(player.getObjectId())) {
            registeredMercenaries
                    .get(castleId)
                    .remove(registeredMercenaries.get(castleId).indexOf(player.getObjectId()));
        }
    }

    public boolean isTWInProgress() {
        WorldPartition.assertOwner();
        return twInProgress;
    }

    public void territoryCatapultDestroyed(int castleId) {
        WorldPartition.assertOwner();
        if (territoryList.get(castleId) != null) {
            territoryList.get(castleId).changeNPCsSpawn(2, false);
        }

        for (Door door : CastleManager.getInstance().getCastleById(castleId).getDoors()) {
            Doors.open(door);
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
                if (!twInProgress && !spawnWardsWhenTwIsNotInProgress) {
                    ret.decayMe();
                }

                if ((terNew.getOwnerClan() != null) && terNew.getOwnedWardIds().contains(newOwnerId + 80)) {
                    for (int wardId : terNew.getOwnedWardIds()) {
                        final List<SkillLearn> residentialSkills =
                                SkillTreeData.getInstance().getAvailableResidentialSkills(wardId);
                        for (SkillLearn s : residentialSkills) {
                            final Skill sk = SkillData.getInstance().getSkill(s.getSkillId(), s.getSkillLevel());
                            if (sk != null) {
                                for (Player member : terNew.getOwnerClan().getOnlineMembers(0)) {
                                    if (!member.isInOlympiadMode()) {
                                        member.addSkill(sk, false);
                                    }
                                }
                            }
                        }
                    }
                }
            }

            final Territory terOld = territoryList.get(oldOwnerId);
            if (terOld != null) {
                terOld.removeWard(territoryId);
                if (broadcastMessage) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.CLAN_S1_HAS_SUCCEEDED_IN_CAPTURING_S2_S_TERRITORY_WARD);
                    sm.text(terNew.getOwnerClan().getName());
                    sm.residence(territoryId);
                    announceToParticipants(sm.build(), 135000, 13500);
                }

                if (terOld.getOwnerClan() != null) {
                    final List<SkillLearn> territorySkills =
                            SkillTreeData.getInstance().getAvailableResidentialSkills(territoryId);
                    for (SkillLearn s : territorySkills) {
                        final Skill sk = SkillData.getInstance().getSkill(s.getSkillId(), s.getSkillLevel());
                        if (sk != null) {
                            for (Player member : terOld.getOwnerClan().getOnlineMembers(0)) {
                                member.removeSkill(sk, false);
                            }
                        }
                    }

                    if (!terOld.getOwnedWardIds().isEmpty()
                            && !terOld.getOwnedWardIds().contains(oldOwnerId + 80)) {
                        for (int wardId : terOld.getOwnedWardIds()) {
                            final List<SkillLearn> wardSkills =
                                    SkillTreeData.getInstance().getAvailableResidentialSkills(wardId);
                            for (SkillLearn s : wardSkills) {
                                final Skill sk = SkillData.getInstance().getSkill(s.getSkillId(), s.getSkillLevel());
                                if (sk != null) {
                                    for (Player member : terOld.getOwnerClan().getOnlineMembers(0)) {
                                        member.removeSkill(sk, false);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            log.warn("Missing territory for new Ward owner: {};{}", newOwnerId, territoryId);
        }

        return ret;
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
        clanFlags.put(clan, flag);
    }

    public boolean isClanHasFlag(Clan clan) {
        WorldPartition.assertOwner();
        return clanFlags.containsKey(clan);
    }

    public SiegeFlag getFlagForClan(Clan clan) {
        WorldPartition.assertOwner();
        return clanFlags.get(clan);
    }

    public void removeClanFlag(Clan clan) {
        WorldPartition.assertOwner();
        clanFlags.remove(clan);
    }

    public TerritoryWard getTerritoryWardForOwner(int castleId) {
        WorldPartition.assertOwner();
        for (TerritoryWard twWard : allTerritoryWards) {
            if (twWard.getTerritoryId() == castleId) {
                return twWard;
            }
        }

        return null;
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
                        for (TerritoryNPCSpawn wardSpawn :
                                territoryList.get(twWard.getOwnerCastleId()).getOwnedWard()) {
                            if (wardSpawn.getId() == twWard.getTerritoryId()) {
                                wardSpawn.setNPC(wardSpawn.getNpc().getSpawn().doSpawn(false));
                                twWard.unSpawnMe();
                                twWard.setNpc(wardSpawn.getNpc());
                            }
                        }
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

    public void giveTWQuestPoint(Player player) {
        WorldPartition.assertOwner();
        participantPoints.putIfAbsent(player.getObjectId(), new Integer[] {player.getSiegeSide(), 0, 0, 0, 0, 0, 0});
        participantPoints.get(player.getObjectId())[2]++;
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
                    if ((pl.getSiegeSide() == victimSide)
                            || (pl.getSiegeSide() == 0)
                            || !LocationUtil.checkIfInRange(2000, killer, pl, false)) {
                        continue;
                    }

                    participantPoints.putIfAbsent(
                            pl.getObjectId(), new Integer[] {pl.getSiegeSide(), 0, 0, 0, 0, 0, 0});
                    participantPoints.get(pl.getObjectId())[type]++;
                }
            }
        } else {
            if ((killer.getSiegeSide() == victimSide) || (killer.getSiegeSide() == 0)) {
                return;
            }

            participantPoints.putIfAbsent(
                    killer.getObjectId(), new Integer[] {killer.getSiegeSide(), 0, 0, 0, 0, 0, 0});
            participantPoints.get(killer.getObjectId())[type]++;
        }
    }

    public int[] calcReward(Player player) {
        WorldPartition.assertOwner();
        if (participantPoints.containsKey(player.getObjectId())) {
            final int[] reward = new int[2];
            final Integer[] temp = participantPoints.get(player.getObjectId());
            reward[0] = temp[0];
            reward[1] = 0;

            // Under 10 minutes online earns nothing, which also covers players who already got their reward.
            if (temp[6] < 10) {
                return reward;
            }

            reward[1] += (temp[6] > 70 ? 7 : (int) (temp[6] * 0.1));

            // badges for player Quests
            reward[1] += temp[2] * 7;

            // badges for player Kills
            if (temp[1] < 50) {
                reward[1] += temp[1] * 0.1;
            } else if (temp[1] < 120) {
                reward[1] += (5 + ((temp[1] - 50) / 14));
            } else {
                reward[1] += 10;
            }

            // badges for territory npcs
            reward[1] += temp[3];

            // badges for territory catapults
            reward[1] += temp[4] * 2;

            // badges for territory Wards
            reward[1] += (temp[5] > 0 ? 5 : 0);

            // badges for territory quest done
            reward[1] += Math.min(territoryList.get(temp[0] - 80).getQuestDone()[0], 10);
            reward[1] += territoryList.get(temp[0] - 80).getQuestDone()[1];
            reward[1] += territoryList.get(temp[0] - 80).getOwnedWardIds().size();
            return reward;
        }

        return new int[] {0, 0};
    }

    public void debugReward(Player player) {
        WorldPartition.assertOwner();
        player.sendMessage("Registred TerrId: " + player.getSiegeSide());
        if (participantPoints.containsKey(player.getObjectId())) {
            final Integer[] temp = participantPoints.get(player.getObjectId());
            player.sendMessage("TerrId: " + temp[0]);
            player.sendMessage("PcKill: " + temp[1]);
            player.sendMessage("PcQuests: " + temp[2]);
            player.sendMessage("npcKill: " + temp[3]);
            player.sendMessage("CatatKill: " + temp[4]);
            player.sendMessage("WardKill: " + temp[5]);
            player.sendMessage("onlineTime: " + temp[6]);
        } else {
            player.sendMessage("No points for you!");
        }

        if (territoryList.containsKey(player.getSiegeSide() - 80)) {
            player.sendMessage("Your Territory's jobs:");
            player.sendMessage(
                    "npcKill: " + territoryList.get(player.getSiegeSide() - 80).getQuestDone()[0]);
            player.sendMessage("WardCaptured: "
                    + territoryList.get(player.getSiegeSide() - 80).getQuestDone()[1]);
        }
    }

    public void resetReward(Player player) {
        WorldPartition.assertOwner();
        if (participantPoints.containsKey(player.getObjectId())) {
            participantPoints.get(player.getObjectId())[6] = 0;
        }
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

    /** A mercenary whose character is no longer stored has no row. */
    public List<TerritoryRegistration> registrationRows() {
        WorldPartition.assertOwner();
        final List<TerritoryRegistration> rows = new ArrayList<>();
        registeredClans.forEach((castleId, clans) -> clans.forEach(
                clan -> rows.add(registration(castleId, clan.getPersistentId(), TerritoryRegistrantType.CLAN))));
        registeredMercenaries.forEach((castleId, mercenaries) -> mercenaries.forEach(objectId -> IdManager.getInstance()
                .findId(objectId)
                .ifPresent(id -> rows.add(registration(castleId, id, TerritoryRegistrantType.MERCENARY)))));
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
                        .build()));
        return rows;
    }

    /** Reads the territory tables once; the rows read become the first saved-rows of the territory war's aggregate. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final ConfigReader territoryWarConfig = new ConfigReader(TW_CONFIG_FILE);

        playerMinLevel = territoryWarConfig.getInt("PlayerMinLevel", 40);
        warLength = territoryWarConfig.getLong("WarLength", 120) * 60000;
        playerWithWardCanBeKilledInPeaceZone =
                territoryWarConfig.getBoolean("PlayerWithWardCanBeKilledInPeaceZone", false);
        spawnWardsWhenTwIsNotInProgress = territoryWarConfig.getBoolean("SpawnWardsWhenTWIsNotInProgress", false);
        returnWardsWhenTwStarts = territoryWarConfig.getBoolean("ReturnWardsWhenTWStarts", false);
        minTwBadgeForNobless = territoryWarConfig.getInt("MinTerritoryBadgeForNobless", 100);
        minTwBadgeForStriders = territoryWarConfig.getInt("MinTerritoryBadgeForStriders", 50);
        minTwBadgeForBigStrider = territoryWarConfig.getInt("MinTerritoryBadgeForBigStrider", 80);

        for (TerritoryTemplate template : TerritoryData.getInstance().getTerritories()) {
            final int castleId = template.castleId();
            final Territory territory = territoryList.computeIfAbsent(castleId, k -> new Territory(castleId));
            territory.fortId = template.fortId();
            for (TerritorySpawn spawn : template.spawns()) {
                final Location loc = spawn.spawnPoint().toLocation();
                switch (spawn.type()) {
                    case 0: // town npcs
                    case 1: // fortress npcs
                    case 2: // castle npcs
                    {
                        territory
                                .getSpawnList()
                                .add(new TerritoryNPCSpawn(castleId, loc, spawn.npcId(), spawn.type(), null));
                        break;
                    }
                    case 3: // ward spawns
                    {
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
        final Map<Integer, List<Integer>> storedWards = storedStates.stream()
                .collect(Collectors.toMap(TerritoryState::territoryId, TerritoryState::ownedWardTerritoryIds));

        for (Territory t : territoryList.values()) {
            final int castleId = t.getCastleId();
            if (CastleManager.getInstance().getCastleById(castleId).getOwnerId() > 0) {
                t.setOwnerClan(ClanTable.getInstance()
                        .getClan(CastleManager.getInstance()
                                .getCastleById(castleId)
                                .getOwnerId()));
                t.changeNPCsSpawn(0, true);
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
                    registeredClans
                            .computeIfAbsent(castleId, k -> new ArrayList<>())
                            .add(clan);
                }
            } else {
                registeredMercenaries
                        .computeIfAbsent(castleId, k -> new ArrayList<>())
                        .add(registeredId);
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
                                        registrationRepository::findAll))));
    }

    protected void startTerritoryWar() {
        if (territoryList == null) {
            log.warn("TerritoryList is NULL!");
            return;
        }

        final List<Territory> activeTerritoryList = new ArrayList<>();
        for (Territory t : territoryList.values()) {
            final Castle castle = CastleManager.getInstance().getCastleById(t.getCastleId());
            if (castle != null) {
                if (castle.getOwnerId() > 0) {
                    activeTerritoryList.add(t);
                }
            } else {
                log.warn("Castle missing! CastleId: {}", t.getCastleId());
            }
        }

        if (activeTerritoryList.size() < 2) {
            return;
        }

        twInProgress = true;
        updatePlayerTWStateFlags(false);

        for (Territory t : activeTerritoryList) {
            final Castle castle = CastleManager.getInstance().getCastleById(t.getCastleId());
            final Fort fort = FortManager.getInstance().getFortById(t.getFortId());

            if (castle != null) {
                t.changeNPCsSpawn(2, true);
                castle.spawnDoor();
                castle.getZone().setSiegeInstance(this);
                castle.getZone().setActive(true);
                castle.getZone().updateZoneStatusForCharactersInside();
            } else {
                log.warn("Castle missing! CastleId: {}", t.getCastleId());
            }

            if (fort != null) {
                t.changeNPCsSpawn(1, true);
                fort.resetDoors();
                fort.getZone().setSiegeInstance(this);
                fort.getZone().setActive(true);
                fort.getZone().updateZoneStatusForCharactersInside();
            } else {
                log.warn("Fort missing! FortId: {}", t.getFortId());
            }

            for (TerritoryNPCSpawn ward : t.getOwnedWard()) {
                if ((ward.getNpc() != null) && (t.getOwnerClan() != null)) {
                    if (!ward.getNpc().isSpawned()) {
                        ward.setNPC(ward.getNpc().getSpawn().doSpawn(false));
                    }

                    allTerritoryWards.add(new TerritoryWard(
                            ward.getId(),
                            ward.getLocation().getX(),
                            ward.getLocation().getY(),
                            ward.getLocation().getZ(),
                            0,
                            ward.getId() + 13479,
                            t.getCastleId(),
                            ward.getNpc()));
                }
            }

            t.getQuestDone()[0] = 0; // killed npc
            t.getQuestDone()[1] = 0; // captured wards
        }

        participantPoints.clear();

        if (returnWardsWhenTwStarts) {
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

    protected void endTerritoryWar() {
        twInProgress = false;
        if (territoryList == null) {
            log.warn("TerritoryList is NULL!");
            return;
        }

        final List<Territory> activeTerritoryList = new ArrayList<>();
        for (Territory t : territoryList.values()) {
            final Castle castle = CastleManager.getInstance().getCastleById(t.getCastleId());
            if (castle != null) {
                if (castle.getOwnerId() > 0) {
                    activeTerritoryList.add(t);
                }
            } else {
                log.warn("Castle missing! CastleId: {}", t.getCastleId());
            }
        }

        updatePlayerTWStateFlags(true);

        try (Snapshot<TerritoryWard> wards = ScratchBuffers.snapshot(allTerritoryWards)) {
            for (TerritoryWard twWard : wards) {
                if (allTerritoryWards.remove(twWard)) {
                    twWard.unSpawnMe();
                }
            }
        }

        if (activeTerritoryList.size() > 1) {
            for (Territory t : activeTerritoryList) {
                final Castle castle = CastleManager.getInstance().getCastleById(t.getCastleId());
                final Fort fort = FortManager.getInstance().getFortById(t.getFortId());
                if (castle != null) {
                    castle.spawnDoor();
                    t.changeNPCsSpawn(2, false);
                    castle.getZone().setActive(false);
                    castle.getZone().updateZoneStatusForCharactersInside();
                    castle.getZone().setSiegeInstance(null);
                } else {
                    log.warn("Castle missing! CastleId: {}", t.getCastleId());
                }

                if (fort != null) {
                    t.changeNPCsSpawn(1, false);
                    fort.getZone().setActive(false);
                    fort.getZone().updateZoneStatusForCharactersInside();
                    fort.getZone().setSiegeInstance(null);
                } else {
                    log.warn("Fort missing! FortId: {}", t.getFortId());
                }

                if (t.getHQ() != null) {
                    t.getHQ().deleteMe();
                    t.setHQ(null);
                }

                for (TerritoryNPCSpawn ward : t.getOwnedWard()) {
                    if (ward.getNpc() != null) {
                        if (!ward.getNpc().isSpawned() && spawnWardsWhenTwIsNotInProgress) {
                            ward.setNPC(ward.getNpc().getSpawn().doSpawn(false));
                        } else if (ward.getNpc().isSpawned() && !spawnWardsWhenTwIsNotInProgress) {
                            ward.getNpc().decayMe();
                        }
                    }
                }
            }
        }

        for (SiegeFlag flag : clanFlags.values()) {
            flag.deleteMe();
        }

        clanFlags.clear();

        registeredClans.clear();
        registeredMercenaries.clear();

        setNextTWDate();
        World.broadcastToAllOnlinePlayers(MessageShown.of(MessageKey.TERRITORY_WAR_HAS_ENDED));
    }

    public void setNextTWDate() {
        WorldPartition.assertOwner();
        final Calendar cal = ClockBridge.calendar();
        final long nextSiegeDate = GlobalVariablesManager.getInstance().getLong(GLOBAL_VARIABLE, 0);
        if (nextSiegeDate > ClockBridge.wallMillis()) {
            cal.setTimeInMillis(nextSiegeDate);
        } else {
            if (cal.before(ClockBridge.calendar())) {
                cal.setTimeInMillis(ClockBridge.wallMillis());
            }

            final boolean hasOwnedCastle = CastleManager.getInstance().hasOwnedCastle();
            cal.set(Calendar.DAY_OF_WEEK, hasOwnedCastle ? Calendar.SATURDAY : Calendar.SUNDAY);
            cal.set(Calendar.HOUR_OF_DAY, hasOwnedCastle ? 20 : 22);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            if (cal.before(ClockBridge.calendar())) {
                cal.add(Calendar.WEEK_OF_YEAR, 2);
            }

            GlobalVariablesManager.getInstance().set(GLOBAL_VARIABLE, cal.getTimeInMillis());
        }

        setTWStartTimeInMillis(cal.getTimeInMillis());
    }

    protected void updatePlayerTWStateFlags(boolean clear) {
        final List<Player> changed = new ArrayList<>();
        final Quest twQuest = ScriptManager.getInstance().getScript(qn);
        if (twQuest != null) {
            twQuest.setOnEnterWorld(twInProgress);
        }

        for (int castleId : registeredClans.keySet()) {
            for (Clan clan : registeredClans.get(castleId)) {
                for (Player player : clan.getOnlineMembers(0)) {
                    if (clear) {
                        player.setSiegeState((byte) 0);
                        if (!twChannelOpen) {
                            player.setSiegeSide(0);
                        }
                    } else {
                        if ((player.getLevel() < playerMinLevel)
                                || (player.getPlayerClass().level() < 2)) {
                            continue;
                        }

                        if (twInProgress) {
                            player.setSiegeState((byte) 1);
                        }

                        player.setSiegeSide(80 + castleId);
                    }

                    player.updateUserInfo();
                    changed.add(player);
                }
            }
        }

        for (int castleId : registeredMercenaries.keySet()) {
            for (int objId : registeredMercenaries.get(castleId)) {
                final Player player = World.getPlayer(objId);
                if (player == null) {
                    continue;
                }

                if (clear) {
                    player.setSiegeState((byte) 0);
                    if (!twChannelOpen) {
                        player.setSiegeSide(0);
                    }
                } else {
                    if (twInProgress) {
                        player.setSiegeState((byte) 1);
                    }

                    player.setSiegeSide(80 + castleId);
                }

                player.updateUserInfo();
                changed.add(player);
            }
        }

        for (Territory terr : territoryList.values()) {
            if (terr.getOwnerClan() != null) {
                for (Player player : terr.getOwnerClan().getOnlineMembers(0)) {
                    if (player == null) {
                        continue;
                    }

                    if (clear) {
                        player.setSiegeState((byte) 0);
                        if (!twChannelOpen) {
                            player.setSiegeSide(0);
                        }
                    } else {
                        if ((player.getLevel() < playerMinLevel)
                                || (player.getPlayerClass().level() < 2)) {
                            continue;
                        }

                        if (twInProgress) {
                            player.setSiegeState((byte) 1);
                        }

                        player.setSiegeSide(80 + terr.getCastleId());
                    }

                    player.updateUserInfo();
                    changed.add(player);
                }
            }
        }
        // Before the war only the side of each is noted, which nobody else sees.
        if (clear || twInProgress) {
            RelationUpdates.changed(changed);
        }
    }

    protected class RewardOnlineParticipants implements Runnable {
        @Override
        public void run() {
            if (twInProgress) {
                for (Player player : World.getPlayers()) {
                    if ((player != null) && (player.getSiegeSide() > 0)) {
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
                if (timeRemaining > 7200000) {
                    registrationOver = false;
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining - 7200000, TimeUnit.MILLISECONDS);
                } else if ((timeRemaining <= 7200000) && (timeRemaining > 1200000)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_REQUEST_PERIOD_HAS_ENDED);
                    World.broadcastToAllOnlinePlayers(sm.build());
                    registrationOver = true;
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining - 1200000, TimeUnit.MILLISECONDS);
                } else if ((timeRemaining <= 1200000) && (timeRemaining > 600000)) {
                    final MessageShownBuilder sm = MessageShown.builder(
                            MessageKey
                                    .THE_TERRITORY_WAR_WILL_BEGIN_IN_20_MINUTES_TERRITORY_RELATED_FUNCTIONS_I_E_BATTLEFIELD_CHANNEL_DISGUISE_SCROLLS_TRANSFORMATIONS_ETC_CAN_NOW_BE_USED);
                    World.broadcastToAllOnlinePlayers(sm.build());
                    twChannelOpen = true;
                    registrationOver = true;
                    updatePlayerTWStateFlags(false);
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining - 600000, TimeUnit.MILLISECONDS);
                } else if ((timeRemaining <= 600000) && (timeRemaining > 300000)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_BEGINS_IN_10_MINUTES);
                    World.broadcastToAllOnlinePlayers(sm.build());
                    twChannelOpen = true;
                    registrationOver = true;
                    updatePlayerTWStateFlags(false);
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining - 300000, TimeUnit.MILLISECONDS);
                } else if ((timeRemaining <= 300000) && (timeRemaining > 60000)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_BEGINS_IN_5_MINUTES);
                    World.broadcastToAllOnlinePlayers(sm.build());
                    twChannelOpen = true;
                    registrationOver = true;
                    updatePlayerTWStateFlags(false);
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining - 60000, TimeUnit.MILLISECONDS);
                } else if ((timeRemaining <= 60000) && (timeRemaining > 0)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_BEGINS_IN_1_MINUTE);
                    World.broadcastToAllOnlinePlayers(sm.build());
                    twChannelOpen = true;
                    registrationOver = true;
                    updatePlayerTWStateFlags(false);
                    scheduledStartTWTask = WorldPartition.loop()
                            .schedule(new ScheduleStartTWTask(), timeRemaining, TimeUnit.MILLISECONDS);
                } else if ((timeRemaining + warLength) > 0) {
                    twChannelOpen = true;
                    registrationOver = true;
                    startTerritoryWar();
                    scheduledEndTWTask =
                            WorldPartition.loop().schedule(new ScheduleEndTWTask(), 1000, TimeUnit.MILLISECONDS);
                    scheduledRewardOnlineTask = WorldPartition.loop()
                            .scheduleAtFixedRate(new RewardOnlineParticipants(), 60000, 60000, TimeUnit.MILLISECONDS);
                }
            } catch (Exception e) {
                log.error("", e);
            }
        }
    }

    private class ScheduleEndTWTask implements Runnable {

        protected ScheduleEndTWTask() {}

        @Override
        public void run() {
            try {
                scheduledEndTWTask.cancel(false);
                final long timeRemaining = (twStart.getTimeInMillis() + warLength) - ClockBridge.wallMillis();
                if (timeRemaining > 3600000) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_HOUR_S);
                    sm.number(2);
                    announceToParticipants(sm.build(), 0, 0);
                    scheduledEndTWTask = WorldPartition.loop()
                            .schedule(new ScheduleEndTWTask(), timeRemaining - 3600000, TimeUnit.MILLISECONDS);
                } else if ((timeRemaining <= 3600000) && (timeRemaining > 600000)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S);
                    sm.number((int) (timeRemaining / 60000));
                    announceToParticipants(sm.build(), 0, 0);
                    scheduledEndTWTask = WorldPartition.loop()
                            .schedule(new ScheduleEndTWTask(), timeRemaining - 600000, TimeUnit.MILLISECONDS);
                } else if ((timeRemaining <= 600000) && (timeRemaining > 300000)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S);
                    sm.number((int) (timeRemaining / 60000));
                    announceToParticipants(sm.build(), 0, 0);
                    scheduledEndTWTask = WorldPartition.loop()
                            .schedule(new ScheduleEndTWTask(), timeRemaining - 300000, TimeUnit.MILLISECONDS);
                } else if ((timeRemaining <= 300000) && (timeRemaining > 10000)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S);
                    sm.number((int) (timeRemaining / 60000));
                    announceToParticipants(sm.build(), 0, 0);
                    scheduledEndTWTask = WorldPartition.loop()
                            .schedule(new ScheduleEndTWTask(), timeRemaining - 10000, TimeUnit.MILLISECONDS);
                } else if ((timeRemaining <= 10000) && (timeRemaining > 0)) {
                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.S1_SECOND_S_TO_THE_END_OF_TERRITORY_WAR);
                    sm.number((int) (timeRemaining / 1000));
                    announceToParticipants(sm.build(), 0, 0);
                    scheduledEndTWTask = WorldPartition.loop()
                            .schedule(new ScheduleEndTWTask(), timeRemaining, TimeUnit.MILLISECONDS);
                } else {
                    endTerritoryWar();
                    WorldPartition.loop().schedule(new closeTerritoryChannelTask(), 600000, TimeUnit.MILLISECONDS);
                }
            } catch (Exception e) {
                log.error("", e);
            }
        }
    }

    private class closeTerritoryChannelTask implements Runnable {
        public closeTerritoryChannelTask() {}

        @Override
        public void run() {
            twChannelOpen = false;
            disguisedPlayers.clear();
            updatePlayerTWStateFlags(true);
        }
    }

    public void announceToParticipants(ViewEvent event, int exp, int sp) {
        WorldPartition.assertOwner();
        Audience.emit(
                event,
                send -> forEachParticipant(player -> {
                    send.accept(player.getPort());
                    reward(player, exp, sp);
                }));
    }

    private static void reward(Player player, int exp, int sp) {
        if ((exp > 0) || (sp > 0)) {
            player.addExpAndSp(exp, sp);
        }
    }

    private void forEachParticipant(Consumer<Player> action) {
        for (Territory ter : territoryList.values()) {
            if (ter.getOwnerClan() != null) {
                for (Player member : ter.getOwnerClan().getOnlineMembers(0)) {
                    action.accept(member);
                }
            }
        }

        for (List<Clan> list : registeredClans.values()) {
            for (Clan c : list) {
                for (Player member : c.getOnlineMembers(0)) {
                    action.accept(member);
                }
            }
        }

        for (List<Integer> list : registeredMercenaries.values()) {
            for (int objId : list) {
                final Player player = World.getPlayer(objId);
                if ((player != null) && ((player.getClan() == null) || !checkIsRegistered(-1, player.getClan()))) {
                    action.accept(player);
                }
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

        private final TerritoryNPCSpawn[] ownedWard;

        private boolean inProgress = false;

        private SiegeFlag hq = null;

        private final int[] questDone;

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

        public void setOwnerClan(Clan ownerClan) {
            WorldPartition.assertOwner();
            this.ownerClan = ownerClan;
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

        public void setInProgress(boolean inProgress) {
            WorldPartition.assertOwner();
            this.inProgress = inProgress;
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

        protected void changeNPCsSpawn(int type, boolean isSpawn) {
            if ((type < 0) || (type > 3)) {
                log.warn("Wrong type({}) for NPCs spawn change!", type);
                return;
            }

            for (TerritoryNPCSpawn twSpawn : spawnList) {
                if (twSpawn.getType() != type) {
                    continue;
                }

                if (isSpawn) {
                    twSpawn.setNPC(spawnNPC(twSpawn.getId(), twSpawn.getLocation()));
                } else {
                    final Npc npc = twSpawn.getNpc();
                    if ((npc != null) && !npc.isDead()) {
                        npc.deleteMe();
                    }

                    twSpawn.setNPC(null);
                }
            }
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

    // TODO: callers receive the bean through their constructor (#41).
    public static TerritoryWarManager getInstance() {
        WorldPartition.assertOwner();
        final TerritoryWarManager current = instance;
        if (current == null) {
            throw new IllegalStateException("TerritoryWarManager is used before the Spring context created it.");
        }
        return current;
    }
}

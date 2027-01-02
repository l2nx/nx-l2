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
package app.l2nx.highfive.entity.clan;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;
import static app.l2nx.highfive.repository.LegacyValues.nullIfZero;
import static app.l2nx.highfive.repository.LegacyValues.textOrNull;
import static app.l2nx.highfive.repository.LegacyValues.zeroIfNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clan.ClanMembershipChanged;
import app.l2nx.highfive.clan.ClanRanks;
import app.l2nx.highfive.clan.ClanSkillGrants;
import app.l2nx.highfive.clan.ClanSkills;
import app.l2nx.highfive.clan.ClanSubunit;
import app.l2nx.highfive.clan.ClanSubunits;
import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.clan.CrestTable;
import app.l2nx.highfive.clan.view.ClanClosed;
import app.l2nx.highfive.clan.view.ClanShown;
import app.l2nx.highfive.clan.view.ClanSkillsShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.ClanWarehouse;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.repository.character.model.CharacterClanMember;
import app.l2nx.highfive.repository.clan.model.ClanNotice;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.repository.clan.model.ClanWar;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.skill.SkillList;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

@Slf4j
@SingleWriter
public class Clan {
    public static final int MAX_REPUTATION_SCORE = 100_000_000;

    public static final int PENALTY_TYPE_CLAN_LEAVED = 1;
    public static final int PENALTY_TYPE_CLAN_DISMISSED = 2;
    public static final int PENALTY_TYPE_DISMISS_CLAN = 3;
    public static final int PENALTY_TYPE_DISSOLVE_ALLY = 4;

    public static final int SUBUNIT_ACADEMY = -1;
    /** Clan subunit type of Royal Guard A */
    public static final int SUBUNIT_ROYAL1 = 100;
    /** Clan subunit type of Royal Guard B */
    public static final int SUBUNIT_ROYAL2 = 200;
    /** Clan subunit type of Order of Knights A-1 */
    public static final int SUBUNIT_KNIGHT1 = 1001;
    /** Clan subunit type of Order of Knights A-2 */
    public static final int SUBUNIT_KNIGHT2 = 1002;
    /** Clan subunit type of Order of Knights B-1 */
    public static final int SUBUNIT_KNIGHT3 = 2001;
    /** Clan subunit type of Order of Knights B-2 */
    public static final int SUBUNIT_KNIGHT4 = 2002;

    private String name;

    private int id;

    private final UUID persistentId;

    private ClanMember leader;

    // The stored leader of a clan restored without its leader member, kept so a save does not lose it.
    private UUID storedLeaderId;

    /** Members by object id, in the order they were restored or joined. */
    private final Int2ObjectLinkedOpenHashMap<ClanMember> members = new Int2ObjectLinkedOpenHashMap<>();

    private String allyName;

    private int allyId = 0;

    private int level;

    private int castleId;

    private int fortId;

    private int hideoutId;

    private int crestId;

    private int crestLargeId;

    private int allyCrestId;

    private int auctionBiddedAt = 0;

    private long allyPenaltyExpiryTime;

    private int allyPenaltyType;

    private long charPenaltyExpiryTime;

    private long dissolvingExpiryTime;
    private long dissolutionBanEndsAt;

    private long hallSaleBanEndsAt;

    private int bloodAllianceCount;

    private int bloodOathCount;

    private final ItemContainer warehouse = new ClanWarehouse(this);

    /** Ids of the clans this clan declared war on, in declaration order. */
    private final IntLinkedOpenHashSet warList = new IntLinkedOpenHashSet();

    /** Until when, in epoch milliseconds, by the clan a war this one had declared was over with. */
    private final Int2LongLinkedOpenHashMap truces = new Int2LongLinkedOpenHashMap();

    /** Ids of the clans that declared war on this clan, in declaration order. */
    private final IntLinkedOpenHashSet attackerList = new IntLinkedOpenHashSet();

    private final ClanRanks ranks = new ClanRanks();

    private final ClanSubunits subunits = new ClanSubunits();
    private final ClanSkills skills = new ClanSkills(subunits);

    private int reputationScore = 0;

    private int rank = 0;

    private String notice;

    private boolean noticeEnabled = false;

    private static final int MAX_NOTICE_LENGTH = 8192;

    private int newLeaderId;

    private int siegeKills;
    private int siegeDeaths;

    public Clan(int clanId, StoredClan stored) {
        id = clanId;
        persistentId = stored.row().id();
        restore(stored);
        warehouse.restore();
    }

    public Clan(int clanId, UUID persistentId, String clanName) {
        id = clanId;
        this.persistentId = persistentId;
        name = clanName;
    }

    public String getName() {
        WorldPartition.assertOwner();
        return name;
    }

    public void setName(String name) {
        WorldPartition.assertOwner();
        this.name = name;
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public ClanMember getLeader() {
        WorldPartition.assertOwner();
        return leader;
    }

    public String getAllyName() {
        WorldPartition.assertOwner();
        return allyName;
    }

    public void setAllyName(String allyName) {
        WorldPartition.assertOwner();
        this.allyName = allyName;
    }

    public int getAllyId() {
        WorldPartition.assertOwner();
        return allyId;
    }

    public void setAllyId(int allyId) {
        WorldPartition.assertOwner();
        this.allyId = allyId;
    }

    public int getLevel() {
        WorldPartition.assertOwner();
        return level;
    }

    public int getCastleId() {
        WorldPartition.assertOwner();
        return castleId;
    }

    public void setCastleId(int castleId) {
        WorldPartition.assertOwner();
        this.castleId = castleId;
    }

    public int getFortId() {
        WorldPartition.assertOwner();
        return fortId;
    }

    public void setFortId(int fortId) {
        WorldPartition.assertOwner();
        this.fortId = fortId;
    }

    public int getHideoutId() {
        WorldPartition.assertOwner();
        return hideoutId;
    }

    public void setHideoutId(int hideoutId) {
        WorldPartition.assertOwner();
        this.hideoutId = hideoutId;
    }

    public int getCrestId() {
        WorldPartition.assertOwner();
        return crestId;
    }

    public void setCrestId(int crestId) {
        WorldPartition.assertOwner();
        this.crestId = crestId;
    }

    public int getCrestLargeId() {
        WorldPartition.assertOwner();
        return crestLargeId;
    }

    public void setCrestLargeId(int crestLargeId) {
        WorldPartition.assertOwner();
        this.crestLargeId = crestLargeId;
    }

    public int getAllyCrestId() {
        WorldPartition.assertOwner();
        return allyCrestId;
    }

    public void setAllyCrestId(int allyCrestId) {
        WorldPartition.assertOwner();
        this.allyCrestId = allyCrestId;
    }

    public int getAuctionBiddedAt() {
        WorldPartition.assertOwner();
        return auctionBiddedAt;
    }

    public long getAllyPenaltyExpiryTime() {
        WorldPartition.assertOwner();
        return allyPenaltyExpiryTime;
    }

    public int getAllyPenaltyType() {
        WorldPartition.assertOwner();
        return allyPenaltyType;
    }

    public long getCharPenaltyExpiryTime() {
        WorldPartition.assertOwner();
        return charPenaltyExpiryTime;
    }

    public void setCharPenaltyExpiryTime(long charPenaltyExpiryTime) {
        WorldPartition.assertOwner();
        this.charPenaltyExpiryTime = charPenaltyExpiryTime;
    }

    public long getDissolvingExpiryTime() {
        WorldPartition.assertOwner();
        return dissolvingExpiryTime;
    }

    public void setDissolvingExpiryTime(long dissolvingExpiryTime) {
        WorldPartition.assertOwner();
        this.dissolvingExpiryTime = dissolvingExpiryTime;
    }

    public int getBloodAllianceCount() {
        WorldPartition.assertOwner();
        return bloodAllianceCount;
    }

    public int getBloodOathCount() {
        WorldPartition.assertOwner();
        return bloodOathCount;
    }

    public ClanRanks getRanks() {
        WorldPartition.assertOwner();
        return ranks;
    }

    public ClanSkills getSkills() {
        WorldPartition.assertOwner();
        return skills;
    }

    public ClanSubunits getSubunits() {
        WorldPartition.assertOwner();
        return subunits;
    }

    public ItemContainer getWarehouse() {
        WorldPartition.assertOwner();
        return warehouse;
    }

    /**
     * Adds the ids of the clans this clan declared war on to the target, in declaration order. A caller passes a
     * {@link ScratchBuffers#intEmpty()} lease.
     */
    public void collectWarList(IntCollection target) {
        WorldPartition.assertOwner();
        target.addAll(warList);
    }

    /**
     * Adds the ids of the clans that declared war on this clan to the target, in declaration order. A caller passes a
     * {@link ScratchBuffers#intEmpty()} lease.
     */
    public void collectAttackerList(IntCollection target) {
        WorldPartition.assertOwner();
        target.addAll(attackerList);
    }

    public int getReputationScore() {
        WorldPartition.assertOwner();
        return reputationScore;
    }

    public int getRank() {
        WorldPartition.assertOwner();
        return rank;
    }

    public boolean isNoticeEnabled() {
        WorldPartition.assertOwner();
        return noticeEnabled;
    }

    public int getNewLeaderId() {
        WorldPartition.assertOwner();
        return newLeaderId;
    }

    public int getLeaderId() {
        WorldPartition.assertOwner();
        return leader != null ? leader.getObjectId() : 0;
    }

    public void setLeader(ClanMember leader) {
        WorldPartition.assertOwner();
        this.leader = leader;
        members.put(leader.getObjectId(), leader);
    }

    /** @return {@code null} when the leader is not in the world, and for a clan restored without its leader */
    public Player getLeaderPlayer() {
        WorldPartition.assertOwner();
        return leader == null ? null : leader.getPlayer();
    }

    /**
     * @return the clan leader's name, or {@code null} for a clan restored without its leader.
     */
    public String getLeaderName() {
        WorldPartition.assertOwner();
        if (leader == null) {
            log.warn("Clan {} has no leader", this);
            return null;
        }

        return leader.getName();
    }

    private void addClanMember(ClanMember member) {
        members.put(member.getObjectId(), member);
    }

    public void addClanMember(Player player, int pledgeType) {
        WorldPartition.assertOwner();
        final ClanMember member = new ClanMember(this, player, pledgeType);
        addClanMember(member);

        player.setClan(this);
        member.setPlayer(player);
        player.tell(ClanSkillsShown.of(this));
    }

    public ClanMember getClanMember(String name) {
        WorldPartition.assertOwner();
        for (ClanMember temp : members.values()) {
            if (temp.getName().equals(name)) {
                return temp;
            }
        }

        return null;
    }

    public ClanMember getClanMember(int objectId) {
        WorldPartition.assertOwner();
        return members.get(objectId);
    }

    /** @param joinPenaltyEndsAt epoch milliseconds, 0 for no penalty; a member of the academy never gets one */
    public void removeClanMember(int objectId, long joinPenaltyEndsAt) {
        WorldPartition.assertOwner();
        final ClanMember exMember = members.get(objectId);
        if (exMember == null) {
            log.warn("Member Object ID: {} not found in clan while trying to remove", objectId);
            return;
        }

        forgetMember(exMember);
        takeFrom(exMember, joinPenaltyEndsAt);
    }

    /** What the character has from the clan, after {@link #forgetMember}. */
    public void takeFrom(ClanMember exMember, long joinPenaltyEndsAt) {
        WorldPartition.assertOwner();
        final int objectId = exMember.getObjectId();
        final long penaltyEndsAt = exMember.getPledgeType() == SUBUNIT_ACADEMY ? 0 : joinPenaltyEndsAt;
        final long createPenaltyEndsAt = exMember == leader ? foundingPenaltyFromNow() : 0;
        ClanTable.getInstance()
                .removeMember(
                        objectId, penaltyEndsAt, createPenaltyEndsAt, player -> leftWhileOnline(player, penaltyEndsAt));
    }

    /** In the memory of the clan only: the caller stores the character. */
    public void forgetMember(ClanMember exMember) {
        WorldPartition.assertOwner();
        members.remove(exMember.getObjectId());
        final Player player = exMember.getPlayer();
        if (player != null) {
            player.setClan(null);
            if (exMember == leader) {
                player.setClanCreateExpiryTime(foundingPenaltyFromNow());
            }
        }

        // Back in the clan one day, they would become the leader without being named again.
        if (newLeaderId == exMember.getObjectId()) {
            newLeaderId = 0;
        }

        final ClanSubunit led = subunits.get(subunits.getLedBy(exMember.getObjectId()));
        if (led != null) {
            led.setLeaderId(0);
        }

        if (exMember.getApprentice() != 0) {
            final ClanMember apprentice = getClanMember(exMember.getApprentice());
            if (apprentice != null) {
                apprentice.setApprenticeAndSponsor(0, 0);
            }
        }

        if (exMember.getSponsor() != 0) {
            final ClanMember sponsor = getClanMember(exMember.getSponsor());
            if (sponsor != null) {
                sponsor.setApprenticeAndSponsor(0, 0);
            }
        }

        if (GameSettings.CLAN.get().takesCircletsBack()) {
            CastleManager.getInstance().removeCirclet(exMember, getCastleId());
        }
    }

    private static long foundingPenaltyFromNow() {
        return ClockBridge.wallMillis() + GameSettings.CLAN.get().createAfter().toMillis();
    }

    private void leftWhileOnline(Player player, long joinPenaltyEndsAt) {
        if (player.getObjectId() == getLeaderId()) {
            SiegeManager.getInstance().removeSiegeSkills(player);
            player.setClanCreateExpiryTime(foundingPenaltyFromNow());
        }

        ClanSkillGrants.take(player);

        if (getCastleId() > 0) {
            final Castle castle = CastleManager.getInstance().getCastleByOwner(this);
            if (castle != null) {
                castle.removeResidentialSkills(player);
            }
        }

        if (getFortId() > 0) {
            final Fort fort = FortManager.getInstance().getFortByOwner(this);
            if (fort != null) {
                fort.removeResidentialSkills(player);
            }
        }

        // In another one already, when this clan was dissolved with many members.
        final Clan next = player.getClan() == this ? null : player.getClan();
        if (next == null) {
            player.setClan(null);
            player.tell(new ClanClosed());
        } else {
            ClanSkillGrants.give(player);
        }
        SkillList.showSoon(player);
        player.setClanJoinExpiryTime(joinPenaltyEndsAt);
        // Of the items the clan, its residences and the social class allowed.
        player.checkItemRestriction();
        player.broadcastUserInfo();
        SiegeSides.sideChanged(player);
        RelationUpdates.changedBothWays(player);
        DomainEvents.publish(new ClanMembershipChanged(player));
    }

    /** A read-only snapshot in member order; {@link #getClanMember(int)} and the counts copy nothing. */
    public List<ClanMember> getMembers() {
        WorldPartition.assertOwner();
        return members.isEmpty()
                ? ObjectLists.emptyList()
                : ObjectLists.unmodifiable(new ObjectArrayList<>(members.values()));
    }

    /**
     * Adds the members to the target in member order. A caller that walks the members passes a {@link ScratchBuffers}
     * lease, which spares the copy {@link #getMembers()} allocates.
     */
    public void collectMembers(List<? super ClanMember> target) {
        WorldPartition.assertOwner();
        target.addAll(members.values());
    }

    public int getMembersCount() {
        WorldPartition.assertOwner();
        return members.size();
    }

    public List<Player> getOnlineMembers(int exclude) {
        WorldPartition.assertOwner();
        final List<Player> onlineMembers = new ObjectArrayList<>();
        collectOnlineMembers(onlineMembers, exclude);
        return onlineMembers;
    }

    private void collectOnlineMembers(List<? super Player> into, int exclude) {
        for (ClanMember member : members.values()) {
            if (member.isOnline() && (member.getObjectId() != exclude)) {
                into.add(member.getPlayer());
            }
        }
    }

    /** Without hidden game masters. */
    public int getOnlineMembersCount() {
        WorldPartition.assertOwner();
        int count = 0;
        for (ClanMember member : members.values()) {
            if (member.isKnownOnline()) {
                count++;
            }
        }

        return count;
    }

    /** The level alone: {@code ClanGrowth} changes what comes with it. */
    public void setLevel(int level) {
        WorldPartition.assertOwner();
        this.level = level;
    }

    public boolean isMember(int id) {
        WorldPartition.assertOwner();
        return (id != 0) && members.containsKey(id);
    }

    public void increaseBloodAllianceCount() {
        WorldPartition.assertOwner();
        bloodAllianceCount += SiegeManager.getInstance().getBloodAllianceReward();
        WorldPartition.writeBehind().join(persistentId);
    }

    public void resetBloodAllianceCount() {
        WorldPartition.assertOwner();
        bloodAllianceCount = 0;
        WorldPartition.writeBehind().join(persistentId);
    }

    public void increaseBloodOathCount() {
        WorldPartition.assertOwner();
        bloodOathCount += GameSettings.FORTRESS.get().bloodOaths();
        WorldPartition.writeBehind().join(persistentId);
    }

    public void resetBloodOathCount() {
        WorldPartition.assertOwner();
        bloodOathCount = 0;
        WorldPartition.writeBehind().join(persistentId);
    }

    /**
     * Saves a residence the clan takes or loses in one transaction with the clan. The owner column is unique, and the
     * clan can take another residence before the loss of the first is saved.
     */
    public void saveWithResidence(UUID residenceId) {
        WorldPartition.assertOwner();
        WorldPartition.writeBehind().link(List.of(getPersistentId(), residenceId), List.of());
    }

    public UUID getPersistentId() {
        WorldPartition.assertOwner();
        return persistentId;
    }

    public ClanRow clanRow() {
        WorldPartition.assertOwner();
        return ClanRow.builder()
                .id(persistentId)
                .name(name)
                .clanLevel(level)
                .reputationScore(reputationScore)
                .bloodAllianceCount(bloodAllianceCount)
                .bloodOathCount(bloodOathCount)
                .leaderCharacterId(leader == null ? storedLeaderId : idOrNull(leader.getObjectId()))
                .newLeaderCharacterId(idOrNull(newLeaderId))
                .allyClanId(idOrNull(allyId))
                .allyName(allyName)
                .crestId(nullIfZero(crestId))
                .crestLargeId(nullIfZero(crestLargeId))
                .allyCrestId(nullIfZero(allyCrestId))
                .bidClanHallId(nullIfZero(auctionBiddedAt))
                .allyPenaltyEndsAt(instantOrNull(allyPenaltyExpiryTime))
                .allyPenaltyType(allyPenaltyExpiryTime == 0 ? null : nullIfZero(allyPenaltyType))
                .characterPenaltyEndsAt(instantOrNull(charPenaltyExpiryTime))
                .dissolvingEndsAt(instantOrNull(dissolvingExpiryTime))
                .dissolutionBanEndsAt(instantOrNull(dissolutionBanEndsAt))
                .hallSaleBanEndsAt(instantOrNull(hallSaleBanEndsAt))
                .build();
    }

    /** A notice never written and disabled has no row. */
    public List<ClanNotice> noticeRows() {
        WorldPartition.assertOwner();
        if ((notice == null) && !noticeEnabled) {
            return List.of();
        }
        return List.of(ClanNotice.builder()
                .clanId(persistentId)
                .enabled(noticeEnabled)
                .notice(notice)
                .build());
    }

    /** The wars the clan declared, also those with a truce; a clan that left memory names no row. */
    public List<ClanWar> warRows() {
        WorldPartition.assertOwner();
        final List<ClanWar> rows = new ArrayList<>(warList.size() + truces.size());
        warList.forEach(enemyClanId -> addWarRow(rows, enemyClanId, null));
        truces.int2LongEntrySet()
                .forEach(truce -> addWarRow(rows, truce.getIntKey(), Instant.ofEpochMilli(truce.getLongValue())));
        return rows;
    }

    private void addWarRow(List<ClanWar> rows, int enemyClanId, Instant truceEndsAt) {
        final UUID enemyId = idOrNull(enemyClanId);
        if (enemyId != null) {
            rows.add(new ClanWar(new ClanWar.Key(persistentId, enemyId), truceEndsAt));
        }
    }

    private void restore(StoredClan stored) {
        final ClanRow clanData = stored.row();
        setName(clanData.name());
        setLevel(clanData.clanLevel());
        setCastleId(stored.castleId());
        bloodAllianceCount = clanData.bloodAllianceCount();
        bloodOathCount = clanData.bloodOathCount();
        setAllyId(handleOrZero(clanData.allyClanId()));
        setAllyName(clanData.allyName());
        setAllyPenaltyExpiryTime(
                epochMillisOrZero(clanData.allyPenaltyEndsAt()),
                clanData.allyPenaltyType() == null ? 0 : clanData.allyPenaltyType());
        if (allyPenaltyExpiryTime < ClockBridge.wallMillis()) {
            setAllyPenaltyExpiryTime(0, 0);
        }

        setCharPenaltyExpiryTime(epochMillisOrZero(clanData.characterPenaltyEndsAt()));
        if (charPenaltyExpiryTime < ClockBridge.wallMillis()) {
            setCharPenaltyExpiryTime(0);
        }

        setDissolvingExpiryTime(epochMillisOrZero(clanData.dissolvingEndsAt()));
        dissolutionBanEndsAt = epochMillisOrZero(clanData.dissolutionBanEndsAt());
        hallSaleBanEndsAt = epochMillisOrZero(clanData.hallSaleBanEndsAt());

        setCrestId(zeroIfNull(clanData.crestId()));
        setCrestLargeId(zeroIfNull(clanData.crestLargeId()));
        setAllyCrestId(zeroIfNull(clanData.allyCrestId()));

        reputationScore = clanData.reputationScore();
        auctionBiddedAt = zeroIfNull(clanData.bidClanHallId());
        newLeaderId = handleOrZero(clanData.newLeaderCharacterId());

        final int leaderId = IdManager.getInstance().handleOf(clanData.leaderCharacterId());
        for (CharacterClanMember clanMember : stored.members()) {
            final ClanMember member = new ClanMember(this, clanMember);
            if (member.getObjectId() == leaderId) {
                setLeader(member);
            } else {
                addClanMember(member);
            }
        }
        if (leader == null) {
            storedLeaderId = clanData.leaderCharacterId();
        }
        members.values().forEach(ClanMember::forgetBrokenLinks);

        subunits.restore(stored.subPledges());
        ranks.restore(stored.privileges());
        skills.restore(stored.skills());
        if (stored.notice() != null) {
            noticeEnabled = stored.notice().enabled();
            notice = stored.notice().notice();
        }
    }

    private static int handleOrZero(UUID id) {
        return id == null ? 0 : IdManager.getInstance().handleOf(id);
    }

    private static UUID idOrNull(int handle) {
        return handle <= 0 ? null : IdManager.getInstance().findId(handle).orElse(null);
    }

    private void storeNotice(String noticeValue, boolean enabled) {
        notice = textOrNull(StringUtils.left(noticeValue, MAX_NOTICE_LENGTH));
        noticeEnabled = enabled;
    }

    public void setNoticeEnabled(boolean enabled) {
        WorldPartition.assertOwner();
        storeNotice(getNotice(), enabled);
    }

    public void setNotice(String notice) {
        WorldPartition.assertOwner();
        storeNotice(notice, noticeEnabled);
    }

    /**
     * @return the notice without tags, or {@code null} when the clan has none or it carries a bypass action.
     */
    public String getNotice() {
        WorldPartition.assertOwner();
        if (notice == null) {
            return null;
        }

        final String text = notice.toLowerCase(Locale.ROOT);
        if (text.contains("action") && text.contains("bypass")) {
            return null;
        }

        final String withoutTags = notice.replaceAll("<.*?>", "");
        return withoutTags.isEmpty() ? null : withoutTags;
    }

    public void broadcastToOnlineAllyMembers(ViewEvent event) {
        WorldPartition.assertOwner();
        for (Clan clan : ClanTable.getInstance().getClanAllies(allyId)) {
            clan.broadcastToOnlineMembers(event);
        }
    }

    public void broadcastToOnlineMembers(ViewEvent event) {
        WorldPartition.assertOwner();
        try (Snapshot<Player> online = ScratchBuffers.empty()) {
            collectOnlineMembers(online, 0);
            Replication.tell(online, event);
        }
    }

    public void broadcastToOtherOnlineMembers(ViewEvent event, Player player) {
        WorldPartition.assertOwner();
        try (Snapshot<Player> online = ScratchBuffers.empty()) {
            collectOnlineMembers(online, 0);
            online.remove(player);
            Replication.tell(online, event);
        }
    }

    @Override
    public String toString() {
        return name + "[" + id + "]";
    }

    public boolean isAtWarWith(int id) {
        WorldPartition.assertOwner();
        return warList.contains(id);
    }

    public boolean isAtWarWith(Clan clan) {
        WorldPartition.assertOwner();
        return warList.contains(clan.id);
    }

    public boolean isAtWarAttacker(int id) {
        WorldPartition.assertOwner();
        return attackerList.contains(id);
    }

    public void setEnemyClan(Clan clan) {
        WorldPartition.assertOwner();
        setEnemyClan(clan.id);
    }

    public void setEnemyClan(int id) {
        WorldPartition.assertOwner();
        warList.add(id);
        truces.remove(id);
    }

    public void setAttackerClan(Clan clan) {
        WorldPartition.assertOwner();
        attackerList.add(clan.id);
    }

    public void setAttackerClan(int clan) {
        WorldPartition.assertOwner();
        attackerList.add(clan);
    }

    /** Nothing for a war this clan has not declared. @param truceEndsAt epoch milliseconds */
    public void endWarWith(Clan enemy, long truceEndsAt) {
        WorldPartition.assertOwner();
        if (warList.remove(enemy.id)) {
            truces.put(enemy.id, truceEndsAt);
        }
    }

    /** @param endsAt epoch milliseconds */
    public void restoreTruce(int enemyClanId, long endsAt) {
        WorldPartition.assertOwner();
        truces.put(enemyClanId, endsAt);
    }

    /** Whether a war this clan had declared was over too short a time ago for the next. */
    public boolean hasTruceWith(Clan enemy) {
        WorldPartition.assertOwner();
        return truces.get(enemy.id) > ClockBridge.wallMillis();
    }

    /** For a clan that is no more: neither a war with it is left nor a truce. */
    public void deleteEnemyClan(int clanId) {
        WorldPartition.assertOwner();
        warList.remove(clanId);
        truces.remove(clanId);
    }

    public void deleteAttackerClan(Clan clan) {
        WorldPartition.assertOwner();
        attackerList.remove(clan.id);
    }

    public void deleteAttackerClan(int clanId) {
        WorldPartition.assertOwner();
        attackerList.remove(clanId);
    }

    public boolean isAtWar() {
        WorldPartition.assertOwner();
        return !warList.isEmpty();
    }

    public void broadcastClanStatus() {
        WorldPartition.assertOwner();
        MassWork.run(Kind.CROWD, this::showWindowToAll);
    }

    private void showWindowToAll() {
        final ClanShown window = ClanWindows.windowOf(this);
        try (Snapshot<Player> online = ScratchBuffers.empty()) {
            collectOnlineMembers(online, 0);
            Replication.tell(online, new ClanClosed());
            Replication.tell(online, window);
            online.forEach(Player::updateUserInfo);
        }
    }

    private void broadcastOnlineMembersInfo() {
        try (Snapshot<Player> online = ScratchBuffers.empty()) {
            collectOnlineMembers(online, 0);
            for (Player member : online) {
                member.broadcastUserInfo();
            }
        }
    }

    public void addReputationScore(int value) {
        WorldPartition.assertOwner();
        setReputationScore(reputationScore + value);
    }

    public void takeReputationScore(int value) {
        WorldPartition.assertOwner();
        setReputationScore(reputationScore - value);
    }

    private void setReputationScore(int value) {
        final boolean wereHeldBack = reputationScore < 0;
        reputationScore = Math.clamp(value, -MAX_REPUTATION_SCORE, MAX_REPUTATION_SCORE);

        final boolean areHeldBack = reputationScore < 0;
        if (areHeldBack != wereHeldBack) {
            broadcastToOnlineMembers(
                    MessageShown.of(
                            areHeldBack
                                    ? MessageKey
                                            .SINCE_THE_CLAN_REPUTATION_SCORE_HAS_DROPPED_TO_0_OR_LOWER_YOUR_CLAN_SKILL_S_WILL_BE_DE_ACTIVATED
                                    : MessageKey
                                            .CLAN_SKILLS_WILL_NOW_BE_ACTIVATED_SINCE_THE_CLAN_S_REPUTATION_SCORE_IS_0_OR_HIGHER));
            switchMemberSkills();
        }

        ClanWindows.tellChanged(this);
        WorldPartition.writeBehind().join(persistentId);
    }

    /** Also of who plays offline: that character goes on fighting. */
    private void switchMemberSkills() {
        for (ClanMember member : members.values()) {
            if (member.getPlayer() != null) {
                ClanSkillGrants.followReputation(member.getPlayer());
            }
        }
    }

    public void setRank(int rank) {
        WorldPartition.assertOwner();
        this.rank = rank;
    }

    public void setAuctionBiddedAt(int id) {
        WorldPartition.assertOwner();
        auctionBiddedAt = id;
        WorldPartition.writeBehind().join(persistentId);
    }

    public boolean isBannedFromDissolution() {
        WorldPartition.assertOwner();
        return dissolutionBanEndsAt > ClockBridge.wallMillis();
    }

    /** @param endsAt epoch milliseconds */
    public void banDissolutionUntil(long endsAt) {
        WorldPartition.assertOwner();
        dissolutionBanEndsAt = endsAt;
        WorldPartition.writeBehind().join(persistentId);
    }

    public boolean isBannedFromHallSales() {
        WorldPartition.assertOwner();
        return hallSaleBanEndsAt > ClockBridge.wallMillis();
    }

    /** @param endsAt epoch milliseconds */
    public void banHallSalesUntil(long endsAt) {
        WorldPartition.assertOwner();
        hallSaleBanEndsAt = endsAt;
        WorldPartition.writeBehind().join(persistentId);
    }

    public void setAllyPenaltyExpiryTime(long expiryTime, int penaltyType) {
        WorldPartition.assertOwner();
        allyPenaltyExpiryTime = expiryTime;
        allyPenaltyType = penaltyType;
    }

    /** A {@code crestId} of 0 removes the crest. */
    public void changeClanCrest(int crestId) {
        WorldPartition.assertOwner();
        final int replaced = this.crestId;
        setCrestId(crestId);
        CrestTable.getInstance().forget(replaced, List.of(this));
        broadcastOnlineMembersInfo();
    }

    /** A {@code crestId} of 0 removes the crest. */
    public void changeAllyCrest(int crestId, boolean onlyThisClan) {
        WorldPartition.assertOwner();
        if (onlyThisClan) {
            setAllyCrestId(crestId);
            broadcastOnlineMembersInfo();
            return;
        }
        final int replaced = allyCrestId;
        final List<Clan> alliance = ClanTable.getInstance().getClanAllies(allyId);
        for (Clan clan : alliance) {
            clan.setAllyCrestId(crestId);
            clan.broadcastOnlineMembersInfo();
        }
        CrestTable.getInstance().forget(replaced, alliance);
    }

    /** A {@code crestId} of 0 removes the crest. */
    public void changeLargeCrest(int crestId) {
        WorldPartition.assertOwner();
        final int replaced = crestLargeId;
        setCrestLargeId(crestId);
        CrestTable.getInstance().forget(replaced, List.of(this));
        broadcastOnlineMembersInfo();
    }

    public void setNewLeaderId(int objectId) {
        WorldPartition.assertOwner();
        newLeaderId = objectId;
    }

    public String getNewLeaderName() {
        WorldPartition.assertOwner();
        return CharInfoTable.getInstance().getNameById(newLeaderId);
    }

    public int getSiegeKills() {
        WorldPartition.assertOwner();
        return siegeKills;
    }

    public int getSiegeDeaths() {
        WorldPartition.assertOwner();
        return siegeDeaths;
    }

    public int addSiegeKill() {
        WorldPartition.assertOwner();
        return ++siegeKills;
    }

    public int addSiegeDeath() {
        WorldPartition.assertOwner();
        return ++siegeDeaths;
    }

    public void clearSiegeKills() {
        WorldPartition.assertOwner();
        siegeKills = 0;
    }

    public void clearSiegeDeaths() {
        WorldPartition.assertOwner();
        siegeDeaths = 0;
    }
}

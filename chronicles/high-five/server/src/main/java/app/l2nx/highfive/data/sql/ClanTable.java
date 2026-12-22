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
package app.l2nx.highfive.data.sql;

import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAggregate;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.clan.StoredClan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.managers.AirShipManager;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.clan.ClanNoticeRepository;
import app.l2nx.highfive.repository.clan.ClanRankPrivilegeRepository;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.repository.clan.ClanSkillRepository;
import app.l2nx.highfive.repository.clan.ClanSubPledgeRepository;
import app.l2nx.highfive.repository.clan.ClanWarRepository;
import app.l2nx.highfive.repository.clan.model.ClanNotice;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.repository.clan.model.ClanSkill;
import app.l2nx.highfive.repository.clan.model.ClanWar;
import app.l2nx.highfive.repository.clan.model.RankPrivilege;
import app.l2nx.highfive.repository.clan.model.SubPledgeRow;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import app.l2nx.highfive.util.Names;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOffExecution;

@Slf4j
@Component
@SingleWriter
public class ClanTable {
    private static ClanTable instance;

    private final Int2ObjectMap<Clan> clans = new Int2ObjectLinkedOpenHashMap<>();
    // Names and creators of clans whose row is being inserted: a second creation waits for none of them.
    private final Set<String> creatingNames = new HashSet<>();
    private final Set<Integer> creators = new HashSet<>();
    private final Set<Integer> dissolving = new HashSet<>();

    private final ClanRepository clanRepository;
    private final ClanNoticeRepository noticeRepository;
    private final ClanRankPrivilegeRepository rankPrivilegeRepository;
    private final ClanSkillRepository skillRepository;
    private final ClanSubPledgeRepository subPledgeRepository;
    private final ClanWarRepository warRepository;
    private final CastleStateRepository castleStateRepository;
    private final CharacterRepository characterRepository;
    private final JdbcAggregateOperations template;
    private final IdentityRegistry registry;
    private final BackgroundQueries queries;
    private final PlayerPersistenceManager persistence;

    public ClanTable(
            ClanRepository clanRepository,
            ClanNoticeRepository noticeRepository,
            ClanRankPrivilegeRepository rankPrivilegeRepository,
            ClanSkillRepository skillRepository,
            ClanSubPledgeRepository subPledgeRepository,
            ClanWarRepository warRepository,
            CastleStateRepository castleStateRepository,
            CharacterRepository characterRepository,
            JdbcAggregateOperations template,
            IdentityRegistry registry,
            BackgroundQueries queries,
            PlayerPersistenceManager persistence) {
        this.clanRepository = clanRepository;
        this.noticeRepository = noticeRepository;
        this.rankPrivilegeRepository = rankPrivilegeRepository;
        this.skillRepository = skillRepository;
        this.subPledgeRepository = subPledgeRepository;
        this.warRepository = warRepository;
        this.castleStateRepository = castleStateRepository;
        this.characterRepository = characterRepository;
        this.template = template;
        this.registry = registry;
        this.queries = queries;
        this.persistence = persistence;
        instance = this;
    }

    /** Reads every clan table once; the rows read become the first saved-rows of each clan's aggregate. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        clanRepository.clearAllianceLeftovers();
        final Map<UUID, ClanNotice> notices =
                noticeRepository.findAll().stream().collect(Collectors.toMap(ClanNotice::clanId, Function.identity()));
        final Map<UUID, List<RankPrivilege>> privileges =
                byClan(rankPrivilegeRepository.findAll(), row -> row.id().clanId());
        final Map<UUID, List<SubPledgeRow>> subPledges =
                byClan(subPledgeRepository.findAll(), row -> row.id().clanId());
        final Map<UUID, List<ClanSkill>> skills =
                byClan(skillRepository.findAll(), row -> row.id().clanId());
        final Map<UUID, List<ClanWar>> wars =
                byClan(warRepository.findAll(), row -> row.id().clanId());
        final List<ClanRow> rows = clanRepository.findAll();
        for (ClanRow row : rows) {
            final int handle = registry.handleOf(row.id());
            final StoredClan stored = StoredClan.builder()
                    .row(row)
                    .notice(notices.get(row.id()))
                    .privileges(privileges.getOrDefault(row.id(), List.of()))
                    .subPledges(subPledges.getOrDefault(row.id(), List.of()))
                    .skills(skills.getOrDefault(row.id(), List.of()))
                    .wars(wars.getOrDefault(row.id(), List.of()))
                    .members(characterRepository.findClanMembers(handle))
                    .castleId(castleStateRepository
                            .findCastleIdByOwnerClanId(row.id())
                            .orElse(0))
                    .build();
            final Clan clan = new Clan(handle, stored);
            clans.put(handle, clan);
            WorldPartition.writeBehind().register(aggregate(clan, stored));
        }
        for (Clan clan : clans.values()) {
            if (clan.getDissolvingExpiryTime() != 0) {
                scheduleRemoveClan(clan.getId());
            }
        }

        log.info("Restored {} clans from the database.", rows.size());
        allianceCheck();
        restoreClanWars(wars.values().stream().flatMap(List::stream).toList());

        WorldPartition.loop()
                .scheduleAtFixedRate(this::updateClanRanks, 1000, 1200000, TimeUnit.MILLISECONDS); // 20 minutes.
    }

    private static <R> Map<UUID, List<R>> byClan(List<R> rows, Function<R, UUID> clanId) {
        return rows.stream().collect(Collectors.groupingBy(clanId));
    }

    /** Parts in parent-to-child order: every other table references the clan row. */
    private ClanAggregate aggregate(Clan clan, StoredClan stored) {
        final UUID id = clan.getPersistentId();
        return new ClanAggregate(
                id,
                List.of(
                        part(
                                "clans",
                                List.of(stored.row()),
                                () -> List.of(clan.clanRow()),
                                ClanRow::id,
                                () -> clanRepository.findById(id).stream().toList()),
                        part(
                                "clan_notices",
                                stored.notice() == null ? List.of() : List.of(stored.notice()),
                                clan::noticeRows,
                                ClanNotice::clanId,
                                () -> noticeRepository.findById(id).stream().toList()),
                        part(
                                "clan_rank_privileges",
                                stored.privileges(),
                                clan::privilegeRows,
                                RankPrivilege::id,
                                () -> rankPrivilegeRepository.findAllByClanId(id)),
                        part(
                                "clan_subpledges",
                                stored.subPledges(),
                                clan::subPledgeRows,
                                SubPledgeRow::id,
                                () -> subPledgeRepository.findAllByClanId(id)),
                        AggregatePart.keyed(
                                "clan_skills",
                                stored.skills(),
                                clan::skillRows,
                                ClanSkill::id,
                                skillRepository,
                                () -> skillRepository.findAllByClanId(id)),
                        part(
                                "clan_wars",
                                stored.wars(),
                                clan::warRows,
                                ClanWar::id,
                                () -> warRepository.findAllByClanId(id))));
    }

    private <K, R> AggregatePart<K, R> part(
            String table, List<R> loaded, Supplier<List<R>> current, Function<R, K> key, Supplier<List<R>> stored) {
        return AggregatePart.keyed(table, loaded, current, key, new TemplatePartWriter<>(template), stored);
    }

    public List<Clan> getClans() {
        WorldPartition.assertOwner();
        return List.copyOf(clans.values());
    }

    public int getClanCount() {
        WorldPartition.assertOwner();
        return clans.size();
    }

    public Clan getClan(int clanId) {
        WorldPartition.assertOwner();
        return clans.get(clanId);
    }

    /**
     * @return empty once the clan left the table: its row is about to be deleted, so no new row may reference it
     */
    public Optional<UUID> findPersistentId(int clanId) {
        WorldPartition.assertOwner();
        return Optional.ofNullable(clans.get(clanId)).map(Clan::getPersistentId);
    }

    /** Offline members count: a clan holds all its members. */
    public Optional<Clan> findClanOfMember(int characterHandle) {
        WorldPartition.assertOwner();
        for (Clan clan : clans.values()) {
            if (clan.isMember(characterHandle)) {
                return Optional.of(clan);
            }
        }

        return Optional.empty();
    }

    public Clan getClanByName(String clanName) {
        WorldPartition.assertOwner();
        for (Clan clan : clans.values()) {
            if (clan.getName().equalsIgnoreCase(clanName)) {
                return clan;
            }
        }

        return null;
    }

    /**
     * Inserts the clan row before memory knows the clan: every row that names a clan (its members' characters, its
     * castle, sieges) can then be saved without waiting for it. Creation is answered once the row is stored.
     *
     * @param created on the world loop: whether the clan exists now
     */
    public void createClan(Player player, String clanName, Consumer<Boolean> created) {
        WorldPartition.assertOwner();
        if (player == null) {
            created.accept(false);
            return;
        }

        if (10 > player.getLevel()) {
            player.tell(MessageKey.YOU_DO_NOT_MEET_THE_CRITERIA_IN_ORDER_TO_CREATE_A_CLAN);
            created.accept(false);
            return;
        }

        if ((0 != player.getClanId()) || creators.contains(player.getObjectId())) {
            player.tell(MessageKey.YOU_HAVE_FAILED_TO_CREATE_A_CLAN);
            created.accept(false);
            return;
        }

        if (ClockBridge.wallMillis() < player.getClanCreateExpiryTime()) {
            player.tell(MessageKey.YOU_MUST_WAIT_10_DAYS_BEFORE_CREATING_A_NEW_CLAN);
            created.accept(false);
            return;
        }

        if (!Names.isPlain(clanName) || (2 > clanName.length())) {
            player.tell(MessageKey.CLAN_NAME_IS_INVALID);
            created.accept(false);
            return;
        }

        if (16 < clanName.length()) {
            player.tell(MessageKey.CLAN_NAME_S_LENGTH_IS_INCORRECT);
            created.accept(false);
            return;
        }

        if ((null != getClanByName(clanName)) || creatingNames.contains(clanName.toLowerCase())) {
            alreadyExists(player, clanName);
            created.accept(false);
            return;
        }

        final int creatorId = player.getObjectId();
        final int clanId = IdManager.getInstance().getNextId();
        final ClanRow row = ClanRow.builder()
                .id(registry.assignId(clanId))
                .name(clanName)
                .leaderCharacterId(player.getCharacterId())
                .build();
        creatingNames.add(clanName.toLowerCase());
        creators.add(creatorId);
        queries.run(
                () -> template.insert(row),
                WorldPartition::offer,
                stored -> {
                    creatingNames.remove(clanName.toLowerCase());
                    creators.remove(creatorId);
                    final Player creator = World.getPlayer(creatorId);
                    if ((creator == null) || (creator.getClanId() != 0)) {
                        dropCreated(clanId, stored.id());
                        created.accept(false);
                        return;
                    }
                    created(creator, clanId, stored);
                    created.accept(true);
                },
                failure -> {
                    creatingNames.remove(clanName.toLowerCase());
                    creators.remove(creatorId);
                    IdManager.getInstance().releaseId(clanId);
                    final Player creator = World.getPlayer(creatorId);
                    if (failure instanceof DuplicateKeyException) {
                        if (creator != null) {
                            alreadyExists(creator, clanName);
                        }
                    } else {
                        log.error("Clan {} of {} not created", clanName, creatorId, failure);
                        if (creator != null) {
                            creator.tell(MessageKey.YOU_HAVE_FAILED_TO_CREATE_A_CLAN);
                        }
                    }
                    created.accept(false);
                });
    }

    private static void alreadyExists(Player player, String clanName) {
        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_ALREADY_EXISTS);
        sm.text(clanName);
        player.tell(sm.build());
    }

    // The creator left the world or joined another clan while the row was stored: the row goes again.
    private void dropCreated(int clanId, UUID id) {
        queries.run(
                () -> {
                    clanRepository.deleteById(id);
                    return id;
                },
                WorldPartition::offer,
                deleted -> IdManager.getInstance().releaseId(clanId),
                failure -> log.error("Clan {} whose creator left was not deleted", id, failure));
    }

    private void created(Player player, int clanId, ClanRow row) {
        final Clan clan = new Clan(clanId, row.id(), row.name());
        final ClanMember leader = new ClanMember(clan, player);
        clan.setLeader(leader);
        leader.setPlayer(player);
        player.setClan(clan);

        clans.put(clan.getId(), clan);
        WorldPartition.writeBehind()
                .register(aggregate(
                        clan,
                        StoredClan.builder()
                                .row(row)
                                .privileges(List.of())
                                .subPledges(List.of())
                                .skills(List.of())
                                .wars(List.of())
                                .members(List.of())
                                .build()));

        ClanWindows.show(player);
        player.tell(MessageKey.YOUR_CLAN_HAS_BEEN_CREATED);
    }

    /**
     * The clan has no members any more in one moment, so nobody can begin anything in its name. What each of them loses with
     * it is a piece of the mass work of the world. After the last one the clan gives back what it owns, and its row goes. A
     * second call meanwhile does nothing.
     */
    public void destroyClan(int clanId) {
        WorldPartition.assertOwner();
        final Clan clan = getClan(clanId);
        if ((clan == null) || !dissolving.add(clanId)) {
            return;
        }

        // Stored before the first member leaves: a server that dies in between goes on after its start.
        final long now = ClockBridge.wallMillis();
        if ((clan.getDissolvingExpiryTime() == 0) || (clan.getDissolvingExpiryTime() > now)) {
            clan.setDissolvingExpiryTime(now);
        }
        whenSaved(clan, ScheduledRetry.pauses(), () -> dissolve(clan));
    }

    private static void whenSaved(Clan clan, BackOffExecution pauses, Runnable next) {
        WorldPartition.writeBehind().save(clan.getPersistentId(), CommitMode.SYNCHRONOUS, outcome -> {
            if (outcome instanceof SaveOutcome.Committed) {
                next.run();
                return;
            }
            WorldPartition.loop()
                    .schedule(() -> whenSaved(clan, pauses, next), pauses.nextBackOff(), TimeUnit.MILLISECONDS);
        });
    }

    private void dissolve(Clan clan) {
        clan.broadcastToOnlineMembers(MessageShown.of(MessageKey.CLAN_HAS_DISPERSED));
        final ClanHallAuction auction = ClanHallAuctionManager.getInstance().getAuction(clan.getAuctionBiddedAt());
        if (auction != null) {
            auction.cancelBid(clan.getId());
        }

        final List<ClanMember> members = List.copyOf(clan.getMembers());
        members.forEach(clan::forgetMember);
        members.forEach(member -> MassWork.run(Kind.CROWD, () -> clan.takeFrom(member, 0)));
        MassWork.run(Kind.CROWD, () -> dissolved(clan));
    }

    private void dissolved(Clan clan) {
        final int clanId = clan.getId();
        dissolving.remove(clanId);
        // One commit, and the row goes after it: nothing is left without its clan, and no hall sale refers to the row.
        WorldPartition.writeBehind().move(() -> {
            clan.getWarehouse().destroyAllItems(ItemProcessType.DESTROY, null, null);
            releaseResidences(clan);
            WorldPartition.writeBehind().join(clan.getPersistentId());
            // With the penalty for founding: no clan is left after this that would set it again.
            final Player leader = clan.getLeaderPlayer();
            if (leader != null) {
                WorldPartition.writeBehind().join(leader.getCharacterId());
            }
        });
        // After the release: releasing a castle mid-siege runs midVictory, which ends the siege on a lone attacker with
        // no defender, so the owner's entry must still be present.
        for (Siege siege : SiegeManager.getInstance().getSieges()) {
            siege.removeDissolvedClan(clanId);
        }

        for (FortSiege siege : FortSiegeManager.getInstance().getSieges()) {
            siege.removeAttacker(clan);
        }

        for (SiegableHall hall :
                CHSiegeManager.getInstance().getConquerableHalls().values()) {
            hall.removeAttacker(clan);
        }

        clans.remove(clanId);
        AirShipManager.getInstance().releaseClan(clanId);
        // The war rows of the clan go with its row; the clans it fought forget the wars too.
        for (Clan other : clans.values()) {
            other.deleteEnemyClan(clanId);
            other.deleteAttackerClan(clanId);
        }

        whenSaved(clan, ScheduledRetry.pauses(), () -> deleteRow(clanId, clan.getPersistentId()));
    }

    /**
     * The clan leaves the write-behind once no save of it is in flight, and its row is deleted with its notice,
     * privileges, skills, sub-units and wars as a write of the clan: a save begun meanwhile would race the delete.
     */
    private void deleteRow(int clanId, UUID id) {
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        inFlight.whenIdle(id, () -> {
            WorldPartition.writeBehind().unregister(id);
            inFlight.tryBegin(id);
            queries.runUntilCommitted(
                    "Row of dissolved clan " + id,
                    () -> {
                        clanRepository.deleteById(id);
                        return id;
                    },
                    WorldPartition::offer,
                    deleted -> {
                        inFlight.end(id);
                        IdManager.getInstance().releaseId(clanId);
                    },
                    refusal -> inFlight.end(id));
        });
    }

    /**
     * Frees every residence the clan owns, which has no members any more: from each of them the residence would take its
     * skills. Must run while the clan is still in the table, where the release looks up the owner.
     */
    private void releaseResidences(Clan clan) {
        final Castle castle = CastleManager.getInstance().getCastleByOwner(clan);
        if (castle != null) {
            castle.removeOwner(clan);
            castle.setTaxPercent(0);
        }

        final Fort fort = FortManager.getInstance().getFortByOwner(clan);
        if (fort != null) {
            fort.removeOwner();
        }

        final ClanHall hall = ClanHallTable.getInstance().getAbstractHallByOwner(clan);
        if (hall == null) {
            return;
        }

        if (hall.isSiegableHall()) {
            hall.free();
            return;
        }

        WorldPartition.writeBehind().move(() -> {
            ClanHallTable.getInstance().setFree(hall.getId());
            ClanHallAuctionManager.getInstance().initNPC(hall.getId());
        });
    }

    /** A clan whose time ran out while the server was down goes with the first pass after the start. */
    public void scheduleRemoveClan(int clanId) {
        WorldPartition.assertOwner();
        final long wait = getClan(clanId).getDissolvingExpiryTime() - ClockBridge.wallMillis();
        WorldPartition.loop().schedule(() -> removeIfDue(clanId), Math.max(wait, 0), TimeUnit.MILLISECONDS);
    }

    private void removeIfDue(int clanId) {
        final Clan clan = getClan(clanId);
        if ((clan == null) || (clan.getDissolvingExpiryTime() == 0)) {
            return;
        }
        // Taken back and asked for again meanwhile.
        if (clan.getDissolvingExpiryTime() > ClockBridge.wallMillis()) {
            scheduleRemoveClan(clanId);
            return;
        }
        destroyClan(clanId);
    }

    public boolean isAllyExists(String allyName) {
        WorldPartition.assertOwner();
        for (Clan clan : clans.values()) {
            if ((clan.getAllyName() != null) && clan.getAllyName().equalsIgnoreCase(allyName)) {
                return true;
            }
        }

        return false;
    }

    public void storeClanWars(int clanId1, int clanId2) {
        WorldPartition.assertOwner();
        final Clan clan1 = getClan(clanId1);
        final Clan clan2 = getClan(clanId2);

        clan1.setEnemyClan(clan2);
        clan2.setAttackerClan(clan1);
        clan1.broadcastClanStatus();
        clan2.broadcastClanStatus();

        MessageShownBuilder msg = MessageShown.builder(
                MessageKey
                        .A_CLAN_WAR_HAS_BEEN_DECLARED_AGAINST_THE_CLAN_S1_IF_YOU_ARE_KILLED_DURING_THE_CLAN_WAR_BY_MEMBERS_OF_THE_OPPOSING_CLAN_YOU_WILL_ONLY_LOSE_A_QUARTER_OF_THE_NORMAL_EXPERIENCE_FROM_DEATH);
        msg.text(clan2.getName());
        clan1.broadcastToOnlineMembers(msg.build());

        msg = MessageShown.builder(MessageKey.S1_HAS_DECLARED_A_CLAN_WAR);
        msg.text(clan1.getName());
        clan2.broadcastToOnlineMembers(msg.build());
    }

    public void deleteClanWars(int clanId1, int clanId2) {
        WorldPartition.assertOwner();
        final Clan clan1 = getClan(clanId1);
        final Clan clan2 = getClan(clanId2);

        clan1.deleteEnemyClan(clan2);
        clan2.deleteAttackerClan(clan1);
        clan2.deleteEnemyClan(clan1);
        clan1.deleteAttackerClan(clan2);
        clan1.broadcastClanStatus();
        clan2.broadcastClanStatus();

        MessageShownBuilder msg = MessageShown.builder(MessageKey.THE_WAR_AGAINST_S1_CLAN_HAS_BEEN_STOPPED);
        msg.text(clan2.getName());
        clan1.broadcastToOnlineMembers(msg.build());
        msg = MessageShown.builder(MessageKey.THE_CLAN_S1_HAS_DECIDED_TO_STOP_THE_WAR);
        msg.text(clan1.getName());
        clan2.broadcastToOnlineMembers(msg.build());
    }

    private void restoreClanWars(List<ClanWar> wars) {
        for (ClanWar war : wars) {
            final int clanId = registry.handleOf(war.id().clanId());
            final int enemyClanId = registry.handleOf(war.id().enemyClanId());
            getClan(clanId).setEnemyClan(enemyClanId);
            getClan(enemyClanId).setAttackerClan(clanId);
        }
    }

    private void allianceCheck() {
        try (Snapshot<Clan> snapshot = ScratchBuffers.snapshot(clans.values())) {
            for (Clan clan : snapshot) {
                final int allyId = clan.getAllyId();
                if ((allyId != 0) && (clan.getId() != allyId) && !clans.containsKey(allyId)) {
                    clan.setAllyId(0);
                    clan.setAllyName(null);
                    clan.changeAllyCrest(0, true);
                    log.info("Removed alliance from clan: {}", clan);
                }
            }
        }
    }

    public List<Clan> getClanAllies(int allianceId) {
        WorldPartition.assertOwner();
        final List<Clan> clanAllies = new ArrayList<>();
        if (allianceId != 0) {
            for (Clan clan : clans.values()) {
                if ((clan != null) && (clan.getAllyId() == allianceId)) {
                    clanAllies.add(clan);
                }
            }
        }

        return clanAllies;
    }

    private void updateClanRanks() {
        for (Clan clan : clans.values()) {
            clan.setRank(getClanRank(clan));
        }
    }

    public int getClanRank(Clan clan) {
        WorldPartition.assertOwner();
        if (clan.getLevel() < 3) {
            return 0;
        }

        int rank = 1;
        for (Clan c : clans.values()) {
            if ((clan != c)
                    && ((clan.getLevel() < c.getLevel())
                            || ((clan.getLevel() == c.getLevel())
                                    && (clan.getReputationScore() <= c.getReputationScore())))) {
                rank++;
            }
        }

        return rank;
    }

    /** The clans {@code clan} declared war on that did not declare war back, by name. */
    public List<Clan> getDeclaredWarsOnly(Clan clan) {
        WorldPartition.assertOwner();
        return warOpponents(other -> clan.isAtWarWith(other.getId()) && !other.isAtWarWith(clan.getId()));
    }

    /** The clans that declared war on {@code clan} without the clan declaring war back, by name. */
    public List<Clan> getAttackersOnly(Clan clan) {
        WorldPartition.assertOwner();
        return warOpponents(other -> other.isAtWarWith(clan.getId()) && !clan.isAtWarWith(other.getId()));
    }

    /** The clans at war with {@code clan} in both directions, by name. */
    public List<Clan> getMutualWars(Clan clan) {
        WorldPartition.assertOwner();
        return warOpponents(other -> clan.isAtWarWith(other.getId()) && other.isAtWarWith(clan.getId()));
    }

    private List<Clan> warOpponents(Predicate<Clan> opponent) {
        return clans.values().stream()
                .filter(opponent)
                .sorted(Comparator.comparing(Clan::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * @param joinPenaltyEndsAt epoch milliseconds, 0 for no penalty
     * @param createPenaltyEndsAt epoch milliseconds, 0 for no penalty
     * @param inWorld the member leaves while settled in the world
     */
    public void removeMember(int objectId, long joinPenaltyEndsAt, long createPenaltyEndsAt, Consumer<Player> inWorld) {
        WorldPartition.assertOwner();
        persistence.applyToCharacter(
                objectId,
                inWorld,
                id -> characterRepository.removeFromClan(
                        objectId, instantOrNull(joinPenaltyEndsAt), instantOrNull(createPenaltyEndsAt)));
    }

    /** The row of an offline member; an online one is saved with the player, who asks the member. */
    public void changeMemberPledgeType(int objectId, int pledgeType) {
        WorldPartition.assertOwner();
        persistence.applyToCharacter(
                objectId, _ -> {}, id -> characterRepository.updatePledgeType(objectId, pledgeType));
    }

    /** As {@link #changeMemberPledgeType}. */
    public void changeMemberPowerGrade(int objectId, int powerGrade) {
        WorldPartition.assertOwner();
        persistence.applyToCharacter(
                objectId, _ -> {}, id -> characterRepository.updatePowerGrade(objectId, powerGrade));
    }

    /** As {@link #changeMemberPledgeType}. */
    public void changeMemberApprenticeAndSponsor(int objectId, int apprenticeId, int sponsorId) {
        WorldPartition.assertOwner();
        persistence.applyToCharacter(
                objectId,
                _ -> {},
                id -> characterRepository.updateApprenticeAndSponsor(objectId, apprenticeId, sponsorId));
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static ClanTable getInstance() {
        WorldPartition.assertOwner();
        final ClanTable current = instance;
        if (current == null) {
            throw new IllegalStateException("ClanTable is used before the Spring context created it.");
        }
        return current;
    }
}

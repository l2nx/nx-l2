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
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.clan.ClanDissolution;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAggregate;
import app.l2nx.highfive.entity.clan.StoredClan;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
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
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class ClanTable {
    private static ClanTable instance;

    private final Int2ObjectMap<Clan> clans = new Int2ObjectLinkedOpenHashMap<>();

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
            add(clan, stored);
        }
        for (Clan clan : clans.values()) {
            if (clan.getDissolvingExpiryTime() != 0) {
                ClanDissolution.getInstance().schedule(clan);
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

    /** @param stored what the database has of it: the next save writes the difference */
    public void add(Clan clan, StoredClan stored) {
        WorldPartition.assertOwner();
        clans.put(clan.getId(), clan);
        WorldPartition.writeBehind().register(aggregate(clan, stored));
    }

    /** It is saved until its row goes. */
    public void remove(Clan clan) {
        WorldPartition.assertOwner();
        clans.remove(clan.getId());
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
                                () -> clan.getRanks().getRows(id),
                                RankPrivilege::id,
                                () -> rankPrivilegeRepository.findAllByClanId(id)),
                        part(
                                "clan_subpledges",
                                stored.subPledges(),
                                () -> clan.getSubunits().getRows(id),
                                SubPledgeRow::id,
                                () -> subPledgeRepository.findAllByClanId(id)),
                        AggregatePart.keyed(
                                "clan_skills",
                                stored.skills(),
                                () -> clan.getSkills().getRows(id),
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

    public boolean isAllyExists(String allyName) {
        WorldPartition.assertOwner();
        for (Clan clan : clans.values()) {
            if ((clan.getAllyName() != null) && clan.getAllyName().equalsIgnoreCase(allyName)) {
                return true;
            }
        }

        return false;
    }

    private void restoreClanWars(List<ClanWar> wars) {
        for (ClanWar war : wars) {
            final int clanId = registry.handleOf(war.id().clanId());
            final int enemyClanId = registry.handleOf(war.id().enemyClanId());
            if (war.truceEndsAt() == null) {
                getClan(clanId).setEnemyClan(enemyClanId);
                getClan(enemyClanId).setAttackerClan(clanId);
            } else if (war.truceEndsAt().toEpochMilli() > ClockBridge.wallMillis()) {
                // The next save of the clan takes the row of any other away.
                getClan(clanId).restoreTruce(enemyClanId, war.truceEndsAt().toEpochMilli());
            }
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
    public void changeMemberPowerGrade(int objectId, int powerGrade) {
        WorldPartition.assertOwner();
        persistence.applyToCharacter(
                objectId, _ -> {}, id -> characterRepository.updatePowerGrade(objectId, powerGrade));
    }

    /** As {@link #changeMemberPowerGrade}. */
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

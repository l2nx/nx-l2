/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.repository.character;

import static app.l2nx.highfive.repository.LegacyValues.handleOrZero;
import static app.l2nx.highfive.repository.LegacyValues.positiveOrNull;
import static app.l2nx.highfive.repository.References.requiredOrNull;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.repository.character.model.BirthdayCharacter;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
import app.l2nx.highfive.repository.character.model.CharacterClanMember;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterSlotRow;
import app.l2nx.highfive.repository.character.model.CharacterSummaryRow;
import app.l2nx.highfive.repository.character.model.ClanPlace;
import app.l2nx.highfive.repository.character.model.Faction;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class CharacterRepository {
    private static final String COLUMNS = """
        id, account_id, name, title, title_color, race, sex, face, hair_style, hair_color, class_id, base_class_id,
        character_level, exp, exp_before_death, sp, max_hp, current_hp, max_cp, current_cp, max_mp, current_mp,
        x, y, z, heading, karma, fame, pvp_kills, pk_kills, access_level, online_status, online_time_s, newbie_flags,
        noble, in_seven_signs_dungeon, faction, language, vitality_points, exp_gain_off, death_penalty_level,
        bookmark_slots, pc_cafe_points, clan_id, pledge_type, power_grade, academy_join_level, apprentice_id,
        sponsor_id, wants_peace, clan_join_penalty_ends_at, clan_create_penalty_ends_at, delete_at, created_at,
        last_access_at\
        """;
    private static final String INSERT_CHARACTER = """
        INSERT INTO characters (%s)
        VALUES (
            :id, :accountId, :name, :title, :titleColor, :race, :sex, :face, :hairStyle, :hairColor, :classId,
            :baseClassId, :level, :exp, :expBeforeDeath, :sp, :maxHp, :currentHp, :maxCp, :currentCp, :maxMp,
            :currentMp, :x, :y, :z, :heading, :karma, :fame, :pvpKills, :pkKills, :accessLevel, :onlineStatus,
            :onlineTime, :newbie, :noble, :inSevenSignsDungeon, :faction, :language, :vitalityPoints,
            :expGainOff, :deathPenaltyLevel, :bookmarkSlots, :pcCafePoints, :clanId, :pledgeType, :powerGrade,
            :academyJoinLevel, :apprenticeId, :sponsorId, :wantsPeace, :clanJoinPenaltyEndsAt,
            :clanCreatePenaltyEndsAt, :deleteAt, :createdAt, :lastAccessAt)\
        """.formatted(COLUMNS);
    private static final String SELECT_SLOTS_BY_ACCOUNT = """
        SELECT id, clan_id, name, access_level, class_id, base_class_id, character_level, exp, sp, max_hp, current_hp,
            max_mp, current_mp, karma, pk_kills, pvp_kills, face, hair_style, hair_color, sex, race, x, y, z, faction,
            vitality_points, delete_at, last_access_at
        FROM characters
        WHERE account_id = ?
        ORDER BY created_at\
        """;
    private static final String SELECT_OTHER_NAMES =
            "SELECT id, name FROM characters WHERE account_id = ? AND id <> ? ORDER BY created_at";
    // It also waits for the rows an open commit of a killed run holds. No start may rely on that:
    // EarlierWrites is the guard.
    private static final String RESET_ONLINE_STATUS =
            "UPDATE characters SET online_status = 'OFFLINE' WHERE online_status <> 'OFFLINE'";
    private static final String SELECT_ALL_ACCESS = "SELECT id, name, access_level FROM characters";
    private static final String SELECT_ACCESS_BY_NAME = "SELECT id, name, access_level FROM characters WHERE name = ?";
    private static final String COUNT_BY_ACCOUNT = "SELECT count(*) FROM characters WHERE account_id = ?";
    private static final String SELECT_DELETE_TIMES =
            "SELECT delete_at FROM characters WHERE account_id = ? AND delete_at IS NOT NULL";
    private static final String SELECT_SUMMARIES =
            "SELECT id, name, class_id, character_level FROM characters WHERE id IN (:ids)";
    private static final String SELECT_ACCOUNT_ID = "SELECT account_id FROM characters WHERE id = ?";
    private static final String UPDATE_DELETE_AT = "UPDATE characters SET delete_at = ? WHERE id = ?";
    private static final String DELETE_CHARACTER = "DELETE FROM characters WHERE id = ?";
    private static final String UPDATE_KARMA = "UPDATE characters SET karma = ?, pk_kills = ? WHERE id = ?";
    private static final String UPDATE_ACCESS_LEVEL = "UPDATE characters SET access_level = ? WHERE id = ?";
    private static final String UPDATE_POSITION_BY_NAME = "UPDATE characters SET x = ?, y = ?, z = ? WHERE name = ?";
    private static final String CLEAR_CLAN_JOIN_PENALTY_BY_NAME =
            "UPDATE characters SET clan_join_penalty_ends_at = NULL WHERE name = ?";
    private static final String CLEAR_CLAN_CREATE_PENALTY_BY_NAME =
            "UPDATE characters SET clan_create_penalty_ends_at = NULL WHERE name = ?";
    private static final String CLAN_WITHOUT_EXPELLED = """
        UPDATE clans
        SET character_penalty_ends_at = ?, new_leader_character_id = NULLIF(new_leader_character_id, ?)
        WHERE id = ?\
        """;
    private static final String SUBUNITS_WITHOUT_EXPELLED = """
        UPDATE clan_subpledges SET leader_character_id = NULL WHERE clan_id = ? AND leader_character_id = ?\
        """;
    private static final String REMOVE_FROM_CLAN = """
        UPDATE characters
        SET clan_id = NULL, title = CASE WHEN noble THEN title END, clan_join_penalty_ends_at = ?,
            clan_create_penalty_ends_at = COALESCE(?, clan_create_penalty_ends_at),
            wants_peace = false, pledge_type = 0, academy_join_level = NULL,
            apprentice_id = NULL, sponsor_id = NULL
        WHERE id = ?\
        """;
    private static final String CLEAR_APPRENTICE = "UPDATE characters SET apprentice_id = NULL WHERE apprentice_id = ?";
    private static final String CLEAR_SPONSOR = "UPDATE characters SET sponsor_id = NULL WHERE sponsor_id = ?";
    private static final String SELECT_CLAN_MEMBERS = """
        SELECT id, name, character_level, class_id, title, power_grade, pledge_type, apprentice_id, sponsor_id, sex,
               race
        FROM characters
        WHERE clan_id = ?\
        """;
    private static final String JOIN_CLAN = "UPDATE characters SET clan_id = ? WHERE id = ?";
    private static final String UPDATE_CLAN_PLACE =
            "UPDATE characters SET pledge_type = ?, apprentice_id = ?, sponsor_id = ? WHERE id = ? AND clan_id = ?";
    private static final String UPDATE_POWER_GRADE = "UPDATE characters SET power_grade = ? WHERE id = ?";
    private static final String UPDATE_APPRENTICE_AND_SPONSOR =
            "UPDATE characters SET apprentice_id = ?, sponsor_id = ? WHERE id = ?";

    // Ages and anniversaries count in UTC whatever the session time zone; a gift sent since the last anniversary is
    // that anniversary's, so a missed day is caught up and a repeated one sends nothing.
    private static final String SELECT_BIRTHDAYS = """
        SELECT id, name, age, extract(year FROM anniversary)::integer AS year
        FROM (SELECT id, name, age, created + make_interval(years => age) AS anniversary
              FROM (SELECT id, name, created_at AT TIME ZONE 'UTC' AS created,
                           extract(year FROM age(CAST(? AS timestamptz) AT TIME ZONE 'UTC',
                                                 created_at AT TIME ZONE 'UTC'))::integer AS age
                    FROM characters) aged) c
        WHERE age > 0
          AND NOT EXISTS (
              SELECT 1 FROM mails m
              WHERE m.receiver_id = c.id AND m.type = 'BIRTHDAY' AND m.sent_at >= c.anniversary AT TIME ZONE 'UTC')\
        """;

    private final JdbcClient jdbcClient;
    private final IdentityRegistry registry;
    private final JdbcAggregateOperations template;

    /** The creation insert sets the columns a save of the character never writes. */
    public void insert(CharacterEntity row) {
        jdbcClient
                .sql(INSERT_CHARACTER)
                .param("id", row.id())
                .param("accountId", row.accountId())
                .param("name", row.name())
                .param("title", row.title())
                .param("titleColor", row.titleColor())
                .param("race", row.race().name())
                .param("sex", row.sex().name())
                .param("face", row.face())
                .param("hairStyle", row.hairStyle())
                .param("hairColor", row.hairColor())
                .param("classId", row.classId())
                .param("baseClassId", row.baseClassId())
                .param("level", row.level())
                .param("exp", row.exp())
                .param("expBeforeDeath", row.expBeforeDeath())
                .param("sp", row.sp())
                .param("maxHp", row.maxHp())
                .param("currentHp", row.currentHp())
                .param("maxCp", row.maxCp())
                .param("currentCp", row.currentCp())
                .param("maxMp", row.maxMp())
                .param("currentMp", row.currentMp())
                .param("x", row.x())
                .param("y", row.y())
                .param("z", row.z())
                .param("heading", row.heading())
                .param("karma", row.karma())
                .param("fame", row.fame())
                .param("pvpKills", row.pvpKills())
                .param("pkKills", row.pkKills())
                .param("accessLevel", row.accessLevel())
                .param("onlineStatus", row.onlineStatus().name())
                .param("onlineTime", row.onlineTimeSeconds())
                .param("newbie", row.newbie())
                .param("noble", row.noble())
                .param("inSevenSignsDungeon", row.inSevenSignsDungeon())
                .param("faction", row.faction() == null ? null : row.faction().name())
                .param("language", row.language())
                .param("vitalityPoints", row.vitalityPoints())
                .param("expGainOff", row.expGainOff())
                .param("deathPenaltyLevel", row.deathPenaltyLevel())
                .param("bookmarkSlots", row.bookmarkSlots())
                .param("pcCafePoints", row.pcCafePoints())
                .param("clanId", row.clanId())
                .param("pledgeType", row.pledgeType())
                .param("powerGrade", row.powerGrade())
                .param("academyJoinLevel", row.academyJoinLevel())
                .param("apprenticeId", row.apprenticeId())
                .param("sponsorId", row.sponsorId())
                .param("wantsPeace", row.wantsPeace())
                .param("clanJoinPenaltyEndsAt", JdbcTimes.utc(row.clanJoinPenaltyEndsAt()))
                .param("clanCreatePenaltyEndsAt", JdbcTimes.utc(row.clanCreatePenaltyEndsAt()))
                .param("deleteAt", JdbcTimes.utc(row.deleteAt()))
                .param("createdAt", JdbcTimes.utc(row.createdAt()))
                .param("lastAccessAt", JdbcTimes.utc(row.lastAccessAt()))
                .update();
    }

    public List<CharacterEntity> findAllById(Collection<UUID> characterIds) {
        return template.findAllById(characterIds, CharacterEntity.class);
    }

    public Optional<CharacterEntity> findById(UUID characterId) {
        return Optional.ofNullable(template.findById(characterId, CharacterEntity.class));
    }

    public List<CharacterSlotRow> findSlotsByAccount(UUID accountId) {
        return jdbcClient
                .sql(SELECT_SLOTS_BY_ACCOUNT)
                .param(accountId)
                .query(CharacterRepository::mapSlot)
                .list();
    }

    public Map<UUID, String> findOtherNames(UUID accountId, UUID excludedCharacterId) {
        final Map<UUID, String> names = new LinkedHashMap<>();
        jdbcClient
                .sql(SELECT_OTHER_NAMES)
                .param(accountId)
                .param(excludedCharacterId)
                .query(rs -> {
                    names.put(rs.getObject("id", UUID.class), rs.getString("name"));
                });
        return names;
    }

    /** A start after a crash finds the status of the last run. */
    public void resetOnlineStatus() {
        jdbcClient.sql(RESET_ONLINE_STATUS).update();
    }

    public List<CharacterAccess> findAllAccess() {
        return jdbcClient.sql(SELECT_ALL_ACCESS).query(this::mapAccess).list();
    }

    public Optional<CharacterAccess> findAccessByName(String name) {
        return jdbcClient
                .sql(SELECT_ACCESS_BY_NAME)
                .param(name)
                .query(this::mapAccess)
                .optional();
    }

    public int countByAccount(UUID accountId) {
        return jdbcClient
                .sql(COUNT_BY_ACCOUNT)
                .param(accountId)
                .query(Integer.class)
                .single();
    }

    public List<Instant> findDeleteTimes(UUID accountId) {
        return jdbcClient
                .sql(SELECT_DELETE_TIMES)
                .param(accountId)
                .query((rs, rowNum) -> JdbcTimes.instant(rs, "delete_at"))
                .list();
    }

    public List<CharacterSummaryRow> findSummaries(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbcClient
                .sql(SELECT_SUMMARIES)
                .param("ids", ids)
                .query((rs, rowNum) -> CharacterSummaryRow.builder()
                        .objectId(registry.handleOf(rs.getObject("id", UUID.class)))
                        .name(rs.getString("name"))
                        .classId(rs.getInt("class_id"))
                        .level(rs.getInt("character_level"))
                        .build())
                .list();
    }

    public Optional<UUID> findAccountId(int objectId) {
        return registry.findId(objectId)
                .flatMap(id -> jdbcClient
                        .sql(SELECT_ACCOUNT_ID)
                        .param(id)
                        .query(UUID.class)
                        .optional());
    }

    /**
     * @param deleteAt when the character is deleted, {@code null} to cancel a pending deletion
     */
    public void updateDeleteTime(int objectId, Instant deleteAt) {
        registry.findId(objectId)
                .ifPresent(id -> jdbcClient
                        .sql(UPDATE_DELETE_AT)
                        .param(JdbcTimes.utc(deleteAt))
                        .param(id)
                        .update());
    }

    /** The child tables cascade. */
    public void delete(int objectId) {
        registry.findId(objectId)
                .ifPresent(id -> jdbcClient.sql(DELETE_CHARACTER).param(id).update());
    }

    public boolean updateKarmaAndPkKills(UUID characterId, int karma, int pkKills) {
        return jdbcClient
                        .sql(UPDATE_KARMA)
                        .param(karma)
                        .param(pkKills)
                        .param(characterId)
                        .update()
                > 0;
    }

    public void updateAccessLevel(int objectId, int accessLevel) {
        registry.findId(objectId)
                .ifPresent(id -> jdbcClient
                        .sql(UPDATE_ACCESS_LEVEL)
                        .param(accessLevel)
                        .param(id)
                        .update());
    }

    public boolean updatePositionByName(String name, int x, int y, int z) {
        return jdbcClient
                        .sql(UPDATE_POSITION_BY_NAME)
                        .param(x)
                        .param(y)
                        .param(z)
                        .param(name)
                        .update()
                > 0;
    }

    public boolean clearClanJoinPenaltyByName(String name) {
        return jdbcClient.sql(CLEAR_CLAN_JOIN_PENALTY_BY_NAME).param(name).update() > 0;
    }

    public boolean clearClanCreatePenaltyByName(String name) {
        return jdbcClient.sql(CLEAR_CLAN_CREATE_PENALTY_BY_NAME).param(name).update() > 0;
    }

    /**
     * Clears the clan membership of a character who leaves or is dismissed, and its academy links: its own and those
     * of the members it sponsored or was sponsored by.
     *
     * @param joinPenaltyEndsAt {@code null} for no penalty
     * @param createPenaltyEndsAt {@code null} for no new penalty: one that runs goes on
     */
    @Transactional
    public void removeFromClan(int objectId, Instant joinPenaltyEndsAt, Instant createPenaltyEndsAt) {
        registry.findId(objectId).ifPresent(id -> {
            leaveClan(id, joinPenaltyEndsAt, createPenaltyEndsAt);
            jdbcClient.sql(CLEAR_APPRENTICE).param(id).update();
            jdbcClient.sql(CLEAR_SPONSOR).param(id).update();
        });
    }

    /**
     * The rows of the member and of the clan. An apprentice and a sponsor are stored by those who take their link away.
     *
     * @param joinPenaltyEndsAt {@code null} for no penalty
     */
    @Transactional
    public void expelFromClan(UUID characterId, UUID clanId, Instant joinPenaltyEndsAt, Instant clanPenaltyEndsAt) {
        leaveClan(characterId, joinPenaltyEndsAt, null);
        jdbcClient
                .sql(CLAN_WITHOUT_EXPELLED)
                .param(JdbcTimes.utc(clanPenaltyEndsAt))
                .param(characterId)
                .param(clanId)
                .update();
        jdbcClient
                .sql(SUBUNITS_WITHOUT_EXPELLED)
                .param(clanId)
                .param(characterId)
                .update();
    }

    private void leaveClan(UUID characterId, Instant joinPenaltyEndsAt, Instant createPenaltyEndsAt) {
        jdbcClient
                .sql(REMOVE_FROM_CLAN)
                .param(JdbcTimes.utc(joinPenaltyEndsAt))
                .param(JdbcTimes.utc(createPenaltyEndsAt))
                .param(characterId)
                .update();
    }

    public List<CharacterClanMember> findClanMembers(int clanId) {
        return registry.findId(clanId)
                .map(refId -> jdbcClient
                        .sql(SELECT_CLAN_MEMBERS)
                        .param(refId)
                        .query((rs, rowNum) -> CharacterClanMember.builder()
                                .objectId(registry.handleOf(rs.getObject("id", UUID.class)))
                                .name(rs.getString("name"))
                                .level(rs.getInt("character_level"))
                                .classId(rs.getInt("class_id"))
                                .title(rs.getString("title"))
                                .powerGrade(rs.getInt("power_grade"))
                                .pledgeType(rs.getInt("pledge_type"))
                                .apprenticeId(handleOrZero(registry, rs.getObject("apprentice_id", UUID.class)))
                                .sponsorId(handleOrZero(registry, rs.getObject("sponsor_id", UUID.class)))
                                .sex(Sex.valueOf(rs.getString("sex")))
                                .race(Race.valueOf(rs.getString("race")))
                                .build())
                        .list())
                .orElse(List.of());
    }

    /** Its leader is in it from the first moment on: a crash leaves no clan without a member, which would keep its name. */
    @Transactional
    public void foundClan(ClanRow clan) {
        template.insert(clan);
        jdbcClient
                .sql(JOIN_CLAN)
                .param(clan.id())
                .param(clan.leaderCharacterId())
                .update();
    }

    @Transactional
    public void updateClanPlaces(List<ClanPlace> places) {
        for (ClanPlace place : places) {
            jdbcClient
                    .sql(UPDATE_CLAN_PLACE)
                    .param(place.pledgeType())
                    .param(place.apprenticeId())
                    .param(place.sponsorId())
                    .param(place.characterId())
                    .param(place.clanId())
                    .update();
        }
    }

    /**
     * @param powerGrade {@code 0} to clear it
     */
    public void updatePowerGrade(int objectId, int powerGrade) {
        registry.findId(objectId)
                .ifPresent(id -> jdbcClient
                        .sql(UPDATE_POWER_GRADE)
                        .param(positiveOrNull(powerGrade))
                        .param(id)
                        .update());
    }

    /**
     * @param apprenticeId the apprentice handle, {@code 0} for none
     * @param sponsorId the sponsor handle, {@code 0} for none
     */
    public void updateApprenticeAndSponsor(int objectId, int apprenticeId, int sponsorId) {
        registry.findId(objectId)
                .ifPresent(id -> jdbcClient
                        .sql(UPDATE_APPRENTICE_AND_SPONSOR)
                        .param(requiredOrNull(registry, apprenticeId))
                        .param(requiredOrNull(registry, sponsorId))
                        .param(id)
                        .update());
    }

    /**
     * @return the characters at least a year old that got no birthday mail since their last anniversary before
     *     {@code now}
     */
    public List<BirthdayCharacter> findBirthdays(Instant now) {
        return jdbcClient
                .sql(SELECT_BIRTHDAYS)
                .param(JdbcTimes.utc(now))
                .query((rs, rowNum) -> BirthdayCharacter.builder()
                        .id(rs.getObject("id", UUID.class))
                        .name(rs.getString("name"))
                        .age(rs.getInt("age"))
                        .year(rs.getInt("year"))
                        .build())
                .list();
    }

    private static CharacterSlotRow mapSlot(ResultSet rs, int rowNum) throws SQLException {
        final String faction = rs.getString("faction");
        return CharacterSlotRow.builder()
                .id(rs.getObject("id", UUID.class))
                .clanId(rs.getObject("clan_id", UUID.class))
                .name(rs.getString("name"))
                .accessLevel(rs.getInt("access_level"))
                .classId(rs.getInt("class_id"))
                .baseClassId(rs.getInt("base_class_id"))
                .level(rs.getInt("character_level"))
                .exp(rs.getLong("exp"))
                .sp(rs.getLong("sp"))
                .maxHp(rs.getInt("max_hp"))
                .currentHp(rs.getDouble("current_hp"))
                .maxMp(rs.getInt("max_mp"))
                .currentMp(rs.getDouble("current_mp"))
                .karma(rs.getInt("karma"))
                .pkKills(rs.getInt("pk_kills"))
                .pvpKills(rs.getInt("pvp_kills"))
                .face(rs.getInt("face"))
                .hairStyle(rs.getInt("hair_style"))
                .hairColor(rs.getInt("hair_color"))
                .sex(Sex.valueOf(rs.getString("sex")))
                .race(Race.valueOf(rs.getString("race")))
                .x(rs.getInt("x"))
                .y(rs.getInt("y"))
                .z(rs.getInt("z"))
                .faction(faction == null ? null : Faction.valueOf(faction))
                .vitalityPoints(rs.getInt("vitality_points"))
                .deleteAt(JdbcTimes.instant(rs, "delete_at"))
                .lastAccessAt(JdbcTimes.instant(rs, "last_access_at"))
                .build();
    }

    private CharacterAccess mapAccess(ResultSet rs, int rowNum) throws SQLException {
        return CharacterAccess.builder()
                .objectId(registry.handleOf(rs.getObject("id", UUID.class)))
                .name(rs.getString("name"))
                .accessLevel(rs.getInt("access_level"))
                .build();
    }
}

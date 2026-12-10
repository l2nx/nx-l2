/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * The stored base of a player character. The {@code *EndsAt} and {@code deleteAt} instants are {@code null} for none.
 *
 * @param level the level of the base class; a subclass keeps its own in {@link CharacterSubclass}
 * @param exp the experience of the base class
 * @param sp the skill points of the base class
 * @param faction {@code null} outside a faction
 * @param powerGrade 1 to 9, {@code null} outside a clan
 * @param academyJoinLevel {@code null} unless the character joined a clan academy
 * @param effectsSavedAtGameMs game time of the save that wrote the effects of the class in play, {@code null} when
 *     it has none
 * @param onlineStatus written by the login and logout marks only, never by a save of the character
 * @param lastAccessAt written by the login and logout marks only, never by a save of the character
 */
@Table("characters")
@Builder(toBuilder = true)
public record CharacterEntity(
        @Id UUID id,
        UUID accountId,
        String name,
        String title,
        int titleColor,
        Race race,
        Sex sex,
        int face,
        int hairStyle,
        int hairColor,
        int classId,
        int baseClassId,
        @Column("character_level") int level,
        long exp,
        long expBeforeDeath,
        long sp,
        int maxHp,
        int currentHp,
        int maxCp,
        int currentCp,
        int maxMp,
        int currentMp,
        int x,
        int y,
        int z,
        int heading,
        int karma,
        int fame,
        int pvpKills,
        int pkKills,
        int accessLevel,
        @ReadOnlyProperty OnlineStatus onlineStatus,
        @Column("online_time_s") long onlineTimeSeconds,
        @Column("newbie_flags") int newbie,
        boolean noble,
        boolean inSevenSignsDungeon,
        Faction faction,
        String language,
        int vitalityPoints,
        int deathPenaltyLevel,
        int bookmarkSlots,
        int pcCafePoints,
        Long effectsSavedAtGameMs,
        UUID clanId,
        int clanPrivileges,
        int pledgeType,
        Integer powerGrade,
        Integer academyJoinLevel,
        UUID apprenticeId,
        UUID sponsorId,
        boolean wantsPeace,
        Instant clanJoinPenaltyEndsAt,
        Instant clanCreatePenaltyEndsAt,
        Instant deleteAt,
        Instant createdAt,
        @ReadOnlyProperty Instant lastAccessAt) {}

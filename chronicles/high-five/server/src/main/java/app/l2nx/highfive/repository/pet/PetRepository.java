/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.pet;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.repository.pet.model.PetSkillSave;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PetRepository {
    private static final String SELECT_RESTORABLE = """
        SELECT i.owner_id, p.item_id
        FROM pets p
        JOIN items i ON i.id = p.item_id
        WHERE p.restore_on_login AND i.location = 'INVENTORY'\
        """;
    private static final String EXISTS_NAME = """
        SELECT EXISTS (
            SELECT 1
            FROM pets p
            JOIN items i ON i.id = p.item_id
            WHERE p.name = ? AND i.item_template_id = ?)\
        """;
    private static final String SELECT_PETS = """
        SELECT p.item_id, p.name, p.pet_level, p.current_hp, p.current_mp, p.exp, p.sp, p.fed,
               p.restore_on_login, p.effects_saved_at_game_ms
        FROM pets p
        JOIN items i ON i.id = p.item_id
        WHERE %s\
        """;
    private static final String SELECT_SKILL_SAVES = """
        SELECT s.item_id, s.skill_id, s.skill_level, s.ends_at_game_ms, s.tick_origin_game_ms
        FROM character_pet_skill_saves s
        JOIN items i ON i.id = s.item_id
        WHERE %s
        ORDER BY s.item_id, s.buff_index\
        """;
    private static final String BY_OWNER = "i.owner_id = :key";
    private static final String BY_ITEMS = "i.id IN (:key)";

    private final JdbcClient jdbcClient;
    private final IdentityRegistry registry;

    /** @return the control item of the pet to summon on login, by the character holding it */
    public Map<Integer, Integer> findRestorable() {
        final Map<Integer, Integer> pets = new LinkedHashMap<>();
        jdbcClient.sql(SELECT_RESTORABLE).query((RowCallbackHandler) rs -> pets.put(
                registry.handleOf(rs.getObject("owner_id", UUID.class)),
                registry.handleOf(rs.getObject("item_id", UUID.class))));
        return pets;
    }

    /** @return the pets of the owner's control items, by control item */
    public Map<UUID, PetEntity> findByOwner(UUID ownerId) {
        return find(BY_OWNER, ownerId);
    }

    /** @return pets by control item; items that are not control items are skipped */
    public Map<UUID, PetEntity> findByItems(Collection<UUID> itemIds) {
        return itemIds.isEmpty() ? Map.of() : find(BY_ITEMS, itemIds);
    }

    private Map<UUID, PetEntity> find(String condition, Object key) {
        final Map<UUID, List<PetSkillSave>> saves = new HashMap<>();
        jdbcClient
                .sql(SELECT_SKILL_SAVES.formatted(condition))
                .param("key", key)
                .query((RowCallbackHandler) rs -> saves.computeIfAbsent(
                                rs.getObject("item_id", UUID.class), _ -> new ArrayList<>())
                        .add(PetSkillSave.builder()
                                .skillId(rs.getInt("skill_id"))
                                .skillLevel(rs.getInt("skill_level"))
                                .endsAtGameMs(rs.getObject("ends_at_game_ms", Long.class))
                                .tickOriginGameMs(rs.getLong("tick_origin_game_ms"))
                                .build()));
        final Map<UUID, PetEntity> pets = new HashMap<>();
        jdbcClient.sql(SELECT_PETS.formatted(condition)).param("key", key).query((RowCallbackHandler) rs -> {
            final UUID itemId = rs.getObject("item_id", UUID.class);
            pets.put(
                    itemId,
                    PetEntity.builder()
                            .name(rs.getString("name"))
                            .level(rs.getInt("pet_level"))
                            .currentHp(rs.getInt("current_hp"))
                            .currentMp(rs.getInt("current_mp"))
                            .exp(rs.getLong("exp"))
                            .sp(rs.getLong("sp"))
                            .fed(rs.getInt("fed"))
                            .restore(rs.getBoolean("restore_on_login"))
                            .effectsSavedAtGameMs(rs.getObject("effects_saved_at_game_ms", Long.class))
                            .skillSaves(saves.getOrDefault(itemId, List.of()))
                            .build());
        });
        return pets;
    }

    /** @return whether a pet of the same control item template already has the name, ignoring case */
    public boolean nameExists(String name, int controlItemTemplateId) {
        return jdbcClient
                .sql(EXISTS_NAME)
                .param(name)
                .param(controlItemTemplateId)
                .query(Boolean.class)
                .single();
    }
}

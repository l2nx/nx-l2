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
package app.l2nx.highfive.data.sql;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.repository.pet.model.CharacterSummonSkillSave;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * @author Nyaran
 */
@SingleWriter
public class SummonEffectTable {
    // charObjectId -> classIndex -> servitorSkillId -> effects, in the order they are applied in
    private final Int2ObjectMap<Int2ObjectMap<Int2ObjectMap<List<SummonEffect>>>> servitorEffects =
            new Int2ObjectOpenHashMap<>();

    private final Int2ObjectMap<List<SummonEffect>> petEffects = new Int2ObjectOpenHashMap<>();

    private Int2ObjectMap<List<SummonEffect>> getServitorEffects(Player owner) {
        return servitorEffects
                .getOrDefault(owner.getObjectId(), Int2ObjectMaps.emptyMap())
                .get(PlayerClasses.of(owner).getIndex());
    }

    private List<SummonEffect> getServitorEffects(Player owner, int referenceSkill) {
        final Int2ObjectMap<List<SummonEffect>> bySkill = getServitorEffects(owner);
        return bySkill == null ? null : bySkill.get(referenceSkill);
    }

    private void removeEffects(List<SummonEffect> effects, int skillId) {
        if (effects != null) {
            effects.removeIf(
                    effect -> (effect.skill() != null) && (effect.skill().getId() == skillId));
        }
    }

    private void applyEffects(Summon summon, List<SummonEffect> summonEffects) {
        if (summonEffects == null) {
            return;
        }

        try (Snapshot<SummonEffect> snapshot = ScratchBuffers.snapshot(summonEffects)) {
            for (SummonEffect se : snapshot) {
                se.skill().applyStoredEffects(summon, se.stored());
            }
        }
    }

    public boolean containsSkill(Player owner, int referenceSkill) {
        WorldPartition.assertOwner();
        final Int2ObjectMap<List<SummonEffect>> bySkill = getServitorEffects(owner);
        return (bySkill != null) && bySkill.containsKey(referenceSkill);
    }

    public void clearServitorEffects(Player owner, int referenceSkill) {
        WorldPartition.assertOwner();
        final List<SummonEffect> effects = getServitorEffects(owner, referenceSkill);
        if (effects != null) {
            effects.clear();
        }
    }

    public void addServitorEffect(Player owner, int referenceSkill, Skill skill, StoredEffect stored) {
        WorldPartition.assertOwner();
        addServitorEffect(owner, PlayerClasses.of(owner).getIndex(), referenceSkill, skill, stored);
    }

    private void addServitorEffect(Player owner, int classIndex, int referenceSkill, Skill skill, StoredEffect stored) {
        servitorEffects
                .computeIfAbsent(owner.getObjectId(), _ -> new Int2ObjectOpenHashMap<>())
                .computeIfAbsent(classIndex, _ -> new Int2ObjectOpenHashMap<>())
                .computeIfAbsent(referenceSkill, _ -> new ArrayList<>())
                .add(new SummonEffect(skill, stored));
    }

    /**
     * Effects held since an earlier load of the character are kept: every save went through them, so they are never
     * older than the rows.
     *
     * @param saves the stored effects, in the order they are applied in within a class index and summon skill
     */
    public void restoreServitorEffects(Player owner, List<CharacterSummonSkillSave> saves) {
        WorldPartition.assertOwner();
        final Map<Integer, Map<Integer, List<CharacterSummonSkillSave>>> byServitor = new HashMap<>();
        for (CharacterSummonSkillSave save : saves) {
            byServitor
                    .computeIfAbsent(save.id().classIndex(), _ -> new HashMap<>())
                    .computeIfAbsent(save.id().summonSkillId(), _ -> new ArrayList<>())
                    .add(save);
        }
        final Int2ObjectMap<Int2ObjectMap<List<SummonEffect>>> held =
                servitorEffects.getOrDefault(owner.getObjectId(), Int2ObjectMaps.emptyMap());
        byServitor.forEach((classIndex, bySkill) -> bySkill.forEach((referenceSkill, rows) -> {
            if (held.getOrDefault((int) classIndex, Int2ObjectMaps.emptyMap()).containsKey((int) referenceSkill)) {
                return;
            }
            rows.sort(Comparator.comparingInt(CharacterSummonSkillSave::buffIndex));
            for (CharacterSummonSkillSave row : rows) {
                final Skill skill = SkillData.getInstance()
                        .getSkill(row.id().skillId(), row.id().skillLevel());
                if ((skill != null) && skill.hasEffects(EffectScope.GENERAL)) {
                    StoredEffectRows.read(
                                    row.remainingMs(),
                                    row.tickPhaseMs(),
                                    owner.getObjectId(),
                                    row.id().skillId())
                            .ifPresent(stored -> addServitorEffect(owner, classIndex, referenceSkill, skill, stored));
                }
            }
        }));
    }

    /** @return rows numbered in the order the effects are applied in */
    public List<CharacterSummonSkillSave> rows(Player owner, UUID characterId) {
        WorldPartition.assertOwner();
        final List<CharacterSummonSkillSave> rows = new ArrayList<>();
        servitorEffects
                .getOrDefault(owner.getObjectId(), Int2ObjectMaps.emptyMap())
                .forEach((classIndex, bySkill) -> bySkill.forEach((summonSkillId, effects) -> {
                    int buffIndex = 0;
                    for (SummonEffect effect : effects) {
                        final Skill skill = effect.skill();
                        rows.add(CharacterSummonSkillSave.builder()
                                .id(CharacterSummonSkillSave.Key.builder()
                                        .characterId(characterId)
                                        .classIndex(classIndex)
                                        .summonSkillId(summonSkillId)
                                        .skillId(skill.getId())
                                        .skillLevel(skill.getLevel())
                                        .build())
                                .remainingMs(effect.stored().remainingMillis())
                                .tickPhaseMs(effect.stored().tickPhaseMillis())
                                .buffIndex(++buffIndex)
                                .build());
                    }
                }));
        return rows;
    }

    public void removeServitorEffects(Player owner, int referenceSkill, int skillId) {
        WorldPartition.assertOwner();
        removeEffects(getServitorEffects(owner, referenceSkill), skillId);
    }

    public void forgetClass(Player owner, int classIndex) {
        WorldPartition.assertOwner();
        final Int2ObjectMap<Int2ObjectMap<List<SummonEffect>>> held = servitorEffects.get(owner.getObjectId());
        if (held != null) {
            held.remove(classIndex);
        }
    }

    public void applyServitorEffects(Servitor servitor, Player owner, int referenceSkill) {
        WorldPartition.assertOwner();
        applyEffects(servitor, getServitorEffects(owner, referenceSkill));
    }

    public void addPetEffect(int controlObjectId, Skill skill, StoredEffect stored) {
        WorldPartition.assertOwner();
        petEffects.computeIfAbsent(controlObjectId, _ -> new ArrayList<>()).add(new SummonEffect(skill, stored));
    }

    public boolean containsPetId(int controlObjectId) {
        WorldPartition.assertOwner();
        return petEffects.containsKey(controlObjectId);
    }

    public void applyPetEffects(Pet pet, int controlObjectId) {
        WorldPartition.assertOwner();
        applyEffects(pet, petEffects.get(controlObjectId));
    }

    public void clearPetEffects(int controlObjectId) {
        WorldPartition.assertOwner();
        final List<SummonEffect> effects = petEffects.get(controlObjectId);
        if (effects != null) {
            effects.clear();
        }
    }

    public void removePetEffects(int controlObjectId, int skillId) {
        WorldPartition.assertOwner();
        removeEffects(petEffects.get(controlObjectId), skillId);
    }

    /**
     * Pet effects are keyed by control item, so they are found through the owner's inventory, warehouse and freight.
     * The saved rows restore the dropped effects on the next load.
     */
    public void release(Player owner) {
        WorldPartition.assertOwner();
        servitorEffects.remove(owner.getObjectId());
        if (petEffects.isEmpty()) {
            return;
        }

        final List<Item> controlItems = new ArrayList<>();
        final Predicate<Item> withEffects = item -> petEffects.containsKey(item.getObjectId());
        owner.getInventory().collectItemsIncludingPending(controlItems, withEffects);
        owner.getWarehouse().collectItemsIncludingPending(controlItems, withEffects);
        owner.getFreight().collectItemsIncludingPending(controlItems, withEffects);
        for (Item item : controlItems) {
            petEffects.remove(item.getObjectId());
        }
    }

    private record SummonEffect(Skill skill, StoredEffect stored) {}

    public static SummonEffectTable getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final SummonEffectTable INSTANCE = new SummonEffectTable();
    }
}

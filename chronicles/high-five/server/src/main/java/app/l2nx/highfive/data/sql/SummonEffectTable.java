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

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.repository.pet.model.CharacterSummonSkillSave;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Getter;

/**
 * @author Nyaran
 */
public class SummonEffectTable {
    // charObjectId -> classIndex -> servitorSkillId -> effects, in the order they are applied in
    private final Map<Integer, Map<Integer, Map<Integer, Collection<SummonEffect>>>> servitorEffects =
            new ConcurrentHashMap<>();

    private Map<Integer, Collection<SummonEffect>> getServitorEffects(Player owner) {
        final Map<Integer, Map<Integer, Collection<SummonEffect>>> servitorMap =
                servitorEffects.get(owner.getObjectId());
        if (servitorMap == null) {
            return null;
        }

        return servitorMap.get(owner.getClassIndex());
    }

    private Collection<SummonEffect> getServitorEffects(Player owner, int referenceSkill) {
        return containsOwner(owner) ? getServitorEffects(owner).get(referenceSkill) : null;
    }

    private boolean containsOwner(Player owner) {
        return servitorEffects
                .getOrDefault(owner.getObjectId(), Collections.emptyMap())
                .containsKey(owner.getClassIndex());
    }

    private void removeEffects(Collection<SummonEffect> effects, int skillId) {
        if (effects != null) {
            effects.removeIf(
                    effect -> (effect.getSkill() != null) && (effect.getSkill().getId() == skillId));
        }
    }

    private void applyEffects(Summon summon, Collection<SummonEffect> summonEffects) {
        if (summonEffects == null) {
            return;
        }

        for (SummonEffect se : summonEffects) {
            if (se != null) {
                se.getSkill().applyStoredEffects(summon, se.getStored());
            }
        }
    }

    public boolean containsSkill(Player owner, int referenceSkill) {
        return containsOwner(owner) && getServitorEffects(owner).containsKey(referenceSkill);
    }

    public void clearServitorEffects(Player owner, int referenceSkill) {
        if (containsOwner(owner)) {
            getServitorEffects(owner)
                    .getOrDefault(referenceSkill, Collections.emptyList())
                    .clear();
        }
    }

    public void addServitorEffect(Player owner, int referenceSkill, Skill skill, StoredEffect stored) {
        addServitorEffect(owner, owner.getClassIndex(), referenceSkill, skill, stored);
    }

    private void addServitorEffect(Player owner, int classIndex, int referenceSkill, Skill skill, StoredEffect stored) {
        servitorEffects
                .computeIfAbsent(owner.getObjectId(), _ -> new ConcurrentHashMap<>())
                .computeIfAbsent(classIndex, _ -> new ConcurrentHashMap<>())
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
        final Map<Integer, Map<Integer, List<CharacterSummonSkillSave>>> byServitor = new HashMap<>();
        for (CharacterSummonSkillSave save : saves) {
            byServitor
                    .computeIfAbsent(save.id().classIndex(), _ -> new HashMap<>())
                    .computeIfAbsent(save.id().summonSkillId(), _ -> new ArrayList<>())
                    .add(save);
        }
        byServitor.forEach((classIndex, bySkill) -> bySkill.forEach((referenceSkill, rows) -> {
            if (servitorEffects
                    .getOrDefault(owner.getObjectId(), Map.of())
                    .getOrDefault(classIndex, Map.of())
                    .containsKey(referenceSkill)) {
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
        final List<CharacterSummonSkillSave> rows = new ArrayList<>();
        servitorEffects
                .getOrDefault(owner.getObjectId(), Map.of())
                .forEach((classIndex, bySkill) -> bySkill.forEach((summonSkillId, effects) -> {
                    int buffIndex = 0;
                    for (SummonEffect effect : effects) {
                        final Skill skill = effect.getSkill();
                        rows.add(CharacterSummonSkillSave.builder()
                                .id(CharacterSummonSkillSave.Key.builder()
                                        .characterId(characterId)
                                        .classIndex(classIndex)
                                        .summonSkillId(summonSkillId)
                                        .skillId(skill.getId())
                                        .skillLevel(skill.getLevel())
                                        .build())
                                .remainingMs(effect.getStored().remainingMillis())
                                .tickPhaseMs(effect.getStored().tickPhaseMillis())
                                .buffIndex(++buffIndex)
                                .build());
                    }
                }));
        return rows;
    }

    public void removeServitorEffects(Player owner, int referenceSkill, int skillId) {
        removeEffects(getServitorEffects(owner, referenceSkill), skillId);
    }

    public void applyServitorEffects(Servitor servitor, Player owner, int referenceSkill) {
        applyEffects(servitor, getServitorEffects(owner, referenceSkill));
    }

    private final Map<Integer, Collection<SummonEffect>> petEffects = new ConcurrentHashMap<>();

    public void addPetEffect(int controlObjectId, Skill skill, StoredEffect stored) {
        petEffects
                .computeIfAbsent(controlObjectId, _ -> ConcurrentHashMap.newKeySet())
                .add(new SummonEffect(skill, stored));
    }

    public boolean containsPetId(int controlObjectId) {
        return petEffects.containsKey(controlObjectId);
    }

    public void applyPetEffects(Pet pet, int controlObjectId) {
        applyEffects(pet, petEffects.get(controlObjectId));
    }

    public void clearPetEffects(int controlObjectId) {
        petEffects.getOrDefault(controlObjectId, Collections.emptyList()).clear();
    }

    public void removePetEffects(int controlObjectId, int skillId) {
        removeEffects(petEffects.get(controlObjectId), skillId);
    }

    private static final class SummonEffect {
        @Getter
        private final Skill skill;

        @Getter
        private final StoredEffect stored;

        SummonEffect(Skill skill, StoredEffect stored) {
            this.skill = skill;
            this.stored = stored;
        }
    }

    public static SummonEffectTable getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final SummonEffectTable INSTANCE = new SummonEffectTable();
    }
}

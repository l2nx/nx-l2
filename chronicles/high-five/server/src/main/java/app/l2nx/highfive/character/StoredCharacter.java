/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterHenna;
import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import app.l2nx.highfive.repository.character.model.CharacterMacro;
import app.l2nx.highfive.repository.character.model.CharacterPremiumItem;
import app.l2nx.highfive.repository.character.model.CharacterQuestVariable;
import app.l2nx.highfive.repository.character.model.CharacterRecipe;
import app.l2nx.highfive.repository.character.model.CharacterRecipeShopItem;
import app.l2nx.highfive.repository.character.model.CharacterRecommendation;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.repository.character.model.CharacterTeleportBookmark;
import app.l2nx.highfive.repository.forum.model.BbsFavorite;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlayPartyMember;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlaySetting;
import app.l2nx.highfive.repository.offline.model.OfflineTrade;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import app.l2nx.highfive.repository.pet.model.CharacterSummonSkillSave;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.Builder;

/**
 * The class-dependent rows of every class are keyed by class index, a class without rows absent.
 *
 * @param summonSkillSaves the stored servitor effects by class index, then by summon skill
 * @param instanceTimes the reenter instant by instance template
 * @param offlineTrade {@code null} when the character runs no offline store
 * @param offlinePlayPartyMember {@code null} when the character is stored in no offline play group
 */
@Builder(toBuilder = true)
public record StoredCharacter(
        UUID characterId,
        CharacterEntity character,
        List<CharacterSubclass> subclasses,
        int classIndex,
        Map<UUID, String> otherCharacters,
        List<ItemEntity> inventory,
        List<ItemEntity> warehouse,
        List<ItemEntity> freight,
        Map<Integer, List<CharacterSkill>> skills,
        Map<Integer, List<CharacterSkillSave>> skillSaves,
        List<CharacterMacro> macros,
        Map<Integer, List<CharacterShortcut>> shortcuts,
        Map<Integer, List<CharacterHenna>> hennas,
        List<CharacterTeleportBookmark> bookmarks,
        List<CharacterRecipe> recipes,
        List<CharacterRecipeShopItem> recipeShop,
        List<CharacterPremiumItem> premiumItems,
        List<ItemEntity> petItems,
        List<CharacterItemReuse> itemReuses,
        List<UUID> friends,
        List<UUID> blocked,
        Map<UUID, String> contacts,
        Map<String, String> variables,
        Map<String, String> accountVariables,
        int rebirthCount,
        List<Integer> rebirthSkillIds,
        List<CharacterSummon> summons,
        List<CharacterSummonSkillSave> summonSkillSaves,
        Map<Integer, Instant> instanceTimes,
        OfflineTrade offlineTrade,
        List<OfflineTradeItem> offlineTradeItems,
        List<CharacterOfflinePlaySetting> offlinePlaySettings,
        CharacterOfflinePlayPartyMember offlinePlayPartyMember,
        List<BbsFavorite> bbsFavorites,
        WorldEntry worldEntry) {

    /** {@code recommendation} and {@code premiumEndsAt} are {@code null} when nothing is stored. */
    @Builder(toBuilder = true)
    public record WorldEntry(
            List<CharacterQuestVariable> questStates,
            List<CharacterQuestVariable> questVariables,
            CharacterRecommendation recommendation,
            Instant premiumEndsAt,
            List<Integer> transmogItemIds) {}

    public static int activeClassIndex(CharacterEntity character, List<CharacterSubclass> subclasses) {
        if (character.classId() == character.baseClassId()) {
            return 0;
        }
        for (CharacterSubclass subclass : subclasses) {
            if (subclass.classId() == character.classId()) {
                return subclass.id().classIndex();
            }
        }
        return 0;
    }
}

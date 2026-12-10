/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.repository.account.AccountPremiumRepository;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.repository.account.model.AccountVariable;
import app.l2nx.highfive.repository.character.CharacterHennaRepository;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.CharacterItemReuseRepository;
import app.l2nx.highfive.repository.character.CharacterMacroRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumItemRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterQuestRepository;
import app.l2nx.highfive.repository.character.CharacterRebirthRepository;
import app.l2nx.highfive.repository.character.CharacterRecipeRepository;
import app.l2nx.highfive.repository.character.CharacterRecipeShopRepository;
import app.l2nx.highfive.repository.character.CharacterRecommendationRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.CharacterSkillRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.CharacterTeleportBookmarkRepository;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import app.l2nx.highfive.repository.character.CharacterVariableRepository;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterInstanceTime;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import app.l2nx.highfive.repository.character.model.CharacterRebirth;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.repository.character.model.CharacterVariable;
import app.l2nx.highfive.repository.character.model.OnlineStatus;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlayPartyMemberRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlaySettingRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeItemRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.SummonSkillSaveRepository;
import app.l2nx.highfive.repository.social.CharacterContactRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.repository.social.model.RelationType;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StoredCharacterRepository {
    private static final Set<ItemLocation> HELD_LOCATIONS = Set.of(
            ItemLocation.INVENTORY,
            ItemLocation.PAPERDOLL,
            ItemLocation.WAREHOUSE,
            ItemLocation.FREIGHT,
            ItemLocation.PET,
            ItemLocation.PET_EQUIP);

    private final CharacterRepository characters;
    private final CharacterSubclassRepository subclasses;
    private final CharacterSkillRepository skills;
    private final CharacterMacroRepository macros;
    private final CharacterShortcutRepository shortcuts;
    private final CharacterHennaRepository hennas;
    private final CharacterTeleportBookmarkRepository bookmarks;
    private final CharacterRecipeRepository recipes;
    private final CharacterRecipeShopRepository recipeShop;
    private final CharacterPremiumItemRepository premiumItems;
    private final CharacterItemReuseRepository itemReuses;
    private final CharacterVariableRepository variables;
    private final CharacterQuestRepository quests;
    private final CharacterRecommendationRepository recommendations;
    private final CharacterSkillSaveRepository skillSaves;
    private final CharacterPremiumRepository characterPremiums;
    private final AccountPremiumRepository accountPremiums;
    private final AccountVariableRepository accountVariables;
    private final CharacterTransmogRepository transmogs;
    private final CharacterRebirthRepository rebirths;
    private final CharacterContactRepository contacts;
    private final CharacterRelationRepository relations;
    private final ItemRepository items;
    private final CharacterSummonRepository summons;
    private final SummonSkillSaveRepository summonSkillSaves;
    private final CharacterInstanceTimeRepository instanceTimes;
    private final OfflineTradeRepository offlineTrades;
    private final OfflineTradeItemRepository offlineTradeItems;
    private final CharacterOfflinePlaySettingRepository offlinePlaySettings;
    private final CharacterOfflinePlayPartyMemberRepository offlinePlayPartyMembers;

    public Optional<StoredCharacter> find(UUID characterId) {
        return characters.findById(characterId).map(character -> read(characterId, character));
    }

    public void updateOnlineStatus(UUID characterId, OnlineStatus status, Instant at) {
        characters.updateOnlineStatus(characterId, status, at);
    }

    private StoredCharacter read(UUID characterId, CharacterEntity character) {
        final UUID accountId = character.accountId();
        final Optional<CharacterRebirth> rebirth = rebirths.findById(characterId);
        final List<CharacterSubclass> classes = subclasses.findAllByCharacterId(characterId);
        final int classIndex = StoredCharacter.activeClassIndex(character, classes);
        final List<ItemEntity> held = items.findOwned(characterId, HELD_LOCATIONS);
        return StoredCharacter.builder()
                .characterId(characterId)
                .character(character)
                .subclasses(classes)
                .classIndex(classIndex)
                .otherCharacters(characters.findOtherNames(accountId, characterId))
                .inventory(in(held, ItemLocation.INVENTORY, ItemLocation.PAPERDOLL))
                .warehouse(in(held, ItemLocation.WAREHOUSE))
                .freight(in(held, ItemLocation.FREIGHT))
                .skills(byClass(
                        skills.findAllByCharacterId(characterId),
                        row -> row.id().classIndex()))
                .skillSaves(byClass(
                        skillSaves.findAllByCharacterId(characterId),
                        row -> row.id().classIndex()))
                .macros(macros.findAllByCharacterId(characterId))
                .shortcuts(byClass(
                        shortcuts.findAllByCharacterId(characterId),
                        row -> row.id().classIndex()))
                .hennas(byClass(
                        hennas.findAllByCharacterId(characterId),
                        row -> row.id().classIndex()))
                .bookmarks(bookmarks.findAllByCharacterId(characterId))
                .recipes(recipes.findAllByCharacterId(characterId))
                .recipeShop(
                        PlayerConfig.STORE_RECIPE_SHOPLIST ? recipeShop.findAllByCharacterId(characterId) : List.of())
                .premiumItems(premiumItems.findAllByCharacterId(characterId))
                .petItems(in(held, ItemLocation.PET, ItemLocation.PET_EQUIP))
                .itemReuses(itemReuses.findAllByCharacterId(characterId))
                .friends(relations.findTargets(characterId, RelationType.FRIEND))
                .blocked(relations.findTargets(characterId, RelationType.BLOCK))
                .contacts(contactNames(characterId))
                .variables(variables(
                        variables.findAllByCharacterId(characterId),
                        row -> row.id().name(),
                        CharacterVariable::content))
                .accountVariables(variables(
                        accountVariables.findAllWithoutPrefix(accountId, SecondaryPasswordAuth.VARIABLE_PREFIX),
                        row -> row.id().name(),
                        AccountVariable::content))
                .rebirthCount(rebirth.map(CharacterRebirth::rebirthCount).orElse(0))
                .rebirthSkillIds(rebirth.map(CharacterRebirth::selectedSkillIds).orElse(List.of()))
                .summons(summons.findAllByCharacterId(characterId))
                .summonSkillSaves(summonSkillSaves.findAllByCharacterId(characterId))
                .instanceTimes(instanceTimes(characterId))
                .offlineTrade(offlineTrades.findById(characterId).orElse(null))
                .offlineTradeItems(offlineTradeItems.findAllByCharacterId(characterId))
                .offlinePlaySettings(offlinePlaySettings.findAllByCharacterId(characterId))
                .offlinePlayPartyMember(
                        offlinePlayPartyMembers.findById(characterId).orElse(null))
                .worldEntry(StoredCharacter.WorldEntry.builder()
                        .questStates(quests.findStates(characterId))
                        .questVariables(quests.findVariables(characterId))
                        .recommendation(recommendations.findById(characterId).orElse(null))
                        .premiumEndsAt(premiumEndsAt(characterId, accountId))
                        .transmogItemIds(transmogItemIds(characterId, accountId))
                        .build())
                .build();
    }

    // A variable stored without a value is kept by name: memory leaves it unset, so the save deletes its row.
    private static <R> Map<String, String> variables(
            List<R> rows, Function<R, String> name, Function<R, String> content) {
        final Map<String, String> variables = new LinkedHashMap<>();
        rows.forEach(row -> variables.put(name.apply(row), content.apply(row)));
        return variables;
    }

    private Map<UUID, String> contactNames(UUID characterId) {
        final Map<UUID, String> names = new LinkedHashMap<>();
        contacts.findContactNames(characterId)
                .forEach(contact -> names.put(contact.contactCharacterId(), contact.name()));
        return names;
    }

    private Map<Integer, Instant> instanceTimes(UUID characterId) {
        return instanceTimes.findAllByCharacterId(characterId).stream()
                .collect(Collectors.toUnmodifiableMap(
                        row -> row.id().instanceTemplateId(), CharacterInstanceTime::reenterAt));
    }

    /** @return the rows of each class index in the order read, a class without rows absent */
    private static <R> Map<Integer, List<R>> byClass(List<R> rows, ToIntFunction<R> classIndex) {
        return Map.copyOf(
                rows.stream().collect(Collectors.groupingBy(classIndex::applyAsInt, Collectors.toUnmodifiableList())));
    }

    private static List<ItemEntity> in(List<ItemEntity> items, ItemLocation... locations) {
        final Set<ItemLocation> wanted = Set.of(locations);
        return items.stream().filter(item -> wanted.contains(item.location())).toList();
    }

    private Instant premiumEndsAt(UUID characterId, UUID accountId) {
        if (!PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED) {
            return null;
        }
        return (PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM
                        ? accountPremiums.findEndsAt(accountId)
                        : characterPremiums.findById(characterId).map(CharacterPremium::endsAt))
                .orElse(null);
    }

    private List<Integer> transmogItemIds(UUID characterId, UUID accountId) {
        if (!TransmogConfig.ENABLE_TRANSMOG) {
            return List.of();
        }
        return TransmogConfig.TRANSMOG_SHARE_ACCOUNT
                ? transmogs.findByAccount(accountId)
                : transmogs.findAllByCharacterId(characterId).stream()
                        .map(row -> row.id().itemTemplateId())
                        .toList();
    }
}

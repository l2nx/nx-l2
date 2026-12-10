/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.entity.actor.Player;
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
import app.l2nx.highfive.repository.character.model.CharacterHenna;
import app.l2nx.highfive.repository.character.model.CharacterInstanceTime;
import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import app.l2nx.highfive.repository.character.model.CharacterMacro;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import app.l2nx.highfive.repository.character.model.CharacterPremiumItem;
import app.l2nx.highfive.repository.character.model.CharacterQuestVariable;
import app.l2nx.highfive.repository.character.model.CharacterRebirth;
import app.l2nx.highfive.repository.character.model.CharacterRecipe;
import app.l2nx.highfive.repository.character.model.CharacterRecipeShopItem;
import app.l2nx.highfive.repository.character.model.CharacterRecommendation;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.repository.character.model.CharacterTeleportBookmark;
import app.l2nx.highfive.repository.character.model.CharacterTransmog;
import app.l2nx.highfive.repository.character.model.CharacterVariable;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlayPartyMemberRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlaySettingRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeItemRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlayPartyMember;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlaySetting;
import app.l2nx.highfive.repository.offline.model.OfflineTrade;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.SummonSkillSaveRepository;
import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import app.l2nx.highfive.repository.pet.model.CharacterSummonSkillSave;
import app.l2nx.highfive.repository.social.CharacterContactRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.repository.social.model.CharacterContact;
import app.l2nx.highfive.repository.social.model.CharacterRelation;
import app.l2nx.highfive.repository.social.model.RelationType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * Builds the parts of a loaded character, one per table, in parent-to-child order of their foreign keys: the rows the
 * load read are the first saved-rows, and the current rows are taken from the player's memory on the loop.
 */
@Component
@RequiredArgsConstructor
public class CharacterParts {
    private final JdbcAggregateOperations template;
    private final CharacterRepository characters;
    private final CharacterSubclassRepository subclasses;
    private final CharacterSkillRepository skills;
    private final CharacterSkillSaveRepository skillSaves;
    private final CharacterHennaRepository hennas;
    private final CharacterMacroRepository macros;
    private final CharacterRecipeRepository recipes;
    private final CharacterRecipeShopRepository recipeShop;
    private final CharacterTeleportBookmarkRepository bookmarks;
    private final CharacterRecommendationRepository recommendations;
    private final CharacterQuestRepository quests;
    private final CharacterVariableRepository variables;
    private final CharacterContactRepository contacts;
    private final CharacterRelationRepository relations;
    private final CharacterPremiumItemRepository premiumItems;
    private final CharacterPremiumRepository premiums;
    private final CharacterRebirthRepository rebirths;
    private final CharacterTransmogRepository transmogs;
    private final CharacterInstanceTimeRepository instanceTimes;
    private final CharacterSummonRepository summons;
    private final SummonSkillSaveRepository summonSkillSaves;
    private final CharacterOfflinePlayPartyMemberRepository offlinePlayPartyMembers;
    private final CharacterOfflinePlaySettingRepository offlinePlaySettings;
    private final OfflinePlaySettingWriter offlinePlaySettingWriter;
    private final CharacterShortcutRepository shortcuts;
    private final CharacterItemReuseRepository itemReuses;
    private final OfflineTradeRepository offlineTrades;
    private final OfflineTradeItemRepository offlineTradeItems;
    private final OfflineTradeItemWriter offlineTradeItemWriter;
    private final ItemRepository items;
    private final IdentityRegistry registry;

    public CharacterAggregate aggregate(StoredCharacter stored, Player player) {
        final UUID characterId = stored.characterId();
        final StoredCharacter.WorldEntry worldEntry = stored.worldEntry();
        final List<AggregatePart<?, ?>> parts = new ArrayList<>(List.of(
                character(stored, player),
                part(
                        "character_subclasses",
                        stored.subclasses(),
                        player::subclassRows,
                        CharacterSubclass::id,
                        () -> subclasses.findAllByCharacterId(characterId)),
                part(
                        "character_skills",
                        byClass(stored.skills()),
                        player::skillRows,
                        CharacterSkill::id,
                        () -> skills.findAllByCharacterId(characterId)),
                part(
                        "character_skill_saves",
                        byClass(stored.skillSaves()),
                        player::skillSaveRows,
                        CharacterSkillSave::id,
                        () -> skillSaves.findAllByCharacterId(characterId)),
                part(
                        "character_hennas",
                        byClass(stored.hennas()),
                        player::hennaRows,
                        CharacterHenna::id,
                        () -> hennas.findAllByCharacterId(characterId)),
                part(
                        "character_macros",
                        stored.macros(),
                        () -> player.getMacros().rows(characterId),
                        CharacterMacro::id,
                        () -> macros.findAllByCharacterId(characterId)),
                part(
                        "character_recipes",
                        stored.recipes(),
                        player::recipeRows,
                        CharacterRecipe::id,
                        () -> recipes.findAllByCharacterId(characterId)),
                part(
                        "character_recipe_shop_items",
                        stored.recipeShop(),
                        player::recipeShopRows,
                        CharacterRecipeShopItem::id,
                        () -> recipeShop.findAllByCharacterId(characterId)),
                part(
                        "character_teleport_bookmarks",
                        stored.bookmarks(),
                        player::bookmarkRows,
                        CharacterTeleportBookmark::id,
                        () -> bookmarks.findAllByCharacterId(characterId)),
                part(
                        "character_recommendations",
                        optional(worldEntry.recommendation()),
                        () -> List.of(player.recommendationRow()),
                        CharacterRecommendation::characterId,
                        () -> recommendations.findById(characterId).stream().toList()),
                part(
                        "character_quests",
                        concat(worldEntry.questStates(), worldEntry.questVariables()),
                        player::questRows,
                        CharacterQuestVariable::id,
                        () -> quests.findAllByCharacterId(characterId)),
                part(
                        "character_variables",
                        variableRows(characterId, stored.variables()),
                        player::variableRows,
                        CharacterVariable::id,
                        () -> variables.findAllByCharacterId(characterId)),
                part(
                        "character_contacts",
                        stored.contacts().keySet().stream()
                                .map(contactId -> new CharacterContact(CharacterContact.Key.builder()
                                        .characterId(characterId)
                                        .contactCharacterId(contactId)
                                        .build()))
                                .toList(),
                        player::contactRows,
                        CharacterContact::id,
                        () -> contacts.findAllByCharacterId(characterId)),
                part(
                        "character_relations",
                        relationRows(characterId, stored),
                        player::relationRows,
                        CharacterRelation::id,
                        () -> relations.findAllByCharacterId(characterId)),
                part(
                        "character_premium_items",
                        stored.premiumItems(),
                        player::premiumItemRows,
                        CharacterPremiumItem::id,
                        () -> premiumItems.findAllByCharacterId(characterId)),
                part(
                        "character_rebirths",
                        rebirthRows(characterId, stored),
                        () -> player.rebirthRow().stream().toList(),
                        CharacterRebirth::characterId,
                        () -> rebirths.findById(characterId).stream().toList()),
                part(
                        "character_instance_times",
                        stored.instanceTimes().entrySet().stream()
                                .map(time -> CharacterInstanceTime.builder()
                                        .id(new CharacterInstanceTime.Key(characterId, time.getKey()))
                                        .reenterAt(time.getValue())
                                        .build())
                                .toList(),
                        player::instanceTimeRows,
                        CharacterInstanceTime::id,
                        () -> instanceTimes.findAllByCharacterId(characterId)),
                part(
                        "character_summons",
                        stored.summons(),
                        player::summonRows,
                        CharacterSummon::id,
                        () -> summons.findAllByCharacterId(characterId)),
                part(
                        "character_summon_skill_saves",
                        stored.summonSkillSaves(),
                        player::summonSkillSaveRows,
                        CharacterSummonSkillSave::id,
                        () -> summonSkillSaves.findAllByCharacterId(characterId)),
                part(
                        "character_offline_play_party_members",
                        optional(stored.offlinePlayPartyMember()),
                        () -> player.offlinePlayPartyMemberRow().stream().toList(),
                        CharacterOfflinePlayPartyMember::characterId,
                        () -> offlinePlayPartyMembers.findById(characterId).stream()
                                .toList()),
                part(
                        "character_offline_play_settings",
                        stored.offlinePlaySettings(),
                        player::offlinePlaySettingRows,
                        CharacterOfflinePlaySetting::id,
                        () -> offlinePlaySettings.findAllByCharacterId(characterId),
                        offlinePlaySettingWriter)));
        // The account's premium and unlocks are rows of the account, not of the character.
        if (PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED && !PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            parts.add(part(
                    "character_premiums",
                    optional(
                            worldEntry.premiumEndsAt() == null
                                    ? null
                                    : new CharacterPremium(characterId, worldEntry.premiumEndsAt())),
                    () -> player.premiumRow().stream().toList(),
                    CharacterPremium::characterId,
                    () -> premiums.findById(characterId).stream().toList()));
        }
        if (TransmogConfig.ENABLE_TRANSMOG && !TransmogConfig.TRANSMOG_SHARE_ACCOUNT) {
            parts.add(part(
                    "character_transmogs",
                    worldEntry.transmogItemIds().stream()
                            .map(itemTemplateId ->
                                    new CharacterTransmog(new CharacterTransmog.Key(characterId, itemTemplateId)))
                            .toList(),
                    player::transmogRows,
                    CharacterTransmog::id,
                    () -> transmogs.findAllByCharacterId(characterId)));
        }
        parts.add(new ItemsPart(characterId, player::containerItems, player.getItemHolding(), registry)
                .part(
                        concat(
                                concat(concat(stored.inventory(), stored.warehouse()), stored.freight()),
                                stored.petItems()),
                        items,
                        held -> items.findHeld(characterId, held)));
        // Last: their rows reference item rows, and the current ones only items the character holds.
        parts.add(part(
                "character_shortcuts",
                byClass(stored.shortcuts()),
                player::shortcutRows,
                CharacterShortcut::id,
                () -> shortcuts.findAllByCharacterId(characterId)));
        parts.add(part(
                "character_item_reuse_saves",
                stored.itemReuses(),
                player::itemReuseRows,
                CharacterItemReuse::id,
                () -> itemReuses.findAllByCharacterId(characterId)));
        parts.add(part(
                "character_offline_trades",
                optional(stored.offlineTrade()),
                () -> player.offlineTradeRow().stream().toList(),
                OfflineTrade::characterId,
                () -> offlineTrades.findById(characterId).stream().toList()));
        parts.add(part(
                "character_offline_trade_items",
                stored.offlineTradeItems(),
                player::offlineTradeItemRows,
                OfflineTradeItem::id,
                () -> offlineTradeItems.findAllByCharacterId(characterId),
                offlineTradeItemWriter));
        return CharacterAggregate.builder()
                .id(characterId)
                .player(player)
                .parts(parts)
                .build();
    }

    private static List<CharacterVariable> variableRows(UUID characterId, Map<String, String> variables) {
        return variables.entrySet().stream()
                .map(variable -> CharacterVariable.builder()
                        .id(new CharacterVariable.Key(characterId, variable.getKey()))
                        .content(variable.getValue())
                        .build())
                .toList();
    }

    private static List<CharacterRelation> relationRows(UUID characterId, StoredCharacter stored) {
        final List<CharacterRelation> rows = new ArrayList<>();
        stored.friends()
                .forEach(target -> rows.add(new CharacterRelation(CharacterRelation.Key.builder()
                        .characterId(characterId)
                        .targetCharacterId(target)
                        .relation(RelationType.FRIEND)
                        .build())));
        stored.blocked()
                .forEach(target -> rows.add(new CharacterRelation(CharacterRelation.Key.builder()
                        .characterId(characterId)
                        .targetCharacterId(target)
                        .relation(RelationType.BLOCK)
                        .build())));
        return rows;
    }

    // The load maps a missing row to a character never reborn.
    private static List<CharacterRebirth> rebirthRows(UUID characterId, StoredCharacter stored) {
        if ((stored.rebirthCount() == 0) && stored.rebirthSkillIds().isEmpty()) {
            return List.of();
        }
        return List.of(CharacterRebirth.builder()
                .characterId(characterId)
                .rebirthCount(stored.rebirthCount())
                .selectedSkillIds(stored.rebirthSkillIds())
                .build());
    }

    private static <R> List<R> concat(List<R> first, List<R> second) {
        final List<R> rows = new ArrayList<>(first);
        rows.addAll(second);
        return rows;
    }

    // The login and logout marks are no columns of the save: memory takes them from the loaded row, so they never
    // differ.
    private AggregatePart<UUID, CharacterEntity> character(StoredCharacter stored, Player player) {
        final CharacterEntity loaded = stored.character();
        return part(
                "characters",
                List.of(loaded),
                () -> List.of(player.characterRow().toBuilder()
                        .onlineStatus(loaded.onlineStatus())
                        .lastAccessAt(loaded.lastAccessAt())
                        .build()),
                CharacterEntity::id,
                () -> characters.findById(stored.characterId()).stream().toList());
    }

    private <K, R> AggregatePart<K, R> part(
            String table,
            Collection<R> loaded,
            Supplier<Collection<R>> current,
            Function<R, K> key,
            Supplier<Collection<R>> stored) {
        return part(table, loaded, current, key, stored, new TemplatePartWriter<>(template));
    }

    private static <K, R> AggregatePart<K, R> part(
            String table,
            Collection<R> loaded,
            Supplier<Collection<R>> current,
            Function<R, K> key,
            Supplier<Collection<R>> stored,
            PartWriter<R> writer) {
        return new AggregatePart<>(
                table, index(loaded, key), () -> index(current.get(), key), writer, held -> index(stored.get(), key));
    }

    private static <R> List<R> byClass(Map<Integer, List<R>> rows) {
        return rows.values().stream().flatMap(List::stream).toList();
    }

    private static <R> List<R> optional(R row) {
        return row == null ? List.of() : List.of(row);
    }

    private static <K, R> Map<K, R> index(Collection<R> rows, Function<R, K> key) {
        final Map<K, R> indexed = new HashMap<>();
        rows.forEach(row -> indexed.put(key.apply(row), row));
        return indexed;
    }
}

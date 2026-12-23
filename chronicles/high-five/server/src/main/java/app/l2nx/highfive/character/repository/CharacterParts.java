/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.HolderReader;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.OfflineStores;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.repository.character.CharacterItemReuseRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumItemRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterRebirthRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.CharacterSkillRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import app.l2nx.highfive.repository.character.CharacterVariableRepository;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import app.l2nx.highfive.repository.character.model.CharacterPremiumItem;
import app.l2nx.highfive.repository.character.model.CharacterRebirth;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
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
import app.l2nx.highfive.shortcut.Shortcuts;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
    private final List<PlayerTable<?, ?>> tables;
    private final CharacterVariableRepository variables;
    private final CharacterContactRepository contacts;
    private final CharacterRelationRepository relations;
    private final CharacterPremiumItemRepository premiumItems;
    private final CharacterPremiumRepository premiums;
    private final CharacterRebirthRepository rebirths;
    private final CharacterTransmogRepository transmogs;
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
                        () -> PlayerClasses.rows(player),
                        CharacterRows.of(
                                characterId,
                                subclasses::findAllByCharacterIds,
                                row -> row.id().characterId(),
                                CharacterSubclass::id)),
                AggregatePart.taken(
                        "character_skills",
                        byClass(stored.skills()),
                        () -> LearnedSkills.take(player),
                        new TemplatePartWriter<>(template),
                        CharacterRows.of(
                                characterId,
                                skills::findAllByCharacterIds,
                                row -> row.id().characterId(),
                                CharacterSkill::id),
                        () -> LearnedSkills.state(player)),
                part(
                        "character_skill_saves",
                        byClass(stored.skillSaves()),
                        player::skillSaveRows,
                        CharacterRows.of(
                                characterId,
                                skillSaves::findAllByCharacterIds,
                                row -> row.id().characterId(),
                                CharacterSkillSave::id)),
                part(
                        "character_variables",
                        variableRows(characterId, stored.variables()),
                        player::variableRows,
                        CharacterRows.of(
                                characterId,
                                variables::findAllByCharacterIds,
                                row -> row.id().characterId(),
                                CharacterVariable::id)),
                part(
                        "character_contacts",
                        stored.contacts().keySet().stream()
                                .map(contactId -> new CharacterContact(CharacterContact.Key.builder()
                                        .characterId(characterId)
                                        .contactCharacterId(contactId)
                                        .build()))
                                .toList(),
                        player::contactRows,
                        CharacterRows.of(
                                characterId,
                                contacts::findAllByCharacterIds,
                                row -> row.id().characterId(),
                                CharacterContact::id)),
                part(
                        CharacterAggregate.RELATIONS,
                        relationRows(characterId, stored),
                        player::relationRows,
                        CharacterRows.of(
                                characterId,
                                relations::findAllByCharacterIds,
                                row -> row.id().characterId(),
                                CharacterRelation::id)),
                part(
                        "character_premium_items",
                        stored.premiumItems(),
                        player::premiumItemRows,
                        CharacterRows.of(
                                characterId,
                                premiumItems::findAllByCharacterIds,
                                row -> row.id().characterId(),
                                CharacterPremiumItem::id)),
                part(
                        "character_rebirths",
                        rebirthRows(characterId, stored),
                        () -> player.rebirthRow().stream().toList(),
                        CharacterRows.of(
                                characterId,
                                rebirths::findAllById,
                                CharacterRebirth::characterId,
                                CharacterRebirth::characterId)),
                part(
                        "character_summons",
                        stored.summons(),
                        player::summonRows,
                        CharacterRows.of(
                                characterId,
                                summons::findAllByCharacterIds,
                                row -> row.id().characterId(),
                                CharacterSummon::id)),
                part(
                        "character_summon_skill_saves",
                        stored.summonSkillSaves(),
                        player::summonSkillSaveRows,
                        CharacterRows.of(
                                characterId,
                                summonSkillSaves::findAllByCharacterIds,
                                row -> row.id().characterId(),
                                CharacterSummonSkillSave::id)),
                part(
                        "character_offline_play_party_members",
                        optional(stored.offlinePlayPartyMember()),
                        () -> player.offlinePlayPartyMemberRow().stream().toList(),
                        CharacterRows.of(
                                characterId,
                                offlinePlayPartyMembers::findAllById,
                                CharacterOfflinePlayPartyMember::characterId,
                                CharacterOfflinePlayPartyMember::characterId)),
                AggregatePart.keyed(
                        "character_offline_play_settings",
                        stored.offlinePlaySettings(),
                        player::offlinePlaySettingRows,
                        offlinePlaySettingWriter,
                        CharacterRows.of(
                                characterId,
                                offlinePlaySettings::findAllByCharacterIds,
                                row -> row.id().characterId(),
                                CharacterOfflinePlaySetting::id))));
        // The account's premium and unlocks are rows of the account, not of the character.
        if (PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED && !PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            parts.add(part(
                    "character_premiums",
                    optional(
                            worldEntry.premiumEndsAt() == null
                                    ? null
                                    : new CharacterPremium(characterId, worldEntry.premiumEndsAt())),
                    () -> player.premiumRow().stream().toList(),
                    CharacterRows.of(
                            characterId,
                            premiums::findAllById,
                            CharacterPremium::characterId,
                            CharacterPremium::characterId)));
        }
        if (TransmogConfig.ENABLE_TRANSMOG && !TransmogConfig.TRANSMOG_SHARE_ACCOUNT) {
            parts.add(part(
                    "character_transmogs",
                    worldEntry.transmogItemIds().stream()
                            .map(itemTemplateId ->
                                    new CharacterTransmog(new CharacterTransmog.Key(characterId, itemTemplateId)))
                            .toList(),
                    player::transmogRows,
                    CharacterRows.of(
                            characterId,
                            transmogs::findAllByCharacterIds,
                            row -> row.id().characterId(),
                            CharacterTransmog::id)));
        }
        tables.forEach(table -> parts.add(part(table, stored.ofSlices(), player)));
        parts.add(new ItemsPart(characterId, player::containerItems, player.getItemHolding(), registry)
                .part(
                        concat(
                                concat(concat(stored.inventory(), stored.warehouse()), stored.freight()),
                                stored.petItems()),
                        items,
                        new HolderReader<>(characterId, new ItemRows(items))));
        // Last: their rows reference item rows, and the current ones only items the character holds.
        parts.add(AggregatePart.taken(
                CharacterAggregate.SHORTCUTS,
                byClass(stored.shortcuts()),
                () -> Shortcuts.take(player),
                new TemplatePartWriter<>(template),
                CharacterRows.of(
                        characterId,
                        shortcuts::findAllByCharacterIds,
                        row -> row.id().characterId(),
                        CharacterShortcut::id),
                () -> Shortcuts.state(player)));
        parts.add(part(
                CharacterAggregate.ITEM_REUSES,
                stored.itemReuses(),
                player::itemReuseRows,
                CharacterRows.of(
                        characterId,
                        itemReuses::findAllByCharacterIds,
                        row -> row.id().characterId(),
                        CharacterItemReuse::id)));
        parts.add(part(
                "character_offline_trades",
                optional(stored.offlineTrade()),
                () -> OfflineStores.rowOf(player).stream().toList(),
                CharacterRows.of(
                        characterId,
                        offlineTrades::findAllById,
                        OfflineTrade::characterId,
                        OfflineTrade::characterId)));
        parts.add(AggregatePart.keyed(
                "character_offline_trade_items",
                stored.offlineTradeItems(),
                () -> OfflineStores.itemRowsOf(player),
                offlineTradeItemWriter,
                CharacterRows.of(
                        characterId,
                        offlineTradeItems::findAllByCharacterIds,
                        row -> row.id().characterId(),
                        OfflineTradeItem::id)));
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

    private AggregatePart<UUID, CharacterEntity> character(StoredCharacter stored, Player player) {
        return part(
                "characters",
                List.of(stored.character()),
                () -> List.of(player.characterRow()),
                CharacterRows.of(
                        stored.characterId(), characters::findAllById, CharacterEntity::id, CharacterEntity::id));
    }

    private <K, R> AggregatePart<K, R> part(PlayerTable<K, R> table, SavedRows saved, Player player) {
        // Asked here: a save repeated after a failure reads off the loop.
        final UUID characterId = player.getCharacterId();
        return AggregatePart.taken(
                table.name(),
                saved.of(table),
                () -> table.take(player),
                new TemplatePartWriter<>(template),
                CharacterRows.of(characterId, table::read, table::characterOf, table::key),
                () -> table.state(player));
    }

    private <K, R> AggregatePart<K, R> part(
            String table, Collection<R> loaded, Supplier<Collection<R>> current, HolderReader<K, R> stored) {
        return AggregatePart.keyed(table, loaded, current, new TemplatePartWriter<>(template), stored);
    }

    private static <R> List<R> byClass(Map<Integer, List<R>> rows) {
        return rows.values().stream().flatMap(List::stream).toList();
    }

    private static <R> List<R> optional(R row) {
        return row == null ? List.of() : List.of(row);
    }
}

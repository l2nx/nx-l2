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
package app.l2nx.highfive.character.repository;

import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.repository.account.AccountHardwareRepository;
import app.l2nx.highfive.repository.account.AccountPrimePointsRepository;
import app.l2nx.highfive.repository.account.model.AccountHardware;
import app.l2nx.highfive.repository.account.model.AccountPrimePoints;
import app.l2nx.highfive.repository.account.model.StoredAccount;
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
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import app.l2nx.highfive.repository.character.model.CharacterRebirth;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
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
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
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
    private final CharacterShortcutRepository shortcuts;
    private final List<PlayerTable<?, ?>> tables;
    private final CharacterPremiumItemRepository premiumItems;
    private final CharacterItemReuseRepository itemReuses;
    private final CharacterSkillSaveRepository skillSaves;
    private final CharacterPremiumRepository characterPremiums;
    private final AccountPrimePointsRepository primePoints;
    private final AccountHardwareRepository hardware;
    private final CharacterTransmogRepository transmogs;
    private final CharacterRebirthRepository rebirths;
    private final CharacterContactRepository contacts;
    private final CharacterRelationRepository relations;
    private final ItemRepository items;
    private final CharacterSummonRepository summons;
    private final SummonSkillSaveRepository summonSkillSaves;
    private final OfflineTradeRepository offlineTrades;
    private final OfflineTradeItemRepository offlineTradeItems;
    private final CharacterOfflinePlaySettingRepository offlinePlaySettings;
    private final CharacterOfflinePlayPartyMemberRepository offlinePlayPartyMembers;

    public Optional<StoredCharacter> find(UUID characterId) {
        return characters.findById(characterId).map(character -> read(characterId, character));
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
                .shortcuts(byClass(
                        shortcuts.findAllByCharacterId(characterId),
                        row -> row.id().classIndex()))
                .ofSlices(SavedRows.read(tables, characterId))
                .premiumItems(premiumItems.findAllByCharacterId(characterId))
                .petItems(in(held, ItemLocation.PET, ItemLocation.PET_EQUIP))
                .itemReuses(itemReuses.findAllByCharacterId(characterId))
                .friends(relations.findTargets(characterId, RelationType.FRIEND))
                .blocked(relations.findTargets(characterId, RelationType.BLOCK))
                .contacts(contactNames(characterId))
                .account(account(accountId))
                .rebirthCount(rebirth.map(CharacterRebirth::rebirthCount).orElse(0))
                .rebirthSkillIds(rebirth.map(CharacterRebirth::selectedSkillIds).orElse(List.of()))
                .summons(summons.findAllByCharacterId(characterId))
                .summonSkillSaves(summonSkillSaves.findAllByCharacterId(characterId))
                .offlineTrade(offlineTrades.findById(characterId).orElse(null))
                .offlineTradeItems(offlineTradeItems.findAllByCharacterId(characterId))
                .offlinePlaySettings(offlinePlaySettings.findAllByCharacterId(characterId))
                .offlinePlayPartyMember(
                        offlinePlayPartyMembers.findById(characterId).orElse(null))
                .worldEntry(StoredCharacter.WorldEntry.builder()
                        .premiumEndsAt(premiumEndsAt(characterId))
                        .transmogItemIds(transmogItemIds(characterId, accountId))
                        .build())
                .build();
    }

    // A variable stored without a value is kept by name: memory leaves it unset, so the save deletes its row.
    private StoredAccount account(UUID accountId) {
        return new StoredAccount(
                primePoints.findById(accountId).map(AccountPrimePoints::points).orElse(0L),
                hardware.findById(accountId).map(AccountHardware::hardware).orElse(null));
    }

    private Map<UUID, String> contactNames(UUID characterId) {
        final Map<UUID, String> names = new LinkedHashMap<>();
        contacts.findContactNames(characterId)
                .forEach(contact -> names.put(contact.contactCharacterId(), contact.name()));
        return names;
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

    private Instant premiumEndsAt(UUID characterId) {
        if (!PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED || PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            return null;
        }
        return characterPremiums
                .findById(characterId)
                .map(CharacterPremium::endsAt)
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

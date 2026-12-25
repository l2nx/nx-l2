/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.character.view.CharacterListShown;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.AccountSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.protocol.game.p557.wire.SCharacterSelectionInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public final class CharacterListShownMapper implements OutboundMapper<CharacterListShown> {
    private static final int[] ENCHANTED_ARMOR = {
        Inventory.PAPERDOLL_CHEST,
        Inventory.PAPERDOLL_LEGS,
        Inventory.PAPERDOLL_HEAD,
        Inventory.PAPERDOLL_GLOVES,
        Inventory.PAPERDOLL_FEET
    };
    // The client draws no enchant glow above this value.
    private static final int MAX_ENCHANT_EFFECT = 127;
    // Told to the client of a server without a limit, which always leaves room for one more.
    private static final int USUAL_LIMIT = 7;

    private final ExperienceData experience;
    private final Supplier<AccountSettings> settings;

    @Override
    public Class<CharacterListShown> eventType() {
        return CharacterListShown.class;
    }

    @Override
    public Object map(CharacterListShown event) {
        final List<CharacterSummary> characters = event.characters();
        final long now = ClockBridge.wallMillis();
        final List<SCharacterSelectionInfo.Slot> slots = new ArrayList<>(characters.size());
        for (int i = 0; i < characters.size(); i++) {
            slots.add(slot(event, characters.get(i), i == event.activeSlot(), now));
        }
        final int limit = settings.get().maxCharacters();
        final int shown = characters.size();
        return SCharacterSelectionInfo.builder()
                .maxCharacters((limit > 0) ? limit : Math.max(USUAL_LIMIT, shown + 1))
                .creationBlocked((limit > 0) && (shown >= limit))
                .slots(slots)
                .build();
    }

    @Override
    public int sizeHint() {
        return 4_096;
    }

    private SCharacterSelectionInfo.Slot slot(
            CharacterListShown event, CharacterSummary character, boolean active, long now) {
        return SCharacterSelectionInfo.Slot.builder()
                .name(character.name())
                .objectId(character.objectId())
                .login(event.login())
                .playOk1(event.playOk1())
                .clanId(character.clanId())
                .sex(character.sex().ordinal())
                .race(character.race().ordinal())
                .baseClassId(character.baseClassId())
                .serverId(ServerConfig.SERVER_ID)
                .x(character.x())
                .y(character.y())
                .z(character.z())
                .currentHp(character.currentHp())
                .currentMp(character.currentMp())
                .sp(character.sp())
                .exp(character.exp())
                .expPercent(expPercent(character))
                .level(character.level())
                .reputation(-character.karma())
                .pkKills(character.pkKills())
                .pvpKills(character.pvpKills())
                .paperdollItemIds(paperdoll(character))
                .enchants(enchants(character))
                .hairStyle(character.hairStyle())
                .hairColor(character.hairColor())
                .face(character.face())
                .maxHp(character.maxHp())
                .maxMp(character.maxMp())
                .deleteSeconds(deleteSeconds(character, now))
                .classId(character.classId())
                .lastPlayed(active)
                .weaponEnchant(Math.min(character.enchantEffect(), MAX_ENCHANT_EFFECT))
                // High Five packs both options of a life stone into one id.
                .augmentationOption1(character.augmentationId() & 0xFFFF)
                .augmentationOption2(character.augmentationId() >>> 16)
                .vitalityPoints(character.vitalityPoints())
                .available(!character.banned())
                .hairAccessoryShown(true)
                .lastAccessSeconds((int) TimeUnit.MILLISECONDS.toSeconds(character.lastAccess()))
                .drawnHairColor(character.hairColor() + 1)
                .build();
    }

    private static List<Integer> paperdoll(CharacterSummary character) {
        final List<Integer> items = new ArrayList<>(Collections.nCopies(SCharacterSelectionInfo.PAPERDOLL_SLOTS, 0));
        for (P557Paperdoll.Slot slot : P557Paperdoll.SLOTS) {
            items.set(slot.client(), character.paperdollItemId(slot.worn()));
        }
        return items;
    }

    private static List<Integer> enchants(CharacterSummary character) {
        final List<Integer> enchants = new ArrayList<>(ENCHANTED_ARMOR.length);
        for (int slot : ENCHANTED_ARMOR) {
            enchants.add(character.paperdoll().get(slot).enchantLevel());
        }
        return enchants;
    }

    private double expPercent(CharacterSummary character) {
        final long levelExp = experience.getExpForLevel(character.level());
        return (double) (character.exp() - levelExp) / (experience.getExpForLevel(character.level() + 1) - levelExp);
    }

    private static int deleteSeconds(CharacterSummary character, long now) {
        // A character that is due and stays is marked all the same.
        return (character.deleteTimer() > 0)
                ? (int) Math.max(1, TimeUnit.MILLISECONDS.toSeconds(character.deleteTimer() - now))
                : 0;
    }
}

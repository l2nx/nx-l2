/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.character.view.CharacterListShown;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.protocol.game.p557.wire.SCharacterSelectionInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public final class CharacterListShownMapper implements OutboundMapper<CharacterListShown> {
    // The client's slots 0 to 18; the five agathion slots after them do not exist in High Five.
    private static final int[] WORN = {
        Inventory.PAPERDOLL_UNDER,
        Inventory.PAPERDOLL_REAR,
        Inventory.PAPERDOLL_LEAR,
        Inventory.PAPERDOLL_NECK,
        Inventory.PAPERDOLL_RFINGER,
        Inventory.PAPERDOLL_LFINGER,
        Inventory.PAPERDOLL_HEAD,
        Inventory.PAPERDOLL_RHAND,
        Inventory.PAPERDOLL_LHAND,
        Inventory.PAPERDOLL_GLOVES,
        Inventory.PAPERDOLL_CHEST,
        Inventory.PAPERDOLL_LEGS,
        Inventory.PAPERDOLL_FEET,
        Inventory.PAPERDOLL_CLOAK,
        Inventory.PAPERDOLL_RHAND,
        Inventory.PAPERDOLL_HAIR,
        Inventory.PAPERDOLL_HAIR2,
        Inventory.PAPERDOLL_RBRACELET,
        Inventory.PAPERDOLL_LBRACELET,
    };
    private static final int FIRST_TALISMAN = 24;
    private static final int TALISMANS = 6;
    private static final int BELT = 30;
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

    @Override
    public Class<CharacterListShown> eventType() {
        return CharacterListShown.class;
    }

    @Override
    public Object map(CharacterListShown event, GameClient viewer) {
        final List<CharacterSummary> characters = event.characters();
        final long now = ClockBridge.wallMillis();
        final List<SCharacterSelectionInfo.Slot> slots = new ArrayList<>(characters.size());
        for (int i = 0; i < characters.size(); i++) {
            slots.add(slot(event, characters.get(i), i == event.activeSlot(), now));
        }
        final int limit = ServerConfig.MAX_CHARACTERS_NUMBER_PER_ACCOUNT;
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
                .available(character.accessLevel() >= 0)
                .hairAccessoryShown(true)
                .lastAccessSeconds((int) TimeUnit.MILLISECONDS.toSeconds(character.lastAccess()))
                .drawnHairColor(character.hairColor() + 1)
                .build();
    }

    private static List<Integer> paperdoll(CharacterSummary character) {
        final List<Integer> items = new ArrayList<>(Collections.nCopies(SCharacterSelectionInfo.PAPERDOLL_SLOTS, 0));
        for (int slot = 0; slot < WORN.length; slot++) {
            items.set(slot, character.paperdollItemId(WORN[slot]));
        }
        for (int talisman = 0; talisman < TALISMANS; talisman++) {
            items.set(FIRST_TALISMAN + talisman, character.paperdollItemId(Inventory.PAPERDOLL_DECO1 + talisman));
        }
        items.set(BELT, character.paperdollItemId(Inventory.PAPERDOLL_BELT));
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
        return (character.deleteTimer() > 0) ? (int) TimeUnit.MILLISECONDS.toSeconds(character.deleteTimer() - now) : 0;
    }
}

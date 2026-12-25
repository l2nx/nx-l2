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
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.character.view.CharacterListShown;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.AccountSettings;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.network.protocol.p267.P267Looks;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.protocol.game.p267.serverpackets.GameServerPacket;
import app.l2nx.protocol.game.p267.serverpackets.SCharacterSelectionInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public final class CharacterListShownMapper implements SharedMapper<CharacterListShown> {
    private static final int[] PAPERDOLL_ORDER = ServerPacket.paperdollOrder();
    // The client draws no enchant glow above this value.
    private static final int MAX_ENCHANT_EFFECT = 127;
    private static final int BANNED = -1;

    private final ExperienceData experience;
    private final Supplier<AccountSettings> settings;

    @Override
    public Class<CharacterListShown> eventType() {
        return CharacterListShown.class;
    }

    @Override
    public GameServerPacket map(CharacterListShown event) {
        final List<CharacterSummary> characters = event.characters();
        final long now = ClockBridge.wallMillis();
        final List<SCharacterSelectionInfo.Slot> slots = new ArrayList<>(characters.size());
        for (int i = 0; i < characters.size(); i++) {
            slots.add(slot(event, characters.get(i), i == event.activeSlot(), now));
        }
        // 0 keeps the client from offering character creation.
        return new SCharacterSelectionInfo(settings.get().maxCharacters(), slots);
    }

    @Override
    public int sizeHint() {
        return 1_024;
    }

    private SCharacterSelectionInfo.Slot slot(
            CharacterListShown event, CharacterSummary character, boolean active, long now) {
        final List<Integer> items = new ArrayList<>(PAPERDOLL_ORDER.length);
        for (int slot : PAPERDOLL_ORDER) {
            items.add(character.paperdollItemId(slot));
        }
        return SCharacterSelectionInfo.Slot.builder()
                .name(character.name())
                .objectId(character.objectId())
                .login(event.login())
                .playOk1(event.playOk1())
                .clanId(character.clanId())
                .sex(character.sex().ordinal())
                .race(character.race().ordinal())
                .baseClassId(character.baseClassId())
                .x(character.x())
                .y(character.y())
                .z(character.z())
                .currentHp(character.currentHp())
                .currentMp(character.currentMp())
                .sp((int) character.sp())
                .exp(character.exp())
                .expPercent(expPercent(character))
                .level(character.level())
                .karma(character.karma())
                .pkKills(character.pkKills())
                .pvpKills(character.pvpKills())
                .paperdollItemIds(items)
                .hairStyle(P267Looks.hairStyle(character.hairStyle(), character.sex() == Sex.FEMALE))
                .hairColor(character.hairColor())
                .face(P267Looks.face(character.face()))
                .maxHp(character.maxHp())
                .maxMp(character.maxMp())
                .deleteSeconds(deleteSeconds(character, now))
                .classId(character.classId())
                .active(active)
                .enchantEffect(Math.min(character.enchantEffect(), MAX_ENCHANT_EFFECT))
                .augmentationId(character.augmentationId())
                .vitalityPoints(character.vitalityPoints())
                .build();
    }

    // Single precision, as the client's own computation: the bytes stay the ones the legacy packet wrote.
    private double expPercent(CharacterSummary character) {
        final long levelExp = experience.getExpForLevel(character.level());
        return (float) (character.exp() - levelExp) / (experience.getExpForLevel(character.level() + 1) - levelExp);
    }

    private static int deleteSeconds(CharacterSummary character, long now) {
        if (character.banned()) {
            return BANNED;
        }
        // A character that is due and stays is marked all the same, and a negative number means banned.
        return (character.deleteTimer() > 0) ? (int) Math.max(1, (character.deleteTimer() - now) / 1000) : 0;
    }
}

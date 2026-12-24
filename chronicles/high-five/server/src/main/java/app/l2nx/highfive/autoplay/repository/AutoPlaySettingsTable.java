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
package app.l2nx.highfive.autoplay.repository;

import app.l2nx.highfive.autoplay.AutoPlayChoices;
import app.l2nx.highfive.autoplay.AutoPlayers;
import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.AutoPlaySettingsHolder;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** A player who has changed nothing and does not hunt has no row. */
@Component
@RequiredArgsConstructor
public class AutoPlaySettingsTable implements PlayerTable<UUID, CharacterAutoPlaySettings> {
    private final CharacterAutoPlaySettingsRepository settings;

    @Override
    public String name() {
        return "character_auto_play_settings";
    }

    @Override
    public List<CharacterAutoPlaySettings> read(Collection<UUID> characterIds) {
        return settings.findAllById(characterIds);
    }

    @Override
    public UUID characterOf(CharacterAutoPlaySettings row) {
        return row.characterId();
    }

    @Override
    public UUID key(CharacterAutoPlaySettings row) {
        return row.characterId();
    }

    @Override
    public List<CharacterAutoPlaySettings> rows(Player player) {
        final UUID characterId = player.getCharacterId();
        final CharacterAutoPlaySettings row =
                row(characterId, AutoPlayers.isPlaying(player), AutoPlayChoices.huntOf(player));
        return row.equals(row(characterId, false, new AutoPlaySettingsHolder())) ? List.of() : List.of(row);
    }

    private static CharacterAutoPlaySettings row(UUID characterId, boolean active, AutoPlaySettingsHolder held) {
        return CharacterAutoPlaySettings.builder()
                .characterId(characterId)
                .active(active)
                .pickUp(held.doPickup())
                .nextTargetMode(held.getNextTargetMode())
                .shortRange(held.isShortRange())
                .respectfulHunting(held.isRespectfulHunting())
                .potionPercent(held.getAutoPotionPercent())
                .build();
    }
}

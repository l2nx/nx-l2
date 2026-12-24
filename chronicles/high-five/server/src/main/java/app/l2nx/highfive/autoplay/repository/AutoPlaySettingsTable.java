/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.autoplay.repository;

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
        final CharacterAutoPlaySettings row = row(characterId, player.isAutoPlaying(), player.getAutoPlaySettings());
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

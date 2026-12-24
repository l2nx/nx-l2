/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.repository;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.vitality.model.NevitProgress;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** A player who has not begun has no row. */
@Component
@RequiredArgsConstructor
public class NevitProgressTable implements PlayerTable<UUID, CharacterNevitProgress> {
    private final CharacterNevitProgressRepository progress;

    @Override
    public String name() {
        return "character_nevit_progress";
    }

    @Override
    public List<CharacterNevitProgress> read(Collection<UUID> characterIds) {
        return progress.findAllById(characterIds);
    }

    @Override
    public UUID characterOf(CharacterNevitProgress row) {
        return row.characterId();
    }

    @Override
    public UUID key(CharacterNevitProgress row) {
        return row.characterId();
    }

    @Override
    public List<CharacterNevitProgress> rows(Player player) {
        final NevitProgress held = NevitProgress.KEY.require(player);
        if (held.equals(NevitProgress.NONE)) {
            return List.of();
        }
        return List.of(CharacterNevitProgress.builder()
                .characterId(player.getCharacterId())
                .points(held.points())
                .huntingSeconds(held.huntingSeconds())
                .blessingSeconds(held.blessingSeconds())
                .build());
    }

    @Override
    public Object state(Player player) {
        return NevitProgress.KEY.require(player);
    }
}

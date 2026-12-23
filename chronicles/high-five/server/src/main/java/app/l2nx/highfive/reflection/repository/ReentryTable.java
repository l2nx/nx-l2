/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection.repository;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.reflection.model.ReentryLocks;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReentryTable implements PlayerTable<CharacterInstanceTime.Key, CharacterInstanceTime> {
    private final CharacterInstanceTimeRepository times;

    @Override
    public String name() {
        return "character_instance_times";
    }

    @Override
    public List<CharacterInstanceTime> read(Collection<UUID> characterIds) {
        return times.findAllByCharacterIds(characterIds);
    }

    @Override
    public UUID characterOf(CharacterInstanceTime row) {
        return row.id().characterId();
    }

    @Override
    public CharacterInstanceTime.Key key(CharacterInstanceTime row) {
        return row.id();
    }

    @Override
    public List<CharacterInstanceTime> rows(Player player) {
        return ReentryLocks.KEY.require(player).getUntilByTemplate().entrySet().stream()
                .map(lock -> CharacterInstanceTime.builder()
                        .id(new CharacterInstanceTime.Key(player.getCharacterId(), lock.getKey()))
                        .reenterAt(Instant.ofEpochMilli(lock.getValue()))
                        .build())
                .toList();
    }
}

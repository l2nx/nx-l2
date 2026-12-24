/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.repository;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.territory.model.WarDeeds;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TerritoryPointsTable implements PlayerTable<UUID, CharacterTerritoryPoints> {
    private final CharacterTerritoryPointsRepository points;

    @Override
    public String name() {
        return "character_territory_points";
    }

    @Override
    public List<CharacterTerritoryPoints> read(Collection<UUID> characterIds) {
        return points.findAllById(characterIds);
    }

    @Override
    public UUID characterOf(CharacterTerritoryPoints row) {
        return row.characterId();
    }

    @Override
    public UUID key(CharacterTerritoryPoints row) {
        return row.characterId();
    }

    @Override
    public List<CharacterTerritoryPoints> rows(Player player) {
        final WarDeeds deeds = WarDeeds.KEY.require(player);
        return deeds == WarDeeds.NONE
                ? List.of()
                : List.of(CharacterTerritoryPoints.of(player.getCharacterId(), deeds));
    }

    @Override
    public Object state(Player player) {
        return WarDeeds.KEY.require(player);
    }
}

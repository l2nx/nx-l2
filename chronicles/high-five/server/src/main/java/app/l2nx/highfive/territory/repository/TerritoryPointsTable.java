/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.repository;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.territory.model.WarPoints;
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
        final WarPoints points = WarPoints.KEY.require(player);
        return points == WarPoints.NONE
                ? List.of()
                : List.of(CharacterTerritoryPoints.of(player.getCharacterId(), points));
    }

    @Override
    public Object state(Player player) {
        return WarPoints.KEY.require(player);
    }
}

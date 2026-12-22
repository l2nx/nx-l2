/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.partition.HeldRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.ClanPlace;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Two members of a clan who change together, places in its subunits or a link between them: a crash leaves the change
 * with both or with neither.
 */
@Component
@SingleWriter
@RequiredArgsConstructor
public class ClanMemberPairs {
    private final CharacterRepository characters;
    private final BackgroundQueries queries;

    /**
     * @param change asked once nobody else writes the two: changes them in memory, or answers {@code false} when it is not
     *     allowed any more
     */
    public void change(ClanMember first, ClanMember second, BooleanSupplier change) {
        WorldPartition.assertOwner();
        HeldRows.change(
                queries,
                "Two members of a clan",
                Set.of(first.getPlace().characterId(), second.getPlace().characterId()),
                () -> {
                    if (!change.getAsBoolean()) {
                        return null;
                    }
                    final List<ClanPlace> places = List.of(first.getPlace(), second.getPlace());
                    return () -> characters.updateClanPlaces(places);
                },
                _ -> {});
    }
}

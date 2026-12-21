/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.CastleState;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

/** A castle without a state row has its initial values. */
public interface CastleStateRepository extends ListCrudRepository<CastleState, Integer> {
    @Query("SELECT castle_id FROM castle_states WHERE owner_clan_id = :clanId")
    Optional<Integer> findCastleIdByOwnerClanId(UUID clanId);

    /** An owner clan deleted outside the game leaves its castle with the tax it set; the next owner starts at 0. */
    @Modifying
    @Query("UPDATE castle_states SET tax_percent = 0 WHERE owner_clan_id IS NULL AND tax_percent <> 0")
    int resetTaxOfUnownedCastles();
}

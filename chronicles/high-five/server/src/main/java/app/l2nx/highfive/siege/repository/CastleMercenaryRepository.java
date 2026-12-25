/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.CastleMercenary;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CastleMercenaryRepository extends ListCrudRepository<CastleMercenary, UUID> {
    /** In hiring order: the ids are UUIDv7. */
    @Query("SELECT * FROM castle_mercenaries ORDER BY id")
    List<CastleMercenary> findAllInHiringOrder();

    @Query("SELECT * FROM castle_mercenaries WHERE castle_id = :castleId")
    List<CastleMercenary> findAllByCastleId(int castleId);
}

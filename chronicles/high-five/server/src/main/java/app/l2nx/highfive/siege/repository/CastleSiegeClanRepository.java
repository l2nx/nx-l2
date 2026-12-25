/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.repository;

import java.util.List;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CastleSiegeClanRepository extends ListCrudRepository<CastleSiegeClan, CastleSiegeClan.Key> {
    @Query("SELECT * FROM castle_siege_clans WHERE castle_id = :castleId")
    List<CastleSiegeClan> findAllByCastleId(int castleId);
}

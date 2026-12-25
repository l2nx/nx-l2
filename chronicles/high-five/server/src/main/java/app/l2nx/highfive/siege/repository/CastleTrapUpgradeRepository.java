/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.CastleTrapUpgrade;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CastleTrapUpgradeRepository extends ListCrudRepository<CastleTrapUpgrade, CastleTrapUpgrade.Key> {
    @Query("SELECT * FROM castle_trap_upgrades WHERE castle_id = :castleId")
    List<CastleTrapUpgrade> findAllByCastleId(int castleId);
}

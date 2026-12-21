/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.CastleDoorUpgrade;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CastleDoorUpgradeRepository extends ListCrudRepository<CastleDoorUpgrade, Integer> {
    @Query("SELECT * FROM castle_door_upgrades WHERE castle_id = :castleId")
    List<CastleDoorUpgrade> findAllByCastleId(int castleId);
}

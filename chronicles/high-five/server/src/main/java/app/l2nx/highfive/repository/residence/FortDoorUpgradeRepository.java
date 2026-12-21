/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.FortDoorUpgrade;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface FortDoorUpgradeRepository extends ListCrudRepository<FortDoorUpgrade, Integer> {
    @Query("SELECT * FROM fort_door_upgrades WHERE fort_id = :fortId")
    List<FortDoorUpgrade> findAllByFortId(int fortId);
}

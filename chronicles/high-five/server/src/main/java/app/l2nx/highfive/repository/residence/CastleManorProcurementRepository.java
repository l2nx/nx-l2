/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.ManorProcurement;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CastleManorProcurementRepository extends ListCrudRepository<ManorProcurement, ManorProcurement.Key> {
    @Query("SELECT * FROM castle_manor_procurements WHERE castle_id = :castleId")
    List<ManorProcurement> findAllByCastleId(int castleId);
}

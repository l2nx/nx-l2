/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.CastleFunctionRow;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CastleFunctionRepository extends ListCrudRepository<CastleFunctionRow, CastleFunctionRow.Key> {
    @Query("SELECT * FROM castle_functions WHERE castle_id = :castleId")
    List<CastleFunctionRow> findAllByCastleId(int castleId);
}

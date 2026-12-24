/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege;

import app.l2nx.highfive.repository.siege.model.FortSiegeHeadquarters;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface FortSiegeHeadquartersRepository
        extends ListCrudRepository<FortSiegeHeadquarters, FortSiegeHeadquarters.Key> {
    @Query("SELECT * FROM fort_siege_headquarters WHERE fort_id = :fortId")
    List<FortSiegeHeadquarters> findAllByFortId(int fortId);
}

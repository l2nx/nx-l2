/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.highfive.repository.territory.model.TerritoryWar;
import app.l2nx.highfive.repository.territory.model.TerritoryWarHeadquarters;
import app.l2nx.highfive.repository.territory.model.TerritoryWarRuin;
import java.util.List;
import lombok.Builder;

/** The territory war the server went down in, as it was stored. */
@Builder(toBuilder = true)
record InterruptedWar(TerritoryWar course, List<TerritoryWarRuin> ruins, List<TerritoryWarHeadquarters> headquarters) {
    InterruptedWar {
        ruins = List.copyOf(ruins);
        headquarters = List.copyOf(headquarters);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import app.l2nx.highfive.repository.siege.model.CastleSiege;
import app.l2nx.highfive.repository.siege.model.CastleSiegeHeadquarters;
import app.l2nx.highfive.repository.siege.model.CastleSiegeRuin;
import java.util.List;
import lombok.Builder;

/** A siege the server went down in, as it was stored. */
@Builder(toBuilder = true)
public record InterruptedSiege(
        CastleSiege course, List<CastleSiegeRuin> ruins, List<CastleSiegeHeadquarters> headquarters) {
    public InterruptedSiege {
        ruins = List.copyOf(ruins);
        headquarters = List.copyOf(headquarters);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import app.l2nx.highfive.repository.siege.model.FortSiegeCourse;
import app.l2nx.highfive.repository.siege.model.FortSiegeHeadquarters;
import app.l2nx.highfive.repository.siege.model.FortSiegeRuin;
import java.util.List;
import lombok.Builder;

/** A siege of a fortress the server went down in, as it was stored. */
@Builder(toBuilder = true)
public record InterruptedFortSiege(
        FortSiegeCourse course, List<FortSiegeRuin> ruins, List<FortSiegeHeadquarters> headquarters) {
    public InterruptedFortSiege {
        ruins = List.copyOf(ruins);
        headquarters = List.copyOf(headquarters);
    }
}

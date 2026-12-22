/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.place;

import app.l2nx.load.bot.model.Position;
import java.util.List;
import lombok.Builder;

/** @param walks points around the centre the server lets a character stand on and walk to from there */
@Builder(toBuilder = true)
public record HuntingPlace(Position center, List<Position> walks) {
    public HuntingPlace {
        walks = List.copyOf(walks);
    }
}

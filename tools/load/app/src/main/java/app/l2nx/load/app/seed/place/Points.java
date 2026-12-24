/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.place;

import app.l2nx.load.bot.model.Position;
import java.util.Arrays;
import java.util.List;

/** Points as the generated files hold them: {@code x,y,z;x,y,z}. */
final class Points {
    private Points() {}

    static List<Position> parse(String points) {
        return Arrays.stream(points.split(";"))
                .map(point -> {
                    final String[] xyz = point.split(",");
                    return Position.builder()
                            .x(Integer.parseInt(xyz[0]))
                            .y(Integer.parseInt(xyz[1]))
                            .z(Integer.parseInt(xyz[2]))
                            .build();
                })
                .toList();
    }
}

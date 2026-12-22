/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import app.l2nx.highfive.entity.Location;
import java.util.List;
import lombok.Builder;

/**
 * Where a flag war is fought and who takes part in it.
 *
 * @param messenger registers the clans; its pages have the same numbers in both halls
 * @param firstTeleporter of the camp of the owner, the five of the challengers follow
 * @param firstFlag of five, one for each challenger
 * @param firstWarrior of the five kinds a clan may choose from
 * @param placeOfTheLast where the last challenger stands when it meets the owner
 * @param center where the warriors go
 * @param certificate registers instead of the fee; given for {@code proofsNeeded} of {@code proof}
 */
@Builder
public record FlagWarHall(
        int hallId,
        int messenger,
        int firstTeleporter,
        int flagOfTheOwner,
        int firstFlag,
        int firstWarrior,
        List<Integer> outerDoors,
        List<Integer> innerDoors,
        List<Location> placesOfTheChallengers,
        Location placeOfTheOwner,
        Location placeOfTheLast,
        Location center,
        int certificate,
        int proof,
        int proofsNeeded) {}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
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

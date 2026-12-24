/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.scripts.conquerablehalls.WildBeastReserve;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripts.conquerablehalls.FlagWar;
import app.l2nx.highfive.scripts.conquerablehalls.FlagWarHall;
import java.util.List;

/**
 * @author LordWinter
 */
@SingleWriter
public class WildBeastReserve extends FlagWar {
    public WildBeastReserve() {
        super(FlagWarHall.builder()
                .hallId(ClanHallSiege.BEAST_FARM)
                .messenger(35_627)
                .firstTeleporter(35_612)
                .flagOfTheOwner(35_606)
                .firstFlag(35_607)
                .firstWarrior(35_618)
                .outerDoors(List.of(21_150_003, 21_150_004))
                .innerDoors(List.of(21_150_001, 21_150_002))
                .placesOfTheChallengers(List.of(
                        new Location(56963, -92211, -1303, 60611),
                        new Location(58090, -91641, -1303, 47274),
                        new Location(58908, -92556, -1303, 34450),
                        new Location(58336, -93600, -1303, 21100),
                        new Location(57152, -93360, -1303, 8400)))
                .placeOfTheOwner(new Location(59116, -93251, -1302, 31000))
                .placeOfTheLast(new Location(56432, -92864, -1303, 64000))
                .center(new Location(57762, -92696, -1359, 0))
                .certificate(8_293)
                .proof(8_084)
                .proofsNeeded(10)
                .build());
    }

    public static void main(String[] args) {
        WorldPartition.assertOwner();
        new WildBeastReserve();
    }
}

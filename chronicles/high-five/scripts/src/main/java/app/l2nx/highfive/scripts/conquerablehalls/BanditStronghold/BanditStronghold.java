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
package app.l2nx.highfive.scripts.conquerablehalls.BanditStronghold;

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
public class BanditStronghold extends FlagWar {
    public BanditStronghold() {
        super(FlagWarHall.builder()
                .hallId(ClanHallSiege.BANDIT_STRONGHOLD)
                .messenger(35_437)
                .firstTeleporter(35_560)
                .flagOfTheOwner(35_422)
                .firstFlag(35_423)
                .firstWarrior(35_428)
                .outerDoors(List.of(22_170_001, 22_170_002))
                .innerDoors(List.of(22_170_003, 22_170_004))
                .placesOfTheChallengers(List.of(
                        new Location(83699, -17468, -1774, 19048),
                        new Location(82053, -17060, -1784, 5432),
                        new Location(82142, -15528, -1799, 58792),
                        new Location(83544, -15266, -1770, 44976),
                        new Location(84609, -16041, -1769, 35816)))
                .placeOfTheOwner(new Location(81981, -15708, -1858, 60392))
                .placeOfTheLast(new Location(84375, -17060, -1860, 27712))
                .center(new Location(82882, -16280, -1894, 0))
                .certificate(5_009)
                .proof(4_332)
                .proofsNeeded(30)
                .build());
    }

    public static void main(String[] args) {
        WorldPartition.assertOwner();
        new BanditStronghold();
    }
}

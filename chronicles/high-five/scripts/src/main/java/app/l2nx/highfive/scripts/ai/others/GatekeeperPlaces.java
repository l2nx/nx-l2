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
package app.l2nx.highfive.scripts.ai.others;

import app.l2nx.highfive.entity.Location;
import java.util.Map;

/** Where the town gatekeepers stand, by NPC id: the way back for who left through one of them. */
public final class GatekeeperPlaces {
    public static final Map<Integer, Location> BY_NPC_ID = Map.ofEntries(
            Map.entry(30320, new Location(-80826, 149775, -3043)), // Richlin
            Map.entry(30256, new Location(-12672, 122776, -3116)), // Bella
            Map.entry(30059, new Location(15670, 142983, -2705)), // Trisha
            Map.entry(30080, new Location(83400, 147943, -3404)), // Clarissa
            Map.entry(30899, new Location(111409, 219364, -3545)), // Flauen
            Map.entry(30177, new Location(82956, 53162, -1495)), // Valentina
            Map.entry(30848, new Location(146331, 25762, -2018)), // Elisa
            Map.entry(30233, new Location(116819, 76994, -2714)), // Esmeralda
            Map.entry(31320, new Location(43835, -47749, -792)), // Ilyana
            Map.entry(31275, new Location(147930, -55281, -2728)), // Tatiana
            Map.entry(31964, new Location(87386, -143246, -1293))); // Bilia

    private GatekeeperPlaces() {}
}

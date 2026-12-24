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
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SeedOfDestruction.MountedTroops;

import java.util.List;

/**
 * Gracia SoD Soldiers Mounted Troop Instance
 * @author Lomka, Mobius
 */
public final class SoldiersMountedTroop extends MountedTroop {
    private static final int TEMPLATE_ID = 124;

    @Override
    protected int template() {
        return TEMPLATE_ID;
    }

    @Override
    protected int difficulty() {
        return 2;
    }

    @Override
    protected int doorman() {
        return INFANTRY;
    }

    @Override
    protected List<Group> firstHall() {
        return List.of(new Group(WHITE_DRAGON_LEADER, 4), new Group(INFANTRY, 3), new Group(MAGIC_SOLDIER, 3));
    }

    @Override
    protected List<Group> secondHall() {
        return List.of(new Group(INFANTRY, 4), new Group(MAGIC_SOLDIER, 3));
    }
}

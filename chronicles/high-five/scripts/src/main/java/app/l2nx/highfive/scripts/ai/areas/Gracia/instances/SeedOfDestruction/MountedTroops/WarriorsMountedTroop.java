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
 * Gracia SoD Warriors Mounted Troop Instance
 * @author Lomka, Mobius
 */
public final class WarriorsMountedTroop extends MountedTroop {
    private static final int TEMPLATE_ID = 125;

    @Override
    protected int template() {
        return TEMPLATE_ID;
    }

    @Override
    protected int difficulty() {
        return 3;
    }

    @Override
    protected int doorman() {
        return WHITE_DRAGON_LEADER;
    }

    @Override
    protected List<Group> firstHall() {
        return List.of(
                new Group(WHITE_DRAGON_LEADER, 1),
                new Group(INFANTRY, 3),
                new Group(HEALER, 2),
                new Group(BATALION_COMMANDER, 3),
                new Group(COMMANDER, 1));
    }

    @Override
    protected List<Group> secondHall() {
        return List.of(new Group(BATALION_COMMANDER, 3), new Group(MAGICIAN, 3), new Group(INFANTRY, 1));
    }
}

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
package app.l2nx.highfive.scripts.quests.Q00030_ChestCaughtWithABaitOfFire;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00053_LinnaeusSpecialBait.Q00053_LinnaeusSpecialBait;
import app.l2nx.highfive.scripts.quests.baitchest.BaitChest;
import app.l2nx.highfive.scripts.quests.baitchest.BaitChestCourse;
import lombok.RequiredArgsConstructor;

/**
 * Chest Caught With A Bait Of Fire (30)<br>
 * Original Jython script by Ethernaly.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00030_ChestCaughtWithABaitOfFire implements Script {
    // NPCs
    private static final int LINNAEUS = 31577;
    private static final int RUKAL = 30629;

    // Items
    private static final int RED_TREASURE_BOX = 6511;
    private static final int RUKAL_MUSICAL = 7628;
    private static final int PROTECTION_NECKLACE = 916;

    private static final int MIN_LEVEL = 61;

    private static final BaitChest CHEST = BaitChest.builder()
            .questId(30)
            .fisher(LINNAEUS)
            .receiver(RUKAL)
            .baitQuest(Q00053_LinnaeusSpecialBait.class)
            .minLevel(MIN_LEVEL)
            .chest(RED_TREASURE_BOX)
            .delivery(RUKAL_MUSICAL)
            .reward(PROTECTION_NECKLACE)
            .refusalPage("31577-00.htm")
            .offerPage("31577-01.htm")
            .acceptPage("31577-02.htm")
            .chestPage("31577-03.htm")
            .noChestPage("31577-03a.htm")
            .openLink("31577-04a.htm")
            .openedPage("31577-04.htm")
            .deliveringPage("31577-05.htm")
            .receiverPage("30629-01.htm")
            .deliverLink("30629-02.htm")
            .deliveredPage("30629-03.htm")
            .build();

    private final BaitChestCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, CHEST);
    }
}

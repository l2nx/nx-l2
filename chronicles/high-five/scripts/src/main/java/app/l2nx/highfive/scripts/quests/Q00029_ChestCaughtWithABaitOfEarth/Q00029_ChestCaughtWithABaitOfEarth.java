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
package app.l2nx.highfive.scripts.quests.Q00029_ChestCaughtWithABaitOfEarth;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00052_WilliesSpecialBait.Q00052_WilliesSpecialBait;
import app.l2nx.highfive.scripts.quests.baitchest.BaitChest;
import app.l2nx.highfive.scripts.quests.baitchest.BaitChestCourse;
import lombok.RequiredArgsConstructor;

/**
 * Chest Caught With A Bait Of Earth (29)<br>
 * Original Jython script by Skeleton.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00029_ChestCaughtWithABaitOfEarth implements Script {
    // NPCs
    private static final int WILLIE = 31574;
    private static final int ANABEL = 30909;

    // Items
    private static final int PURPLE_TREASURE_BOX = 6507;
    private static final int SMALL_GLASS_BOX = 7627;
    private static final int PLATED_LEATHER_GLOVES = 2455;

    private static final int MIN_LEVEL = 48;

    private static final BaitChest CHEST = BaitChest.builder()
            .questId(29)
            .fisher(WILLIE)
            .receiver(ANABEL)
            .baitQuest(Q00052_WilliesSpecialBait.class)
            .minLevel(MIN_LEVEL)
            .chest(PURPLE_TREASURE_BOX)
            .delivery(SMALL_GLASS_BOX)
            .reward(PLATED_LEATHER_GLOVES)
            .refusalPage("31574-02.htm")
            .offerPage("31574-01.htm")
            .acceptPage("31574-04.htm")
            .chestPage("31574-05.htm")
            .noChestPage("31574-06.htm")
            .openLink("31574-08.htm")
            .openedPage("31574-07.htm")
            .deliveringPage("31574-09.htm")
            .receiverPage("30909-01.htm")
            .deliverLink("30909-03.htm")
            .deliveredPage("30909-02.htm")
            .build();

    private final BaitChestCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, CHEST);
    }
}

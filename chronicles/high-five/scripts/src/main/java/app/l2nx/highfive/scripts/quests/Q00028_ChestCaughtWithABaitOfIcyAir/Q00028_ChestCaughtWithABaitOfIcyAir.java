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
package app.l2nx.highfive.scripts.quests.Q00028_ChestCaughtWithABaitOfIcyAir;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00051_OFullesSpecialBait.Q00051_OFullesSpecialBait;
import app.l2nx.highfive.scripts.quests.baitchest.BaitChest;
import app.l2nx.highfive.scripts.quests.baitchest.BaitChestCourse;
import lombok.RequiredArgsConstructor;

/**
 * Chest Caught With A Bait Of Icy Air (28)<br>
 * Original Jython script by Skeleton.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00028_ChestCaughtWithABaitOfIcyAir implements Script {
    // NPCs
    private static final int OFULLE = 31572;
    private static final int KIKI = 31442;

    // Items
    private static final int YELLOW_TREASURE_BOX = 6503;
    private static final int KIKIS_LETTER = 7626;
    private static final int ELVEN_RING = 881;

    private static final int MIN_LEVEL = 36;

    private static final BaitChest CHEST = BaitChest.builder()
            .questId(28)
            .fisher(OFULLE)
            .receiver(KIKI)
            .baitQuest(Q00051_OFullesSpecialBait.class)
            .minLevel(MIN_LEVEL)
            .chest(YELLOW_TREASURE_BOX)
            .delivery(KIKIS_LETTER)
            .reward(ELVEN_RING)
            .refusalPage("31572-02.htm")
            .offerPage("31572-01.htm")
            .acceptPage("31572-04.htm")
            .chestPage("31572-05.htm")
            .noChestPage("31572-06.htm")
            .openLink("31572-08.htm")
            .openedPage("31572-07.htm")
            .deliveringPage("31572-09.htm")
            .receiverPage("31442-01.htm")
            .deliverLink("31442-03.htm")
            .deliveredPage("31442-02.htm")
            .build();

    private final BaitChestCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, CHEST);
    }
}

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
package app.l2nx.highfive.scripts.quests.Q00027_ChestCaughtWithABaitOfWind;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00050_LanoscosSpecialBait.Q00050_LanoscosSpecialBait;
import app.l2nx.highfive.scripts.quests.baitchest.BaitChest;
import app.l2nx.highfive.scripts.quests.baitchest.BaitChestCourse;
import lombok.RequiredArgsConstructor;

/**
 * Chest Caught With A Bait Of Wind (27)<br>
 * Original Jython script by DooMIta.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00027_ChestCaughtWithABaitOfWind implements Script {
    // NPCs
    private static final int LANOSCO = 31570;
    private static final int SHALING = 31434;

    // Items
    private static final int BLUE_TREASURE_BOX = 6500;
    private static final int STRANGE_BLUEPRINT = 7625;
    private static final int BLACK_PEARL_RING = 880;

    private static final int MIN_LEVEL = 27;

    private static final BaitChest CHEST = BaitChest.builder()
            .questId(27)
            .fisher(LANOSCO)
            .receiver(SHALING)
            .baitQuest(Q00050_LanoscosSpecialBait.class)
            .minLevel(MIN_LEVEL)
            .chest(BLUE_TREASURE_BOX)
            .delivery(STRANGE_BLUEPRINT)
            .reward(BLACK_PEARL_RING)
            .refusalPage("31570-02.htm")
            .offerPage("31570-01.htm")
            .acceptPage("31570-03.htm")
            .chestPage("31570-04.htm")
            .noChestPage("31570-05.htm")
            .openLink("31570-05.htm")
            .openedPage("31570-06.htm")
            .deliveringPage("31570-07.htm")
            .receiverPage("31434-00.htm")
            .deliverLink("31434-02.htm")
            .deliveredPage("31434-01.htm")
            .build();

    private final BaitChestCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, CHEST);
    }
}

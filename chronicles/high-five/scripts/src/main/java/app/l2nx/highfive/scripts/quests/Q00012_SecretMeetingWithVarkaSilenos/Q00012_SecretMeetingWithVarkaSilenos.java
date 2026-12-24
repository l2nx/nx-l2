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
package app.l2nx.highfive.scripts.quests.Q00012_SecretMeetingWithVarkaSilenos;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.secretmeeting.SecretMeeting;
import app.l2nx.highfive.scripts.quests.secretmeeting.SecretMeetingCourse;
import lombok.RequiredArgsConstructor;

/**
 * Secret Meeting With Varka Silenos (12)<br>
 * Original Jython script by Emperorc.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00012_SecretMeetingWithVarkaSilenos implements Script {
    // NPCs
    private static final int HELMUT = 31258;
    private static final int NARAN = 31378;

    // Item
    private static final int BOX = 7232;

    private final SecretMeetingCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                SecretMeeting.builder()
                        .questId(12)
                        .trader(HELMUT)
                        .messenger(NARAN)
                        .box(BOX)
                        .build());
    }
}

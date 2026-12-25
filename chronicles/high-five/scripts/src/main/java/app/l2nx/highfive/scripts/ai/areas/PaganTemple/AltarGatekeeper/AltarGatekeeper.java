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
package app.l2nx.highfive.scripts.ai.areas.PaganTemple.AltarGatekeeper;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Four gatekeepers appear together when the door to the altar of the Pagan Temple opens; one of them says so.
 *
 * @author Altur
 */
@RequiredArgsConstructor
public final class AltarGatekeeper implements Script {
    private static final int ALTAR_GATEKEEPER = 32051;

    /** The first of the four places {@code AndreasVanHalter} brings them to: whoever hears of its spawn sees all four. */
    private static final Location PLACE_OF_THE_SPEAKER = new Location(-17248, -54832, -10424);

    private static final int AT_THE_PLACE = 100;

    private final Speech speech;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ALTAR_GATEKEEPER).spawn(gatekeeper -> {
            if (gatekeeper.isInsideRadius2D(PLACE_OF_THE_SPEAKER, AT_THE_PLACE)) {
                speech.say(gatekeeper, NpcStringId.THE_DOOR_TO_THE_3RD_FLOOR_OF_THE_ALTAR_IS_NOW_OPEN);
            }
        });
    }
}

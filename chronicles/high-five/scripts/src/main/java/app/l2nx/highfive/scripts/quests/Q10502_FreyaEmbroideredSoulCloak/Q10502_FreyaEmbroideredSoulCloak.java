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
package app.l2nx.highfive.scripts.quests.Q10502_FreyaEmbroideredSoulCloak;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.soulcloak.SoulCloak;
import app.l2nx.highfive.scripts.quests.soulcloak.SoulCloakCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Freya Embroidered Soul Cloak (10502)
 * @author Zoey76, Trevor The Third
 */
@RequiredArgsConstructor
public final class Q10502_FreyaEmbroideredSoulCloak implements Script {
    // Monsters
    private static final int FREYA = 29179;
    private static final int FREYA_HARD = 29180;

    // Items
    private static final int FREYAS_SOUL_FRAGMENT = 21723;
    private static final int SOUL_CLOAK_OF_FREYA = 21720;

    // Misc
    private static final int MIN_LEVEL = 82;

    private final SoulCloakCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                SoulCloak.builder()
                        .questId(10502)
                        .minLevel(MIN_LEVEL)
                        .bosses(List.of(FREYA, FREYA_HARD))
                        .fragment(FREYAS_SOUL_FRAGMENT)
                        .cloak(SOUL_CLOAK_OF_FREYA)
                        .build());
    }
}

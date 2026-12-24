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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.AbyssGaze;

import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Abyss Gaze shows the way into the Seed of Infinity, or into its heart, by the stage of the seed.
 */
@RequiredArgsConstructor
public final class AbyssGaze implements Script {
    private static final int ABYSS_GAZE = 32539;

    private final SeedOfInfinity seedOfInfinity;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ABYSS_GAZE)
                .firstTalk("32539.htm")
                .link("request_permission", this::showTheWay)
                .link("enter_seed", this::letIn);
    }

    private void showTheWay(Click click) {
        click.open(
                switch (seedOfInfinity.stage()) {
                    case 2 -> "32539-2.htm";
                    case 3 -> seedOfInfinity.isOpen() ? "32539-3.htm" : "32539-1.htm";
                    case 5 -> "32539-4.htm";
                    default -> "32539-1.htm";
                });
    }

    private void letIn(Click click) {
        if (seedOfInfinity.isOpen()) {
            seedOfInfinity.enter(click.player());
        } else {
            click.open("32539-1.htm");
        }
    }
}

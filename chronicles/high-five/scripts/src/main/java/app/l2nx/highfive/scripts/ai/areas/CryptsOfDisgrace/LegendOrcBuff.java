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
package app.l2nx.highfive.scripts.ai.areas.CryptsOfDisgrace;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.casting.Casting;
import lombok.RequiredArgsConstructor;

/**
 * Blesses whoever comes near it in the Crypts of Disgrace.
 *
 * @author Altur
 */
@RequiredArgsConstructor
public final class LegendOrcBuff implements Script {
    private static final int LEGEND_ORC_BUFF = 18837;
    private static final SkillHolder BLESSED_FOCUS = new SkillHolder(6235, 1);

    private final Casting casting;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(LEGEND_ORC_BUFF).sees(sight -> {
            if (sight.seen() instanceof Player player) {
                casting.strike(sight.npc(), player, BLESSED_FOCUS);
            }
        });
    }
}

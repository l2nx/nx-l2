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
package app.l2nx.highfive.scripts.quests.Q10277_MutatedKaneusDion;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.kaneus.Kaneus;
import app.l2nx.highfive.scripts.quests.kaneus.KaneusCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Mutated Kaneus - Dion (10277)<br>
 * Original Jython script by Gnacik on 2010-06-29.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q10277_MutatedKaneusDion implements Script {
    // NPCs
    private static final int LUKAS = 30071;
    private static final int MIRIEN = 30461;

    // Monsters
    private static final int CRIMSON_HATU = 18558;
    private static final int SEER_FLOUROS = 18559;

    // Items
    private static final int TISSUE_CH = 13832;
    private static final int TISSUE_SF = 13833;

    // Misc
    private static final int MIN_LEVEL = 28;
    private static final int ADENA = 20000;

    private static final Kaneus KANEUS = Kaneus.builder()
            .questId(10277)
            .npc(LUKAS)
            .magister(MIRIEN)
            .minLevel(MIN_LEVEL)
            .adena(ADENA)
            .specimens(List.of(
                    Kaneus.Specimen.builder()
                            .monster(CRIMSON_HATU)
                            .tissue(TISSUE_CH)
                            .build(),
                    Kaneus.Specimen.builder()
                            .monster(SEER_FLOUROS)
                            .tissue(TISSUE_SF)
                            .build()))
            .ending(".html")
            .build();

    private final KaneusCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, KANEUS);
    }
}

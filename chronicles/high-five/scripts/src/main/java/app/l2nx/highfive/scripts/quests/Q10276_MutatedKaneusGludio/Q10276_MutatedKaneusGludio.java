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
package app.l2nx.highfive.scripts.quests.Q10276_MutatedKaneusGludio;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.kaneus.Kaneus;
import app.l2nx.highfive.scripts.quests.kaneus.KaneusCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Mutated Kaneus - Gludio (10276)<br>
 * Original Jython script by Gnacik on 2010-06-29.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q10276_MutatedKaneusGludio implements Script {
    // NPCs
    private static final int BATHIS = 30332;
    private static final int ROHMER = 30344;

    // Monsters
    private static final int TOMLAN_KAMOS = 18554;
    private static final int OL_ARIOSH = 18555;

    // Items
    private static final int TISSUE_TK = 13830;
    private static final int TISSUE_OA = 13831;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int ADENA = 8500;

    private static final Kaneus KANEUS = Kaneus.builder()
            .questId(10276)
            .npc(BATHIS)
            .magister(ROHMER)
            .minLevel(MIN_LEVEL)
            .adena(ADENA)
            .specimens(List.of(
                    Kaneus.Specimen.builder()
                            .monster(TOMLAN_KAMOS)
                            .tissue(TISSUE_TK)
                            .build(),
                    Kaneus.Specimen.builder()
                            .monster(OL_ARIOSH)
                            .tissue(TISSUE_OA)
                            .build()))
            .ending(".htm")
            .build();

    private final KaneusCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, KANEUS);
    }
}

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
package app.l2nx.highfive.scripts.quests.Q10280_MutatedKaneusSchuttgart;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.kaneus.Kaneus;
import app.l2nx.highfive.scripts.quests.kaneus.KaneusCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Mutated Kaneus - Schuttgart (10280)<br>
 * Original Jython script by Gnacik on 2010-06-29.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q10280_MutatedKaneusSchuttgart implements Script {
    // NPCs
    private static final int VISHOTSKY = 31981;
    private static final int ATRAXIA = 31972;

    // Monsters
    private static final int VENOMOUS_STORACE = 18571;
    private static final int KEL_BILETTE = 18573;

    // Items
    private static final int TISSUE_VS = 13838;
    private static final int TISSUE_KB = 13839;

    // Misc
    private static final int MIN_LEVEL = 58;
    private static final int ADENA = 210000;

    private static final Kaneus KANEUS = Kaneus.builder()
            .questId(10280)
            .npc(VISHOTSKY)
            .magister(ATRAXIA)
            .minLevel(MIN_LEVEL)
            .adena(ADENA)
            .specimens(List.of(
                    Kaneus.Specimen.builder()
                            .monster(VENOMOUS_STORACE)
                            .tissue(TISSUE_VS)
                            .build(),
                    Kaneus.Specimen.builder()
                            .monster(KEL_BILETTE)
                            .tissue(TISSUE_KB)
                            .build()))
            .ending(".htm")
            .build();

    private final KaneusCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, KANEUS);
    }
}

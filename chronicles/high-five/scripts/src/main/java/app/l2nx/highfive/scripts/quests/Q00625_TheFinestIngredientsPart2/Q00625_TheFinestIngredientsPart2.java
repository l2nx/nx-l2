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
package app.l2nx.highfive.scripts.quests.Q00625_TheFinestIngredientsPart2;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.scripts.quests.altar.AltarBoss;
import app.l2nx.highfive.scripts.quests.altar.Offering;
import app.l2nx.highfive.scripts.quests.altar.OfferingCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The Finest Ingredients Part - 2 (625)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00625_TheFinestIngredientsPart2 implements Script {
    private static final ServerValue COMES_AT = ServerValue.named("Q00625_TheFinestIngredientsPart2", "comesAt");

    // NPCs
    private static final int JEREMY = 31521;
    private static final int YETIS_TABLE = 31542;

    // Raid Boss
    private static final AltarBoss ICICLE_EMPEROR_BUMBALUMP = AltarBoss.builder()
            .npcId(25296)
            .place(new Location(158240, -121536, -2222))
            .greeting(NpcStringId.I_SMELL_SOMETHING_DELICIOUS)
            .staysUntilKilled(true)
            .farewell(NpcStringId.OOOH)
            .comesAt(COMES_AT)
            .build();

    // Items
    private static final int SOY_SAUCE_JAR = 7205;
    private static final int FOOD_FOR_BUMBALUMP = 7209;
    private static final int SPECIAL_YETI_MEAT = 7210;

    // Rewards
    private static final List<Integer> GREATER_DYES = List.of(
            4589, // Greater Dye of STR <Str+2 Con-2>
            4590, // Greater Dye of STR <Str+2 Dex-2>
            4591, // Greater Dye of CON <Con+2 Str-2>
            4592, // Greater Dye of CON <Con+2 Dex-2>
            4593, // Greater Dye of DEX <Dex+2 Str-2>
            4594); // Greater Dye of DEX <Dex+2 Con-2>

    private static final Offering OFFERING = Offering.builder()
            .questId(625)
            .giver(JEREMY)
            .altar(YETIS_TABLE)
            .boss(ICICLE_EMPEROR_BUMBALUMP)
            .voucher(SOY_SAUCE_JAR)
            .offering(FOOD_FOR_BUMBALUMP)
            .trophy(SPECIAL_YETI_MEAT)
            .countsFromStep(2)
            .dyes(GREATER_DYES)
            .pages(Offering.Pages.builder()
                    .lowLevel("31521-03.htm")
                    .noVoucher("31521-02.htm")
                    .offer("31521-01.htm")
                    .accepted("31521-04.htm")
                    .reminder("31521-05.html")
                    .unfinished("31521-06.html")
                    .finished("31521-07.html")
                    .paid("31521-08.html")
                    .noTrophy("31521-09.html")
                    .build())
            .build();

    private final OfferingCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, OFFERING);
    }
}

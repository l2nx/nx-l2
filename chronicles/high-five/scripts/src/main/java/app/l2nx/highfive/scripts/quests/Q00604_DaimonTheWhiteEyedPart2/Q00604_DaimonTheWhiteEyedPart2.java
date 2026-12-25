/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00604_DaimonTheWhiteEyedPart2;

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
 * Daimon the White-Eyed - Part 2 (604)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00604_DaimonTheWhiteEyedPart2 implements Script {
    private static final ServerValue COMES_AT = ServerValue.named("Q00604_DaimonTheWhiteEyedPart2", "comesAt");

    // NPCs
    private static final int DAIMONS_ALTAR = 31541;
    private static final int EYE_OF_ARGOS = 31683;

    // Raid Boss
    private static final AltarBoss DAIMON_THE_WHITE_EYED = AltarBoss.builder()
            .npcId(25290)
            .place(new Location(186320, -43904, -3175))
            .greeting(NpcStringId.WHO_IS_CALLING_ME)
            .farewell(NpcStringId.CAN_LIGHT_EXIST_WITHOUT_DARKNESS)
            .comesAt(COMES_AT)
            .build();

    // Items
    private static final int UNFINISHED_SUMMON_CRYSTAL = 7192;
    private static final int SUMMON_CRYSTAL = 7193;
    private static final int ESSENCE_OF_DAIMON = 7194;

    // Rewards
    private static final List<Integer> GREATER_DYES = List.of(
            4595, // Greater Dye of INT <Int+2 Men-2>
            4596, // Greater Dye of INT <Int+2 Wit-2>
            4597, // Greater Dye of MEN <Men+2 Int-2>
            4598, // Greater Dye of MEN <Men+2 Wit-2>
            4599, // Greater Dye of WIT <Wit+2 Int-2>
            4600); // Greater Dye of WIT <Wit+2 Men-2>

    private static final Offering OFFERING = Offering.builder()
            .questId(604)
            .giver(EYE_OF_ARGOS)
            .altar(DAIMONS_ALTAR)
            .boss(DAIMON_THE_WHITE_EYED)
            .voucher(UNFINISHED_SUMMON_CRYSTAL)
            .offering(SUMMON_CRYSTAL)
            .trophy(ESSENCE_OF_DAIMON)
            .countsFromStep(1)
            .dyes(GREATER_DYES)
            .pages(Offering.Pages.builder()
                    .lowLevel("31683-01.htm")
                    .noVoucher("31683-02.htm")
                    .offer("31683-03.htm")
                    .accepted("31683-04.htm")
                    .reminder("31683-05.html")
                    .unfinished("31683-09.html")
                    .finished("31683-06.html")
                    .paid("31683-07.html")
                    .noTrophy("31683-08.html")
                    .build())
            .build();

    private final OfferingCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, OFFERING);
    }
}

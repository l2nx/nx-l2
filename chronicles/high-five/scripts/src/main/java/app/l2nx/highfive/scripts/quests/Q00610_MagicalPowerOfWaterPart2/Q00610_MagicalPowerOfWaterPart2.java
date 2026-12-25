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
package app.l2nx.highfive.scripts.quests.Q00610_MagicalPowerOfWaterPart2;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.scripts.quests.altar.AltarBoss;
import app.l2nx.highfive.scripts.quests.altar.SoulAltar;
import app.l2nx.highfive.scripts.quests.altar.SoulAltarCourse;
import lombok.RequiredArgsConstructor;

/**
 * Magical Power of Water - Part 2 (610)
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00610_MagicalPowerOfWaterPart2 implements Script {
    private static final ServerValue COMES_AT = ServerValue.named("Q00610_MagicalPowerOfWaterPart2", "comesAt");

    // NPCs
    private static final int ASEFA = 31372;
    private static final int VARKAS_HOLY_ALTAR = 31560;

    // Raid Boss
    private static final AltarBoss ASHUTAR = AltarBoss.builder()
            .npcId(25316)
            .place(new Location(104825, -36926, -1136))
            .greeting(
                    NpcStringId
                            .THE_MAGICAL_POWER_OF_WATER_COMES_FROM_THE_POWER_OF_STORM_AND_HAIL_IF_YOU_DARE_TO_CONFRONT_IT_ONLY_DEATH_WILL_AWAIT_YOU)
            .farewell(NpcStringId.THE_POWER_OF_CONSTRAINT_IS_GETTING_WEAKER_YOUR_RITUAL_HAS_FAILED)
            .comesAt(COMES_AT)
            .build();

    // Items
    private static final int GREEN_TOTEM = 7238;
    private static final int ICE_HEART_OF_ASHUTAR = 7239;

    private static final SoulAltar ALTAR = SoulAltar.builder()
            .questId(610)
            .guide(ASEFA)
            .altar(VARKAS_HOLY_ALTAR)
            .altarPlace(new Location(105452, -36775, -1050, 34000))
            .soul(ASHUTAR)
            .totem(GREEN_TOTEM)
            .heart(ICE_HEART_OF_ASHUTAR)
            .build();

    private final SoulAltarCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, ALTAR);
    }
}

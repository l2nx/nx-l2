/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.others.VarkaKetra;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00605_AllianceWithKetraOrcs.Q00605_AllianceWithKetraOrcs;
import app.l2nx.highfive.scripts.quests.Q00606_BattleAgainstVarkaSilenos.Q00606_BattleAgainstVarkaSilenos;
import app.l2nx.highfive.scripts.quests.Q00607_ProveYourCourageKetra.Q00607_ProveYourCourageKetra;
import app.l2nx.highfive.scripts.quests.Q00608_SlayTheEnemyCommanderKetra.Q00608_SlayTheEnemyCommanderKetra;
import app.l2nx.highfive.scripts.quests.Q00609_MagicalPowerOfWaterPart1.Q00609_MagicalPowerOfWaterPart1;
import app.l2nx.highfive.scripts.quests.Q00610_MagicalPowerOfWaterPart2.Q00610_MagicalPowerOfWaterPart2;
import app.l2nx.highfive.scripts.quests.Q00611_AllianceWithVarkaSilenos.Q00611_AllianceWithVarkaSilenos;
import app.l2nx.highfive.scripts.quests.Q00612_BattleAgainstKetraOrcs.Q00612_BattleAgainstKetraOrcs;
import app.l2nx.highfive.scripts.quests.Q00613_ProveYourCourageVarka.Q00613_ProveYourCourageVarka;
import app.l2nx.highfive.scripts.quests.Q00614_SlayTheEnemyCommanderVarka.Q00614_SlayTheEnemyCommanderVarka;
import app.l2nx.highfive.scripts.quests.Q00615_MagicalPowerOfFirePart1.Q00615_MagicalPowerOfFirePart1;
import app.l2nx.highfive.scripts.quests.Q00616_MagicalPowerOfFirePart2.Q00616_MagicalPowerOfFirePart2;
import app.l2nx.highfive.util.LocationUtil;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class VarkaKetra implements Script {
    private static final int NEAR = 1_500;

    // Monsters
    private static final int[] KETRA = {
        21324, // Ketra Orc Footman
        21325, // Ketra's War Hound
        21327, // Ketra Orc Raider
        21328, // Ketra Orc Scout
        21329, // Ketra Orc Shaman
        21331, // Ketra Orc Warrior
        21332, // Ketra Orc Lieutenant
        21334, // Ketra Orc Medium
        21335, // Ketra Orc Elite Soldier
        21336, // Ketra Orc White Captain
        21338, // Ketra Orc Seer
        21339, // Ketra Orc General
        21340, // Ketra Orc Battalion Commander
        21342, // Ketra Orc Grand Seer
        21343, // Ketra Commander
        21344, // Ketra Elite Guard
        21345, // Ketra's Head Shaman
        21346, // Ketra's Head Guard
        21347, // Ketra Prophet
        21348, // Prophet's Guard
        21349, // Prophet's Aide
        25299, // Ketra's Hero Hekaton (Raid Boss)
        25302, // Ketra's Commander Tayr (Raid Boss)
        25305, // Ketra's Chief Brakki (Raid Boss)
        25306, // Soul of Fire Nastron (Raid Boss)
    };
    private static final int[] VARKA = {
        21350, // Varka Silenos Recruit
        21351, // Varka Silenos Footman
        21353, // Varka Silenos Scout
        21354, // Varka Silenos Hunter
        21355, // Varka Silenos Shaman
        21357, // Varka Silenos Priest
        21358, // Varka Silenos Warrior
        21360, // Varka Silenos Medium
        21361, // Varka Silenos Magus
        21362, // Varka Silenos Officer
        21364, // Varka Silenos Seer
        21365, // Varka Silenos Great Magus
        21366, // Varka Silenos General
        21368, // Varka Silenos Great Seer
        21369, // Varka's Commander
        21370, // Varka's Elite Guard
        21371, // Varka's Head Magus
        21372, // Varka's Head Guard
        21373, // Varka's Prophet
        21374, // Prophet's Guard
        21375, // Disciple of Prophet
        25309, // Varka's Hero Shadith (Raid Boss)
        25312, // Varka's Commander Mos (Raid Boss)
        25315, // Varka's Chief Horus (Raid Boss)
        25316, // Soul of Water Ashutar (Raid Boss)
    };

    private static final List<Tribe> TRIBES = List.of(
            Tribe.builder()
                    .monsters(KETRA)
                    .marks(List.of(
                            7211, // Mark of Ketra's Alliance - Level 1
                            7212, // Mark of Ketra's Alliance - Level 2
                            7213, // Mark of Ketra's Alliance - Level 3
                            7214, // Mark of Ketra's Alliance - Level 4
                            7215)) // Mark of Ketra's Alliance - Level 5
                    .quests(List.of(
                            Q00605_AllianceWithKetraOrcs.class,
                            Q00606_BattleAgainstVarkaSilenos.class,
                            Q00607_ProveYourCourageKetra.class,
                            Q00608_SlayTheEnemyCommanderKetra.class,
                            Q00609_MagicalPowerOfWaterPart1.class,
                            Q00610_MagicalPowerOfWaterPart2.class))
                    .build(),
            Tribe.builder()
                    .monsters(VARKA)
                    .marks(List.of(
                            7221, // Mark of Varka's Alliance - Level 1
                            7222, // Mark of Varka's Alliance - Level 2
                            7223, // Mark of Varka's Alliance - Level 3
                            7224, // Mark of Varka's Alliance - Level 4
                            7225)) // Mark of Varka's Alliance - Level 5
                    .quests(List.of(
                            Q00611_AllianceWithVarkaSilenos.class,
                            Q00612_BattleAgainstKetraOrcs.class,
                            Q00613_ProveYourCourageVarka.class,
                            Q00614_SlayTheEnemyCommanderVarka.class,
                            Q00615_MagicalPowerOfFirePart1.class,
                            Q00616_MagicalPowerOfFirePart2.class))
                    .build());

    private final Items items;
    private final Parties parties;
    private final Quests quests;

    /** @param marks from the first level to the fifth */
    @Builder(toBuilder = true)
    private record Tribe(int[] monsters, List<Integer> marks, List<Class<?>> quests) {}

    @Override
    public void register(ScriptRegistration on) {
        for (Tribe tribe : TRIBES) {
            on.npc(tribe.monsters())
                    .attacksOnSight(player -> !isAlly(player, tribe))
                    .kill(kill -> punish(kill, tribe));
        }
    }

    private boolean isAlly(Player player, Tribe tribe) {
        return tribe.marks().stream().anyMatch(mark -> items.has(player, mark));
    }

    private void punish(Kill kill, Tribe tribe) {
        for (Player member : parties.partyOf(kill.player())) {
            if (LocationUtil.checkIfInRange(NEAR, member, kill.npc(), false) && isAlly(member, tribe)) {
                fallALevel(member, tribe.marks());
                dropQuests(member, tribe.quests());
            }
        }
    }

    private void fallALevel(Player ally, List<Integer> marks) {
        for (int i = 0; i < marks.size(); i++) {
            if (items.has(ally, marks.get(i))) {
                items.takeAll(ally, marks.get(i));
                if (i > 0) {
                    items.give(ally, marks.get(i - 1), 1);
                }
                return;
            }
        }
    }

    private void dropQuests(Player player, List<Class<?>> questsOfTheTribe) {
        for (Class<?> quest : questsOfTheTribe) {
            final QuestProgress progress = quests.of(player, quest);
            if (progress.isStarted()) {
                progress.drop();
            }
        }
    }
}

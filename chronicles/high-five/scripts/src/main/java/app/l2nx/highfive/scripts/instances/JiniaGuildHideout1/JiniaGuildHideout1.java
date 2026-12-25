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
package app.l2nx.highfive.scripts.instances.JiniaGuildHideout1;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.mechanics.script.InstanceScript;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.scripts.quests.Q10284_AcquisitionOfDivineSword.Q10284_AcquisitionOfDivineSword;

/**
 * Jinia Guild Hideout instance zone.
 * @author Adry_85
 */
public class JiniaGuildHideout1 extends InstanceScript {
    // NPC
    private static final int RAFFORTY = 32020;

    // Location
    private static final Location START_LOC = new Location(-23530, -8963, -5413);

    /** The last step of Q10284 before the talk with Jinia is over. */
    private static final int HEAR_JINIA = 2;

    // Misc
    private static final int TEMPLATE_ID = 140;

    private JiniaGuildHideout1() {
        addStartNpc(RAFFORTY);
        addTalkId(RAFFORTY);
    }

    @Override
    public String onTalk(Npc npc, Player talker) {
        final QuestState qs = talker.getQuestState(Q10284_AcquisitionOfDivineSword.class.getSimpleName());
        // Until the end of the talk with Jinia, however often the player leaves before.
        if ((qs != null) && qs.isStarted() && (qs.getCond() <= HEAR_JINIA)) {
            enterInstance(talker, TEMPLATE_ID);
            if (qs.isCond(1)) {
                qs.setCond(2, true);
            }
        }

        return super.onTalk(npc, talker);
    }

    @Override
    public void onEnterInstance(Player player, InstanceWorld world, boolean firstEntrance) {
        if (firstEntrance) {
            world.addAllowed(player);
        }

        teleportPlayer(player, START_LOC, world.getInstanceId(), false);
    }

    public static void main(String[] args) {
        new JiniaGuildHideout1();
    }
}

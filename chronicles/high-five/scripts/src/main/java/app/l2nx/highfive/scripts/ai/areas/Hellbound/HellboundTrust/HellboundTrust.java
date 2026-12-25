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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.HellboundTrust;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.hellbound.HellboundLevelChanged;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.ai.areas.Hellbound.HellboundTrust.TrustPoints.Points;
import lombok.RequiredArgsConstructor;

/**
 * What the natives of Hellbound think of a kill on their island. At the fourth level they wait for one death alone, that of Derek.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class HellboundTrust implements Script {
    private static final int DEREK = 18465;
    private static final int LEVEL_OF_DEREK = 4;

    private final Hellbound hellbound;
    private final Speech speech;

    private final TrustPoints points = new TrustPoints();

    @Override
    public void register(ScriptRegistration on) {
        points.byNpc().forEach((npcId, forAKill) -> on.npc(npcId).kill(kill -> judge(kill, forAKill)));
        on.happened(HellboundLevelChanged.class, this::announce);
    }

    private void judge(Kill kill, Points forAKill) {
        if (forAKill.countAt(hellbound.level(), hellbound.trust())) {
            hellbound.addTrust(forAKill.amount());
        }
        if ((kill.npc().getId() == DEREK) && (hellbound.level() == LEVEL_OF_DEREK)) {
            hellbound.setLevel(LEVEL_OF_DEREK + 1);
        }
    }

    /** The one who opens the island hears of it from his quest. */
    private void announce(HellboundLevelChanged level) {
        if (level.before() > 0) {
            speech.announce(ServerLineShown.announcing(ScriptText.HELLBOUND_LEVEL_REACHED)
                    .number(level.now())
                    .build());
        }
    }
}

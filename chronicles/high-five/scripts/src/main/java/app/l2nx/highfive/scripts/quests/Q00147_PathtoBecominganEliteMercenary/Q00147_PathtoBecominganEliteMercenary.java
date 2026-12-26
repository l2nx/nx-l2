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
package app.l2nx.highfive.scripts.quests.Q00147_PathtoBecominganEliteMercenary;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Path to Becoming an Elite Mercenary (147)
 * @author Gnacik
 * @version 2010-09-30 Based on official server Franz
 */
@RequiredArgsConstructor
public final class Q00147_PathtoBecominganEliteMercenary implements Script {
    // NPCs
    private static final int[] MERCENARY_CAPTAINS = {36481, 36482, 36483, 36484, 36485, 36486, 36487, 36488, 36489};

    // Items
    private static final int ORDINARY_CERTIFICATE = 13766;
    private static final int ELITE_CERTIFICATE = 13767;

    private static final int FIGHT = 1;
    private static final int ENEMIES_SLAIN = 2;
    private static final int CATAPULTS_DESTROYED = 3;
    private static final int BOTH_DONE = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 147);

        for (int captain : MERCENARY_CAPTAINS) {
            quest.start(captain)
                    .requires(Q00147_PathtoBecominganEliteMercenary::holdsNoCastle, "castle.htm")
                    .offer("elite-01.htm")
                    .link("elite-02.htm", this::enlist)
                    .pages("elite-03.htm")
                    .accept("elite-04.htm");
            quest.talk(captain)
                    .atStep(FIGHT, ENEMIES_SLAIN, CATAPULTS_DESTROYED)
                    .open("elite-05.htm");
            quest.talk(captain).atStep(BOTH_DONE).run(this::certify);
        }
    }

    private static boolean holdsNoCastle(Player player) {
        return (player.getClan() == null) || (player.getClan().getCastleId() == 0);
    }

    private String enlist(Player player) {
        if (items.has(player, ORDINARY_CERTIFICATE)) {
            return "elite-02a.htm";
        }

        items.give(player, ORDINARY_CERTIFICATE, 1);
        return "elite-02.htm";
    }

    private void certify(QuestTalk talk) {
        items.takeAll(talk.player(), ORDINARY_CERTIFICATE);
        items.give(talk.player(), ELITE_CERTIFICATE, 1);
        talk.progress().finishQuietly();
        talk.open("elite-06.htm");
    }
}

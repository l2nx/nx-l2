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
package app.l2nx.highfive.scripts.quests.Q00148_PathtoBecominganExaltedMercenary;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00147_PathtoBecominganEliteMercenary.Q00147_PathtoBecominganEliteMercenary;
import lombok.RequiredArgsConstructor;

/**
 * Path to Becoming an Exalted Mercenary (148)
 * @author Gnacik
 * @version 2010-09-30 Based on official server Franz
 */
@RequiredArgsConstructor
public final class Q00148_PathtoBecominganExaltedMercenary implements Script {
    // NPCs
    private static final int[] MERCENARY_CAPTAINS = {36481, 36482, 36483, 36484, 36485, 36486, 36487, 36488, 36489};

    // Items
    private static final int ELITE_CERTIFICATE = 13767;
    private static final int TOP_ELITE_CERTIFICATE = 13768;

    private static final int FIGHT = 1;
    private static final int ENEMIES_SLAIN = 2;
    private static final int CATAPULTS_DESTROYED = 3;
    private static final int BOTH_DONE = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 148);

        for (int captain : MERCENARY_CAPTAINS) {
            quest.start(captain)
                    .requires(Q00148_PathtoBecominganExaltedMercenary::holdsNoCastle, "castle.htm")
                    .requires(this::isEliteMercenary, "exalted-00.htm")
                    .offer(player -> items.has(player, ELITE_CERTIFICATE) ? "exalted-01.htm" : "exalted-00a.htm")
                    .link("exalted-00b.htm", this::replaceLostCertificate)
                    .pages("exalted-02.htm")
                    .accept("exalted-03.htm");
            quest.talk(captain)
                    .atStep(FIGHT, ENEMIES_SLAIN, CATAPULTS_DESTROYED)
                    .open("exalted-04.htm");
            quest.talk(captain).atStep(BOTH_DONE).run(this::certify);
        }
    }

    private static boolean holdsNoCastle(Player player) {
        return (player.getClan() == null) || (player.getClan().getCastleId() == 0);
    }

    private boolean isEliteMercenary(Player player) {
        return items.has(player, ELITE_CERTIFICATE)
                || quests.of(player, Q00147_PathtoBecominganEliteMercenary.class)
                        .isCompleted();
    }

    private String replaceLostCertificate(Player player) {
        if (!items.has(player, ELITE_CERTIFICATE)) {
            items.give(player, ELITE_CERTIFICATE, 1);
        }
        return "exalted-00b.htm";
    }

    private void certify(QuestTalk talk) {
        items.takeAll(talk.player(), ELITE_CERTIFICATE);
        items.give(talk.player(), TOP_ELITE_CERTIFICATE, 1);
        talk.progress().finishQuietly();
        talk.open("exalted-05.htm");
    }
}

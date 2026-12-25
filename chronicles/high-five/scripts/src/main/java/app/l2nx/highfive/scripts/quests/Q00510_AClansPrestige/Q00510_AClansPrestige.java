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
package app.l2nx.highfive.scripts.quests.Q00510_AClansPrestige;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.clanhunt.ClanHunts;
import lombok.RequiredArgsConstructor;

/**
 * A Clan's Prestige (510)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00510_AClansPrestige implements Script {
    private static final int VALDIS = 31331;

    private static final int TYRANNOSAURUS_CLAW = 8767;

    private static final int[] TYRANNOSAURS = {22215, 22216, 22217};

    private static final int HUNT = 1;

    // Misc
    private static final int MIN_CLAN_LEVEL = 5;
    private static final int POINTS_FOR_A_CLAW = 30;
    private static final int CLAWS_FOR_THE_BONUS = 10;
    private static final int BONUS = 59;
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;
    private final ClanHunts hunts;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 510);

        quest.start(VALDIS)
                .requires(player -> ClanHunts.leadsClan(player, MIN_CLAN_LEVEL), "31331-0.htm")
                .offer("31331-1.htm")
                .pages("31331-2.htm")
                .accept("31331-3.html");
        quest.talk(VALDIS).atStep(HUNT).run(this::talk);
        quest.link(VALDIS, "31331-5.html").atStep(HUNT).open();
        quest.link(VALDIS, "31331-6.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("31331-6.html");
        });
        on.npc(TYRANNOSAURS).kill(this::giveClaw);
    }

    private void giveClaw(Kill kill) {
        final Player leader = hunts.leaderOf(kill);
        if ((leader != null) && quests.of(leader, getClass()).isAtStep(HUNT)) {
            items.collect(leader, kill.npc(), TYRANNOSAURUS_CLAW, 1, NO_LIMIT);
        }
    }

    private void talk(QuestTalk talk) {
        final Player leader = talk.player();
        if (!ClanHunts.leadsClan(leader)) {
            talk.progress().drop();
            talk.open("31331-8.html");
        } else if (items.has(leader, TYRANNOSAURUS_CLAW)) {
            hunts.pay(leader, TYRANNOSAURUS_CLAW, pointsFor(items.count(leader, TYRANNOSAURUS_CLAW)));
            talk.open("31331-7.html");
        } else {
            talk.open("31331-4.html");
        }
    }

    private static int pointsFor(long claws) {
        final int points = Math.toIntExact(claws * POINTS_FOR_A_CLAW);
        return claws <= CLAWS_FOR_THE_BONUS ? points : points + BONUS;
    }
}

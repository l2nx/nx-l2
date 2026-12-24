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
package app.l2nx.highfive.scripts.quests.Q00901_HowLavasaurusesAreMade;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * How Lavasauruses Are Made (901)
 * @author UnAfraid, nonom, malyelfik
 */
@RequiredArgsConstructor
public final class Q00901_HowLavasaurusesAreMade implements Script {
    // NPC
    private static final int ROONEY = 32049;

    // Monsters
    private static final int LAVASAURUS_NEWBORN = 18799;
    private static final int LAVASAURUS_FLEDGIING = 18800;
    private static final int LAVASAURUS_ADULT = 18801;
    private static final int LAVASAURUS_ELDERLY = 18802;

    // Items
    private static final int FRAGMENT_STONE = 21909;
    private static final int FRAGMENT_HEAD = 21910;
    private static final int FRAGMENT_BODY = 21911;
    private static final int FRAGMENT_HORN = 21912;

    // Rewards
    private static final int TOTEM_OF_BODY = 21899;
    private static final int TOTEM_OF_SPIRIT = 21900;
    private static final int TOTEM_OF_COURAGE = 21901;
    private static final int TOTEM_OF_FORTITUDE = 21902;

    // Misc
    private static final int MIN_LEVEL = 76;
    private static final int FRAGMENTS_OF_A_KIND = 10;

    private static final int LAVASAURUS_RESEARCH = 1;
    private static final int LAVASAURUS_FRAGMENTS = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 901).items(FRAGMENT_STONE, FRAGMENT_HORN, FRAGMENT_HEAD, FRAGMENT_BODY);

        quest.start(ROONEY)
                .daily("32049-16.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32049-02.htm")
                .offer("32049-01.htm")
                .pages("32049-03.htm")
                .accept("32049-04.htm");
        quest.talk(ROONEY).atStep(LAVASAURUS_RESEARCH).open("32049-05.html");
        quest.talk(ROONEY).atStep(LAVASAURUS_FRAGMENTS).run(this::handOver);

        quest.link(ROONEY, "32049-08.html", "32049-09.html", "32049-10.html", "32049-11.html")
                .atStep(LAVASAURUS_FRAGMENTS)
                .open();
        quest.link(ROONEY, "32049-12.html")
                .atStep(LAVASAURUS_FRAGMENTS)
                .run(click -> reward(click, TOTEM_OF_BODY, "32049-12.html"));
        quest.link(ROONEY, "32049-13.html")
                .atStep(LAVASAURUS_FRAGMENTS)
                .run(click -> reward(click, TOTEM_OF_SPIRIT, "32049-13.html"));
        quest.link(ROONEY, "32049-14.html")
                .atStep(LAVASAURUS_FRAGMENTS)
                .run(click -> reward(click, TOTEM_OF_FORTITUDE, "32049-14.html"));
        quest.link(ROONEY, "32049-15.html")
                .atStep(LAVASAURUS_FRAGMENTS)
                .run(click -> reward(click, TOTEM_OF_COURAGE, "32049-15.html"));

        quest.kill(LAVASAURUS_NEWBORN)
                .atStep(LAVASAURUS_RESEARCH)
                .byKiller()
                .run(kill -> collect(kill, FRAGMENT_STONE));
        quest.kill(LAVASAURUS_FLEDGIING)
                .atStep(LAVASAURUS_RESEARCH)
                .byKiller()
                .run(kill -> collect(kill, FRAGMENT_HEAD));
        quest.kill(LAVASAURUS_ADULT).atStep(LAVASAURUS_RESEARCH).byKiller().run(kill -> collect(kill, FRAGMENT_BODY));
        quest.kill(LAVASAURUS_ELDERLY).atStep(LAVASAURUS_RESEARCH).byKiller().run(kill -> collect(kill, FRAGMENT_HORN));
    }

    private void collect(QuestKill kill, int fragment) {
        if (items.collectUntil(kill.player(), kill.npc(), fragment, 1, FRAGMENTS_OF_A_KIND, 1, this::hasAllFragments)) {
            kill.progress().advanceQuietlyTo(LAVASAURUS_FRAGMENTS);
        }
    }

    /** The first talk takes the fragments, every later one offers the totems. */
    private void handOver(QuestTalk talk) {
        if (hasAllFragments(talk.player())) {
            items.takeAll(talk.player(), FRAGMENT_STONE, FRAGMENT_HEAD, FRAGMENT_BODY, FRAGMENT_HORN);
            talk.open("32049-06.html");
        } else {
            talk.open("32049-07.html");
        }
    }

    private void reward(QuestClick click, int totem, String page) {
        items.give(click.player(), totem, 1);
        click.progress().finish();
        click.open(page);
    }

    private boolean hasAllFragments(Player player) {
        return (items.count(player, FRAGMENT_STONE) >= FRAGMENTS_OF_A_KIND)
                && (items.count(player, FRAGMENT_HEAD) >= FRAGMENTS_OF_A_KIND)
                && (items.count(player, FRAGMENT_BODY) >= FRAGMENTS_OF_A_KIND)
                && (items.count(player, FRAGMENT_HORN) >= FRAGMENTS_OF_A_KIND);
    }
}

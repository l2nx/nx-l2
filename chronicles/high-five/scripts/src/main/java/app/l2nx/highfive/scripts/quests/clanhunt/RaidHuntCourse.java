/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.clanhunt;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The leader chooses a raid boss, the clan kills it, and its trophy raises the reputation of the clan. */
@Component
@RequiredArgsConstructor
public class RaidHuntCourse {
    private static final int HUNT = 1;

    /** Counts from 1, 0 while none is chosen. */
    private static final QuestCounter TARGET = QuestCounter.named("raid");

    private final Quests quests;
    private final Items items;
    private final ClanHunts hunts;

    public void register(ScriptRegistration on, RaidHunt hunt) {
        final QuestRegistration quest = quests.define(on, hunt.questId());
        final int npc = hunt.npc();

        quest.start(npc)
                .requires(player -> ClanHunts.leadsClan(player, hunt.minClanLevel()), npc + "-0a.htm")
                .offer(npc + "-0b.htm")
                .pages(npc + "-0c.htm")
                .acceptAndShowAgain(npc + "-0.html");
        quest.talk(npc).atStep(HUNT).run(talk -> talk(talk, hunt));
        quest.link(npc, hunt.quitPage()).atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open(hunt.quitPage());
        });

        final Class<?> script = on.script().getClass();
        for (int number = 1; number <= hunt.targets().size(); number++) {
            final int chosen = number;
            final RaidTarget target = hunt.targets().get(number - 1);
            quest.link(npc, npc + "-" + chosen + ".html").atStep(HUNT).run(click -> {
                click.progress().set(TARGET, chosen);
                final Location lair = target.lair();
                Radar.flag(click.player(), lair.getX(), lair.getY(), lair.getZ());
                click.open(npc + "-" + chosen + ".html");
            });
            on.npc(target.boss()).kill(kill -> giveTrophy(kill, script, chosen, target));
        }
    }

    private void giveTrophy(Kill kill, Class<?> script, int number, RaidTarget target) {
        final Player leader = hunts.leaderOf(kill);
        if (leader == null) {
            return;
        }
        final QuestProgress progress = quests.of(leader, script);
        if (progress.isAtStep(HUNT) && (progress.get(TARGET) == number) && !items.has(leader, target.trophy())) {
            items.giveQuestItem(leader, target.trophy(), 1);
        }
    }

    private void talk(QuestTalk talk, RaidHunt hunt) {
        final Player leader = talk.player();
        if (!ClanHunts.leadsClan(leader)) {
            talk.progress().drop();
            talk.open(hunt.deposedPage());
            return;
        }

        final int number = talk.progress().get(TARGET);
        if (number == 0) {
            talk.open(hunt.npc() + "-0.html");
            return;
        }
        final RaidTarget target = hunt.targets().get(number - 1);
        if (items.has(leader, target.trophy())) {
            hunts.pay(leader, target.trophy(), target.reputation());
            talk.open(hunt.npc() + "-" + number + "b.html");
        } else {
            talk.open(hunt.npc() + "-" + number + "a.html");
        }
    }
}

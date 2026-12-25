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
package app.l2nx.highfive.scripts.quests.Q00551_OlympiadStarter;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.olympiad.OlympiadMatchFought;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Olympiad Starter (551)
 * @author Gnacik, Adry_85
 */
@RequiredArgsConstructor
public final class Q00551_OlympiadStarter implements Script {
    // NPC
    private static final int MANAGER = 31688;

    // Items
    private static final int CERTIFICATE_OF_3_MATCHES = 17238;
    private static final int CERTIFICATE_OF_5_MATCHES = 17239;
    private static final int CERTIFICATE_OF_10_MATCHES = 17240;
    private static final int OLYMPIAD_CHEST = 17169;
    private static final int MEDAL_OF_GLORY = 21874;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int ALL_MATCHES = 10;

    private static final int JOIN_MATCHES = 1;
    private static final int COMPLETED_10_MATCHES = 2;

    private static final QuestCounter MATCHES = QuestCounter.named("matches");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 551)
                .items(CERTIFICATE_OF_3_MATCHES, CERTIFICATE_OF_5_MATCHES, CERTIFICATE_OF_10_MATCHES);
        quest.start(MANAGER)
                .daily("31688-05.html")
                .requires(player -> (player.getLevel() >= MIN_LEVEL) && Ranks.isNoble(player), "31688-00.htm")
                .offer("31688-01.htm")
                .pages("31688-02.htm")
                .accept("31688-03.html");

        on.happened(OlympiadMatchFought.class, match -> match.fighters().forEach(this::countAMatch));

        quest.giveAgain(items, MANAGER, CERTIFICATE_OF_3_MATCHES, progress -> progress.get(MATCHES) >= 3, JOIN_MATCHES);
        quest.giveAgain(items, MANAGER, CERTIFICATE_OF_5_MATCHES, progress -> progress.get(MATCHES) >= 50, JOIN_MATCHES);
        quest.talk(MANAGER)
                .atStep(JOIN_MATCHES)
                .run(talk -> talk.open(hasACertificate(talk.player()) ? "31688-07.html" : "31688-06.html"));
        quest.link(MANAGER, "31688-04.html").atStep(JOIN_MATCHES).run(this::payForTheMatchesSoFar);
        quest.talk(MANAGER).atStep(COMPLETED_10_MATCHES).run(this::payForAllMatches);
    }

    private void countAMatch(Player player) {
        final QuestProgress progress = quests.of(player, getClass());
        if (!progress.isAtStep(JOIN_MATCHES)) {
            return;
        }

        final int matches = progress.get(MATCHES) + 1;
        progress.set(MATCHES, matches);
        switch (matches) {
            case 3 -> certify(player, CERTIFICATE_OF_3_MATCHES);
            case 5 -> certify(player, CERTIFICATE_OF_5_MATCHES);
            case ALL_MATCHES -> {
                items.give(player, CERTIFICATE_OF_10_MATCHES, 1);
                progress.advanceTo(COMPLETED_10_MATCHES);
            }
            default -> quests.playFound(player);
        }
    }

    private void certify(Player player, int certificate) {
        if (!items.has(player, certificate)) {
            items.give(player, certificate, 1);
        }
        quests.playFound(player);
    }

    private boolean hasACertificate(Player player) {
        return items.has(player, CERTIFICATE_OF_3_MATCHES) || items.has(player, CERTIFICATE_OF_5_MATCHES);
    }

    private void payForTheMatchesSoFar(QuestClick click) {
        final Player player = click.player();
        final List<ItemHolder> certificates = new ArrayList<>();
        final List<ItemHolder> reward = new ArrayList<>();
        if (items.has(player, CERTIFICATE_OF_3_MATCHES)) {
            certificates.add(Items.item(CERTIFICATE_OF_3_MATCHES, 1));
            reward.add(Items.item(OLYMPIAD_CHEST, 1));
        }
        if (items.has(player, CERTIFICATE_OF_5_MATCHES)) {
            certificates.add(Items.item(CERTIFICATE_OF_5_MATCHES, 1));
            reward.add(Items.item(OLYMPIAD_CHEST, 1));
            reward.add(Items.item(MEDAL_OF_GLORY, 3));
        }
        if (certificates.isEmpty()) {
            click.openNothingHere();
        } else if (items.exchange(player, certificates, reward).isDone()) {
            click.progress().finish();
            click.open("31688-04.html");
        }
    }

    private void payForAllMatches(QuestTalk talk) {
        if (items.exchange(
                        talk.player(), List.of(), List.of(Items.item(OLYMPIAD_CHEST, 4), Items.item(MEDAL_OF_GLORY, 5)))
                .isDone()) {
            talk.progress().finish();
            talk.open("31688-04.html");
        }
    }
}

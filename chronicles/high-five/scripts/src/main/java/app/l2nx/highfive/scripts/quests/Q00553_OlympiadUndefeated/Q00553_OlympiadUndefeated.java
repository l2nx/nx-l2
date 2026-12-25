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
package app.l2nx.highfive.scripts.quests.Q00553_OlympiadUndefeated;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.olympiad.OlympiadMatchFought;
import app.l2nx.highfive.olympiad.OlympiadRecords;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * Olympiad Undefeated (553)
 * @author lion
 */
@RequiredArgsConstructor
public final class Q00553_OlympiadUndefeated implements Script {
    // NPC
    private static final int MANAGER = 31688;

    // Items
    private static final int CERTIFICATE_OF_2_WINS = 17244;
    private static final int CERTIFICATE_OF_5_WINS = 17245;
    private static final int CERTIFICATE_OF_10_WINS = 17246;
    private static final int OLYMPIAD_CHEST = 17169;
    private static final int MEDAL_OF_GLORY = 21874;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int ALL_WINS = 10;

    private static final int CONSECUTIVE_WINS = 1;
    private static final int UNDISPUTED_CHAMPION = 2;

    private static final QuestCounter WINS = QuestCounter.named("consecutiveWins");
    /** The defeats the Olympiad had written down at the last look, and one more. */
    private static final QuestCounter DEFEATS_KNOWN = QuestCounter.named("defeatsKnown");

    private final Quests quests;
    private final Items items;
    private final OlympiadRecords records;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 553).items(CERTIFICATE_OF_2_WINS, CERTIFICATE_OF_5_WINS, CERTIFICATE_OF_10_WINS);
        quest.start(MANAGER)
                .daily("31688-05.html")
                .requires(player -> (player.getLevel() >= MIN_LEVEL) && Ranks.isNoble(player), "31688-00.htm")
                .offer("31688-01.htm")
                .pages("31688-02.htm")
                .accept("31688-03.html", click -> {
                    beginAnewAfterADefeat(click.player(), click.progress());
                    click.open("31688-03.html");
                });

        on.happened(OlympiadMatchFought.class, match -> {
            match.winners().forEach(this::countAWin);
            match.losers().forEach(player -> beginAnewAfterADefeat(player, quests.of(player, getClass())));
        });

        quest.talk(MANAGER).atStep(CONSECUTIVE_WINS).run(this::showTheWins);
        quest.link(MANAGER, "31688-04.html").atStep(CONSECUTIVE_WINS).run(this::payForTheWinsSoFar);
        quest.talk(MANAGER).atStep(UNDISPUTED_CHAMPION).run(this::payForAllWins);
    }

    /** The Olympiad keeps the number of defeats: one more than at the last look, and the wins are counted from the beginning. */
    private void beginAnewAfterADefeat(Player player, QuestProgress progress) {
        if (!progress.isAtStep(CONSECUTIVE_WINS)) {
            return;
        }

        final int defeats = records.defeatsOf(player) + 1;
        final int known = progress.get(DEFEATS_KNOWN);
        progress.set(DEFEATS_KNOWN, defeats);
        if ((known != 0) && (defeats > known)) {
            progress.set(WINS, 0);
            items.takeAll(player, CERTIFICATE_OF_2_WINS, CERTIFICATE_OF_5_WINS);
        }
    }

    private void countAWin(Player player) {
        final QuestProgress progress = quests.of(player, getClass());
        if (!progress.isAtStep(CONSECUTIVE_WINS)) {
            return;
        }

        beginAnewAfterADefeat(player, progress);
        final int wins = progress.get(WINS) + 1;
        progress.set(WINS, wins);
        switch (wins) {
            case 2 -> certify(player, CERTIFICATE_OF_2_WINS);
            case 5 -> certify(player, CERTIFICATE_OF_5_WINS);
            case ALL_WINS -> {
                certify(player, CERTIFICATE_OF_10_WINS);
                progress.advanceTo(UNDISPUTED_CHAMPION);
            }
            default -> {}
        }
    }

    private void certify(Player player, int certificate) {
        if (!items.has(player, certificate)) {
            items.give(player, certificate, 1);
        }
    }

    private void showTheWins(QuestTalk talk) {
        final Player player = talk.player();
        beginAnewAfterADefeat(player, talk.progress());
        final int wins = talk.progress().get(WINS);
        if (wins >= 2) {
            certify(player, CERTIFICATE_OF_2_WINS);
        }
        if (wins >= 5) {
            certify(player, CERTIFICATE_OF_5_WINS);
        }
        talk.open("31688-w" + certificatesOf(player).size() + ".html");
    }

    private List<ItemHolder> certificatesOf(Player player) {
        return Stream.of(CERTIFICATE_OF_2_WINS, CERTIFICATE_OF_5_WINS)
                .filter(certificate -> items.has(player, certificate))
                .map(certificate -> Items.item(certificate, 1))
                .toList();
    }

    private void payForTheWinsSoFar(QuestClick click) {
        final Player player = click.player();
        beginAnewAfterADefeat(player, click.progress());
        final List<ItemHolder> certificates = certificatesOf(player);
        if (certificates.isEmpty()) {
            click.openNothingHere();
            return;
        }

        final ItemHolder chests = Items.item(OLYMPIAD_CHEST, certificates.size());
        final List<ItemHolder> reward =
                certificates.size() == 2 ? List.of(chests, Items.item(MEDAL_OF_GLORY, 3)) : List.of(chests);
        if (items.exchange(player, certificates, reward).isDone()) {
            click.progress().finish();
            click.open("31688-04.html");
        }
    }

    private void payForAllWins(QuestTalk talk) {
        if (items.exchange(
                        talk.player(), List.of(), List.of(Items.item(OLYMPIAD_CHEST, 4), Items.item(MEDAL_OF_GLORY, 5)))
                .isDone()) {
            talk.progress().finish();
            talk.open("31688-04.html");
        }
    }
}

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
package app.l2nx.highfive.scripts.quests.Q00552_OlympiadVeteran;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.olympiad.CompetitionType;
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
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Olympiad Veteran (552)
 * @author lion
 */
@RequiredArgsConstructor
public final class Q00552_OlympiadVeteran implements Script {
    // NPC
    private static final int MANAGER = 31688;

    // Items
    private static final int CERTIFICATE_OF_TEAM_MATCHES = 17241;
    private static final int CERTIFICATE_OF_CLASS_FREE_MATCHES = 17242;
    private static final int CERTIFICATE_OF_CLASS_MATCHES = 17243;
    private static final int OLYMPIAD_CHEST = 17169;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int MATCHES_OF_A_KIND = 5;

    private static final int JOIN_MATCHES = 1;
    private static final int MISSION_COMPLETE = 2;

    @RequiredArgsConstructor
    private enum Kind {
        TEAMS(CompetitionType.TEAMS, CERTIFICATE_OF_TEAM_MATCHES, QuestCounter.named("teamMatches")),
        CLASS_FREE(
                CompetitionType.NON_CLASSED, CERTIFICATE_OF_CLASS_FREE_MATCHES, QuestCounter.named("classFreeMatches")),
        CLASS(CompetitionType.CLASSED, CERTIFICATE_OF_CLASS_MATCHES, QuestCounter.named("classMatches"));

        private final CompetitionType type;
        private final int certificate;
        private final QuestCounter matches;
    }

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 552)
                .items(CERTIFICATE_OF_TEAM_MATCHES, CERTIFICATE_OF_CLASS_FREE_MATCHES, CERTIFICATE_OF_CLASS_MATCHES);
        quest.start(MANAGER)
                .daily("31688-05.html")
                .requires(player -> (player.getLevel() >= MIN_LEVEL) && Ranks.isNoble(player), "31688-00.htm")
                .offer("31688-01.htm")
                .pages("31688-02.htm")
                .accept("31688-03.html");

        for (Kind kind : Kind.values()) {
            quest.giveAgain(
                    items,
                    MANAGER,
                    kind.certificate,
                    progress -> progress.get(kind.matches) >= MATCHES_OF_A_KIND,
                    JOIN_MATCHES);
        }
        on.happened(OlympiadMatchFought.class, this::countAMatch);

        quest.talk(MANAGER)
                .atStep(JOIN_MATCHES)
                .run(talk -> talk.open("31688-s" + certificatesOf(talk.player()).size() + ".html"));
        quest.link(MANAGER, "31688-04.html").atStep(JOIN_MATCHES).run(this::payForTheMatchesSoFar);
        quest.talk(MANAGER).atStep(MISSION_COMPLETE).run(this::payForAllKinds);
    }

    private void countAMatch(OlympiadMatchFought match) {
        for (Kind kind : Kind.values()) {
            if (kind.type == match.type()) {
                match.fighters().forEach(player -> countAMatch(player, kind));
            }
        }
    }

    private void countAMatch(Player player, Kind kind) {
        final QuestProgress progress = quests.of(player, getClass());
        if (!progress.isAtStep(JOIN_MATCHES)) {
            return;
        }

        final int matches = progress.get(kind.matches) + 1;
        progress.set(kind.matches, matches);
        if ((matches == MATCHES_OF_A_KIND) && !items.has(player, kind.certificate)) {
            items.give(player, kind.certificate, 1);
            if (Arrays.stream(Kind.values()).allMatch(each -> isProven(player, progress, each))) {
                progress.advanceTo(MISSION_COMPLETE);
            }
        }
    }

    /** A certificate that is lost counts by its matches, one from before the matches were counted by itself. */
    private boolean isProven(Player player, QuestProgress progress, Kind kind) {
        return items.has(player, kind.certificate) || (progress.get(kind.matches) >= MATCHES_OF_A_KIND);
    }

    private List<ItemHolder> certificatesOf(Player player) {
        return Arrays.stream(Kind.values())
                .filter(kind -> items.has(player, kind.certificate))
                .map(kind -> Items.item(kind.certificate, 1))
                .toList();
    }

    private void payForTheMatchesSoFar(QuestClick click) {
        final List<ItemHolder> certificates = certificatesOf(click.player());
        if (certificates.isEmpty()) {
            click.openNothingHere();
        } else if (items.exchange(
                        click.player(), certificates, List.of(Items.item(OLYMPIAD_CHEST, certificates.size())))
                .isDone()) {
            click.progress().finish();
            click.open("31688-04.html");
        }
    }

    private void payForAllKinds(QuestTalk talk) {
        if (items.exchange(talk.player(), List.of(), List.of(Items.item(OLYMPIAD_CHEST, 4)))
                .isDone()) {
            talk.progress().finish();
            talk.open("31688-04.html");
        }
    }
}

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
package app.l2nx.highfive.scripts.quests.reedfield;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00237_WindsOfChange.Q00237_WindsOfChange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the two errands of the Reed Field take, which follow the Winds of Change. */
@Component
@RequiredArgsConstructor
public class ReedFieldCourse {
    private static final int MIN_LEVEL = 82;
    private static final int PIECES = 10;
    private static final int FRAGMENTS = 20;
    private static final double FRAGMENT_CHANCE = 0.8;

    private static final int COLLECT_PIECES = 1;
    private static final int BRING_PIECES = 2;
    private static final int COLLECT_FRAGMENTS = 3;
    private static final int RETURN = 4;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, ReedFieldErrand errand) {
        final QuestRegistration quest = quests.define(on, errand.questId()).items(errand.piece(), errand.fragment());
        final int npc = errand.npc();

        quest.start(npc)
                .requires(player -> !quests.of(player, errand.rival()).isCompleted(), errand.rivalCompletedPage())
                .requires(player -> mayBegin(player, errand), errand.page("-00.html"))
                .offer(errand.page("-01.htm"))
                .pages(errand.page("-02.htm"))
                .accept(errand.page("-03.html"));
        quest.talk(npc)
                .atStep(COLLECT_PIECES)
                .run(talk -> talk.open(
                        items.has(talk.player(), errand.piece()) ? errand.somePiecesPage() : errand.noPieceYetPage()));
        quest.talk(npc).atStep(BRING_PIECES).run(talk -> takePieces(talk, errand));
        quest.link(npc, errand.sentForFragmentsPage())
                .atStep(BRING_PIECES)
                .run(click -> sendForFragments(click, errand));
        quest.talk(npc)
                .atStep(COLLECT_FRAGMENTS)
                .run(talk -> talk.open(
                        items.has(talk.player(), errand.fragment())
                                ? errand.someFragmentsPage()
                                : errand.noFragmentYetPage()));
        quest.talk(npc).atStep(RETURN).run(talk -> reward(talk, errand));
        quest.talkAfterwards(npc).open(errand.completedPage());

        quest.kill(errand.machine()).atStep(COLLECT_PIECES).byRandomMember().run(kill -> collectPiece(kill, errand));
        quest.kill(errand.spirits().stream().mapToInt(Integer::intValue).toArray())
                .atStep(COLLECT_FRAGMENTS)
                .byRandomMember()
                .run(kill -> collectFragment(kill, errand));
    }

    private boolean mayBegin(Player player, ReedFieldErrand errand) {
        return quests.of(player, Q00237_WindsOfChange.class).isCompleted()
                && (player.getLevel() >= MIN_LEVEL)
                && items.has(player, errand.certificate());
    }

    private void collectPiece(QuestKill kill, ReedFieldErrand errand) {
        if (items.collect(kill.player(), kill.npc(), errand.piece(), 1, PIECES)) {
            kill.progress().advanceQuietlyTo(BRING_PIECES);
        }
    }

    private void collectFragment(QuestKill kill, ReedFieldErrand errand) {
        if (items.collect(kill.player(), kill.npc(), errand.fragment(), 1, FRAGMENTS, FRAGMENT_CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    // The page holds the only link onwards, so it opens again when the pieces are gone already.
    private void takePieces(QuestTalk talk, ReedFieldErrand errand) {
        items.takeAll(talk.player(), errand.piece());
        talk.open(errand.piecesBroughtPage());
    }

    private void sendForFragments(QuestClick click, ReedFieldErrand errand) {
        click.progress().advanceTo(COLLECT_FRAGMENTS);
        click.open(errand.sentForFragmentsPage());
    }

    private void reward(QuestTalk talk, ReedFieldErrand errand) {
        if (items.count(talk.player(), errand.fragment()) < FRAGMENTS) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(talk.player(), 283346);
        items.take(talk.player(), errand.certificate(), 1);
        quests.rewardExperience(talk.player(), 1319736, 103553);
        talk.progress().finish();
        talk.open(errand.rewardPage());
    }
}

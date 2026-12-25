/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.quests.Q00716_PathToBecomingALordRune;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00021_HiddenTruth.Q00021_HiddenTruth;
import app.l2nx.highfive.scripts.quests.Q00025_HidingBehindTheTruth.Q00025_HidingBehindTheTruth;
import app.l2nx.highfive.scripts.quests.lordship.Appointment;
import app.l2nx.highfive.scripts.quests.lordship.CastleLords;
import app.l2nx.highfive.scripts.quests.lordship.Confidants;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * Path to Becoming a Lord - Rune (716)
 * @author Sacrifice
 */
@RequiredArgsConstructor
public final class Q00716_PathToBecomingALordRune implements Script {
    private static final int RUNE_CASTLE = 8;

    // NPCs
    private static final int FREDERICK = 35509;
    private static final int AGRIPEL = 31348;
    private static final int INNOCENTIN = 31328;

    /** Everybody in the Pagan Temple. */
    private static final int[] PAGANS = IntStream.concat(
                    IntStream.rangeClosed(22138, 22176), IntStream.rangeClosed(22188, 22195))
            .toArray();

    private static final int KILLS_NEEDED = 100;

    /** By the confidant, while the lord negotiates. */
    private static final QuestCounter KILLS = QuestCounter.named("paganCount");

    // Steps
    private static final int EXPLORE_THE_FOREST = 1;
    private static final int MEET_AGRIPEL = 2;
    private static final int TELL_FREDERICK = 3;
    private static final int FIND_A_CONFIDANT = 4;
    private static final int WAIT_FOR_THE_CONFIDANT = 5;
    private static final int PLAN_THE_REVENGE = 6;
    private static final int NEGOTIATE_AGAIN = 7;
    private static final int RETURN_TO_FREDERICK = 8;

    private final Quests quests;
    private final CastleLords lords;
    private final Confidants confidants;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 716);

        registerFrederick(on, quest);
        registerAgripel(quest);
        lords.toMember(quest, INNOCENTIN, this::pageOfInnocentin);
        on.npc(INNOCENTIN).pages("31328-02.html");
        on.npc(INNOCENTIN).link("31328-03.html", this::offerHelp);
        on.npc(PAGANS).kill(this::countAPagan);
    }

    private void registerFrederick(ScriptRegistration on, QuestRegistration quest) {
        lords.offer(quest, RUNE_CASTLE, FREDERICK).pages("35509-02.html").accept("35509-03.html");
        quest.talk(FREDERICK).atStep(EXPLORE_THE_FOREST).run(lords.atCourt(RUNE_CASTLE, this::askAboutTheForest));
        quest.talk(FREDERICK).atStep(MEET_AGRIPEL).run(lords.atCourt(RUNE_CASTLE, "35509-04a.html"));
        quest.talk(FREDERICK).atStep(TELL_FREDERICK).run(lords.atCourt(RUNE_CASTLE, talk -> {
            talk.progress().advanceTo(FIND_A_CONFIDANT);
            talk.open("35509-05.html");
        }));
        quest.talk(FREDERICK).atStep(FIND_A_CONFIDANT).run(lords.atCourt(RUNE_CASTLE, "35509-06.html"));
        quest.talk(FREDERICK).atStep(WAIT_FOR_THE_CONFIDANT).run(lords.atCourt(RUNE_CASTLE, "35509-09.html"));
        quest.talk(FREDERICK).atStep(PLAN_THE_REVENGE).run(lords.atCourt(RUNE_CASTLE, talk -> {
            talk.progress().advanceTo(NEGOTIATE_AGAIN);
            talk.open("35509-10.html");
        }));
        quest.talk(FREDERICK).atStep(NEGOTIATE_AGAIN).run(lords.atCourt(RUNE_CASTLE, "35509-11.html"));
        quest.talk(FREDERICK).atStep(RETURN_TO_FREDERICK).run(lords.atCourt(RUNE_CASTLE, talk -> {
            lords.proclaim(
                    talk.npc(),
                    talk.player(),
                    NpcStringId.S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_RUNE_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_RUNE);
            talk.progress().finishRepeatable();
            talk.open("35509-12.html");
        }));

        confidants.appoint(
                on,
                quest,
                Appointment.builder()
                        .quest(getClass())
                        .castleId(RUNE_CASTLE)
                        .chamberlain(FREDERICK)
                        .chooseStep(FIND_A_CONFIDANT)
                        .waitStep(WAIT_FOR_THE_CONFIDANT)
                        .question("35509-07.html")
                        .lordAbsent("35509-07a.html")
                        .accepted("35509-08.html")
                        .underway("35509-00b.html")
                        .build());
    }

    private void askAboutTheForest(QuestTalk talk) {
        if (!quests.of(talk.player(), Q00021_HiddenTruth.class).isCompleted()
                || !quests.of(talk.player(), Q00025_HidingBehindTheTruth.class).isCompleted()) {
            talk.open("35509-03.html");
            return;
        }

        talk.progress().advanceTo(MEET_AGRIPEL);
        talk.open("35509-04.html");
    }

    private void registerAgripel(QuestRegistration quest) {
        quest.talk(AGRIPEL).atStep(MEET_AGRIPEL).run(lords.toLord(RUNE_CASTLE, "31348-01.html"));
        quest.link(AGRIPEL, "31348-02.html").atStep(MEET_AGRIPEL).open();
        quest.link(AGRIPEL, "31348-03.html").atStep(MEET_AGRIPEL).run(lords.byLord(RUNE_CASTLE, click -> {
            click.progress().advanceTo(TELL_FREDERICK);
            click.open("31348-03.html");
        }));
        quest.talk(AGRIPEL)
                .atStep(NEGOTIATE_AGAIN)
                .run(lords.toLord(
                        RUNE_CASTLE,
                        talk -> talk.open(isTempleBeaten(talk.progress()) ? "31348-07.html" : "31348-04.html")));
        quest.link(AGRIPEL, "31348-05.html", "31348-06.html")
                .atStep(NEGOTIATE_AGAIN)
                .open();
        quest.link(AGRIPEL, "31348-08.html").atStep(NEGOTIATE_AGAIN).run(lords.byLord(RUNE_CASTLE, click -> {
            if (!isTempleBeaten(click.progress())) {
                click.openNothingHere();
                return;
            }

            click.progress().advanceTo(RETURN_TO_FREDERICK);
            click.open("31348-08.html");
        }));
        quest.talk(AGRIPEL).atStep(RETURN_TO_FREDERICK).run(lords.toLord(RUNE_CASTLE, "31348-09.html"));
    }

    private static boolean isTempleBeaten(QuestProgress ofTheLord) {
        return ofTheLord.get(KILLS) >= KILLS_NEEDED;
    }

    /** @return {@code null} when he has nothing for this player */
    private String pageOfInnocentin(Player player) {
        final QuestProgress progress = lords.questOfLord(player, RUNE_CASTLE, getClass());
        if (progress == null) {
            return null;
        }

        final boolean isConfidant = confidants.questOfLord(player, RUNE_CASTLE, getClass()) != null;
        if (progress.isAtStep(WAIT_FOR_THE_CONFIDANT)) {
            return isConfidant ? "31328-01.html" : "31328-00.html";
        }
        return isConfidant ? "31328-00a.html" : null;
    }

    private void offerHelp(Click click) {
        final QuestProgress progress = confidants.questOfLord(click.player(), RUNE_CASTLE, getClass());
        if ((progress == null) || !progress.isAtStep(WAIT_FOR_THE_CONFIDANT)) {
            click.openNothingHere();
            return;
        }

        progress.advanceTo(PLAN_THE_REVENGE);
        click.open("31328-03.html");
    }

    private void countAPagan(Kill kill) {
        final QuestProgress progress = confidants.questOfLord(kill.player(), RUNE_CASTLE, getClass());
        if ((progress != null) && progress.isAtStep(NEGOTIATE_AGAIN) && !isTempleBeaten(progress)) {
            progress.set(KILLS, progress.get(KILLS) + 1);
        }
    }
}

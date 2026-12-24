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
package app.l2nx.highfive.scripts.quests.alliance;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course an alliance with one of the two tribes takes: five levels, each paid with badges of the enemy. */
@Component
@RequiredArgsConstructor
public class AllianceCourse {
    private static final int MIN_LEVEL = 74;

    private static final int STRANGER = 1;
    private static final int FIRST_LEVEL = 2;
    private static final int SECOND_LEVEL = 3;
    private static final int THIRD_LEVEL = 4;
    private static final int FOURTH_LEVEL = 5;
    private static final int FIFTH_LEVEL = 6;

    private final Quests quests;
    private final Items items;

    /**
     * What the tribe asks for the next level of the alliance.
     *
     * @param badges how many of each, in the order of {@link Alliance#badges}; 0 for none
     * @param proofs what is handed over with them, one of each
     * @param mark of the next level
     * @param readyPage has the link {@code paidPage}; {@code null} when the talk itself takes the payment
     */
    @Builder(toBuilder = true)
    private record Stage(
            int step,
            List<Integer> badges,
            List<Integer> proofs,
            int mark,
            String missingPage,
            String readyPage,
            String paidPage) {}

    public void register(ScriptRegistration on, Alliance alliance) {
        final QuestRegistration quest = quests.define(on, alliance.questId())
                .items(alliance.badges().stream().mapToInt(Alliance.Badge::item).toArray());
        final int npc = alliance.npc();

        quest.start(npc)
                .requires(player -> player.getLevel() >= MIN_LEVEL, alliance.page("-02.htm"))
                .offer(alliance.page("-01.htm"))
                .requires(
                        click -> alliance.enemyMarks().stream().noneMatch(mark -> items.has(click.player(), mark)),
                        alliance.page("-03.htm"))
                .accept(alliance.page("-04.htm"), click -> begin(click, alliance));

        final List<Stage> stages = stagesOf(alliance);
        for (Stage stage : stages) {
            quest.talk(npc).atStep(stage.step()).run(talk -> showProgress(talk, alliance, stage));
            if (stage.readyPage() != null) {
                quest.link(npc, stage.paidPage()).atStep(stage.step()).run(click -> {
                    final boolean paid = pay(click.player(), click.progress(), alliance, stage);
                    click.open(paid ? stage.paidPage() : stage.missingPage());
                });
            }
        }
        quest.talk(npc).atStep(FIFTH_LEVEL).run(talk -> greetTheBestFriend(talk, alliance));
        quest.link(npc, alliance.page("-12a.html"), alliance.page("-12b.html"), alliance.page("-25.html"))
                .atAnyStep()
                .open();
        quest.link(npc, alliance.page("-26.html")).atAnyStep().run(click -> quit(click, alliance));

        for (int i = 0; i < alliance.badges().size(); i++) {
            final int rank = i;
            final Alliance.Badge badge = alliance.badges().get(rank);
            badge.chances()
                    .forEach((monster, chance) -> quest.kill(monster)
                            .atAnyStep()
                            .byRandomMember()
                            .run(kill -> collect(kill, badge.item(), neededAt(kill.progress(), stages, rank), chance)));
        }
    }

    private static List<Stage> stagesOf(Alliance alliance) {
        final List<Integer> marks = alliance.marks();
        return List.of(
                Stage.builder()
                        .step(STRANGER)
                        .badges(List.of(100, 0, 0))
                        .proofs(List.of())
                        .mark(marks.get(0))
                        .missingPage(alliance.page("-10.html"))
                        .readyPage(alliance.page("-11.html"))
                        .paidPage(alliance.page("-12.html"))
                        .build(),
                Stage.builder()
                        .step(FIRST_LEVEL)
                        .badges(List.of(200, 100, 0))
                        .proofs(List.of(marks.get(0)))
                        .mark(marks.get(1))
                        .missingPage(alliance.page("-13.html"))
                        .readyPage(alliance.page("-14.html"))
                        .paidPage(alliance.page("-15.html"))
                        .build(),
                Stage.builder()
                        .step(SECOND_LEVEL)
                        .badges(List.of(300, 200, 100))
                        .proofs(List.of(marks.get(1)))
                        .mark(marks.get(2))
                        .missingPage(alliance.page("-16.html"))
                        .readyPage(alliance.page("-17.html"))
                        .paidPage(alliance.page("-18.html"))
                        .build(),
                Stage.builder()
                        .step(THIRD_LEVEL)
                        .badges(List.of(300, 300, 200))
                        .proofs(List.of(alliance.totemOfValor(), marks.get(2)))
                        .mark(marks.get(3))
                        .missingPage(alliance.page("-19.html"))
                        .readyPage(alliance.page("-20.html"))
                        .paidPage(alliance.page("-21.html"))
                        .build(),
                Stage.builder()
                        .step(FOURTH_LEVEL)
                        .badges(List.of(400, 400, 200))
                        .proofs(List.of(alliance.totemOfWisdom(), marks.get(3)))
                        .mark(marks.get(4))
                        .missingPage(alliance.page("-22.html"))
                        .paidPage(alliance.page("-23.html"))
                        .build());
    }

    /** Who has kept a mark goes on from its level. */
    private void begin(QuestClick click, Alliance alliance) {
        for (int i = 0; i < alliance.marks().size(); i++) {
            if (items.has(click.player(), alliance.marks().get(i))) {
                click.progress().advanceQuietlyTo(FIRST_LEVEL + i);
                click.open(alliance.page("-0" + (i + 5) + ".htm"));
                return;
            }
        }
        click.open(alliance.page("-04.htm"));
    }

    private void showProgress(QuestTalk talk, Alliance alliance, Stage stage) {
        if (!hasEverything(talk.player(), alliance, stage)) {
            talk.open(stage.missingPage());
        } else if (stage.readyPage() != null) {
            talk.open(stage.readyPage());
        } else {
            pay(talk.player(), talk.progress(), alliance, stage);
            talk.open(stage.paidPage());
        }
    }

    private void greetTheBestFriend(QuestTalk talk, Alliance alliance) {
        if (items.has(talk.player(), alliance.marks().getLast())) {
            talk.open(alliance.page("-24.html"));
        } else {
            talk.openNothingHere();
        }
    }

    private boolean hasEverything(Player player, Alliance alliance, Stage stage) {
        for (int rank = 0; rank < stage.badges().size(); rank++) {
            if (items.count(player, alliance.badges().get(rank).item())
                    < stage.badges().get(rank)) {
                return false;
            }
        }
        return stage.proofs().stream().allMatch(proof -> items.has(player, proof));
    }

    /** @return whether the player had everything */
    private boolean pay(Player player, QuestProgress progress, Alliance alliance, Stage stage) {
        if (!hasEverything(player, alliance, stage)) {
            return false;
        }

        for (int rank = 0; rank < stage.badges().size(); rank++) {
            if (stage.badges().get(rank) > 0) {
                items.takeAll(player, alliance.badges().get(rank).item());
            }
        }
        stage.proofs().forEach(proof -> items.takeAll(player, proof));
        items.give(player, stage.mark(), 1);
        progress.advanceTo(stage.step() + 1);
        return true;
    }

    private void quit(QuestClick click, Alliance alliance) {
        alliance.marks().forEach(mark -> items.takeAll(click.player(), mark));
        items.takeAll(click.player(), alliance.totemOfValor(), alliance.totemOfWisdom());
        click.progress().finishRepeatable();
        click.open(alliance.page("-26.html"));
    }

    /** @return 0 when the tribe asks for no badge of this rank now */
    private static int neededAt(QuestProgress progress, List<Stage> stages, int rank) {
        return stages.stream()
                .filter(stage -> progress.isAtStep(stage.step()))
                .mapToInt(stage -> stage.badges().get(rank))
                .findFirst()
                .orElse(0);
    }

    private void collect(QuestKill kill, int badge, int needed, double chance) {
        if (needed > 0) {
            items.collect(kill.player(), kill.npc(), badge, 1, 1, needed, chance, false);
        }
    }
}

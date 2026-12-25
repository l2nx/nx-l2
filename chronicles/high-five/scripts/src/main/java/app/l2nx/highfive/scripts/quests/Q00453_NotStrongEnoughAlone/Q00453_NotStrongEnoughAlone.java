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
package app.l2nx.highfive.scripts.quests.Q00453_NotStrongEnoughAlone;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.view.QuestKillsShown;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10282_ToTheSeedOfAnnihilation.Q10282_ToTheSeedOfAnnihilation;
import java.util.List;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Not Strong Enough Alone (453)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00453_NotStrongEnoughAlone implements Script {
    // NPC
    private static final int KLEMIS = 32734;

    // Rewards
    private static final int[] REWARDS = {
        15815, 15816, 15817, 15818, 15819, 15820, 15821, 15822, 15823, 15824, 15825,
        15634, 15635, 15636, 15637, 15638, 15639, 15640, 15641, 15642, 15643, 15644
    };

    // Misc
    private static final int QUEST_ID = 453;
    private static final int MIN_LEVEL = 84;

    private static final int CHOOSE_A_REGION = 1;
    private static final int SUBDUE_THE_BISTAKONS = 2;
    private static final int SUBDUE_THE_REPTILIKONS = 3;
    private static final int SUBDUE_THE_COKRAKONS = 4;
    private static final int RETURN_TO_KLEMIS = 5;

    /** The kills of each kind of the region, in the order of {@link Region#kinds}. */
    private static final List<QuestCounter> KILLS = List.of(
            QuestCounter.named("killsOfTheFirstKind"),
            QuestCounter.named("killsOfTheSecondKind"),
            QuestCounter.named("killsOfTheThirdKind"),
            QuestCounter.named("killsOfTheFourthKind"));

    private static final List<Region> REGIONS = List.of(
            Region.builder()
                    .step(SUBDUE_THE_BISTAKONS)
                    .choice("32734-07.html")
                    .reminder("32734-11.html")
                    .needed(15)
                    .kinds(List.of(kind(22746, 22750), kind(22747, 22751), kind(22748, 22752), kind(22749, 22753)))
                    .build(),
            Region.builder()
                    .step(SUBDUE_THE_REPTILIKONS)
                    .choice("32734-08.html")
                    .reminder("32734-12.html")
                    .needed(20)
                    .kinds(List.of(kind(22754, 22757), kind(22755, 22758), kind(22756, 22759)))
                    .build(),
            Region.builder()
                    .step(SUBDUE_THE_COKRAKONS)
                    .choice("32734-09.html")
                    .reminder("32734-13.html")
                    .needed(20)
                    .kinds(List.of(kind(22760, 22763), kind(22761, 22764), kind(22762, 22765)))
                    .build());

    private final Quests quests;
    private final Items items;

    /** @param needed kills of each kind */
    @Builder(toBuilder = true)
    private record Region(int step, String choice, String reminder, int needed, List<Kind> kinds) {}

    /** @param elite counts as one of the kind and is shown as such */
    @Builder(toBuilder = true)
    private record Kind(int monster, int elite) {}

    private static Kind kind(int monster, int elite) {
        return Kind.builder().monster(monster).elite(elite).build();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, QUEST_ID);

        quest.start(KLEMIS)
                .daily("32734-02.htm")
                .requires(this::isSeasoned, "32734-03.html")
                .offer("32734-01.htm")
                .pages("32734-04.html", "32734-05.htm")
                .accept("32734-06.htm");
        quest.talk(KLEMIS).atStep(CHOOSE_A_REGION).open("32734-10.html");
        quest.talk(KLEMIS).atStep(RETURN_TO_KLEMIS).run(this::reward);

        for (Region region : REGIONS) {
            quest.link(KLEMIS, region.choice()).atStep(CHOOSE_A_REGION).run(click -> choose(click, region));
            quest.talk(KLEMIS).atStep(region.step()).open(region.reminder());
            for (int kind = 0; kind < region.kinds().size(); kind++) {
                final QuestCounter kills = KILLS.get(kind);
                quest.kill(
                                region.kinds().get(kind).monster(),
                                region.kinds().get(kind).elite())
                        .atStep(region.step())
                        .byEveryMember()
                        .run(kill -> count(kill, region, kills));
            }
        }
    }

    private boolean isSeasoned(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q10282_ToTheSeedOfAnnihilation.class).isCompleted();
    }

    private void choose(QuestClick click, Region region) {
        KILLS.forEach(kills -> click.progress().set(kills, 0));
        click.progress().advanceTo(region.step());
        click.open(region.choice());
    }

    private void count(QuestKill kill, Region region, QuestCounter kills) {
        final QuestProgress progress = kill.progress();
        if (progress.get(kills) < region.needed()) {
            progress.set(kills, progress.get(kills) + 1);
            kill.player()
                    .tell(QuestKillsShown.builder()
                            .questId(QUEST_ID)
                            .kills(killsIn(region, progress))
                            .build());
            if (isSubdued(region, progress)) {
                progress.advanceTo(RETURN_TO_KLEMIS);
            } else {
                quests.playFound(kill.player());
            }
        }
    }

    private static List<QuestKillsShown.Kills> killsIn(Region region, QuestProgress progress) {
        return IntStream.range(0, region.kinds().size())
                .mapToObj(kind -> QuestKillsShown.Kills.builder()
                        .npcId(region.kinds().get(kind).monster())
                        .count(progress.get(KILLS.get(kind)))
                        .build())
                .toList();
    }

    private static boolean isSubdued(Region region, QuestProgress progress) {
        return KILLS.stream().limit(region.kinds().size()).allMatch(kills -> progress.get(kills) >= region.needed());
    }

    private void reward(QuestTalk talk) {
        items.give(talk.player(), REWARDS[ClockBridge.random().nextInt(REWARDS.length)], 1);
        talk.progress().finish();
        talk.open("32734-14.html");
    }
}

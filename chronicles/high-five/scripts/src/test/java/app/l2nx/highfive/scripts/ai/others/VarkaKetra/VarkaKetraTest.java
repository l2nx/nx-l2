/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.VarkaKetra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class VarkaKetraTest {
    private static final int KETRA_FOOTMAN = 21_324;
    private static final int KETRA_1 = 7_211;
    private static final int KETRA_2 = 7_212;
    private static final int KETRA_4 = 7_214;
    private static final int VARKA_2 = 7_222;

    private static final List<String> KETRA_QUESTS = List.of(
            "Q00605_AllianceWithKetraOrcs",
            "Q00606_BattleAgainstVarkaSilenos",
            "Q00607_ProveYourCourageKetra",
            "Q00608_SlayTheEnemyCommanderKetra",
            "Q00609_MagicalPowerOfWaterPart1",
            "Q00610_MagicalPowerOfWaterPart2");
    private static final List<String> VARKA_QUESTS = List.of(
            "Q00611_AllianceWithVarkaSilenos",
            "Q00612_BattleAgainstKetraOrcs",
            "Q00613_ProveYourCourageVarka",
            "Q00614_SlayTheEnemyCommanderVarka",
            "Q00615_MagicalPowerOfFirePart1",
            "Q00616_MagicalPowerOfFirePart2");
    private static final List<String> ALL_QUESTS =
            Stream.concat(KETRA_QUESTS.stream(), VARKA_QUESTS.stream()).toList();

    private final Parties parties = mock(Parties.class);

    @ParameterizedTest(name = "monster {0}, mark {1}")
    @CsvSource({
        "21324, , true",
        "21324, 7211, false",
        "21324, 7215, false",
        "21324, 7221, true",
        "21350, , true",
        "21350, 7221, false",
        "21350, 7225, false",
        "21350, 7211, true"
    })
    void monster_shouldLeaveOnlyTheAlliesOfItsTribeAlone(int monster, Integer mark, boolean attacks) {
        final Bag bag = new Bag();
        if (mark != null) {
            bag.with(mark, 1);
        }
        try (ScriptPlay play = play(bag)) {
            assertThat(play.attacksOnSight(play.npc(monster), play.player())).isEqualTo(attacks);
        }
    }

    @ParameterizedTest(name = "mark {1}")
    @CsvSource({
        "21324, 7211, ",
        "21324, 7212, 7211",
        "21324, 7213, 7212",
        "21324, 7214, 7213",
        "21324, 7215, 7214",
        "21350, 7221, ",
        "21350, 7222, 7221",
        "21350, 7223, 7222",
        "21350, 7224, 7223",
        "21350, 7225, 7224"
    })
    void ally_shouldFallOneLevel_whenTheyKillOneOfTheTribe(int monster, int mark, Integer markBelow) {
        final Bag bag = new Bag().with(mark, 1);
        try (ScriptPlay play = play(bag)) {
            play.kill(play.player(), monster);

            assertThat(bag.content()).isEqualTo(markBelow == null ? Map.of() : Map.of(markBelow, 1L));
        }
    }

    @Test
    void ally_shouldLoseAllMarksOfTheLowestLevelOnly_whenTheyHoldTwoLevels() {
        final Bag bag = new Bag().with(KETRA_2, 2).with(KETRA_4, 1);
        try (ScriptPlay play = play(bag)) {
            play.kill(play.player(), KETRA_FOOTMAN);

            assertThat(bag.content()).isEqualTo(Map.of(KETRA_1, 1L, KETRA_4, 1L));
        }
    }

    @ParameterizedTest(name = "monster {0}")
    @CsvSource({"21324, 7212", "21350, 7222"})
    void ally_shouldDropTheQuestsOfTheTribeAndNoOther_withoutASound(int monster, int mark) {
        try (ScriptPlay play = play(new Bag().with(mark, 1))) {
            final Player ally = play.player();
            ALL_QUESTS.forEach(quest -> play.startQuest(ally, quest, 1));

            play.kill(ally, monster);

            assertThat(questsOf(ally)).isEqualTo(monster == KETRA_FOOTMAN ? VARKA_QUESTS : KETRA_QUESTS);
            verify(ally, never()).tell(isA(SoundPlayed.class));
        }
    }

    @Test
    void ally_shouldKeepMarksAndQuests_whenTheyKillOneOfTheOtherTribe() {
        final Bag bag = new Bag().with(VARKA_2, 1);
        try (ScriptPlay play = play(bag)) {
            final Player ally = play.player();
            ALL_QUESTS.forEach(quest -> play.startQuest(ally, quest, 1));

            play.kill(ally, KETRA_FOOTMAN);

            assertThat(bag.content()).isEqualTo(Map.of(VARKA_2, 1L));
            assertThat(questsOf(ally)).isEqualTo(ALL_QUESTS);
        }
    }

    @Test
    void party_shouldFallWithTheKiller_within1500OnTheGround() {
        final Items items = mock(Items.class);
        try (ScriptPlay play = play(items)) {
            final Player killer = play.player();
            final Player near = play.player();
            when(near.getX()).thenReturn(1_500);
            when(near.getZ()).thenReturn(100_000);
            final Player far = play.player();
            when(far.getX()).thenReturn(1_501);
            when(items.has(any(), eq(KETRA_2))).thenReturn(true);
            when(parties.partyOf(killer)).thenReturn(List.of(killer, near, far));

            play.kill(killer, KETRA_FOOTMAN);

            for (Player fallen : List.of(killer, near)) {
                verify(items).takeAll(fallen, KETRA_2);
                verify(items).give(fallen, KETRA_1, 1);
            }
            verify(items, never()).takeAll(eq(far), anyInt());
            verify(items, never()).give(eq(far), anyInt(), anyLong());
        }
    }

    private ScriptPlay play(Items items) {
        when(parties.partyOf(any())).thenAnswer(call -> List.of(call.<Player>getArgument(0)));
        final ScriptPlay play = new ScriptPlay(new VarkaKetra(items, parties, new Quests()));
        WorldLoopExtension.runInPass(() -> ALL_QUESTS.forEach(
                quest -> ScriptManager.getInstance().addNewQuest(new Quest(605 + ALL_QUESTS.indexOf(quest), quest))));
        return play;
    }

    private static List<String> questsOf(Player player) {
        return WorldLoopExtension.callInPass(() -> ALL_QUESTS.stream()
                .filter(quest -> QuestLog.stateOf(player, quest) != null)
                .toList());
    }
}

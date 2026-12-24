/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00006_StepIntoTheFuture.Q00006_StepIntoTheFuture;
import app.l2nx.highfive.scripts.quests.Q00007_ATripBegins.Q00007_ATripBegins;
import app.l2nx.highfive.scripts.quests.Q00008_AnAdventureBegins.Q00008_AnAdventureBegins;
import app.l2nx.highfive.scripts.quests.Q00010_IntoTheWorld.Q00010_IntoTheWorld;
import app.l2nx.highfive.scripts.quests.Q00022_TragedyInVonHellmannForest.Q00022_TragedyInVonHellmannForest;
import app.l2nx.highfive.scripts.quests.Q00023_LidiasHeart.Q00023_LidiasHeart;
import app.l2nx.highfive.scripts.quests.Q00024_InhabitantsOfTheForestOfTheDead.Q00024_InhabitantsOfTheForestOfTheDead;
import app.l2nx.highfive.scripts.quests.Q00025_HidingBehindTheTruth.Q00025_HidingBehindTheTruth;
import app.l2nx.highfive.scripts.quests.Q00031_SecretBuriedInTheSwamp.Q00031_SecretBuriedInTheSwamp;
import app.l2nx.highfive.scripts.quests.Q00032_AnObviousLie.Q00032_AnObviousLie;
import app.l2nx.highfive.scripts.quests.Q00034_InSearchOfCloth.Q00034_InSearchOfCloth;
import app.l2nx.highfive.scripts.quests.Q00037_MakeFormalWear.Q00037_MakeFormalWear;
import app.l2nx.highfive.scripts.quests.Q00038_DragonFangs.Q00038_DragonFangs;
import app.l2nx.highfive.scripts.quests.Q00040_ASpecialOrder.Q00040_ASpecialOrder;
import app.l2nx.highfive.scripts.quests.Q00045_ToTalkingIsland.Q00045_ToTalkingIsland;
import app.l2nx.highfive.scripts.quests.Q00102_SeaOfSporesFever.Q00102_SeaOfSporesFever;
import app.l2nx.highfive.scripts.quests.Q00124_MeetingTheElroki.Q00124_MeetingTheElroki;
import app.l2nx.highfive.scripts.quests.Q00131_BirdInACage.Q00131_BirdInACage;
import app.l2nx.highfive.scripts.quests.Q00138_TempleChampionPart2.Q00138_TempleChampionPart2;
import app.l2nx.highfive.scripts.quests.Q00153_DeliverGoods.Q00153_DeliverGoods;
import app.l2nx.highfive.scripts.quests.Q00192_SevenSignsSeriesOfDoubt.Q00192_SevenSignsSeriesOfDoubt;
import app.l2nx.highfive.scripts.quests.Q00193_SevenSignsDyingMessage.Q00193_SevenSignsDyingMessage;
import app.l2nx.highfive.scripts.quests.Q00195_SevenSignsSecretRitualOfThePriests.Q00195_SevenSignsSecretRitualOfThePriests;
import app.l2nx.highfive.scripts.quests.Q00197_SevenSignsTheSacredBookOfSeal.Q00197_SevenSignsTheSacredBookOfSeal;
import app.l2nx.highfive.scripts.quests.Q00218_TestimonyOfLife.Q00218_TestimonyOfLife;
import app.l2nx.highfive.scripts.quests.Q00234_FatesWhisper.Q00234_FatesWhisper;
import app.l2nx.highfive.scripts.quests.Q00246_PossessorOfAPreciousSoul3.Q00246_PossessorOfAPreciousSoul3;
import app.l2nx.highfive.scripts.quests.Q00299_GatherIngredientsForPie.Q00299_GatherIngredientsForPie;
import app.l2nx.highfive.scripts.quests.Q00362_BardsMandolin.Q00362_BardsMandolin;
import app.l2nx.highfive.scripts.quests.Q00627_HeartInSearchOfPower.Q00627_HeartInSearchOfPower;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughtsFight;
import app.l2nx.highfive.scripts.quests.homesick.HomesickCourse;
import app.l2nx.highfive.scripts.quests.travelerpass.TravelerPassCourse;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** A quest item can be destroyed, and that does not lock the quest. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LostItemsTest {
    private static final Bag bag = new Bag();

    @BeforeEach
    void emptyTheBag() {
        bag.takeAll(
                null,
                bag.content().keySet().stream().mapToInt(Integer::intValue).toArray());
    }

    private static List<Arguments> giver_shouldGiveTheItemAgain_butOnlyOne() {
        final Script tragedy = new Q00022_TragedyInVonHellmannForest(
                new Quests(), bag, mock(Spawns.class), mock(NpcAi.class), mock(Speech.class), ScriptPlay.timers());
        final Script lidiasHeart =
                new Q00023_LidiasHeart(new Quests(), bag, mock(Spawns.class), mock(Speech.class), ScriptPlay.timers());
        final Script inhabitants = new Q00024_InhabitantsOfTheForestOfTheDead(new Quests(), bag);
        final Script hiding = new Q00025_HidingBehindTheTruth(
                new Quests(), bag, mock(Spawns.class), mock(NpcAi.class), mock(Speech.class), ScriptPlay.timers());
        final Script temple = new Q00138_TempleChampionPart2(new Quests(), bag);
        final Script doubt = new Q00192_SevenSignsSeriesOfDoubt(
                new Quests(), bag, mock(Scenes.class), mock(Movements.class), ScriptPlay.timers());
        final Script dyingMessage =
                new Q00193_SevenSignsDyingMessage(new Quests(), bag, mock(Scenes.class), mock(EvilThoughtsFight.class));
        final Script secretRitual = new Q00195_SevenSignsSecretRitualOfThePriests(
                new Quests(), bag, mock(Casting.class), mock(Movements.class));
        final Script sacredBook =
                new Q00197_SevenSignsTheSacredBookOfSeal(new Quests(), bag, mock(EvilThoughtsFight.class));
        final Script fatesWhisper =
                new Q00234_FatesWhisper(new Quests(), bag, mock(Spawns.class), ScriptPlay.timers(), mock(Speech.class));
        return List.of(
                Arguments.of(new Q00006_StepIntoTheFuture(new TravelerPassCourse(new Quests(), bag)), 2, 30033, 7571),
                Arguments.of(new Q00007_ATripBegins(new TravelerPassCourse(new Quests(), bag)), 2, 30148, 7572),
                Arguments.of(new Q00008_AnAdventureBegins(new TravelerPassCourse(new Quests(), bag)), 2, 30355, 7573),
                Arguments.of(new Q00010_IntoTheWorld(new Quests(), bag), 2, 30520, 7574),
                Arguments.of(new Q00031_SecretBuriedInTheSwamp(new Quests(), bag), 2, 31665, 7252),
                Arguments.of(new Q00032_AnObviousLie(new Quests(), bag), 2, 30094, 7165),
                Arguments.of(new Q00034_InSearchOfCloth(new Quests(), bag), 6, 30165, 7161),
                Arguments.of(new Q00037_MakeFormalWear(new Quests(), bag), 3, 31521, 7160),
                Arguments.of(new Q00037_MakeFormalWear(new Quests(), bag), 5, 31521, 7159),
                Arguments.of(new Q00038_DragonFangs(new Quests(), bag), 3, 30386, 7174),
                Arguments.of(new Q00038_DragonFangs(new Quests(), bag), 4, 30034, 7176),
                Arguments.of(new Q00038_DragonFangs(new Quests(), bag), 5, 30344, 7177),
                Arguments.of(new Q00040_ASpecialOrder(new Quests(), bag), 4, 31572, 12764),
                Arguments.of(new Q00040_ASpecialOrder(new Quests(), bag), 7, 30511, 12765),
                Arguments.of(new Q00045_ToTalkingIsland(new HomesickCourse(new Quests(), bag)), 1, 30097, 7563),
                Arguments.of(new Q00045_ToTalkingIsland(new HomesickCourse(new Quests(), bag)), 2, 30094, 7568),
                Arguments.of(new Q00045_ToTalkingIsland(new HomesickCourse(new Quests(), bag)), 3, 30097, 7564),
                Arguments.of(new Q00045_ToTalkingIsland(new HomesickCourse(new Quests(), bag)), 4, 30090, 7567),
                Arguments.of(new Q00045_ToTalkingIsland(new HomesickCourse(new Quests(), bag)), 5, 30097, 7565),
                Arguments.of(new Q00045_ToTalkingIsland(new HomesickCourse(new Quests(), bag)), 6, 30116, 7566),
                Arguments.of(new Q00124_MeetingTheElroki(new Quests(), bag), 6, 32118, 8778),
                Arguments.of(new Q00131_BirdInACage(new Quests(), bag, mock(Movements.class)), 2, 32264, 9783),
                Arguments.of(new Q00131_BirdInACage(new Quests(), bag, mock(Movements.class)), 3, 32264, 9783),
                Arguments.of(tragedy, 3, 31328, 7141),
                Arguments.of(tragedy, 9, 31328, 7143),
                Arguments.of(tragedy, 13, 31527, 7146),
                Arguments.of(tragedy, 14, 31529, 7147),
                Arguments.of(lidiasHeart, 1, 31328, 7149),
                Arguments.of(lidiasHeart, 2, 31328, 7149),
                Arguments.of(lidiasHeart, 3, 31328, 7149),
                Arguments.of(lidiasHeart, 8, 31523, 7149),
                Arguments.of(lidiasHeart, 9, 31523, 7149),
                Arguments.of(lidiasHeart, 10, 31530, 7150),
                Arguments.of(inhabitants, 1, 31389, 7152),
                Arguments.of(inhabitants, 8, 31389, 7148),
                Arguments.of(hiding, 5, 31348, 7157),
                Arguments.of(hiding, 6, 31348, 7157),
                Arguments.of(hiding, 7, 31348, 7157),
                Arguments.of(hiding, 8, 31348, 7157),
                Arguments.of(hiding, 13, 31531, 7155),
                Arguments.of(temple, 1, 30070, 10341),
                Arguments.of(temple, 2, 30070, 10341),
                Arguments.of(temple, 3, 30070, 10341),
                Arguments.of(temple, 4, 30070, 10341),
                Arguments.of(temple, 5, 30070, 10341),
                Arguments.of(temple, 6, 30070, 10341),
                Arguments.of(temple, 6, 30118, 10344),
                Arguments.of(doubt, 3, 30676, 13813),
                Arguments.of(doubt, 6, 32568, 13814),
                Arguments.of(doubt, 7, 30676, 13815),
                Arguments.of(dyingMessage, 1, 30191, 13814),
                Arguments.of(dyingMessage, 3, 32570, 13816),
                Arguments.of(secretRitual, 2, 32576, 13822),
                Arguments.of(secretRitual, 3, 32576, 13822),
                Arguments.of(secretRitual, 4, 30289, 13823),
                Arguments.of(sacredBook, 6, 32596, 13829),
                Arguments.of(fatesWhisper, 10, 30833, 4671),
                Arguments.of(new Q00246_PossessorOfAPreciousSoul3(new Quests(), bag), 6, 31741, 7594),
                Arguments.of(new Q00153_DeliverGoods(new Quests(), bag), 1, 30041, 1013),
                Arguments.of(new Q00102_SeaOfSporesFever(new Quests(), bag), 5, 30156, 1134),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 1, 30460, 3141),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 2, 30154, 3143),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 3, 30371, 3145),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 6, 30300, 3150),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 7, 30371, 3146),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 8, 30419, 3152),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 11, 30375, 3154),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 12, 30419, 3155),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 14, 30371, 3147),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 18, 30371, 3158),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 20, 30371, 3160),
                Arguments.of(new Q00218_TestimonyOfLife(new Quests(), bag), 21, 30154, 3142),
                Arguments.of(new Q00299_GatherIngredientsForPie(new Quests(), bag), 4, 30063, 7137),
                Arguments.of(new Q00299_GatherIngredientsForPie(new Quests(), bag), 6, 30466, 7136),
                Arguments.of(new Q00362_BardsMandolin(new Quests(), bag), 3, 30958, 4316),
                Arguments.of(new Q00362_BardsMandolin(new Quests(), bag), 4, 30958, 4316),
                Arguments.of(new Q00362_BardsMandolin(new Quests(), bag), 4, 30957, 4317),
                Arguments.of(new Q00627_HeartInSearchOfPower(new Quests(), bag), 3, 31518, 7170),
                Arguments.of(new Q00627_HeartInSearchOfPower(new Quests(), bag), 4, 31519, 7172));
    }

    @ParameterizedTest(name = "{0}, step {1}: the item {3}")
    @MethodSource
    void giver_shouldGiveTheItemAgain_butOnlyOne(Script script, int step, int giver, int item) {
        try (ScriptPlay play = new ScriptPlay(script)) {
            final Player player = play.player();
            play.startQuest(player, script.getClass().getSimpleName(), step);

            play.talk(player, giver);
            play.talk(player, giver);

            assertThat(bag.content()).containsEntry(item, 1L);
            assertThat(play.stepOf(player, script.getClass().getSimpleName())).isEqualTo(step);
        }
    }

    @Test
    void arnold_shouldNotGiveGoodsAgain_onceTheyAreDelivered() {
        final int arnold = 30041;
        final int silvia = 30003;
        final int cloth = 1014;
        try (ScriptPlay play = new ScriptPlay(new Q00153_DeliverGoods(new Quests(), bag))) {
            final Player player = play.player();
            play.startQuest(player, "Q00153_DeliverGoods", 1);
            play.talk(player, arnold);
            play.talk(player, silvia);

            play.talk(player, arnold);

            assertThat(bag.content()).doesNotContainKey(cloth);
        }
    }

    @Test
    void isael_shouldSendForThePiecesAgain_whenTheSpearIsLost() {
        final int isael = 30655;
        final int grail = 3158;
        final int spear = 3026;
        bag.with(grail, 1);
        try (ScriptPlay play = new ScriptPlay(new Q00218_TestimonyOfLife(new Quests(), bag))) {
            final Player player = play.player();
            play.startQuest(player, "Q00218_TestimonyOfLife", 18);

            play.talk(player, isael);

            assertThat(play.pagesOf(player)).containsExactly("30655-03.html");
            assertThat(play.stepOf(player, "Q00218_TestimonyOfLife")).isEqualTo(15);
            assertThat(bag.content()).doesNotContainKeys(grail, spear);
        }
    }
}

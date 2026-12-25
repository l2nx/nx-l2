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
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00001_LettersOfLove.Q00001_LettersOfLove;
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
import app.l2nx.highfive.scripts.quests.Q00060_GoodWorksReward.Q00060_GoodWorksReward;
import app.l2nx.highfive.scripts.quests.Q00064_CertifiedBerserker.Q00064_CertifiedBerserker;
import app.l2nx.highfive.scripts.quests.Q00101_SwordOfSolidarity.Q00101_SwordOfSolidarity;
import app.l2nx.highfive.scripts.quests.Q00102_SeaOfSporesFever.Q00102_SeaOfSporesFever;
import app.l2nx.highfive.scripts.quests.Q00103_SpiritOfCraftsman.Q00103_SpiritOfCraftsman;
import app.l2nx.highfive.scripts.quests.Q00106_ForgottenTruth.Q00106_ForgottenTruth;
import app.l2nx.highfive.scripts.quests.Q00108_JumbleTumbleDiamondFuss.Q00108_JumbleTumbleDiamondFuss;
import app.l2nx.highfive.scripts.quests.Q00114_ResurrectionOfAnOldManager.Q00114_ResurrectionOfAnOldManager;
import app.l2nx.highfive.scripts.quests.Q00120_PavelsLastResearch.Q00120_PavelsLastResearch;
import app.l2nx.highfive.scripts.quests.Q00124_MeetingTheElroki.Q00124_MeetingTheElroki;
import app.l2nx.highfive.scripts.quests.Q00125_TheNameOfEvil1.Q00125_TheNameOfEvil1;
import app.l2nx.highfive.scripts.quests.Q00126_TheNameOfEvil2.Q00126_TheNameOfEvil2;
import app.l2nx.highfive.scripts.quests.Q00131_BirdInACage.Q00131_BirdInACage;
import app.l2nx.highfive.scripts.quests.Q00134_TempleMissionary.Q00134_TempleMissionary;
import app.l2nx.highfive.scripts.quests.Q00135_TempleExecutor.Q00135_TempleExecutor;
import app.l2nx.highfive.scripts.quests.Q00136_MoreThanMeetsTheEye.Q00136_MoreThanMeetsTheEye;
import app.l2nx.highfive.scripts.quests.Q00138_TempleChampionPart2.Q00138_TempleChampionPart2;
import app.l2nx.highfive.scripts.quests.Q00151_CureForFever.Q00151_CureForFever;
import app.l2nx.highfive.scripts.quests.Q00153_DeliverGoods.Q00153_DeliverGoods;
import app.l2nx.highfive.scripts.quests.Q00166_MassOfDarkness.Q00166_MassOfDarkness;
import app.l2nx.highfive.scripts.quests.Q00171_ActsOfEvil.Q00171_ActsOfEvil;
import app.l2nx.highfive.scripts.quests.Q00174_SupplyCheck.Q00174_SupplyCheck;
import app.l2nx.highfive.scripts.quests.Q00192_SevenSignsSeriesOfDoubt.Q00192_SevenSignsSeriesOfDoubt;
import app.l2nx.highfive.scripts.quests.Q00193_SevenSignsDyingMessage.Q00193_SevenSignsDyingMessage;
import app.l2nx.highfive.scripts.quests.Q00195_SevenSignsSecretRitualOfThePriests.Q00195_SevenSignsSecretRitualOfThePriests;
import app.l2nx.highfive.scripts.quests.Q00197_SevenSignsTheSacredBookOfSeal.Q00197_SevenSignsTheSacredBookOfSeal;
import app.l2nx.highfive.scripts.quests.Q00211_TrialOfTheChallenger.Q00211_TrialOfTheChallenger;
import app.l2nx.highfive.scripts.quests.Q00212_TrialOfDuty.Q00212_TrialOfDuty;
import app.l2nx.highfive.scripts.quests.Q00217_TestimonyOfTrust.Q00217_TestimonyOfTrust;
import app.l2nx.highfive.scripts.quests.Q00218_TestimonyOfLife.Q00218_TestimonyOfLife;
import app.l2nx.highfive.scripts.quests.Q00219_TestimonyOfFate.Q00219_TestimonyOfFate;
import app.l2nx.highfive.scripts.quests.Q00220_TestimonyOfGlory.Q00220_TestimonyOfGlory;
import app.l2nx.highfive.scripts.quests.Q00223_TestOfTheChampion.Q00223_TestOfTheChampion;
import app.l2nx.highfive.scripts.quests.Q00224_TestOfSagittarius.Q00224_TestOfSagittarius;
import app.l2nx.highfive.scripts.quests.Q00225_TestOfTheSearcher.Q00225_TestOfTheSearcher;
import app.l2nx.highfive.scripts.quests.Q00226_TestOfTheHealer.Q00226_TestOfTheHealer;
import app.l2nx.highfive.scripts.quests.Q00227_TestOfTheReformer.Q00227_TestOfTheReformer;
import app.l2nx.highfive.scripts.quests.Q00229_TestOfWitchcraft.Q00229_TestOfWitchcraft;
import app.l2nx.highfive.scripts.quests.Q00232_TestOfTheLord.Q00232_TestOfTheLord;
import app.l2nx.highfive.scripts.quests.Q00234_FatesWhisper.Q00234_FatesWhisper;
import app.l2nx.highfive.scripts.quests.Q00246_PossessorOfAPreciousSoul3.Q00246_PossessorOfAPreciousSoul3;
import app.l2nx.highfive.scripts.quests.Q00299_GatherIngredientsForPie.Q00299_GatherIngredientsForPie;
import app.l2nx.highfive.scripts.quests.Q00334_TheWishingPotion.Q00334_TheWishingPotion;
import app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter.Q00335_TheSongOfTheHunter;
import app.l2nx.highfive.scripts.quests.Q00336_CoinsOfMagic.Q00336_CoinsOfMagic;
import app.l2nx.highfive.scripts.quests.Q00337_AudienceWithTheLandDragon.Q00337_AudienceWithTheLandDragon;
import app.l2nx.highfive.scripts.quests.Q00345_MethodToRaiseTheDead.Q00345_MethodToRaiseTheDead;
import app.l2nx.highfive.scripts.quests.Q00348_AnArrogantSearch.Q00348_AnArrogantSearch;
import app.l2nx.highfive.scripts.quests.Q00362_BardsMandolin.Q00362_BardsMandolin;
import app.l2nx.highfive.scripts.quests.Q00407_PathOfTheElvenScout.Q00407_PathOfTheElvenScout;
import app.l2nx.highfive.scripts.quests.Q00415_PathOfTheOrcMonk.Q00415_PathOfTheOrcMonk;
import app.l2nx.highfive.scripts.quests.Q00417_PathOfTheScavenger.Q00417_PathOfTheScavenger;
import app.l2nx.highfive.scripts.quests.Q00420_LittleWing.Q00420_LittleWing;
import app.l2nx.highfive.scripts.quests.Q00422_RepentYourSins.Q00422_RepentYourSins;
import app.l2nx.highfive.scripts.quests.Q00464_Oath.Q00464_Oath;
import app.l2nx.highfive.scripts.quests.Q00604_DaimonTheWhiteEyedPart2.Q00604_DaimonTheWhiteEyedPart2;
import app.l2nx.highfive.scripts.quests.Q00610_MagicalPowerOfWaterPart2.Q00610_MagicalPowerOfWaterPart2;
import app.l2nx.highfive.scripts.quests.Q00616_MagicalPowerOfFirePart2.Q00616_MagicalPowerOfFirePart2;
import app.l2nx.highfive.scripts.quests.Q00620_FourGoblets.Q00620_FourGoblets;
import app.l2nx.highfive.scripts.quests.Q00625_TheFinestIngredientsPart2.Q00625_TheFinestIngredientsPart2;
import app.l2nx.highfive.scripts.quests.Q00627_HeartInSearchOfPower.Q00627_HeartInSearchOfPower;
import app.l2nx.highfive.scripts.quests.Q10288_SecretMission.Q10288_SecretMission;
import app.l2nx.highfive.scripts.quests.altar.OfferingCourse;
import app.l2nx.highfive.scripts.quests.altar.SoulAltarCourse;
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
        final Script challenger =
                new Q00211_TrialOfTheChallenger(new Quests(), bag, mock(Spawns.class), ScriptPlay.timers());
        final Script duty = new Q00212_TrialOfDuty(new Quests(), bag, mock(Spawns.class), ScriptPlay.timers());
        final Script trust = new Q00217_TestimonyOfTrust(new Quests(), bag, mock(Spawns.class), ScriptPlay.timers());
        final Script fate = new Q00219_TestimonyOfFate(new Quests(), bag, mock(Spawns.class), ScriptPlay.timers());
        final Script champion = new Q00223_TestOfTheChampion(
                new Quests(), bag, ScriptPlay.timers(), mock(Spawns.class), mock(NpcAi.class));
        final Script sagittarius =
                new Q00224_TestOfSagittarius(new Quests(), bag, ScriptPlay.timers(), mock(Spawns.class));
        final Script glory = new Q00220_TestimonyOfGlory(
                new Quests(), bag, mock(Spawns.class), mock(NpcAi.class), ScriptPlay.timers(), mock(Speech.class));
        final Script searcher = new Q00225_TestOfTheSearcher(
                new Quests(), bag, mock(Spawns.class), mock(NpcAi.class), ScriptPlay.timers());
        final Script healer = new Q00226_TestOfTheHealer(
                new Quests(), bag, mock(Spawns.class), mock(NpcAi.class), ScriptPlay.timers());
        final Script goodWork = new Q00060_GoodWorksReward(
                new Quests(), bag, mock(Spawns.class), ScriptPlay.timers(), mock(NpcAi.class), mock(Speech.class));
        final Script reformer = new Q00227_TestOfTheReformer(
                new Quests(),
                bag,
                mock(Spawns.class),
                ScriptPlay.timers(),
                mock(NpcAi.class),
                mock(Movements.class),
                mock(Speech.class));
        final Script witchcraft = new Q00229_TestOfWitchcraft(
                new Quests(), bag, mock(Spawns.class), ScriptPlay.timers(), mock(Speech.class));
        final Script lord = new Q00232_TestOfTheLord(new Quests(), bag, mock(Spawns.class), ScriptPlay.timers());
        final Script oldManager = new Q00114_ResurrectionOfAnOldManager(
                new Quests(), bag, mock(Spawns.class), ScriptPlay.timers(), mock(NpcAi.class), mock(Speech.class));
        final Script research = new Q00120_PavelsLastResearch(new Quests(), bag, mock(Casting.class));
        final Script firstEvil = new Q00125_TheNameOfEvil1(new Quests(), bag);
        final Script secondEvil = new Q00126_TheNameOfEvil2(new Quests(), bag);
        final Script secretMission = new Q10288_SecretMission(new Quests(), bag, mock(Movements.class));
        final Script letters = new Q00001_LettersOfLove(new Quests(), bag);
        final OfferingCourse offerings =
                new OfferingCourse(new Quests(), bag, mock(Spawns.class), mock(Speech.class), ScriptPlay.timers());
        final Script daimon = new Q00604_DaimonTheWhiteEyedPart2(offerings);
        final Script bumbalump = new Q00625_TheFinestIngredientsPart2(offerings);
        final SoulAltarCourse souls = new SoulAltarCourse(
                new Quests(), bag, mock(Spawns.class), mock(Speech.class), ScriptPlay.timers(), ScriptPlay.dates());
        final Script arrogantSearch = new Q00348_AnArrogantSearch(
                new Quests(), bag, mock(Spawns.class), ScriptPlay.timers(), mock(Speech.class));
        final Script audience = new Q00337_AudienceWithTheLandDragon(
                new Quests(), bag, mock(Spawns.class), ScriptPlay.timers(), mock(NpcAi.class));
        final Script littleWing = new Q00420_LittleWing(new Quests(), bag, mock(Speech.class));
        final Script wishingPotion = new Q00334_TheWishingPotion(
                new Quests(), bag, mock(Spawns.class), ScriptPlay.timers(), mock(Speech.class));
        final Script songOfTheHunter = new Q00335_TheSongOfTheHunter(
                new Quests(), bag, mock(Spawns.class), mock(Speech.class), ScriptPlay.timers());
        final Script berserker = new Q00064_CertifiedBerserker(
                new Quests(), bag, mock(Spawns.class), ScriptPlay.timers(), mock(Speech.class));
        final Script solidarity = new Q00101_SwordOfSolidarity(new Quests(), bag);
        final Script craftsman = new Q00103_SpiritOfCraftsman(new Quests(), bag);
        final Script truth = new Q00106_ForgottenTruth(new Quests(), bag);
        final Script diamond = new Q00108_JumbleTumbleDiamondFuss(new Quests(), bag);
        final Script scout = new Q00407_PathOfTheElvenScout(new Quests(), bag);
        final Script monk = new Q00415_PathOfTheOrcMonk(new Quests(), bag);
        final Script scavenger =
                new Q00417_PathOfTheScavenger(new Quests(), bag, mock(Spawns.class), ScriptPlay.timers());
        return List.of(
                Arguments.of(letters, 1, 30048, 687),
                Arguments.of(letters, 2, 30006, 688),
                Arguments.of(letters, 3, 30048, 1079),
                Arguments.of(berserker, 14, 32215, 9759),
                Arguments.of(solidarity, 1, 30008, 796),
                Arguments.of(solidarity, 4, 30283, 742),
                Arguments.of(craftsman, 1, 30307, 968),
                Arguments.of(craftsman, 2, 30132, 969),
                Arguments.of(craftsman, 3, 30144, 970),
                Arguments.of(craftsman, 5, 30144, 971),
                Arguments.of(craftsman, 6, 30132, 972),
                Arguments.of(craftsman, 8, 30132, 974),
                Arguments.of(truth, 1, 30358, 984),
                Arguments.of(truth, 4, 30133, 988),
                Arguments.of(diamond, 1, 30523, 1559),
                Arguments.of(diamond, 2, 30516, 1560),
                Arguments.of(diamond, 3, 30555, 1561),
                Arguments.of(diamond, 4, 30529, 1562),
                Arguments.of(diamond, 7, 30526, 1566),
                Arguments.of(diamond, 8, 30523, 1567),
                Arguments.of(diamond, 9, 30526, 1568),
                Arguments.of(diamond, 10, 30521, 1569),
                Arguments.of(scout, 7, 30426, 1215),
                Arguments.of(monk, 9, 30587, 1605),
                Arguments.of(monk, 10, 30501, 1606),
                Arguments.of(scavenger, 9, 30556, 1657),
                Arguments.of(scavenger, 10, 30316, 1644),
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
                Arguments.of(challenger, 3, 30644, 2628),
                Arguments.of(duty, 7, 30654, 2636),
                Arguments.of(duty, 8, 30654, 2636),
                Arguments.of(duty, 7, 30654, 2639),
                Arguments.of(duty, 8, 30654, 2639),
                Arguments.of(duty, 13, 30655, 2640),
                Arguments.of(duty, 16, 30116, 2642),
                Arguments.of(duty, 17, 30311, 2646),
                Arguments.of(duty, 18, 30116, 2634),
                Arguments.of(trust, 1, 30191, 2735),
                Arguments.of(trust, 1, 30191, 2736),
                Arguments.of(trust, 2, 30191, 2736),
                Arguments.of(trust, 3, 30191, 2736),
                Arguments.of(trust, 4, 30191, 2736),
                Arguments.of(trust, 4, 30154, 2741),
                Arguments.of(trust, 5, 30154, 2741),
                Arguments.of(trust, 6, 30154, 2741),
                Arguments.of(trust, 7, 30154, 2741),
                Arguments.of(trust, 8, 30154, 2741),
                Arguments.of(trust, 9, 30154, 2741),
                Arguments.of(trust, 5, 30358, 2748),
                Arguments.of(trust, 9, 30358, 2740),
                Arguments.of(trust, 10, 30191, 2739),
                Arguments.of(trust, 11, 30191, 2739),
                Arguments.of(trust, 12, 30657, 2738),
                Arguments.of(trust, 12, 30657, 2737),
                Arguments.of(trust, 13, 30657, 2737),
                Arguments.of(trust, 14, 30657, 2737),
                Arguments.of(trust, 15, 30657, 2737),
                Arguments.of(trust, 16, 30657, 2737),
                Arguments.of(trust, 17, 30657, 2737),
                Arguments.of(trust, 13, 30565, 2757),
                Arguments.of(trust, 17, 30565, 2743),
                Arguments.of(trust, 18, 30565, 2743),
                Arguments.of(trust, 19, 30565, 2743),
                Arguments.of(trust, 20, 30565, 2743),
                Arguments.of(trust, 21, 30565, 2743),
                Arguments.of(trust, 22, 30565, 2743),
                Arguments.of(trust, 18, 30531, 2759),
                Arguments.of(trust, 22, 30531, 2742),
                Arguments.of(trust, 23, 30191, 2744),
                Arguments.of(fate, 1, 30476, 3173),
                Arguments.of(fate, 5, 30614, 3176),
                Arguments.of(fate, 8, 30463, 3183),
                Arguments.of(fate, 9, 30614, 3184),
                Arguments.of(fate, 11, 30476, 3185),
                Arguments.of(fate, 12, 30114, 3186),
                Arguments.of(fate, 13, 30210, 3187),
                Arguments.of(fate, 15, 30476, 3189),
                Arguments.of(fate, 16, 30358, 3191),
                Arguments.of(fate, 18, 30419, 3202),
                Arguments.of(champion, 1, 30624, 3277),
                Arguments.of(champion, 4, 30625, 3278),
                Arguments.of(champion, 5, 30624, 3280),
                Arguments.of(champion, 8, 30093, 3282),
                Arguments.of(champion, 9, 30624, 3283),
                Arguments.of(champion, 14, 30196, 3286),
                Arguments.of(sagittarius, 1, 30702, 3294),
                Arguments.of(sagittarius, 2, 30626, 3295),
                Arguments.of(sagittarius, 5, 30626, 3296),
                Arguments.of(sagittarius, 9, 30626, 3297),
                Arguments.of(glory, 3, 30514, 3208),
                Arguments.of(glory, 8, 30642, 3220),
                Arguments.of(glory, 11, 30571, 3237),
                Arguments.of(searcher, 1, 30690, 2784),
                Arguments.of(searcher, 2, 30291, 2785),
                Arguments.of(searcher, 7, 30728, 2790),
                Arguments.of(searcher, 7, 30728, 2791),
                Arguments.of(searcher, 8, 30291, 2793),
                Arguments.of(searcher, 9, 30729, 2795),
                Arguments.of(searcher, 12, 30420, 2798),
                Arguments.of(searcher, 13, 30729, 2799),
                Arguments.of(searcher, 19, 30291, 2808),
                Arguments.of(healer, 7, 30658, 2812),
                Arguments.of(healer, 8, 30660, 2814),
                Arguments.of(healer, 22, 30665, 2811),
                Arguments.of(goodWork, 3, 32487, 10867),
                Arguments.of(goodWork, 4, 32487, 10867),
                Arguments.of(reformer, 1, 30118, 2822),
                Arguments.of(reformer, 2, 30118, 2822),
                Arguments.of(reformer, 3, 30118, 2822),
                Arguments.of(reformer, 4, 30118, 2823),
                Arguments.of(reformer, 5, 30666, 2824),
                Arguments.of(reformer, 11, 30666, 2825),
                Arguments.of(reformer, 12, 30666, 2825),
                Arguments.of(reformer, 13, 30666, 2825),
                Arguments.of(reformer, 11, 30666, 5567),
                Arguments.of(reformer, 12, 30666, 5567),
                Arguments.of(reformer, 13, 30666, 5567),
                Arguments.of(reformer, 14, 30666, 5567),
                Arguments.of(reformer, 15, 30666, 5567),
                Arguments.of(reformer, 16, 30666, 5567),
                Arguments.of(reformer, 11, 30666, 5568),
                Arguments.of(reformer, 12, 30666, 5568),
                Arguments.of(reformer, 13, 30666, 5568),
                Arguments.of(reformer, 14, 30666, 5568),
                Arguments.of(reformer, 15, 30666, 5568),
                Arguments.of(reformer, 16, 30666, 5568),
                Arguments.of(reformer, 17, 30666, 5568),
                Arguments.of(reformer, 10, 30668, 2827),
                Arguments.of(reformer, 11, 30668, 2827),
                Arguments.of(reformer, 12, 30668, 2827),
                Arguments.of(reformer, 13, 30668, 2827),
                Arguments.of(reformer, 14, 30668, 2827),
                Arguments.of(reformer, 15, 30668, 2827),
                Arguments.of(reformer, 16, 30668, 2827),
                Arguments.of(reformer, 17, 30668, 2827),
                Arguments.of(reformer, 18, 30668, 2827),
                Arguments.of(reformer, 19, 30668, 2827),
                Arguments.of(reformer, 20, 30668, 2827),
                Arguments.of(reformer, 14, 30669, 3037),
                Arguments.of(reformer, 15, 30669, 3037),
                Arguments.of(reformer, 16, 30669, 3037),
                Arguments.of(reformer, 17, 30669, 3037),
                Arguments.of(reformer, 18, 30669, 3037),
                Arguments.of(reformer, 19, 30669, 3037),
                Arguments.of(reformer, 20, 30669, 3037),
                Arguments.of(reformer, 17, 30670, 2828),
                Arguments.of(reformer, 18, 30670, 2828),
                Arguments.of(reformer, 19, 30670, 2828),
                Arguments.of(reformer, 20, 30670, 2828),
                Arguments.of(reformer, 18, 30667, 2829),
                Arguments.of(reformer, 19, 30667, 2829),
                Arguments.of(reformer, 20, 30667, 2830),
                Arguments.of(witchcraft, 1, 30630, 3308),
                Arguments.of(witchcraft, 2, 30098, 3309),
                Arguments.of(witchcraft, 3, 30098, 3309),
                Arguments.of(witchcraft, 7, 30110, 3332),
                Arguments.of(witchcraft, 8, 30110, 3332),
                Arguments.of(witchcraft, 9, 30110, 3332),
                Arguments.of(lord, 3, 30565, 3412),
                Arguments.of(oldManager, 14, 32050, 8287),
                Arguments.of(oldManager, 17, 32041, 8090),
                Arguments.of(oldManager, 21, 32041, 8288),
                Arguments.of(research, 6, 32046, 8290),
                Arguments.of(research, 23, 32046, 8291),
                Arguments.of(research, 25, 32047, 8292),
                Arguments.of(firstEvil, 2, 32114, 8782),
                Arguments.of(firstEvil, 3, 32114, 8782),
                Arguments.of(firstEvil, 4, 32114, 8782),
                Arguments.of(firstEvil, 5, 32114, 8782),
                Arguments.of(firstEvil, 6, 32114, 8782),
                Arguments.of(firstEvil, 7, 32114, 8782),
                Arguments.of(firstEvil, 8, 32121, 8781),
                Arguments.of(secondEvil, 18, 32122, 8783),
                Arguments.of(secondEvil, 19, 32122, 8783),
                Arguments.of(secretMission, 1, 31350, 15529),
                Arguments.of(secretMission, 2, 31350, 15529),
                Arguments.of(new Q00246_PossessorOfAPreciousSoul3(new Quests(), bag), 6, 31741, 7594),
                Arguments.of(new Q00153_DeliverGoods(new Quests(), bag), 1, 30041, 1013),
                Arguments.of(new Q00102_SeaOfSporesFever(new Quests(), bag), 5, 30156, 1134),
                Arguments.of(new Q00464_Oath(new Quests(), bag, mock(Drops.class)), 1, 32596, 15538),
                Arguments.of(new Q00464_Oath(new Quests(), bag, mock(Drops.class)), 2, 32596, 15539),
                Arguments.of(new Q00464_Oath(new Quests(), bag, mock(Drops.class)), 9, 32596, 15539),
                Arguments.of(new Q00620_FourGoblets(new Quests(), bag, mock(Movements.class)), 2, 31453, 7262),
                Arguments.of(daimon, 1, 31683, 7193),
                Arguments.of(daimon, 2, 31683, 7193),
                Arguments.of(bumbalump, 1, 31521, 7209),
                Arguments.of(bumbalump, 2, 31521, 7209),
                Arguments.of(new Q00610_MagicalPowerOfWaterPart2(souls), 1, 31372, 7238),
                Arguments.of(new Q00616_MagicalPowerOfFirePart2(souls), 1, 31379, 7243),
                Arguments.of(arrogantSearch, 5, 30864, 4288),
                Arguments.of(arrogantSearch, 5, 30864, 4289),
                Arguments.of(arrogantSearch, 5, 30864, 4290),
                Arguments.of(arrogantSearch, 24, 30864, 4294),
                Arguments.of(arrogantSearch, 25, 30864, 4294),
                Arguments.of(new Q00336_CoinsOfMagic(new Quests(), bag), 4, 30232, 3815),
                Arguments.of(new Q00336_CoinsOfMagic(new Quests(), bag), 8, 30232, 3815),
                Arguments.of(new Q00336_CoinsOfMagic(new Quests(), bag), 9, 30232, 3814),
                Arguments.of(new Q00336_CoinsOfMagic(new Quests(), bag), 10, 30232, 3814),
                Arguments.of(new Q00336_CoinsOfMagic(new Quests(), bag), 11, 30232, 3813),
                Arguments.of(audience, 1, 30753, 3852),
                Arguments.of(audience, 2, 30753, 3852),
                Arguments.of(audience, 3, 30753, 3890),
                Arguments.of(wishingPotion, 1, 30738, 3678),
                Arguments.of(wishingPotion, 2, 30738, 3678),
                Arguments.of(wishingPotion, 3, 30738, 3680),
                Arguments.of(wishingPotion, 3, 30738, 3681),
                Arguments.of(wishingPotion, 4, 30738, 3680),
                Arguments.of(wishingPotion, 4, 30738, 3681),
                Arguments.of(wishingPotion, 5, 30738, 3682),
                Arguments.of(songOfTheHunter, 1, 30744, 3695),
                Arguments.of(songOfTheHunter, 2, 30744, 3692),
                Arguments.of(songOfTheHunter, 3, 30744, 3693),
                Arguments.of(littleWing, 2, 30610, 3818),
                Arguments.of(littleWing, 6, 30748, 3822),
                Arguments.of(littleWing, 6, 30749, 3824),
                Arguments.of(littleWing, 6, 30750, 3826),
                Arguments.of(littleWing, 6, 30751, 3828),
                Arguments.of(littleWing, 6, 30752, 3830),
                Arguments.of(littleWing, 7, 30748, 3823),
                Arguments.of(littleWing, 7, 30749, 3825),
                Arguments.of(littleWing, 7, 30750, 3827),
                Arguments.of(littleWing, 7, 30751, 3829),
                Arguments.of(littleWing, 7, 30752, 3831),
                Arguments.of(new Q00422_RepentYourSins(new Quests(), bag), 15, 30300, 4330),
                Arguments.of(
                        new Q00171_ActsOfEvil(
                                new Quests(),
                                bag,
                                mock(Spawns.class),
                                ScriptPlay.timers(),
                                mock(Speech.class),
                                mock(NpcAi.class)),
                        3,
                        30420,
                        4240),
                Arguments.of(
                        new Q00171_ActsOfEvil(
                                new Quests(),
                                bag,
                                mock(Spawns.class),
                                ScriptPlay.timers(),
                                mock(Speech.class),
                                mock(NpcAi.class)),
                        9,
                        30437,
                        4247),
                Arguments.of(
                        new Q00171_ActsOfEvil(
                                new Quests(),
                                bag,
                                mock(Spawns.class),
                                ScriptPlay.timers(),
                                mock(Speech.class),
                                mock(NpcAi.class)),
                        9,
                        30437,
                        4248),
                Arguments.of(
                        new Q00134_TempleMissionary(new Quests(), bag, mock(Spawns.class), ScriptPlay.timers()),
                        5,
                        31418,
                        10338),
                Arguments.of(new Q00135_TempleExecutor(new Quests(), bag), 5, 30291, 10333),
                Arguments.of(new Q00136_MoreThanMeetsTheEye(new Quests(), bag), 5, 30701, 9786),
                Arguments.of(new Q00136_MoreThanMeetsTheEye(new Quests(), bag), 6, 30832, 9788),
                Arguments.of(new Q00136_MoreThanMeetsTheEye(new Quests(), bag), 9, 30464, 9790),
                Arguments.of(new Q00345_MethodToRaiseTheDead(new Quests(), bag), 3, 30912, 4281),
                Arguments.of(new Q00151_CureForFever(new Quests(), bag), 3, 30032, 704),
                Arguments.of(new Q00166_MassOfDarkness(new Quests(), bag), 1, 30130, 1088),
                Arguments.of(new Q00166_MassOfDarkness(new Quests(), bag), 2, 30130, 1088),
                Arguments.of(new Q00166_MassOfDarkness(new Quests(), bag), 2, 30135, 1089),
                Arguments.of(new Q00166_MassOfDarkness(new Quests(), bag), 2, 30139, 1090),
                Arguments.of(new Q00166_MassOfDarkness(new Quests(), bag), 2, 30143, 1091),
                Arguments.of(new Q00174_SupplyCheck(new Quests(), bag), 2, 32170, 9792),
                Arguments.of(new Q00174_SupplyCheck(new Quests(), bag), 4, 32167, 9793),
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

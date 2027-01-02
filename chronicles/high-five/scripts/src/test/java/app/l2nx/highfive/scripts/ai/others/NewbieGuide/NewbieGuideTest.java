/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.NewbieGuide;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.io.File;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NewbieGuideTest {
    private static final Map<Integer, Race> GUIDES = Map.of(
            30598, Race.HUMAN,
            30599, Race.ELF,
            30600, Race.DARK_ELF,
            30601, Race.DWARF,
            30602, Race.ORC,
            32135, Race.KAMAEL);
    private static final int HUMAN_GUIDE = 30598;
    private static final int GUIDE_OF_GLUDIN = 31076;
    private static final int ADENA = 57;
    private static final int SOULSHOT = 5789;
    private static final int SPIRITSHOT = 5790;
    private static final int SCROLL = 8594;
    private static final int WEAPON_COUPON = 7832;
    private static final int ACCESSORY_COUPON = 7833;
    private static final CharacterValue ERRANDS = CharacterValue.named("NewbieGuide", "errands");
    private static final CharacterValue FIRST_GIFT = CharacterValue.named("NewbieGuide", "firstGift");
    private static final NpcStringId LINE = NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE;

    /** A link to a page that is not there would be refused here. */
    private static final String[] FOLDER = new File("data/scripts/ai/others/NewbieGuide").list();

    private final Bag bag = new Bag();
    private final Quests quests = mock(Quests.class);
    private final Casting casting = mock(Casting.class);
    private final Movements movements = mock(Movements.class);
    private final Multisells multisells = mock(Multisells.class);
    private final QuestState tutorial = mock(QuestState.class);
    private MockedStatic<Radar> radar;
    private ScriptPlay play;
    private Player novice;
    private int step;

    @BeforeEach
    void setUp() {
        radar = mockStatic(Radar.class);
        play = new ScriptPlay(new NewbieGuide(bag, quests, casting, movements, multisells), FOLDER);
        novice = play.player();
        is(Race.HUMAN, PlayerClass.FIGHTER, 1);
        doReturn(tutorial).when(novice).getQuestState("Q00255_Tutorial");
        when(tutorial.getMemoStateEx(1)).thenAnswer(_ -> step);
        doAnswer(call -> step = call.getArgument(1)).when(tutorial).setMemoStateEx(eq(1), anyInt());
    }

    @AfterEach
    void tearDown() {
        play.close();
        radar.close();
    }

    private void is(Race race, PlayerClass of, int level) {
        when(novice.getRace()).thenReturn(race);
        when(novice.getPlayerClass()).thenReturn(of);
        when(novice.isMageClass()).thenReturn(of.isMage());
        when(novice.getLevel()).thenReturn(level);
    }

    private Npc guide(int npcId) {
        final Npc guide = play.npc(npcId);
        when(guide.getRace()).thenReturn(GUIDES.getOrDefault(npcId, Race.HUMAN));
        return guide;
    }

    private void talk(int guide) {
        play.firstTalk(novice, guide(guide));
    }

    private void click(int guide, String link) {
        play.click(novice, guide(guide), link);
    }

    private void remember(long errands) {
        WorldLoopExtension.runInPass(() -> ERRANDS.set(novice, errands));
    }

    private long errands() {
        return WorldLoopExtension.callInPass(() -> ERRANDS.of(novice));
    }

    private void hasHadTheGift() {
        WorldLoopExtension.runInPass(() -> FIRST_GIFT.set(novice, 1));
    }

    private void assertPages(String... pages) {
        assertThat(play.pagesOf(novice)).containsExactly(pages).isSubsetOf(FOLDER);
    }

    @Nested
    class TheFirstGift {
        @ParameterizedTest(name = "{0} of level {1}: {3} of {2}")
        @CsvSource({
            "FIGHTER, 1, 5789, 200, tutorial_voice_026, 68",
            "FIGHTER, 2, 5789, 200, tutorial_voice_026, 0",
            "MAGE, 1, 5790, 100, tutorial_voice_027, 68",
            "ORC_MAGE, 1, 5789, 200, tutorial_voice_026, 68",
            "DARK_MAGE, 7, 5790, 100, tutorial_voice_027, 0"
        })
        void guide_shouldWelcomeANewcomerOnce(
                PlayerClass of, int level, int shot, long count, String voice, long experience) {
            is(Race.HUMAN, of, level);

            talk(HUMAN_GUIDE);
            step = 0;
            talk(HUMAN_GUIDE);

            assertThat(bag.content()).isEqualTo(Map.of(shot, count, SCROLL, 2L));
            verify(novice).tell(new SoundPlayed(voice));
            verify(quests).rewardExperience(novice, experience, 50);
            verifyNoMoreInteractions(quests);
            verify(tutorial).setMemoStateEx(1, 5);
        }

        @Test
        void guide_shouldGiveNothing_whenTheTutorialIsFurther() {
            step = 5;

            talk(HUMAN_GUIDE);

            assertThat(bag.content()).isEmpty();
            assertPages("newbie-guide-07a.htm");
        }

        @ParameterizedTest
        @ValueSource(ints = {HUMAN_GUIDE, GUIDE_OF_GLUDIN})
        void guide_shouldNotAnswer_whoIsNotInTheTutorial(int guide) {
            doReturn(null).when(novice).getQuestState("Q00255_Tutorial");

            talk(guide);

            assertPages();
            assertThat(bag.content()).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(ints = {GUIDE_OF_GLUDIN, 31077, 32327})
        void guideOfATown_shouldOnlyOpenTheirPage(int guide) {
            talk(guide);

            assertPages(guide + ".htm");
            assertThat(bag.content()).isEmpty();
        }
    }

    @Nested
    class TheErrands {
        /** The gifts of the first talk are left out of the payment. */
        @ParameterizedTest(name = "level {0}, first {1}, errands {2}: {3}, paid {4}")
        @CsvSource({
            "1, true, 0, 01a, 0, 0, 0, 0",
            "5, true, 0, 01a, 0, 0, 0, 0",
            "2, true, 1, 02, 1240, 5970, 239, 11",
            "3, true, 1, 02, 1186, 5675, 227, 11",
            "4, true, 1, 02, 1041, 4870, 195, 11",
            "5, true, 1, 02, 695, 3154, 127, 11",
            "5, true, 11, 02, 0, 0, 0, 11",
            "6, true, 1, 03, 0, 0, 0, 1",
            "9, true, 1000, 03, 0, 0, 0, 1000",
            "6, true, 100, 04a, 0, 0, 0, 100",
            "6, true, 1100, 05a, 12928, 42191, 1753, 11100",
            "9, true, 1111, 05a, 5563, 16851, 711, 11111",
            "10, true, 111111, 06, 0, 0, 0, 111111",
            "18, true, 0, 06, 0, 0, 0, 0",
            "1, false, 0, 07a, 0, 0, 0, 0",
            "5, false, 100, 07a, 0, 0, 0, 100",
            "1, false, 1, 08, 1240, 5970, 239, 11",
            "5, false, 1, 08, 695, 3154, 127, 11",
            "5, false, 11, 08, 0, 0, 0, 11",
            "6, false, 11, 08, 0, 0, 0, 11",
            "9, false, 1011, 08, 0, 0, 0, 1011",
            "6, false, 111, 09a, 0, 0, 0, 111",
            "6, false, 1100, 10a, 12928, 42191, 1753, 11100",
            "7, false, 1100, 10a, 11567, 36942, 1541, 11100",
            "8, false, 1100, 10a, 9290, 28806, 1207, 11100",
            "9, false, 1100, 10a, 5563, 16851, 711, 11100",
            "9, false, 11100, 09g, 0, 0, 0, 11100",
            "10, false, 11100, 10a, 0, 0, 0, 11100",
            "14, false, 0, 10a, 0, 0, 0, 0",
            "10, false, 100000, 11a, 43054, 206101, 9227, 1100000",
            "11, false, 100000, 11a, 38180, 183128, 8242, 1100000",
            "12, false, 100000, 11a, 31752, 152653, 6914, 1100000",
            "13, false, 100000, 11a, 23468, 113137, 5161, 1100000",
            "14, false, 100000, 11a, 13002, 62876, 2891, 1100000",
            "14, false, 1100000, 15, 0, 0, 0, 1100000",
            "15, false, 1100000, 11a, 0, 0, 0, 1100000",
            "17, false, 0, 11a, 0, 0, 0, 0",
            "15, false, 10000000, 12, 13648, 285670, 58155, 110000000",
            "16, false, 10000000, 12, 10018, 208133, 42237, 110000000",
            "17, false, 10000000, 12, 22996, 113712, 5518, 110000000",
            "17, false, 110000000, 13, 0, 0, 0, 110000000",
            "18, false, 10000000, 14, 0, 0, 0, 10000000"
        })
        void guide_shouldPayWhatIsDone_andSendToTheNext(
                int level, boolean first, long before, String page, long adena, long experience, int sp, long after) {
            is(Race.HUMAN, PlayerClass.FIGHTER, level);
            remember(before);
            if (!first) {
                hasHadTheGift();
            }

            talk(HUMAN_GUIDE);

            assertPages("newbie-guide-" + page + ".htm");
            assertThat(bag.count(novice, ADENA)).isEqualTo(adena);
            assertThat(errands()).isEqualTo(after);
            if (adena > 0) {
                verify(quests).rewardExperience(novice, experience, sp);
            } else {
                verify(quests, atLeast(0)).rewardExperience(eq(novice), anyLong(), eq(50));
            }
            if (!first && (adena == 0)) {
                verifyNoInteractions(quests);
            }
        }

        @Test
        void errand_shouldBePaidOnce() {
            is(Race.HUMAN, PlayerClass.FIGHTER, 3);
            WorldLoopExtension.runInPass(() -> NewbieGuide.finishErrand(novice, 1, LINE));

            talk(HUMAN_GUIDE);
            talk(HUMAN_GUIDE);

            assertThat(bag.count(novice, ADENA)).isEqualTo(1186);
            assertPages("newbie-guide-02.htm", "newbie-guide-08.htm");
        }

        @ParameterizedTest(name = "{0} at level 18: {1}")
        @CsvSource({"FIGHTER, 14", "WARRIOR, 13", "GLADIATOR, 14"})
        void guide_shouldSayGoodbye_byTheClassTransfer(PlayerClass of, String page) {
            is(Race.HUMAN, of, 18);
            hasHadTheGift();

            talk(HUMAN_GUIDE);

            assertPages("newbie-guide-" + page + ".htm");
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "30598, a, -84436, 242793, -3729, -82236, 241573, -3728, -84057, 242832, -3729",
            "30599, b, 42978, 49115, 2994, 42812, 51138, -2996, 45859, 50827, -3058",
            "30600, c, 25790, 10844, -3727, 7644, 18048, -4377, 11258, 14431, -4242",
            "30602, d, -47360, -113791, -237, -46802, -114011, -112, -45863, -112621, -200",
            "30601, e, 112656, -174864, -611, 116103, -178407, -948, 116268, -177524, -914",
            "32135, f, -119378, 49242, 22, -119378, 49242, 22, -125872, 38208, 1251"
        })
        void guide_shouldNameSomebodyOfTheirVillage(
                int guide, String letter, int x1, int y1, int z1, int x2, int y2, int z2, int x3, int y3, int z3) {
            hasHadTheGift();
            talk(guide);
            radar.verify(() -> Radar.mark(novice, x1, y1, z1));

            is(Race.HUMAN, PlayerClass.FIGHTER, 6);
            remember(100);
            radar.clearInvocations();
            talk(guide);
            radar.verify(() -> Radar.mark(novice, x2, y2, z2));

            is(Race.HUMAN, PlayerClass.FIGHTER, 15);
            talk(guide);
            radar.verify(() -> Radar.mark(novice, x3, y3, z3));

            assertPages(
                    "newbie-guide-07" + letter + ".htm",
                    "newbie-guide-09" + letter + ".htm",
                    "newbie-guide-11" + letter + ".htm");
        }

        @ParameterizedTest(name = "{0}, {1}: {2}")
        @CsvSource({
            "HUMAN, FIGHTER, a, -71384, 258304, -3109",
            "HUMAN, MAGE, b, -91008, 248016, -3568",
            "ELF, ELVEN_FIGHTER, c, 47595, 51569, -2996",
            "ELF, ELVEN_MAGE, c, 47595, 51569, -2996",
            "DARK_ELF, DARK_FIGHTER, d, 10580, 17574, -4554",
            "DARK_ELF, DARK_MAGE, e, 10775, 14190, -4242",
            "ORC, ORC_MAGE, f, -46808, -113184, -112",
            "DWARF, DWARVEN_FIGHTER, g, 115717, -183488, -1483",
            "KAMAEL, MALE_SOLDIER, h, -118080, 42835, 720"
        })
        void guide_shouldNameTheOneWhoKnowsOfTheWeaponOfTheRace(
                Race race, PlayerClass of, String letter, int x, int y, int z) {
            is(race, of, 6);
            remember(1100);

            talk(HUMAN_GUIDE);

            assertPages("newbie-guide-05" + letter + ".htm");
            radar.verify(() -> Radar.mark(novice, x, y, z));
        }

        @Test
        void finishErrand_shouldCountItOnce_andShowTheLine() {
            WorldLoopExtension.runInPass(() -> {
                NewbieGuide.finishErrand(novice, NewbieGuide.ERRAND_FOR_SHOTS, LINE);
                NewbieGuide.finishErrand(novice, NewbieGuide.ERRAND_FOR_SHOTS, LINE);
                NewbieGuide.finishErrand(novice, 1, LINE);
            });

            assertThat(errands()).isEqualTo(1001);
            verify(novice, times(2)).tell(ScreenLineShown.of(LINE, Duration.ofSeconds(5)));
        }

        @Test
        void takesTheFirstShots_shouldBeTrueOnce_belowLevel25() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                is(Race.HUMAN, PlayerClass.FIGHTER, 25);
                final boolean at25 = NewbieGuide.takesTheFirstShots(novice);
                is(Race.HUMAN, PlayerClass.FIGHTER, 24);
                return List.of(at25, NewbieGuide.takesTheFirstShots(novice), NewbieGuide.takesTheFirstShots(novice));
            });

            assertThat(actual).containsExactly(false, true, false);
        }
    }

    @Nested
    class TheCoupons {
        @ParameterizedTest(name = "{1} of level {2} asks for {0}: {3}")
        @CsvSource({
            "-1000;1, FIGHTER, 5, newbie-guide-003.htm",
            "-1000;1, FIGHTER, 20, newbie-guide-003.htm",
            "-1000;1, WARRIOR, 19, newbie-guide-003.htm",
            "-1000;2, FIGHTER, 20, newbie-guide-012.htm",
            "-1000;2, WARRIOR, 40, newbie-guide-012.htm",
            "-1000;2, GLADIATOR, 39, newbie-guide-012.htm",
            "-303;528, FIGHTER, 5, newbie-guide-005.htm",
            "-303;528, FIGHTER, 20, newbie-guide-005.htm",
            "-303;528, WARRIOR, 19, newbie-guide-005.htm",
            "-303;529, FIGHTER, 20, newbie-guide-014.htm",
            "-303;529, WARRIOR, 40, newbie-guide-014.htm"
        })
        void guide_shouldRefuse(String link, PlayerClass of, int level, String page) {
            is(Race.HUMAN, of, level);

            click(GUIDE_OF_GLUDIN, link);

            assertPages(page);
            assertThat(bag.content()).isEmpty();
            verifyNoInteractions(multisells);
        }

        @ParameterizedTest
        @ValueSource(ints = {6, 19})
        void weaponCoupons_shouldComeOnce_andCountAsAnErrand(int level) {
            is(Race.HUMAN, PlayerClass.FIGHTER, level);

            click(GUIDE_OF_GLUDIN, "-1000;1");
            click(HUMAN_GUIDE, "-1000;1");

            assertPages("newbie-guide-002.htm", "newbie-guide-004.htm");
            assertThat(bag.content()).isEqualTo(Map.of(WEAPON_COUPON, 5L));
            assertThat(errands()).isEqualTo(100);
            verify(novice)
                    .tell(ScreenLineShown.of(
                            NpcStringId
                                    .ACQUISITION_OF_WEAPON_EXCHANGE_COUPON_FOR_BEGINNERS_COMPLETE_N_GO_SPEAK_WITH_THE_NEWBIE_GUIDE,
                            Duration.ofSeconds(5)));
        }

        @Test
        void couponsOfGludin_shouldCount_beforeTheFirstTalkInTheVillage() {
            is(Race.HUMAN, PlayerClass.FIGHTER, 6);
            click(GUIDE_OF_GLUDIN, "-1000;1");

            talk(HUMAN_GUIDE);
            WorldLoopExtension.runInPass(() -> NewbieGuide.finishErrand(novice, NewbieGuide.ERRAND_FOR_SHOTS, LINE));
            talk(HUMAN_GUIDE);

            assertPages("newbie-guide-002.htm", "newbie-guide-04a.htm", "newbie-guide-10a.htm");
            assertThat(bag.count(novice, ADENA)).isEqualTo(12_928);
        }

        @Test
        void accessoryCoupon_shouldComeOnce() {
            is(Race.HUMAN, PlayerClass.WARRIOR, 39);

            click(GUIDE_OF_GLUDIN, "-1000;2");
            click(GUIDE_OF_GLUDIN, "-1000;2");

            assertPages("newbie-guide-011.htm", "newbie-guide-013.htm");
            assertThat(bag.content()).isEqualTo(Map.of(ACCESSORY_COUPON, 1L));
            assertThat(errands()).isZero();
        }

        @ParameterizedTest(name = "{1} of level {2} at {0}: {3}")
        @CsvSource({
            "-303;528, FIGHTER, 6, 305986001",
            "-303;528, FIGHTER, 19, 305986001",
            "-303;529, WARRIOR, 20, 305986002",
            "-303;529, WARRIOR, 39, 305986002"
        })
        void goods_shouldOpen(String link, PlayerClass of, int level, int list) {
            is(Race.HUMAN, of, level);
            final Npc guide = guide(GUIDE_OF_GLUDIN);

            play.click(novice, guide, link);

            verify(multisells).open(guide, novice, list);
            assertPages();
        }
    }

    @Nested
    class TheAdvice {
        @ParameterizedTest(name = "{1}, {2}, level {3} at {0}: {4}")
        @CsvSource({
            "30598, ELF, ELVEN_FIGHTER, 1, 30598-003.htm",
            "30598, KAMAEL, MALE_SOLDIER, 1, 32135-003.htm",
            "30598, HUMAN, FIGHTER, 21, 30598-002.htm",
            "30598, HUMAN, WARRIOR, 20, 30598-002.htm",
            "30598, HUMAN, FIGHTER, 5, 30598-f05.htm",
            "30598, HUMAN, FIGHTER, 6, 30598-f10.htm",
            "30598, HUMAN, FIGHTER, 10, 30598-f10.htm",
            "30598, HUMAN, FIGHTER, 15, 30598-f15.htm",
            "30598, HUMAN, FIGHTER, 20, 30598-f20.htm",
            "30598, HUMAN, MAGE, 7, 30598-m07.htm",
            "30598, HUMAN, MAGE, 14, 30598-m14.htm",
            "30598, HUMAN, MAGE, 15, 30598-m20.htm",
            "30601, DWARF, DWARVEN_FIGHTER, 1, 30601-f05.htm",
            "32135, HUMAN, FIGHTER, 1, 32135-003.htm",
            "32135, KAMAEL, MALE_SOLDIER, 21, 32135-002.htm",
            "32135, KAMAEL, MALE_SOLDIER, 5, 32135-kmf05.htm",
            "32135, KAMAEL, MALE_SOLDIER, 10, 32135-kmf10.htm",
            "32135, KAMAEL, MALE_SOLDIER, 16, 32135-kmf20.htm",
            "32135, KAMAEL, FEMALE_SOLDIER, 15, 32135-kff15.htm"
        })
        void guide_shouldAdviseTheirOwnPeople(int guide, Race race, PlayerClass of, int level, String page) {
            is(race, of, level);

            click(guide, "-7;1");

            assertPages(page);
        }
    }

    @Nested
    class TheBlessings {
        private static final String FIGHTERS = "4322 4323 5637 4324 4325 4326";
        private static final String MAGES = "4322 4323 5637 4328 4329 4330 4331";

        private String castOn(Creature target) {
            final ArgumentCaptor<SkillHolder> skills = ArgumentCaptor.captor();
            verify(casting, atLeast(0)).cast(any(), eq(target), skills.capture());
            return String.join(
                    " ",
                    skills.getAllValues().stream()
                            .map(skill -> String.valueOf(skill.getSkillId()))
                            .toList());
        }

        @ParameterizedTest(name = "{0} of level {1}: {2}, cubic {3}")
        @CsvSource({
            "FIGHTER, 6, " + FIGHTERS + " 4327, false",
            "FIGHTER, 15, " + FIGHTERS + " 4327, false",
            "FIGHTER, 16, " + FIGHTERS + " 4327, true",
            "WARRIOR, 34, " + FIGHTERS + " 4327, true",
            "WARRIOR, 35, " + FIGHTERS + " 4327, false",
            "WARRIOR, 39, " + FIGHTERS + " 4327, false",
            "GLADIATOR, 40, " + FIGHTERS + " 5632, false",
            "GLADIATOR, 75, " + FIGHTERS + " 5632, false",
            "MAGE, 6, " + MAGES + ", false",
            "WIZARD, 34, " + MAGES + ", true",
            "DUELIST, 75, '', false"
        })
        void guide_shouldBless(PlayerClass of, int level, String skills, boolean cubic) {
            is(Race.HUMAN, of, level);

            click(GUIDE_OF_GLUDIN, "-7;2");

            assertThat(castOn(novice)).isEqualTo(skills);
            final ArgumentCaptor<SkillHolder> own = ArgumentCaptor.captor();
            verify(casting, atLeast(0)).castThemselvesBeside(eq(novice), own.capture());
            assertThat(own.getAllValues().stream().map(SkillHolder::getSkillId))
                    .isEqualTo(cubic ? List.of(4338) : List.of());
            assertPages();
        }

        @ParameterizedTest(name = "level {0}: {1}")
        @CsvSource({"5, buffs-low-level.htm", "76, buffs-big-level.htm"})
        void guide_shouldNotBless(int level, String page) {
            is(Race.HUMAN, PlayerClass.DUELIST, level);

            click(GUIDE_OF_GLUDIN, "-7;2");

            assertPages(page);
            verifyNoInteractions(casting);
        }

        @ParameterizedTest(name = "servitor {0}, level {1}: {2}{3}")
        @CsvSource({
            "false, 10, buffs-no-pet.htm, ''",
            "true, 5, buffs-big-level.htm, ''",
            "true, 76, buffs-big-level.htm, ''",
            "true, 39, '', 4322 4323 5637 4324 4325 4326 4328 4329 4330 4331 4327",
            "true, 40, '', 4322 4323 5637 4324 4325 4326 4328 4329 4330 4331 5632"
        })
        void guide_shouldBlessTheServitor(boolean servitor, int level, String page, String skills) {
            final Summon summon = mock(Summon.class);
            when(summon.isPet()).thenReturn(!servitor);
            when(novice.getSummon()).thenReturn(summon);
            is(Race.HUMAN, PlayerClass.WIZARD, level);

            click(GUIDE_OF_GLUDIN, "-7;4");

            assertThat(String.join("", play.pagesOf(novice))).isEqualTo(page);
            assertThat(castOn(summon)).isEqualTo(skills);
        }

        @Test
        void guide_shouldBlessNobody_withoutASummon() {
            is(Race.HUMAN, PlayerClass.WIZARD, 30);

            click(GUIDE_OF_GLUDIN, "-7;4");

            assertPages("buffs-no-pet.htm");
        }

        @ParameterizedTest(name = "{0} of level {1}: {2}")
        @CsvSource({"GLADIATOR, 39, true", "GLADIATOR, 40, false", "DUELIST, 39, false"})
        void guide_shouldProtect(PlayerClass of, int level, boolean protects) {
            is(Race.HUMAN, of, level);

            click(GUIDE_OF_GLUDIN, "-7;3");

            assertThat(castOn(novice)).isEqualTo(protects ? "5182" : "");
            assertPages(protects ? new String[0] : new String[] {"pk-protection-002.htm"});
        }
    }

    @Nested
    class TheTeleport {
        @ParameterizedTest(name = "{0}: {1} at {2}")
        @CsvSource({
            "19, 0, 30598-teleport.htm",
            "20, 0, teleport-big-level.htm",
            "19, 111, frog-teleport.htm",
            "19, 112, frog-teleport.htm",
            "19, 124, frog-teleport.htm",
            "19, 113, 30598-teleport.htm"
        })
        void guide_shouldOpenTheList(int level, int shape, String page) {
            is(Race.HUMAN, PlayerClass.FIGHTER, level);
            try (MockedStatic<Shapes> shapes = mockStatic(Shapes.class)) {
                shapes.when(() -> Shapes.idOf(novice)).thenReturn(shape);

                click(HUMAN_GUIDE, "teleport");
            }

            assertPages(page);
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "30598, Dark Elf; Dwarf; Elf; Orc; Kamael",
            "30599, Dark Elf; Dwarf; Human; Orc; Kamael",
            "30600, Dwarf; Human; Elf; Orc; Kamael",
            "30601, Dark Elf; Human; Elf; Orc; Kamael",
            "30602, Dark Elf; Dwarf; Human; Elf; Kamael",
            "32135, Human; Dark Elf; Elf; Dwarf; Orc"
        })
        void guide_shouldTeleport_inTheOrderOfTheirPage(int guide, String expected) {
            final Map<String, Location> villages = Map.of(
                    "Human", new Location(-84081, 243227, -3723),
                    "Dark Elf", new Location(12111, 16686, -4582),
                    "Dwarf", new Location(115632, -177996, -905),
                    "Elf", new Location(45475, 48359, -3060),
                    "Orc", new Location(-45032, -113598, -192),
                    "Kamael", new Location(-119697, 44532, 380));

            for (int i = 0; i < 6; i++) {
                click(guide, "teleport_" + i);
            }

            final ArgumentCaptor<Location> places = ArgumentCaptor.captor();
            verify(movements, atLeast(0)).teleport(eq(novice), places.capture());
            assertThat(places.getAllValues())
                    .isEqualTo(
                            Stream.of(expected.split("; ")).map(villages::get).toList());
        }

        @Test
        void guide_shouldTeleportNobodyOfLevel20() {
            is(Race.HUMAN, PlayerClass.FIGHTER, 20);

            click(HUMAN_GUIDE, "teleport_0");

            assertPages("teleport-big-level.htm");
            verifyNoInteractions(movements);
        }
    }

    @Nested
    class ThePeopleOfTheVillage {
        @ParameterizedTest(name = "{0}: to {1}, and {2} places")
        @CsvSource({
            "30598, 19, i, 35, -84108, 244604, -3729, -82041, 242718, -3725",
            "30599, 18, h, 31, 46926, 51511, -2977, 49262, 53607, -3216",
            "30600, 18, h, 35, 9670, 15537, -4574, 12311, 17470, -4574",
            "30601, 18, h, 36, 115072, -178176, -906, 116852, -183595, -1566",
            "30602, 19, i, 26, -45264, -112512, -235, -44624, -111873, -238",
            "32135, 22, l, 43, -116879, 46591, 380, -118080, 42835, 720"
        })
        void guide_shouldTellOfThem(
                int guide, int last, String letter, int places, int x1, int y1, int z1, int x2, int y2, int z2) {
            click(guide, "255;10");
            click(guide, "255;11");
            click(guide, "255;" + last);
            click(guide, "255;" + (last + 1));
            assertPages(guide + "-04.htm", guide + "-04a.htm", guide + "-04" + letter + ".htm");

            click(guide, "255;31");
            radar.verify(() -> Radar.clear(novice));
            radar.verify(() -> Radar.mark(novice, x1, y1, z1));
            click(guide, "255;" + (30 + places));
            radar.verify(() -> Radar.mark(novice, x2, y2, z2));
            click(guide, "255;" + (31 + places));
            radar.verify(() -> Radar.mark(any(), anyInt(), anyInt(), anyInt()), times(2));
            assertThat(play.pagesOf(novice)).endsWith(guide + "-05.htm", guide + "-05.htm");
        }

        @Test
        void guideOfATown_shouldTellOfNobody() {
            click(GUIDE_OF_GLUDIN, "255;10");
            click(GUIDE_OF_GLUDIN, "255;31");

            assertPages();
        }

        @Test
        void everyPage_shouldOpenByItsName() {
            click(HUMAN_GUIDE, "buffs-player.htm");
            click(GUIDE_OF_GLUDIN, "31076-01.htm");

            assertPages("buffs-player.htm", "31076-01.htm");
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00419_GetAPet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00419_GetAPetTest {
    private static final int METTY = 30072;
    private static final int ELICE = 30091;
    private static final int BELLA = 30256;
    private static final int MARTIN = 30731;
    private static final int BLADE_SPIDER = 20108;
    private static final int WOLF_COLLAR = 2375;
    private static final int ANIMAL_LOVERS_LIST = 3417;
    private static final int LIST_OF_THE_HUMANS = 3418;
    private static final int BLOODY_FANG = 3423;
    private static final String NEXT_TASK = "30731-12.html";
    private static final String READY = "30731-13.html";
    private static final String FAILED = "30731-14.html";
    private static final String PASSED = "30731-15.html";
    private static final String GO_AND_MEET_THEM = "30731-16.html";
    private static final String BEGIN_THE_EXAM = "QUESTIONS";

    private static final String NONE_OF_THEM = "None of the above.";
    private static final Map<String, String> RIGHT_REPLIES = Map.ofEntries(
            Map.entry("30731-20.htm", "Can be sent to the village to buy items."),
            Map.entry("30731-21.htm", "When taking down a monster, always have a pet's company."),
            Map.entry("30731-22.htm", "It won't disappear."),
            Map.entry("30731-23.htm", "Dire Wolf"),
            Map.entry("30731-24.htm", "It's tail is always pointing straight down."),
            Map.entry("30731-25.htm", NONE_OF_THEM),
            Map.entry("30731-26.htm", "2.4 km"),
            Map.entry("30731-27.htm", "Male"),
            Map.entry("30731-28.htm", NONE_OF_THEM),
            Map.entry("30731-29.htm", "Pregnancy is nine months."),
            Map.entry("30731-30.htm", "12-15 years"),
            Map.entry("30731-31.htm", "A pregnant wolf makes its home in a wide open place to have its babies."),
            Map.entry("30731-32.htm", "A grown wolf is still not as heavy as a fully-grown male adult human."),
            Map.entry("30731-33.htm", "Orc - Black Wolf"));

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00419_GetAPet(new Quests(), bag));
    private final Player player = play.player();

    @BeforeEach
    void beginTheQuest() {
        when(player.getLevel()).thenReturn(15);
        when(player.getRace()).thenReturn(Race.HUMAN);
        play.click(player, MARTIN, "ACCEPT");
        RIGHT_REPLIES
                .keySet()
                .forEach(page -> play.write(page, page + "|%reply1%|%reply2%|%reply3%|%reply4%|" + NONE_OF_THEM));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void martin_shouldGiveAgain_onlyTheListThatIsStillNeeded() {
        bag.takeAll(player, LIST_OF_THE_HUMANS);
        play.talk(player, MARTIN);
        play.talk(player, MARTIN);
        assertThat(bag.content()).isEqualTo(Map.of(LIST_OF_THE_HUMANS, 1L));

        learnOfTheMembers();
        bag.takeAll(player, ANIMAL_LOVERS_LIST);
        play.talk(player, MARTIN);
        play.talk(player, MARTIN);
        assertThat(bag.content()).isEqualTo(Map.of(ANIMAL_LOVERS_LIST, 1L));
    }

    @Test
    void martin_shouldGiveOneCollar_forTenRightReplies() {
        learnOfTheMembers();
        meetTheMembers();
        play.click(player, MARTIN, BEGIN_THE_EXAM);

        replyRightly(9);
        assertThat(bag.content()).doesNotContainKey(WOLF_COLLAR);
        final String last = rightReply();
        play.click(player, MARTIN, last);
        play.click(player, MARTIN, last);

        assertThat(play.pagesOf(player)).endsWith(PASSED).doesNotContain(FAILED).doesNotHaveDuplicates();
        assertThat(bag.count(player, WOLF_COLLAR)).isOne();
    }

    @Test
    void secondClickOnAReply_shouldNotAnswerTheNextQuestion() {
        learnOfTheMembers();
        meetTheMembers();
        play.click(player, MARTIN, BEGIN_THE_EXAM);
        play.click(player, MARTIN, BEGIN_THE_EXAM);
        final String first = rightReply();

        play.click(player, MARTIN, first);
        final String second = rightReply();
        play.click(player, MARTIN, first);

        assertThat(rightReply()).isEqualTo(second).isNotEqualTo(first);
        assertThat(play.pagesOf(player))
                .filteredOn(page -> page.matches("30731-[23]\\d\\.htm.*"))
                .hasSize(2);
    }

    @Test
    void wrongReply_shouldSendToTheMembersAgain() {
        learnOfTheMembers();
        meetTheMembers();
        play.click(player, MARTIN, BEGIN_THE_EXAM);

        play.click(player, MARTIN, wrongReply());
        play.click(player, MARTIN, BEGIN_THE_EXAM);
        play.talk(player, MARTIN);
        assertThat(play.pagesOf(player)).endsWith(FAILED, GO_AND_MEET_THEM);

        meetTheMembers();
        play.talk(player, MARTIN);
        assertThat(play.pagesOf(player)).last().isEqualTo(READY);
    }

    @Test
    void secondExam_shouldAskTenQuestionsAgain() {
        learnOfTheMembers();
        meetTheMembers();
        play.click(player, MARTIN, BEGIN_THE_EXAM);
        replyRightly(9);
        play.click(player, MARTIN, wrongReply());

        meetTheMembers();
        play.click(player, MARTIN, BEGIN_THE_EXAM);
        replyRightly(9);
        assertThat(bag.content()).doesNotContainKey(WOLF_COLLAR);
        play.click(player, MARTIN, rightReply());

        assertThat(bag.count(player, WOLF_COLLAR)).isOne();
    }

    @ParameterizedTest(name = "without the member {0}")
    @ValueSource(ints = {METTY, ELICE, BELLA})
    void martin_shouldNotExamine_whoHasMissedAMember(int missed) {
        learnOfTheMembers();
        List.of(METTY, ELICE, BELLA).stream()
                .filter(member -> member != missed)
                .forEach(member -> play.talk(player, member));

        play.talk(player, MARTIN);
        play.click(player, MARTIN, BEGIN_THE_EXAM);

        assertThat(play.pagesOf(player)).last().isEqualTo(GO_AND_MEET_THEM);
    }

    @Test
    void whoHasClosedTheExam_shouldBeAbleToTakeAnother() {
        learnOfTheMembers();
        meetTheMembers();
        play.click(player, MARTIN, BEGIN_THE_EXAM);

        play.talk(player, MARTIN);
        assertThat(play.pagesOf(player)).last().isEqualTo(GO_AND_MEET_THEM);

        meetTheMembers();
        play.talk(player, MARTIN);
        assertThat(play.pagesOf(player)).last().isEqualTo(READY);
    }

    private void learnOfTheMembers() {
        for (int kill = 0; kill < 51; kill++) {
            play.kill(player, BLADE_SPIDER);
        }
        assertThat(bag.content()).isEqualTo(Map.of(LIST_OF_THE_HUMANS, 1L, BLOODY_FANG, 50L));

        play.click(player, MARTIN, NEXT_TASK);
        assertThat(bag.content()).isEqualTo(Map.of(ANIMAL_LOVERS_LIST, 1L));
    }

    private void meetTheMembers() {
        play.talk(player, METTY);
        play.talk(player, ELICE);
        play.talk(player, BELLA);
    }

    private void replyRightly(int questions) {
        for (int question = 0; question < questions; question++) {
            play.click(player, MARTIN, rightReply());
        }
    }

    private String rightReply() {
        return reply(placeOfTheRightReply());
    }

    private String wrongReply() {
        return reply((placeOfTheRightReply() + 1) % 5);
    }

    private String reply(int place) {
        return "answer" + openQuestion().getFirst().substring("30731-".length(), "30731-20".length()) + "-" + place;
    }

    private int placeOfTheRightReply() {
        final List<String> question = openQuestion();
        final int place = question.indexOf(RIGHT_REPLIES.get(question.getFirst()));
        assertThat(place).as("the right reply is on the page %s", question).isPositive();
        return place - 1;
    }

    /** The page and its five replies as the player reads them. */
    private List<String> openQuestion() {
        return List.of(play.pagesOf(player).getLast().split("\\|"));
    }
}

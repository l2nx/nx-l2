/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.JiniaGuildHideout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class JiniaGuildHideoutTest {
    private static final int RAFFORTY = 32020;
    private static final int RUN = 300_001;
    private static final Location START = new Location(-23530, -8963, -5413);
    private static final List<String> QUESTS = List.of(
            "Q10284_AcquisitionOfDivineSword",
            "Q10285_MeetingSirra",
            "Q10286_ReunionWithSirra",
            "Q10287_StoryOfThoseLeft");
    private static final int FIRST_ID = 10284;
    private static final Pattern LINK = Pattern.compile("bypass -h Script (JiniaGuildHideout[^\"]*)\"");

    private final InstanceManager manager = mock(InstanceManager.class);
    private MockedStatic<InstanceManager> instances;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        final Instance run = mock(Instance.class);
        when(run.getId()).thenReturn(RUN);
        when(manager.createDynamicInstance(anyInt())).thenReturn(run);
        when(manager.getInstance(RUN)).thenReturn(run);
        instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);

        play = new ScriptPlay(new JiniaGuildHideout(new Reflections(), new Quests()));
        player = play.player();
        WorldLoopExtension.runInPass(() -> IntStream.range(0, QUESTS.size())
                .forEach(i -> ScriptManager.getInstance().addNewQuest(new Quest(FIRST_ID + i, QUESTS.get(i)))));
    }

    @AfterEach
    void tearDown() {
        play.close();
        instances.close();
    }

    static Stream<Arguments> stepsOfTheTalk() {
        return Stream.of(
                        steps("1", "Q10284_AcquisitionOfDivineSword", 2, 140),
                        steps("2", "Q10285_MeetingSirra", 6, 141),
                        steps("3", "Q10286_ReunionWithSirra", 4, 145),
                        steps("4", "Q10287_StoryOfThoseLeft", 4, 146))
                .flatMap(steps -> steps);
    }

    private static Stream<Arguments> steps(String link, String quest, int lastStep, int template) {
        return IntStream.rangeClosed(1, lastStep).mapToObj(step -> arguments(link, quest, step, template));
    }

    @ParameterizedTest(name = "{1} at step {2}")
    @MethodSource("stepsOfTheTalk")
    void rafforty_shouldLetThePlayerIn_untilTheTalkWithJiniaIsOver(String link, String quest, int step, int template) {
        play.startQuest(player, quest, step);

        play.click(player, RAFFORTY, link);

        verify(manager).createDynamicInstance(template);
        verify(player).teleToLocation(START, RUN, 0);
        assertThat(play.stepOf(player, quest)).isEqualTo(Math.max(step, 2));
    }

    @ParameterizedTest(name = "{1} at step {2}")
    @CsvSource({
        "1, Q10284_AcquisitionOfDivineSword, 3",
        "2, Q10285_MeetingSirra, 7",
        "3, Q10286_ReunionWithSirra, 5",
        "4, Q10287_StoryOfThoseLeft, 5"
    })
    void rafforty_shouldLetNobodyIn_afterTheTalkWithJinia(String link, String quest, int step) {
        play.startQuest(player, quest, step);

        play.click(player, RAFFORTY, link);

        assertNobodyWasLetIn();
        assertThat(play.stepOf(player, quest)).isEqualTo(step);
    }

    @ParameterizedTest
    @CsvSource({"1", "2", "3", "4"})
    void rafforty_shouldLetNobodyIn_withoutTheQuest(String link) {
        play.click(player, RAFFORTY, link);

        assertNobodyWasLetIn();
    }

    private void assertNobodyWasLetIn() {
        verify(manager, never()).createDynamicInstance(anyInt());
        verify(player, never()).teleToLocation(any(), anyInt(), anyInt());
        assertThat(play.pagesOf(player)).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "Q10284_AcquisitionOfDivineSword, 1",
        "Q10285_MeetingSirra, 2",
        "Q10286_ReunionWithSirra, 3",
        "Q10287_StoryOfThoseLeft, 4"
    })
    void pagesOfRafforty_shouldLeadToTheHideoutOfTheirQuest(String quest, String link) throws IOException {
        try (Stream<Path> pages = Files.list(Path.of("data/scripts/quests", quest))) {
            assertThat(pages.flatMap(JiniaGuildHideoutTest::linksToTheHideout))
                    .containsExactly("JiniaGuildHideout " + link, "JiniaGuildHideout " + link);
        }
    }

    private static Stream<String> linksToTheHideout(Path page) {
        try {
            return LINK.matcher(Files.readString(page)).results().map(link -> link.group(1));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

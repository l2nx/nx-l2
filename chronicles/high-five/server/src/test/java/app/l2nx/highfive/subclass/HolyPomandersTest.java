/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.player.ClassInfoHolder;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.skill.SkillCheckSettings;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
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
import org.mockito.MockedStatic;

@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SKILL_CHECK")
class HolyPomandersTest {
    private static final int OF_CARDINAL = 15307;
    private static final int OF_EVA_SAINT = 15308;
    private static final int OF_SHILLIEN_SAINT = 15309;
    private static final int FIRST_TRANSFER_SKILL = 1_000;

    private static final int OWN_SKILL = 2_000;

    private final ChangedSetting<SkillCheckSettings> check = ChangedSetting.of(GameSettings.SKILL_CHECK);
    private final SkillLearning learning = mock(SkillLearning.class);
    private final HolyPomanders pomanders = new HolyPomanders(new Items(), learning);
    private final Map<Integer, EtcItem> templates = new HashMap<>();
    private HeldItems items;
    private Player healer;

    @BeforeEach
    void setUp() {
        items = new HeldItems();
        for (int id : List.of(OF_CARDINAL, OF_EVA_SAINT, OF_SHILLIEN_SAINT)) {
            templates.put(id, items.template(id, "weight", 10));
        }
        healer = items.player(80, 100, 100_000);
        final List<SkillLearn> tree = IntStream.range(0, 6)
                .mapToObj(place -> {
                    final SkillLearn learn = mock(SkillLearn.class);
                    when(learn.getSkillId()).thenReturn(FIRST_TRANSFER_SKILL + place);
                    when(learn.getName()).thenReturn("Transfer " + place);
                    return learn;
                })
                .toList();
        when(learning.transferSkills(any())).thenReturn(tree);
        WorldLoopExtension.runInPass(() -> LearnedSkills.load(healer, Map.of()));
    }

    @AfterEach
    void tearDown() {
        items.close();
        check.close();
    }

    private void is(PlayerClass playerClass) {
        when(healer.getPlayerClass()).thenReturn(playerClass);
    }

    private void hold(int pomander, int count) {
        WorldLoopExtension.runInPass(() ->
                IntStream.range(0, count).forEach(_ -> items.hold(healer.getInventory(), templates.get(pomander), 1)));
    }

    private void learnTransferSkills(int count) {
        learn(IntStream.range(0, count).map(place -> FIRST_TRANSFER_SKILL + place));
    }

    private void learn(IntStream ids) {
        final List<Skill> skills = ids.mapToObj(HolyPomandersTest::skill).toList();
        WorldLoopExtension.runInPass(() -> LearnedSkills.learn(healer, 0, skills));
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(3);
        return skill;
    }

    private void classChanged() {
        WorldLoopExtension.runInPass(() -> pomanders.classChanged(healer));
    }

    private void takeBack(PlayerClass replaced) {
        WorldLoopExtension.runInPass(() -> HolyPomanders.takeBack(healer, replaced));
    }

    private void enter() {
        WorldLoopExtension.runInPass(() -> pomanders.entered(healer));
    }

    private long held(int pomander) {
        return WorldLoopExtension.callInPass(() -> healer.getInventory().getInventoryItemCount(pomander, -1));
    }

    private List<Long> heldOfEach() {
        return Stream.of(OF_CARDINAL, OF_EVA_SAINT, OF_SHILLIEN_SAINT)
                .map(this::held)
                .toList();
    }

    private Map<Integer, Integer> learned() {
        return WorldLoopExtension.callInPass(() -> Map.copyOf(LearnedSkills.levels(healer, 0)));
    }

    private void verifyNothingRead() {
        verify(healer.getPort(), never()).emit(any(MessageShown.class));
    }

    @Nested
    class OfAClass {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "CARDINAL, 15307, 1, givenToCardinal",
            "EVA_SAINT, 15308, 1, givenToEvaSaint",
            "SHILLIEN_SAINT, 15309, 4, givenToShillienSaint"
        })
        void pomanders_shouldBeGivenOnce_untilTheClassIsReplaced(
                PlayerClass playerClass, int pomander, long count, String storedAs) {
            final CharacterValue given = CharacterValue.named("SkillTransfer", storedAs);
            is(playerClass);

            classChanged();
            classChanged();

            assertThat(held(pomander)).isEqualTo(count);
            assertThat(WorldLoopExtension.<Long>callInPass(() -> given.of(healer)))
                    .isOne();
            verify(healer.getPort()).emit(Items.earned(pomander, count));

            takeBack(playerClass);

            assertThat(held(pomander)).isZero();
            assertThat(WorldLoopExtension.<Long>callInPass(() -> given.of(healer)))
                    .isZero();
            verify(healer.getPort()).emit(any(MessageShown.class));

            classChanged();

            assertThat(held(pomander)).isEqualTo(count);
        }

        @Test
        void takeBack_shouldLeaveThePomandersOfAnotherClass() {
            is(PlayerClass.CARDINAL);
            classChanged();

            takeBack(PlayerClass.SHILLIEN_SAINT);
            takeBack(PlayerClass.DUELIST);
            classChanged();

            assertThat(heldOfEach()).containsExactly(1L, 0L, 0L);
        }

        /** The skills of the other healers are listed under the second class, which has no pomander itself. */
        @ParameterizedTest
        @ValueSource(strings = {"BISHOP", "DUELIST"})
        void classWithoutPomanders_shouldGetNone(PlayerClass playerClass) {
            is(playerClass);
            learnTransferSkills(1);

            classChanged();
            enter();

            assertThat(heldOfEach()).containsExactly(0L, 0L, 0L);
            assertThat(learned()).containsOnlyKeys(FIRST_TRANSFER_SKILL);
        }
    }

    @Nested
    class Entered {
        @ParameterizedTest(name = "{0}: {2} in the bag, {3} spent on skills")
        @CsvSource({
            "CARDINAL, 15307, 1, 0, 1",
            "CARDINAL, 15307, 0, 0, 1",
            "CARDINAL, 15307, 0, 1, 0",
            "EVA_SAINT, 15308, 0, 0, 1",
            "SHILLIEN_SAINT, 15309, 4, 0, 4",
            "SHILLIEN_SAINT, 15309, 3, 0, 4",
            "SHILLIEN_SAINT, 15309, 0, 0, 4",
            "SHILLIEN_SAINT, 15309, 1, 2, 2",
            "SHILLIEN_SAINT, 15309, 0, 4, 0"
        })
        void missingPomanders_shouldComeBackWithoutAWord(
                PlayerClass playerClass, int pomander, int inTheBag, int spent, long expected) {
            is(playerClass);
            hold(pomander, inTheBag);
            learnTransferSkills(spent);
            learn(IntStream.of(OWN_SKILL));

            enter();

            assertThat(held(pomander)).isEqualTo(expected);
            assertThat(learned()).hasSize(spent + 1);
            verifyNothingRead();
        }

        @ParameterizedTest(name = "takes away: {0}")
        @CsvSource({"true, 0", "false, 2"})
        void eachSkillTooMany_shouldBeReported_andForgottenWhereTheServerTakesAway(boolean takesAway, int left) {
            check.to("takes-away=" + takesAway);
            is(PlayerClass.CARDINAL);
            hold(OF_CARDINAL, 1);
            learnTransferSkills(2);
            final Player gameMaster = mock(Player.class);
            final RecordingPort read = new RecordingPort();
            when(gameMaster.isGM()).thenReturn(true);
            when(gameMaster.getPort()).thenReturn(read);
            final ClassListData classes = mock(ClassListData.class);
            when(classes.getClass(PlayerClass.CARDINAL))
                    .thenReturn(new ClassInfoHolder(PlayerClass.CARDINAL, "Cardinal"));

            final List<String> audited;
            try (RecordedLogs audit = RecordedLogs.of("audit");
                    MockedStatic<ClassListData> classBridge = mockStatic(ClassListData.class)) {
                classBridge.when(ClassListData::getInstance).thenReturn(classes);
                WorldLoopExtension.runInPass(() -> {
                    GmListTable.getInstance().addGm(gameMaster, false);
                    try {
                        pomanders.entered(healer);
                    } finally {
                        GmListTable.getInstance().deleteGm(gameMaster);
                    }
                });
                audited = audit.events().stream()
                        .map(ILoggingEvent::getFormattedMessage)
                        .filter(line -> line.startsWith(healer + ": "))
                        .toList();
            }

            final List<String> found = List.of(
                    healer + " has too many transfered skills or items, skill:Transfer 0 (1000/3), class:Cardinal",
                    healer + " has too many transfered skills or items, skill:Transfer 1 (1001/3), class:Cardinal");
            assertThat(audited)
                    .containsExactlyInAnyOrderElementsOf(
                            found.stream().map(line -> healer + ": " + line).toList());
            assertThat(read.events())
                    .map(MessageShown.class::cast)
                    .containsExactlyInAnyOrderElementsOf(found.stream()
                            .map(line -> MessageShown.of(MessageKey.PLAIN_TEXT, new MessageParam.Text(line)))
                            .toList());
            assertThat(learned()).hasSize(left);
            assertThat(held(OF_CARDINAL)).isOne();
        }

        @Test
        void check_shouldNotRun_whenItIsOff() {
            check.to("enabled=false");
            is(PlayerClass.CARDINAL);

            enter();

            assertThat(held(OF_CARDINAL)).isZero();
        }

        @ParameterizedTest(name = "game masters are checked: {0}")
        @CsvSource({"false, 0", "true, 1"})
        void gameMaster_shouldBeCheckedOnlyWhereTheServerAsksForIt(boolean gameMasters, long expected) {
            check.to("game-masters=" + gameMasters);
            is(PlayerClass.CARDINAL);
            when(healer.isGM()).thenReturn(true);

            enter();

            assertThat(held(OF_CARDINAL)).isEqualTo(expected);
        }

        @Test
        void characterWithoutAClient_shouldNotBeChecked() {
            is(PlayerClass.CARDINAL);
            when(healer.isInOfflineMode()).thenReturn(true);

            enter();

            assertThat(held(OF_CARDINAL)).isZero();
        }
    }
}

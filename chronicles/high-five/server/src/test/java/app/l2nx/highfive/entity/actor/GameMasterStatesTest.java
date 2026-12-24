/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.block.Silence;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.actor.GameMasterStates.ClickMove;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.question.Question;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.verification.VerificationMode;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GameMasterStatesTest {
    private final Player player = mock(Player.class);
    private final AccessLevel level = mock(AccessLevel.class);
    private final AdminData rights = mock(AdminData.class);
    private final GmListTable table = mock(GmListTable.class);
    private final ChatService chat = mock(ChatService.class);
    private static final int OWN_SKILL = 3;
    private static final int GAME_MASTER_SKILL = 7_041;

    private final Skill gameMasterSkill = mock(Skill.class);
    private final Skill ownSkill = mock(Skill.class);
    private final EffectList effects = mock(EffectList.class);
    private final PlayerStat stat = mock(PlayerStat.class);
    private final PetitionManager petitions = mock(PetitionManager.class);
    private final MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
    private int ends;

    @AfterEach
    void release() {
        exchanges.close();
    }

    @BeforeEach
    void haveSkills() {
        when(player.getAccessLevel()).thenReturn(level);
        when(gameMasterSkill.getId()).thenReturn(GAME_MASTER_SKILL);
        when(player.getEffectList()).thenReturn(effects);
        when(player.getStat()).thenReturn(stat);
        when(ownSkill.getId()).thenReturn(OWN_SKILL);
        WorldLoopExtension.runInPass(() -> {
            Skills.add(player, SkillSource.GAME_MASTER, gameMasterSkill);
            Skills.add(player, SkillSource.LEARNED, ownSkill);
            Silence.keep(player, true);
            GameMasterStates.setDiet(player, true);
            GameMasterStates.setClickMove(player, ClickMove.JUMPS);
        });
    }

    static Stream<Arguments> states() {
        return Stream.of(
                state("admin_snoop", test -> verify(test.chat, test.once()).stopSnooping(test.player)),
                state("admin_invul", test -> verify(test.player, test.once()).setInvul(false)),
                state(
                        "admin_invisible",
                        test -> verify(test.player, test.once()).setInvisible(false)),
                state("admin_silence", test -> assertThat(test.isSilent()).isEqualTo(test.ends == 0)),
                state(
                        "admin_teleto",
                        test -> assertThat(test.clickMove() == ClickMove.WALKS).isEqualTo(test.ends == 1)),
                state("admin_diet", test -> assertThat(test.isOnDiet()).isEqualTo(test.ends == 0)),
                state(
                        "admin_tradeoff",
                        test -> test.exchanges.verify(() -> Exchanges.refuse(test.player, false), test.once())),
                state(
                        "admin_superhaste",
                        test -> verify(test.player, test.once()).stopSkillEffects(SkillFinishType.REMOVED, 7029)),
                state("admin_gmspeed", test -> verify(test.stat, test.once()).setGmSpeedMultiplier(1)),
                state(
                        "admin_accept_petition",
                        test -> verify(test.petitions, test.once()).leaveConsultation(test.player)));
    }

    private static Arguments state(String command, Consumer<GameMasterStatesTest> ended) {
        return Arguments.of(command, ended);
    }

    private boolean isSilent() {
        return WorldLoopExtension.callInPass(() -> Silence.isKeptBy(player));
    }

    private boolean isOnDiet() {
        return WorldLoopExtension.callInPass(() -> GameMasterStates.isOnDiet(player));
    }

    private ClickMove clickMove() {
        return WorldLoopExtension.callInPass(() -> GameMasterStates.clickMoveOf(player));
    }

    private VerificationMode once() {
        return times(ends);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("states")
    void rightsChanged_shouldEndTheState_whenNoRightToItIsLeft(String command, Consumer<GameMasterStatesTest> ended) {
        rightsChanged(false, Set.of());

        ends = 1;
        ended.accept(this);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("states")
    void rightsChanged_shouldKeepTheState_whenTheLowerLevelStillAllowsIt(
            String command, Consumer<GameMasterStatesTest> ended) {
        rightsChanged(true, Set.of(command));

        ended.accept(this);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("states")
    void rightsChanged_shouldEndTheState_whenALevelThatIsNoGameMasterHasTheCommand(
            String command, Consumer<GameMasterStatesTest> ended) {
        rightsChanged(false, Set.of(command));

        ends = 1;
        ended.accept(this);
    }

    @ParameterizedTest(name = "down to level {0}")
    @CsvSource({"70, false", "60, true"})
    void rightsChanged_shouldFollowTheShippedRights(int lowered, boolean snoopingEnds) {
        final AdminData shipped = AdminData.getInstance();
        final AccessLevel now = shipped.getAccessLevel(lowered);
        when(player.getAccessLevel()).thenReturn(now);

        rightsChanged(now.isGm(), shipped);

        verify(chat, times(snoopingEnds ? 1 : 0)).stopSnooping(player);
        assertThat(isOnDiet()).isFalse();
    }

    @Test
    void rightsChanged_shouldLeaveAnObserverUnseen() {
        WorldLoopExtension.runInPass(() -> Observers.begin(player));

        rightsChanged(false, Set.of());

        verify(player, never()).setInvul(anyBoolean());
        verify(player, never()).setInvisible(anyBoolean());
    }

    @Test
    void rightsChanged_shouldLeaveTheHideSkillToItsOwnTime() {
        when(effects.isAffectedByAbnormalType(AbnormalType.HIDE)).thenReturn(true);

        rightsChanged(false, Set.of());

        verify(player, never()).setInvisible(anyBoolean());
        verify(player).setInvul(false);
    }

    @Test
    void rightsChanged_shouldKeepWhatTheHideCommandStarted_whenOnlyThatIsLeft() {
        rightsChanged(true, Set.of("admin_hide"));

        verify(player, never()).setInvul(anyBoolean());
        verify(player, never()).setInvisible(anyBoolean());
        assertThat(isSilent()).isTrue();
    }

    private Set<Integer> knownSkills() {
        return WorldLoopExtension.callInPass(() -> Skills.all(player)).keySet();
    }

    @Test
    void rightsChanged_shouldTakeTheListEntryAndTheSkills_whenThePlayerIsNoGameMasterAnyMore() {
        try (MockedStatic<SkillList> lists = mockStatic(SkillList.class)) {
            rightsChanged(false, Set.of());

            lists.verify(() -> SkillList.showSoon(player));
        }

        verify(table).deleteGm(player);
        assertThat(knownSkills()).containsOnly(OWN_SKILL);
    }

    @Test
    void rightsChanged_shouldKeepTheSkillsAndEnterTheList_whenThePlayerIsAGameMaster() {
        rightsChanged(true, Set.of());

        verify(table).addNewGm(player);
        assertThat(knownSkills()).containsOnly(GAME_MASTER_SKILL, OWN_SKILL);
    }

    @Test
    void rightsChanged_shouldForgetTheCommandThatWaitsForAnAnswer() {
        final List<Boolean> answers = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> Questions.ask(
                player,
                Question.inWords("Delete?")
                        .asker(AdminCommandHandler.class)
                        .answered(answers::add)
                        .build()));

        rightsChanged(true, Set.of("admin_delete"));
        WorldLoopExtension.runInPass(() -> Questions.answer(player, 1, true));

        assertThat(answers).isEmpty();
    }

    private void rightsChanged(boolean gameMaster, Set<String> allowed) {
        allowed.forEach(command -> when(rights.hasAccess(command, level)).thenReturn(true));
        rightsChanged(gameMaster, rights);
    }

    private void rightsChanged(boolean gameMaster, AdminData adminData) {
        when(player.isGM()).thenReturn(gameMaster);
        try (MockedStatic<AdminData> data = mockStatic(AdminData.class);
                MockedStatic<GmListTable> tables = mockStatic(GmListTable.class);
                MockedStatic<ChatService> service = mockStatic(ChatService.class);
                MockedStatic<PetitionManager> petitionManager = mockStatic(PetitionManager.class)) {
            data.when(AdminData::getInstance).thenReturn(adminData);
            tables.when(GmListTable::getInstance).thenReturn(table);
            service.when(ChatService::getInstance).thenReturn(chat);
            petitionManager.when(PetitionManager::getInstance).thenReturn(petitions);
            WorldLoopExtension.runInPass(() -> GameMasterStates.rightsChanged(player));
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.instances;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.variables.NpcVariables;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionEntry;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.areas.PrimevalIsle.PrimevalIsle;
import app.l2nx.highfive.scripts.ai.areas.SelMahumTrainingGrounds.SelMahumSquad;
import app.l2nx.highfive.scripts.instances.CastleDungeon.CastleDungeon;
import app.l2nx.highfive.scripts.instances.CavernOfThePirateCaptain.CavernOfThePirateCaptain;
import app.l2nx.highfive.scripts.instances.NornilsGarden.NornilsGarden;
import app.l2nx.highfive.scripts.quests.Q10285_MeetingSirra.Q10285_MeetingSirra;
import app.l2nx.highfive.scripts.quests.Q10286_ReunionWithSirra.Q10286_ReunionWithSirra;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.ArrayList;
import java.util.List;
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

/** One player leaves the game, dies or comes back: the run and the hunting ground go on for the others. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RunsAfterALogoutTest {
    private static final int CANDLE = 32_705;
    private static final int GATEKEEPER_WITH_KEY = 18_352;
    private static final int CHEF = 18_908;
    private static final int JINIA = 32_760;
    private static final int SIRRA = 32_762;
    /** Of the quests, which are made before the tests. */
    private static final Spawns SPAWNS = mock(Spawns.class);

    private static final int T_REX = 22_215;
    private static final int GLUDIO_WARDEN = 36_403;
    private static final int GLUDIO_DUNGEON = 13;

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Player player = mock(Player.class);
    private final Npc npc = mock(Npc.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    /** The names of the timers that end with the player. */
    private final List<String> ofThePlayer = new ArrayList<>();

    private final List<String> ofTheNpcAlone = new ArrayList<>();
    private MockedStatic<ReflectionEntry> entries;

    @BeforeEach
    void setUp() {
        final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        statics.add(managers);
        final MockedStatic<SkillData> skills = mockStatic(SkillData.class);
        skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
        statics.add(skills);
        entries = mockStatic(ReflectionEntry.class);
        statics.add(entries);
        when(npc.getVariables()).thenReturn(new NpcVariables());
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    private <T extends Quest> T script(Class<T> type) {
        final T script = mock(type, CALLS_REAL_METHODS);
        doAnswer(call -> (call.getArgument(3) == null ? ofTheNpcAlone : ofThePlayer).add(call.getArgument(0)))
                .when(script)
                .startQuestTimer(anyString(), anyLong(), any(), any());
        return script;
    }

    private InstanceWorld run(int templateId) {
        final Instance instance = mock(Instance.class);
        when(instance.getTemplateId()).thenReturn(templateId);
        final InstanceWorld run = new InstanceWorld();
        WorldLoopExtension.runInPass(() -> run.setInstance(instance));
        return run;
    }

    @Test
    void zaken_shouldCome_whenWhoeverHasLitTheLastCandleIsGone() {
        final CavernOfThePirateCaptain cavern = script(CavernOfThePirateCaptain.class);
        final InstanceWorld run = run(133);
        when(manager.getWorld(any(Npc.class))).thenReturn(run);

        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < 4; i++) {
                final Npc candle = mock(Npc.class);
                final NpcVariables blue = new NpcVariables();
                blue.set("isBlue", 1);
                when(candle.getId()).thenReturn(CANDLE);
                when(candle.isScriptValue(0)).thenReturn(true);
                when(candle.getVariables()).thenReturn(blue);
                cavern.onFirstTalk(candle, player);
            }
        });

        assertThat(ofTheNpcAlone).containsExactly("SHOW_ZAKEN");
    }

    @Test
    void nornilsGarden_shouldGiveTheKey_toWhoHasNotTalkedToTheGuard() {
        final NornilsGarden garden = script(NornilsGarden.class);
        when(npc.getId()).thenReturn(GATEKEEPER_WITH_KEY);

        WorldLoopExtension.runInPass(() -> garden.onKill(npc, player, false));

        verify(npc).dropItem(eq(player), anyInt(), eq(1L));
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource({
        "JiniaGuildHideout1, Q10284_AcquisitionOfDivineSword, 2, 140",
        "JiniaGuildHideout2, Q10285_MeetingSirra, 6, 141",
        "JiniaGuildHideout3, Q10286_ReunionWithSirra, 4, 145",
        "JiniaGuildHideout4, Q10287_StoryOfThoseLeft, 4, 146"
    })
    void hideout_shouldLetThePlayerIn_untilTheTalkWithJiniaIsOver(
            String hideoutName, String questName, int lastStep, int template) throws ClassNotFoundException {
        final Quest hideout =
                script(Class.forName("app.l2nx.highfive.scripts.instances." + hideoutName + "." + hideoutName)
                        .asSubclass(Quest.class));
        final QuestState quest = mock(QuestState.class);
        when(quest.isStarted()).thenReturn(true);
        when(player.getQuestState(questName)).thenReturn(quest);

        for (int step : new int[] {1, lastStep, lastStep + 1}) {
            when(quest.getCond()).thenReturn(step);
            when(quest.isCond(1)).thenReturn(step == 1);
            WorldLoopExtension.runInPass(() -> hideout.onTalk(npc, player));
        }

        entries.verify(() -> ReflectionEntry.enter(eq(player), eq(template), any(), any()), times(2));
        verify(quest).setCond(anyInt(), eq(true));
        verify(quest).setCond(2, true);
    }

    static Stream<Arguments> talksAfterSirraHasCome() {
        final Script meeting = new Q10285_MeetingSirra(new Quests(), new Bag(), mock(Movements.class), SPAWNS);
        final Script reunion = new Q10286_ReunionWithSirra(new Quests(), new Bag(), mock(Movements.class), SPAWNS);
        return Stream.of(
                arguments(meeting.name(), meeting, 5, "32760-07.html", true),
                arguments(meeting.name(), meeting, 5, "32760-07.html", false),
                arguments(reunion.name(), reunion, 3, "32760-05.html", true),
                arguments(reunion.name(), reunion, 3, "32760-05.html", false));
    }

    @ParameterizedTest(name = "{0}, in a run: {4}")
    @MethodSource("talksAfterSirraHasCome")
    void jinia_shouldBringSirraToANewRun_andOnlyTalkInTheOpenWorld(
            String name, Script quest, int step, String page, boolean inARun) {
        final InstanceWorld run = inARun ? run(141) : null;
        final List<Integer> spawned = new ArrayList<>();
        doAnswer(call -> {
                    spawned.add(call.getArgument(0));
                    return mock(Npc.class);
                })
                .when(SPAWNS)
                .spawn(anyInt(), any(), anyInt());

        try (ScriptPlay play = new ScriptPlay(quest)) {
            final Player visitor = play.player();
            final Npc jinia = play.npc(JINIA);
            when(manager.getWorld(jinia)).thenReturn(run);
            play.startQuest(visitor, name, step);

            play.talk(visitor, jinia);

            assertThat(play.pagesOf(visitor)).containsExactly(page);
        }
        assertThat(spawned).isEqualTo(inARun ? List.of(SIRRA) : List.of());
    }

    @Test
    void castleDungeon_shouldTakeBackWhoHasARun_andNobodyElseWithoutTheLeader() {
        final CastleDungeon dungeon = script(CastleDungeon.class);
        when(npc.getId()).thenReturn(GLUDIO_WARDEN);
        final Party party = mock(Party.class);
        when(player.getParty()).thenReturn(party);

        WorldLoopExtension.runInPass(() -> dungeon.onTalk(npc, player));
        entries.verifyNoInteractions();
        verify(player).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);

        final InstanceWorld run = run(GLUDIO_DUNGEON);
        when(manager.getPlayerWorld(player)).thenReturn(run);
        WorldLoopExtension.runInPass(() -> dungeon.onTalk(npc, player));

        entries.verify(() -> ReflectionEntry.enter(eq(player), eq(GLUDIO_DUNGEON), any(), any()));
    }

    @Test
    void chef_shouldBecomeVulnerableAgain_whenHisAttackerIsGone() {
        final SelMahumSquad squad = script(SelMahumSquad.class);
        when(npc.getId()).thenReturn(CHEF);

        WorldLoopExtension.runInPass(() -> squad.onAttack(npc, player, 1, false, null));

        assertThat(ofTheNpcAlone).contains("chef_remove_invul");
    }

    @Test
    void tyrannosaurus_shouldLieInWaitAgain_whenItsPreyIsGone() {
        final PrimevalIsle isle = script(PrimevalIsle.class);
        when(npc.getId()).thenReturn(T_REX);
        when(npc.isScriptValue(0)).thenReturn(true);
        when(npc.asAttackable()).thenReturn(mock(Attackable.class));

        WorldLoopExtension.runInPass(() -> isle.onAggroRangeEnter(npc, player, false));

        assertThat(ofTheNpcAlone).containsExactly("TREX_ATTACK");
    }
}

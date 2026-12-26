/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.ai.AttackableAI;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.GraciaSettings;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.SeedOfDestructionManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfErosionAttack.HallOfErosionAttack;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfSufferingAttack.HallOfSufferingAttack;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfSufferingDefence.HallOfSufferingDefence;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HeartInfinityDefence.HeartInfinityDefence;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SeedOfDestruction.SeedOfDestruction;
import app.l2nx.highfive.scripts.instances.CrystalCaverns.CrystalCaverns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** Several groups play a hall at the same time or one after the other: what happens in one run is nothing to the others. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.GRACIA")
class RunsSideBySideTest {
    private static final int LIVING_TUMOR = 18708;
    private static final int COHEMENES = 25634;
    private static final int SOUL_WAGON = 22523;
    private static final int WAGONS_TO_FAIL = 20;
    private static final int TIAT = 29163;
    private static final int THRONE_ZONE = 25253;
    private static final int MOVING_DEVICE = 32601;
    private static final Duration TUMORS_REVIVE = Duration.ofSeconds(201);

    // A loop per test: a run leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int KLODEKUS = 25665;
    private static final int KLANIKUS = 25666;

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Map<Integer, InstanceWorld> runs = new HashMap<>();
    private final Map<Integer, Player> players = new HashMap<>();
    private final List<Spawned> spawned = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final ChangedSetting<GraciaSettings> settings =
            ChangedSetting.of(GameSettings.GRACIA, "heart-defence.devourer-limit=" + WAGONS_TO_FAIL);
    private MockedStatic<Reentries> reentries;
    private MockedStatic<Items> payment;

    @BeforeEach
    void stubTheWorld() {
        when(manager.createDynamicInstance(anyInt())).thenAnswer(_ -> {
            final int instanceId = players.size();
            final Instance instance = mock(Instance.class);
            when(instance.getId()).thenReturn(instanceId);
            when(instance.getDoor(anyInt())).thenReturn(mock(Door.class));
            when(manager.getInstance(instanceId)).thenReturn(instance);
            return instance;
        });
        doAnswer(call -> {
                    final InstanceWorld run = call.getArgument(0);
                    return runs.put(run.getInstanceId(), run);
                })
                .when(manager)
                .addWorld(any());
        when(manager.getPlayerWorld(any()))
                .thenAnswer(call -> runs.get(call.<Player>getArgument(0).getInstanceId()));
        when(manager.getWorld(any(Npc.class)))
                .thenAnswer(call -> runs.get(call.<Npc>getArgument(0).getInstanceId()));
        when(manager.getWorld(any(Player.class)))
                .thenAnswer(call -> runs.get(call.<Player>getArgument(0).getInstanceId()));
        when(manager.timersOf(anyInt())).thenAnswer(_ -> ScriptPlay.timers().with(Lives.begin()));
        final MockedStatic<InstanceManager> instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        statics.add(instances);
        reentries = mockStatic(Reentries.class);
        statics.add(reentries);

        final MockedStatic<World> world = mockStatic(World.class);
        world.when(() -> World.getPlayer(anyInt())).thenAnswer(call -> players.get(call.<Integer>getArgument(0)));
        statics.add(world);

        final MockedStatic<SkillData> skills = mockStatic(SkillData.class);
        skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
        statics.add(skills);
        statics.add(mockStatic(Doors.class));
        statics.add(mockStatic(Health.class));
        payment = mockStatic(Items.class);
        statics.add(payment);
        GraciaSeedsFixture.startAnew();
        final SeedOfDestructionManager open = mock(SeedOfDestructionManager.class);
        when(open.getSoDState()).thenReturn(1);
        final MockedStatic<SeedOfDestructionManager> seedOfDestruction = mockStatic(SeedOfDestructionManager.class);
        seedOfDestruction.when(SeedOfDestructionManager::getInstance).thenReturn(open);
        statics.add(seedOfDestruction);
        final MockedStatic<WalkingManager> routes = mockStatic(WalkingManager.class);
        routes.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
        statics.add(routes);
        statics.add(mockStatic(Quest.class, call -> {
            if (!call.getMethod().getName().equals("addSpawn")) {
                return RETURNS_DEFAULTS.answer(call);
            }
            return spawn(call.getArgument(0), call.getArgument(call.getArguments().length - 1));
        }));
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
        settings.close();
    }

    @Test
    void hallOfErosionAttack_shouldReviveTheTumorsOfARun_whenAnotherRunWasWon() {
        final Quest hall = script(HallOfErosionAttack.class);
        enter(hall, 32537);
        final Player second = enter(hall, 32537);
        final Npc tumor = first(LIVING_TUMOR, 2);

        WorldLoopExtension.runInPass(() -> {
            hall.onKill(spawn(COHEMENES, 1), second, false);
            hall.onKill(tumor, second, false);
        });
        final long before = count(LIVING_TUMOR, 2);
        LOOP.passAfter(TUMORS_REVIVE);

        assertThat(count(LIVING_TUMOR, 2)).isEqualTo(before + 1);
    }

    @Test
    void heartOfInfinityDefence_shouldReviveTheTumorsOfARun_whenAnotherRunHasFailed() {
        final Quest heart = script(HeartInfinityDefence.class);
        enter(heart, 32539);
        enter(heart, 32539);
        LOOP.passAfter(Duration.ofSeconds(21));

        WorldLoopExtension.runInPass(() -> {
            for (int wagon = 0; wagon < WAGONS_TO_FAIL; wagon++) {
                heart.onEnterZone(spawn(SOUL_WAGON, 1), mock(ZoneType.class));
            }
        });
        LOOP.passAfter(TUMORS_REVIVE);

        assertThat(count(LIVING_TUMOR, 1)).isZero();
        assertThat(count(LIVING_TUMOR, 2)).isPositive();
    }

    @Test
    void seedOfDestruction_shouldBringTiat_whenThePlayerWhoCameFirstHasLeft() {
        final Quest seed = script(SeedOfDestruction.class);
        final Player first = enter(seed, 32526);
        final ZoneType throne = mock(ZoneType.class);
        when(throne.getId()).thenReturn(THRONE_ZONE);

        WorldLoopExtension.runInPass(() -> seed.onEnterZone(first, throne));
        players.put(1, null);
        LOOP.passAfter(Duration.ofSeconds(56));

        assertThat(count(TIAT, 1)).isEqualTo(1);
    }

    @Test
    void seedOfDestruction_shouldCallTheWarriorsInEachRun_whenTiatIsBelowHalf() {
        final Quest seed = script(SeedOfDestruction.class);
        final ZoneType throne = mock(ZoneType.class);
        when(throne.getId()).thenReturn(THRONE_ZONE);
        final List<Integer> called = new ArrayList<>();

        for (int run = 1; run <= 2; run++) {
            final Player player = enter(seed, 32526);
            WorldLoopExtension.runInPass(() -> seed.onEnterZone(player, throne));
            LOOP.passAfter(Duration.ofSeconds(56));
            final Npc tiat = first(TIAT, run);
            when(tiat.getMaxHp()).thenReturn(100);
            when(tiat.getCurrentHp()).thenReturn(40.0);
            final int before = spawned.size();
            WorldLoopExtension.runInPass(() -> seed.onAttack(tiat, player, 1, false, null));
            called.add(spawned.size() - before);
        }

        assertThat(called).allSatisfy(portals -> assertThat(portals).isPositive());
    }

    @ParameterizedTest
    @ValueSource(classes = {HallOfSufferingAttack.class, HallOfSufferingDefence.class})
    void hallOfSuffering_shouldGoOnWithTheTwinsOfARun_whenAnotherRunIsWon(Class<? extends Quest> type) {
        final Quest hall = script(type);
        final List<Timer> running = timersOf(hall);
        final Npc firstTwin = fightTheTwins(hall, enter(hall, 32537));
        final Npc secondTwin = fightTheTwins(hall, enter(hall, 32537));

        when(first(KLODEKUS, 1).isDead()).thenReturn(true);
        when(first(KLANIKUS, 1).isDead()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> hall.onKill(firstTwin, players.get(1), false));

        assertThat(running)
                .containsExactlyInAnyOrder(
                        new Timer("spawnBossGuards", secondTwin, null), new Timer("isTwinSeparated", secondTwin, null));
    }

    /** Kills what stands in the rooms before them and hits the first twin. */
    private Npc fightTheTwins(Quest hall, Player player) {
        final int run = player.getInstanceId();
        final Set<Npc> killed = new HashSet<>();
        while (count(KLODEKUS, run) == 0) {
            final List<Npc> alive = spawned.stream()
                    .filter(npc -> npc.instanceId() == run)
                    .map(Spawned::npc)
                    .filter(killed::add)
                    .toList();
            assertThat(alive).isNotEmpty();
            WorldLoopExtension.runInPass(() -> alive.forEach(npc -> hall.onKill(npc, player, false)));
        }
        final Npc twin = first(KLODEKUS, run);
        WorldLoopExtension.runInPass(() -> hall.onAttack(twin, player, 1, false, null));
        return twin;
    }

    @Test
    void crystalCaverns_shouldKeepTheTimeLimitOfARun_whenAnotherRunGoesOnToItsNextRoom() {
        final Skill any = mock(Skill.class);
        when(SkillData.getInstance().getSkill(anyInt(), anyInt())).thenReturn(any);
        final Quest caverns = script(CrystalCaverns.class);
        final List<Timer> running = timersOf(caverns);
        final Player first = enter(caverns, 32281);
        final Player second = enter(caverns, 32281);
        final Npc firstOracle = goOn(caverns, first, 32275, 22);
        final Npc secondOracle = goOn(caverns, second, 32275, 22);

        goOn(caverns, first, 32276, 23);

        assertThat(running)
                .contains(new Timer("Timer31", secondOracle, null), new Timer("Timer3", secondOracle, second))
                .doesNotContain(new Timer("Timer31", firstOracle, null), new Timer("Timer3", firstOracle, first));
    }

    /** Wakes the oracle of the steam corridor and asks it for the way: that ends the time for this room and begins the next. */
    private Npc goOn(Quest caverns, Player player, int oracleId, int status) {
        final Npc oracle = spawn(oracleId, player.getInstanceId());
        final Skill heal = mock(Skill.class);
        when(heal.getId()).thenReturn(1011);
        WorldLoopExtension.runInPass(() -> {
            runs.get(player.getInstanceId()).setStatus(status);
            caverns.onSkillSee(oracle, player, heal, List.of(oracle), false);
            caverns.onTalk(oracle, player);
        });
        return oracle;
    }

    /** Those that run: by name the script cancels all of them, with the NPC and the player just the one. */
    private static List<Timer> timersOf(Quest script) {
        final List<Timer> running = new ArrayList<>();
        doAnswer(start -> running.add(new Timer(start.getArgument(0), start.getArgument(2), start.getArgument(3))))
                .when(script)
                .startQuestTimer(anyString(), anyLong(), any(), any());
        doAnswer(cancel -> running.removeIf(timer -> timer.name().equals(cancel.getArgument(0))))
                .when(script)
                .cancelQuestTimers(anyString());
        doAnswer(cancel ->
                        running.remove(new Timer(cancel.getArgument(0), cancel.getArgument(1), cancel.getArgument(2))))
                .when(script)
                .cancelQuestTimer(anyString(), any(), any());
        return running;
    }

    @Test
    void heartOfInfinityDefence_shouldBeWonByWhoIsStillInside_whenItHeldForItsTime() {
        final Quest heart = script(HeartInfinityDefence.class);
        final Player defender = enter(heart, 32539);
        final Player whoLeft = mock(Player.class);
        when(whoLeft.getObjectId()).thenReturn(2);
        final QuestState ofWhoLeft = startedQuest();
        when(whoLeft.getQuestState(anyString())).thenReturn(ofWhoLeft);
        players.put(2, whoLeft);
        WorldLoopExtension.runInPass(() -> runs.get(1).addAllowed(whoLeft));

        for (int minute = 0; minute < 31; minute++) {
            LOOP.passAfter(Duration.ofMinutes(1));
        }

        verify(defender.getQuestState("Q00698_BlockTheLordsEscape")).set("defenceDone", 1);
        verify(whoLeft.getQuestState("Q00698_BlockTheLordsEscape"), never()).set(anyString(), anyInt());
    }

    @Test
    void heartOfInfinityDefence_shouldBeLost_whenEkimusGotHisCoffins() {
        final Quest heart = script(HeartInfinityDefence.class);
        final Player defender = enter(heart, 32539);
        LOOP.passAfter(Duration.ofSeconds(21));

        WorldLoopExtension.runInPass(() -> {
            for (int wagon = 0; wagon < WAGONS_TO_FAIL; wagon++) {
                heart.onEnterZone(spawn(SOUL_WAGON, 1), mock(ZoneType.class));
            }
        });
        LOOP.passAfter(Duration.ofMinutes(31));

        verify(defender.getQuestState("Q00698_BlockTheLordsEscape"), never()).set(anyString(), anyInt());
    }

    @Test
    void heartOfInfinityDefence_shouldForbidAnotherRunFromItsBeginning() {
        final Quest heart = script(HeartInfinityDefence.class);

        enter(heart, 32539);

        reentries.verify(() -> Reentries.lockAll(runs.get(1)));
    }

    @ParameterizedTest
    @CsvSource({"warpechmus", "reenterechmus", "warp"})
    void heartOfInfinityDefence_shouldTakeNothing_whenTheReaderOfThePageHasLeftTheParty(String link) {
        final Quest heart = script(HeartInfinityDefence.class);
        final Player player = enter(heart, 32539);
        LOOP.passAfter(Duration.ofSeconds(21));

        WorldLoopExtension.runInPass(() -> heart.onEvent(link, mock(Npc.class), player));

        payment.verifyNoInteractions();
    }

    @Test
    void hallOfErosionAttack_shouldNotLeadToATumorThatHasRevived() {
        final Quest hall = script(HallOfErosionAttack.class);
        final Player player = enter(hall, 32537);
        leadAParty(player);
        final Npc tumor = first(LIVING_TUMOR, 1);
        WorldLoopExtension.runInPass(() -> {
            runs.get(1).setParameter("tag", 1);
            hall.onKill(tumor, player, false);
            hall.onEvent("warp", mock(Npc.class), player);
        });
        payment.verify(() -> Items.charge(any(), eq(player), anyInt(), anyLong(), any()));
        payment.clearInvocations();

        LOOP.passAfter(TUMORS_REVIVE);
        WorldLoopExtension.runInPass(() -> {
            runs.get(1).setParameter("tag", 1);
            hall.onEvent("warp", mock(Npc.class), player);
        });

        payment.verifyNoInteractions();
    }

    @Test
    void seedOfDestruction_shouldLetTheWinnersOut_whenTiatIsDead() {
        final Quest seed = script(SeedOfDestruction.class);
        final Player player = enter(seed, 32526);
        final Npc tiat = spawn(TIAT, 1);
        WorldLoopExtension.runInPass(() -> {
            runs.get(1).setStatus(8);
            seed.onKill(tiat, player, false);
            seed.onEvent("KillTiatPart1", tiat, null);
        });
        final Npc device = first(MOVING_DEVICE, 1);

        final String page = WorldLoopExtension.callInPass(() -> seed.onFirstTalk(device, player));
        WorldLoopExtension.runInPass(() -> seed.onTalk(device, player));

        assertThat(page).isEqualTo("32601-3.htm");
        verify(manager.getInstance(1)).eject(player);
    }

    private static void leadAParty(Player player) {
        final Party party = mock(Party.class);
        when(party.getLeader()).thenReturn(player);
        when(player.getParty()).thenReturn(party);
    }

    private static QuestState startedQuest() {
        final QuestState quest = mock(QuestState.class);
        when(quest.isCond(1)).thenReturn(true);
        return quest;
    }

    private Quest script(Class<? extends Quest> type) {
        final Quest script = mock(type, CALLS_REAL_METHODS);
        doAnswer(call -> spawn(call.getArgument(0), call.getArgument(2)))
                .when(script)
                .addSpawn(anyInt(), any(Location.class), anyInt());
        doNothing().when(script).startQuestTimer(anyString(), anyLong(), any(), any());
        doNothing().when(script).startQuestTimer(anyString(), anyLong(), any(), any(), anyBoolean());
        doNothing().when(script).cancelQuestTimer(anyString(), any(), any());
        return script;
    }

    /** As a game master, who needs no command channel. */
    private Player enter(Quest script, int npcId) {
        final int number = players.size() + 1;
        final Player player = mock(Player.class);
        when(player.isGM()).thenReturn(true);
        when(player.getAI()).thenReturn(mock(PlayerAI.class));
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        when(player.getObjectId()).thenReturn(number);
        when(player.getInstanceId()).thenReturn(number);
        final QuestState quest = startedQuest();
        when(player.getQuestState(anyString())).thenReturn(quest);
        players.put(number, player);
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        WorldLoopExtension.runInPass(() -> script.onTalk(npc, player));
        return player;
    }

    private Npc first(int npcId, int instanceId) {
        return spawned.stream()
                .filter(npc -> (npc.npcId() == npcId) && (npc.instanceId() == instanceId))
                .findFirst()
                .orElseThrow()
                .npc();
    }

    private long count(int npcId, int instanceId) {
        return spawned.stream()
                .filter(npc -> (npc.npcId() == npcId) && (npc.instanceId() == instanceId))
                .count();
    }

    private Npc spawn(int npcId, int instanceId) {
        final Monster npc = mock(Monster.class);
        when(npc.getId()).thenReturn(npcId);
        when(npc.getInstanceId()).thenReturn(instanceId);
        when(npc.getSpawn()).thenReturn(mock(Spawn.class));
        when(npc.getAI()).thenReturn(mock(AttackableAI.class));
        when(npc.isAttackable()).thenReturn(true);
        when(npc.asAttackable()).thenReturn(npc);
        when(npc.asMonster()).thenReturn(npc);
        spawned.add(new Spawned(npc, npcId, instanceId));
        return npc;
    }

    private record Timer(String name, Npc npc, Player player) {}

    private record Spawned(Npc npc, int npcId, int instanceId) {}
}

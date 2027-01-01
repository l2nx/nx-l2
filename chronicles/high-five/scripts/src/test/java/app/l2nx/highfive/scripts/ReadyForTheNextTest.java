/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.AttackableAI;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.holders.OnDayNightChange;
import app.l2nx.highfive.mechanics.events.holders.sieges.castle.OnCastleSiegeFinish;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.variables.NpcVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.scripts.ai.areas.ForestOfTheDead.EilhalderVonHellmann;
import app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.Nemo.Nemo;
import app.l2nx.highfive.scripts.ai.areas.Rune.RuneCastle.Venom.Venom;
import app.l2nx.highfive.scripts.ai.others.Minigame.Minigame;
import app.l2nx.highfive.scripts.events.CharacterBirthday.CharacterBirthday;
import app.l2nx.highfive.scripts.instances.SSQSanctumOfTheLordsOfDawn.SSQSanctumOfTheLordsOfDawn;
import app.l2nx.highfive.scripts.quests.QuestFields;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.util.LocationUtil;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Whatever becomes of a player, a fight or a run, the script is ready for the next one. The constructors register the scripts
 * with the engine; the mocks run the real handlers without it.
 */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ReadyForTheNextTest {
    // A loop per test: some scripts leave their timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final List<Npc> spawned = new ArrayList<>();
    private final List<Timer> timers = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void stubTheWorld() {
        statics.add(mockStatic(Quest.class, call -> switch (call.getMethod().getName()) {
            case "addSpawn" -> spawn(call.getArgument(0));
            case "hasQuestItems", "hasAtLeastOneQuestItem", "takeItems" -> true;
            default -> RETURNS_DEFAULTS.answer(call);
        }));
        statics.add(mockStatic(Cooldowns.class));
        final MockedStatic<SkillData> skills = mockStatic(SkillData.class);
        skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
        statics.add(skills);
        final MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class);
        scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class, RETURNS_DEEP_STUBS));
        statics.add(scripts);
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void birthday_shouldServeTheNext_whenThoseBeforeHaveLeftTheGame() {
        statics.add(mockStatic(LocationUtil.class));
        final CharacterBirthday script = script(CharacterBirthday.class);
        set(script, "alegrias", List.of(new CalledNpc(), new CalledNpc(), new CalledNpc()));
        final Npc gatekeeper = spawn(30006);
        for (int player = 1; player <= 3; player++) {
            final Player caller = player(player);
            WorldLoopExtension.runInPass(() -> script.onTalk(gatekeeper, caller));
        }
        final String whileTheyAreThere = WorldLoopExtension.callInPass(() -> script.onTalk(gatekeeper, player(4)));

        endTheTimeWithoutThePlayers(script);
        final String later = WorldLoopExtension.callInPass(() -> script.onTalk(gatekeeper, player(4)));

        assertThat(whileTheyAreThere).isEqualTo("busy.htm");
        assertThat(later).isNull();
    }

    @Test
    void minigame_shouldLetTheNextPlay_whenTheTimeOfTheOneBeforeIsUp() {
        final Minigame script = script(Minigame.class);
        set(script, "rooms", new ArrayList<>());
        final Npc sumiel = spawn(32758);
        final MockedStatic<SpawnTable> table = mockStatic(SpawnTable.class);
        table.when(SpawnTable::getInstance).thenReturn(mock(SpawnTable.class));
        statics.add(table);

        WorldLoopExtension.runInPass(() -> {
            script.onSpawn(sumiel);
            script.onEvent("restart", sumiel, player(1));
        });
        final String during = WorldLoopExtension.callInPass(() -> script.onFirstTalk(sumiel, player(2)));
        WorldLoopExtension.runInPass(() -> script.onEvent("expire", sumiel, null));
        final String after = WorldLoopExtension.callInPass(() -> script.onFirstTalk(sumiel, player(2)));

        assertThat(during).isEqualTo("32758-04.html");
        assertThat(after).isEqualTo("32758.html");
    }

    @Test
    void nemo_shouldCallAnotherMaguen_whenTheFirstHasGoneByItself() {
        final Nemo script = script(Nemo.class);
        final Npc nemo = spawn(32735);
        final Player player = player(1);

        final List<String> pages = WorldLoopExtension.callInPass(() -> {
            Lives.begin(player);
            final String first = script.onEvent("summonMaguen", nemo, player);
            final String second = script.onEvent("summonMaguen", nemo, player);
            spawned.getLast().deleteMe();
            return List.of(first, second, script.onEvent("summonMaguen", nemo, player));
        });

        assertThat(pages).containsExactly("32735-05.html", "32735-06.html", "32735-05.html");
    }

    @Test
    void venom_shouldComeBack_whenTheSiegeAfterHisDeathIsOver() {
        ServerValuesFixture.startEmpty();
        final MockedStatic<CastleManager> castles = mockStatic(CastleManager.class);
        castles.when(CastleManager::getInstance).thenReturn(mock(CastleManager.class, RETURNS_DEEP_STUBS));
        statics.add(castles);
        final Venom script = script(Venom.class);
        final Npc dead = spawn(29054);
        WorldLoopExtension.runInPass(() -> {
            script.onSpawn(dead);
            when(dead.isDead()).thenReturn(true);
            script.onKill(dead, player(1), false);
        });
        spawned.clear();

        WorldLoopExtension.runInPass(() -> script.onSiegeFinish(mock(OnCastleSiegeFinish.class)));

        assertThat(spawned).extracting(Npc::getId).containsExactly(29054);
    }

    @Test
    void guardOfTheDawn_shouldGoItsRoundsAgain_whenItHasSentAnIntruderAway() {
        final MockedStatic<InstanceManager> instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(mock(InstanceManager.class));
        statics.add(instances);
        statics.add(mockStatic(Replication.class));
        final SSQSanctumOfTheLordsOfDawn script = script(SSQSanctumOfTheLordsOfDawn.class);
        final Monster guard = spawn(18834);
        final Player intruder = player(1);

        WorldLoopExtension.runInPass(() -> script.onAggroRangeEnter(guard, intruder, false));
        verify(guard).disableCoreAI(true);
        verify(guard, never()).disableCoreAI(false);
        WorldLoopExtension.runInPass(() -> script.onEvent("teleportPlayer", guard, intruder));

        final InOrder then = inOrder(guard);
        then.verify(guard).stopHating(intruder);
        then.verify(guard).disableCoreAI(false);
    }

    @Test
    void eilhalder_shouldComeInTheNight_whenHeDiedInTheMorningBefore() {
        final EilhalderVonHellmann script = script(EilhalderVonHellmann.class);
        WorldLoopExtension.runInPass(() -> script.onDayNightChange(new OnDayNightChange(true)));
        final Npc first = spawned.getFirst();
        when(first.isInCombat()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> script.onDayNightChange(new OnDayNightChange(false)));
        when(first.isDead()).thenReturn(true);

        WorldLoopExtension.runInPass(() -> script.onDayNightChange(new OnDayNightChange(true)));

        assertThat(spawned).hasSize(2);
    }

    private <T extends Quest> T script(Class<T> type) {
        final T script = mock(type, CALLS_REAL_METHODS);
        QuestFields.fill(script, type);
        doAnswer(start -> timers.add(new Timer(start.getArgument(0), start.getArgument(2), start.getArgument(3))))
                .when(script)
                .startQuestTimer(anyString(), anyLong(), any(), any());
        doNothing().when(script).startQuestTimer(anyString(), anyLong(), any(), any(), anyBoolean());
        doNothing().when(script).cancelQuestTimer(anyString(), any(), any());
        doNothing().when(script).cancelQuestTimers(anyString());
        Mockito.doReturn(null).when(script).getQuestTimer(anyString(), any(), any());
        return script;
    }

    private static void set(Quest script, String name, Object value) {
        try {
            final Field field = fieldOf(script.getClass(), name);
            field.setAccessible(true);
            field.set(script, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field fieldOf(Class<?> type, String name) {
        try {
            return type.getDeclaredField(name);
        } catch (NoSuchFieldException e) {
            return fieldOf(type.getSuperclass(), name);
        }
    }

    /** As in the world: the timers of a player end when the player leaves. */
    private void endTheTimeWithoutThePlayers(Quest script) {
        final List<Timer> due =
                timers.stream().filter(timer -> timer.player() == null).toList();
        timers.clear();
        WorldLoopExtension.runInPass(() -> due.forEach(timer -> script.onEvent(timer.name(), timer.npc(), null)));
    }

    private static Player player(int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.isOnline()).thenReturn(true);
        final PlayerInventory withEverything = mock(PlayerInventory.class);
        when(withEverything.getItemByItemId(anyInt())).thenReturn(mock(Item.class));
        when(player.getInventory()).thenReturn(withEverything);
        when(player.getName()).thenReturn("Player" + objectId);
        return player;
    }

    private Monster spawn(int npcId) {
        final Monster npc = mock(Monster.class);
        final HashMap<String, Object> target = new HashMap<>();
        final NpcVariables variables = new NpcVariables();
        when(npc.getId()).thenReturn(npcId);
        when(npc.getLocation()).thenReturn(new Location(0, 0, 0));
        when(npc.getVariables()).thenReturn(variables);
        when(npc.getAI()).thenReturn(mock(AttackableAI.class));
        when(npc.asAttackable()).thenReturn(npc);
        when(npc.asMonster()).thenReturn(npc);
        when(npc.getTarget()).thenAnswer(_ -> target.get("target"));
        doAnswer(set -> target.put("target", set.getArgument(0))).when(npc).setTarget(any());
        when(npc.deleteMe()).thenAnswer(_ -> {
            when(npc.isDecayed()).thenReturn(true);
            return true;
        });
        when(npc.doDie(any())).thenAnswer(_ -> {
            when(npc.isDead()).thenReturn(true);
            return true;
        });
        spawned.add(npc);
        return npc;
    }

    private record Timer(String name, Npc npc, Player player) {}
}

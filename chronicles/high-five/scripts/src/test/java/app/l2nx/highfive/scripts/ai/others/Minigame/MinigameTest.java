/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.Minigame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSkillUse;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MinigameTest {
    private static final int SUMIEL = 32_758;
    private static final int BURNER = 18_913;
    private static final int TORCH_LIGHT = 9_059;
    private static final int POTS = 9;
    private static final int UNLIT_TORCHLIGHT = 15_540;
    private static final int TORCHLIGHT = 15_485;

    private final MockedStatic<Quest> items = mockStatic(Quest.class);
    private final MockedStatic<SpawnTable> spawns = mockStatic(SpawnTable.class);
    private final MockedStatic<SkillData> skills = mockStatic(SkillData.class);
    private final Minigame minigame = mock(Minigame.class, CALLS_REAL_METHODS);
    private final Npc sumiel = mock(Npc.class);
    private final Player player = mock(Player.class);
    private final List<Npc> burners =
            Stream.generate(MinigameTest::burner).limit(POTS).toList();
    private final Map<Timer, Long> timers = new HashMap<>();

    private record Timer(String name, Npc npc) {}

    private enum Game {
        NONE,
        OWN,
        OF_ONE_WHO_IS_GONE
    }

    @BeforeEach
    void aRoom() {
        final List<Spawn> places = burners.stream().map(MinigameTest::placeOf).toList();
        final SpawnTable table = mock(SpawnTable.class);
        when(table.getSpawns(BURNER)).thenReturn(places);
        spawns.when(SpawnTable::getInstance).thenReturn(table);
        final SkillData noSkills = mock(SkillData.class);
        skills.when(SkillData::getInstance).thenReturn(noSkills);
        when(sumiel.getId()).thenReturn(SUMIEL);
        ReflectionTestUtils.setField(minigame, "rooms", new ArrayList<>());
        // As the real ones: a timer that is pending is not set anew.
        doAnswer(call -> timers.putIfAbsent(new Timer(call.getArgument(0), call.getArgument(2)), call.getArgument(1)))
                .when(minigame)
                .startQuestTimer(anyString(), anyLong(), any(), any());
        doAnswer(call -> timers.remove(new Timer(call.getArgument(0), call.getArgument(1))))
                .when(minigame)
                .cancelQuestTimer(anyString(), any(), any());

        WorldLoopExtension.runInPass(() -> minigame.onSpawn(sumiel));
    }

    @AfterEach
    void close() {
        skills.close();
        spawns.close();
        items.close();
    }

    @ParameterizedTest
    @EnumSource
    void restart_shouldChangeNothing_withoutAnUnlitTorchlight(Game game) {
        run(game);

        assertThat(restart(player)).isEqualTo("32758-05.html");

        items.verify(() -> Quest.giveItems(any(), anyInt(), anyLong()), never());
        verify(minigame, never()).startQuestTimer(anyString(), anyLong(), any(), any());
        verify(minigame, never()).cancelQuestTimer(anyString(), any(), any());
        verify(sumiel, never()).setTarget(any());
    }

    @ParameterizedTest
    @EnumSource
    void restart_shouldGiveATorchlightForAnUnlitOne(Game game) {
        run(game);
        hasAnUnlitTorchlight(player);

        assertThat(restart(player)).isNull();

        items.verify(() -> Quest.takeItems(player, UNLIT_TORCHLIGHT, 1L));
        items.verify(() -> Quest.giveItems(player, TORCHLIGHT, 1L));
        verify(minigame).startQuestTimer("start", 1_000, sumiel, null);
        verify(sumiel).setTarget(player);
    }

    @Test
    void restart_shouldTakeNothing_whenAnotherPlayerIsInTheGame() {
        when(sumiel.getTarget()).thenReturn(mock(Player.class));
        hasAnUnlitTorchlight(player);

        assertThat(restart(player)).isEqualTo("32758-04.html");

        items.verify(() -> Quest.takeItems(any(), anyInt(), anyLong()), never());
    }

    @Test
    void restart_shouldEndTheTimersOfTheGameBefore() {
        for (String name : List.of("start", "timer", "off", "end", "hurry_up", "hurry_up2", "expire")) {
            timers.put(new Timer(name, sumiel), 1L);
        }
        burners.forEach(burner -> timers.put(new Timer("off", burner), 1L));
        hasAnUnlitTorchlight(player);

        restart(player);

        assertThat(timers)
                .isEqualTo(Map.of(
                        new Timer("start", sumiel), 1_000L,
                        new Timer("hurry_up", sumiel), 120_000L,
                        new Timer("expire", sumiel), 190_000L));
    }

    @Test
    void restart_shouldShowTheWholeOrderAnew() {
        run(Game.OWN);
        tick(3);
        hasAnUnlitTorchlight(player);

        restart(player);

        tick(POTS);
        verify(sumiel, never()).say(ChatType.NPC_GENERAL, NpcStringId.NOW_LIGHT_THE_FURNACE_S_FIRE);
        tick(1);
        verify(sumiel).say(ChatType.NPC_GENERAL, NpcStringId.NOW_LIGHT_THE_FURNACE_S_FIRE);
    }

    @Test
    void restart_shouldGiveAllAttemptsAnew() {
        run(Game.OWN);
        tick(POTS + 1);
        lightAWrongOne();
        lightAWrongOne();
        hasAnUnlitTorchlight(player);

        restart(player);
        tick(POTS + 1);
        lightAWrongOne();

        verify(sumiel, times(3))
                .say(ChatType.NPC_GENERAL, NpcStringId.AH_IS_THIS_FAILURE_BUT_IT_LOOKS_LIKE_I_CAN_KEEP_GOING);
        verify(sumiel, never()).say(ChatType.NPC_GENERAL, NpcStringId.AH_I_VE_FAILED_GOING_FURTHER_WILL_BE_DIFFICULT);
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = "NONE")
    void restart_shouldEndTheListeningOfTheGameBefore(Game game) {
        final Player before = run(game);
        final List<AbstractEventListener> listeners = listenersOf(before);
        tick(POTS + 1);
        assertThat(listeners).hasSize(1);
        hasAnUnlitTorchlight(player);

        restart(player);

        assertThat(listeners).isEmpty();
    }

    @Test
    void restart_shouldDrawFromAllBurners() {
        items.when(() -> Quest.getRandom(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) - 1);
        run(Game.OWN);

        tick(1);

        verify(burners.getLast()).setDisplayEffect(1);
    }

    @Test
    void wrongTorch_shouldBeginTheNextAttemptWithTheFirstBurnerOfTheOrder() {
        drawOneAfterTheOther();
        run(Game.OWN);
        tick(POTS + 1);
        light(burners.getFirst());
        light(burners.getLast());

        burners.forEach(this::light);

        verify(sumiel).say(ChatType.NPC_GENERAL, NpcStringId.AH_IS_THIS_FAILURE_BUT_IT_LOOKS_LIKE_I_CAN_KEEP_GOING);
        verify(sumiel).say(ChatType.NPC_GENERAL, NpcStringId.OH_YOU_VE_SUCCEEDED);
    }

    @ParameterizedTest
    @CsvSource({"0, 32758-07.html", "1, 32758-02.html", "2, 32758-03.html"})
    void firstTalk_shouldTellWhichAttemptItIs(int failures, String page) {
        run(Game.OWN);
        tick(POTS + 1);
        for (int i = 0; i < failures; i++) {
            lightAWrongOne();
        }

        assertThat(WorldLoopExtension.callInPass(() -> minigame.onFirstTalk(sumiel, player)))
                .isEqualTo(page);
    }

    /** @return who plays it */
    private Player run(Game game) {
        if (game == Game.NONE) {
            return null;
        }
        final Player who = game == Game.OWN ? player : mock(Player.class);
        hasAnUnlitTorchlight(who);
        restart(who);
        when(sumiel.getTarget()).thenReturn(game == Game.OWN ? player : null);

        items.reset();
        clearInvocations(minigame, sumiel);
        return who;
    }

    private void tick(int times) {
        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < times; i++) {
                minigame.onEvent("timer", sumiel, null);
            }
        });
    }

    /** The order is the first burner all along: nothing is drawn here. */
    private void lightAWrongOne() {
        light(burners.getLast());
    }

    private void drawOneAfterTheOther() {
        final Iterator<Integer> order = IntStream.range(0, POTS).iterator();
        items.when(() -> Quest.getRandom(anyInt())).thenAnswer(_ -> order.next());
    }

    private void light(Npc burner) {
        final Skill light = mock(Skill.class);
        when(light.getId()).thenReturn(TORCH_LIGHT);
        when(player.asPlayer()).thenReturn(player);
        WorldLoopExtension.runInPass(() -> minigame.onSkillUse(OnCreatureSkillUse.builder()
                .caster(player)
                .skill(light)
                .targets(List.of(burner))
                .build()));
    }

    private static List<AbstractEventListener> listenersOf(Player who) {
        final List<AbstractEventListener> listeners = new ArrayList<>();
        doAnswer(call -> {
                    listeners.add(call.getArgument(0));
                    return call.getArgument(0);
                })
                .when(who)
                .addListener(any());
        doAnswer(call -> listeners.remove(call.<AbstractEventListener>getArgument(0)))
                .when(who)
                .removeListener(any());
        return listeners;
    }

    private static Npc burner() {
        final Npc burner = mock(Npc.class);
        when(burner.getId()).thenReturn(BURNER);
        when(burner.isNpc()).thenReturn(true);
        when(burner.asNpc()).thenReturn(burner);
        return burner;
    }

    private static Spawn placeOf(Npc burner) {
        final Spawn place = mock(Spawn.class);
        when(place.getLastSpawn()).thenReturn(burner);
        return place;
    }

    private void hasAnUnlitTorchlight(Player who) {
        items.when(() -> Quest.hasQuestItems(who, UNLIT_TORCHLIGHT)).thenReturn(true);
        items.when(() -> Quest.takeItems(who, UNLIT_TORCHLIGHT, 1L)).thenReturn(true);
    }

    private String restart(Player who) {
        return WorldLoopExtension.callInPass(() -> minigame.onEvent("restart", sumiel, who));
    }
}

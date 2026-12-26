/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.PailakaSongOfIceAndFire;

import static app.l2nx.highfive.scripts.quests.pailaka.PailakaStage.INSIDE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneExit;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.pailaka.PailakaStage;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PailakaSongOfIceAndFireTest {
    private static final int ADLER = 32497;
    private static final int GARGOS = 18607;
    private static final int BLOOM = 18616;
    private static final int BOTTLE = 32492;
    private static final int BRAZIER = 32493;
    private static final int SHIELD_POTION = 13032;
    private static final int DRAWS = 6;
    private static final int ZONE = 20108;
    private static final int TEMPLATE = 43;
    private static final int OPEN_WORLD = 0;
    private static final Location ENTRANCE = new Location(-52875, 188232, -4696);
    private static final Duration A_SECOND = Duration.ofSeconds(1);
    private static final Duration UNTIL_IT_IS_GONE = Duration.ofSeconds(3);
    private static final Duration A_MOMENT = Duration.ofMillis(1);

    private final Movements movements = mock(Movements.class);
    private final Speech speech = mock(Speech.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Drops drops = mock(Drops.class);
    private final RandomGenerator dice = mock(RandomGenerator.class);
    private final Deque<Roll> rolls = new ArrayDeque<>();
    private final ScriptZone zone = mock(ScriptZone.class);
    private final ListenersContainer zoneListeners = new ListenersContainer();
    private FixedClockBinding clock;
    private MockedStatic<ZoneManager> zones;
    private PailakaStage stage;
    private ScriptPlay play;
    private Spawns spawns;
    private Player player;

    private record Roll(int bound, int number) {}

    @BeforeEach
    void setUp() {
        when(dice.nextInt(anyInt())).thenAnswer(call -> {
            final Roll next = rolls.remove();
            assertThat(call.<Integer>getArgument(0)).isEqualTo(next.bound());
            return next.number();
        });
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        openTheZone();

        stage = new PailakaStage(
                TEMPLATE,
                PailakaSongOfIceAndFire.class,
                on -> new PailakaSongOfIceAndFire(
                        on.reflections, ScriptPlay.timers(), on.spawns, movements, speech, scenes, drops));
        play = stage.play;
        spawns = stage.spawns;
        player = stage.player;
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
    }

    private void openTheZone() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(ZONE)).thenReturn(zone);
        when(zone.addListener(any())).thenAnswer(call -> zoneListeners.addListener(call.getArgument(0)));
        zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(manager);
    }

    @AfterEach
    void tearDown() {
        stage.close();
        zones.close();
        clock.close();
    }

    @Test
    void enter_shouldLeadIntoTheTemple() {
        when(player.getInstanceId()).thenReturn(OPEN_WORLD);

        play.click(player, ADLER, "enter");

        verify(player).teleToLocation(ENTRANCE, INSIDE, 0);
    }

    @ParameterizedTest(name = "{0} with the draw {1}: up to {3} of {2}")
    @CsvSource({
        "32492, 0, 13041, 6",
        "32492, 2, 13032, 10",
        "32492, 3, 13032, 10",
        "32492, 4, 13033, 10",
        "32492, 5, 13033, 10",
        "32493, 1, 13040, 6",
        "32493, 2, 13032, 10",
        "32493, 3, 13032, 10",
        "32493, 4, 13033, 10",
        "32493, 5, 13033, 10"
    })
    void blow_shouldDropWhatIsDrawn(int vesselId, int draw, int itemId, int most) {
        final Attackable withTheLeast = stage.npc(vesselId);
        final Attackable withTheMost = stage.npc(vesselId);
        willRoll(DRAWS, draw);
        willRoll(most, 0);
        willRoll(DRAWS, draw);
        willRoll(most, most - 1);

        play.attack(player, withTheLeast, false);
        play.attack(player, withTheMost, false);

        verify(drops).drop(withTheLeast, player, itemId, 1);
        verify(drops).drop(withTheMost, player, itemId, most);
        verifyNoMoreInteractions(drops);
    }

    @ParameterizedTest(name = "{0} with the draw {1}")
    @CsvSource({"32492, 1", "32493, 0"})
    void blow_shouldDropNothing_whenTheDrawIsForTheOtherKind(int vesselId, int draw) {
        final Attackable vessel = stage.npc(vesselId);
        willRoll(DRAWS, draw);

        play.attack(player, vessel, false);
        play.pass(UNTIL_IT_IS_GONE);

        verifyNoInteractions(drops);
        verify(spawns).despawn(vessel);
    }

    @Test
    void blow_shouldCountOnce_andTheThingIsGoneThreeSecondsLater() {
        final Attackable bottle = stage.npc(BOTTLE);
        willRoll(DRAWS, 2);
        willRoll(10, 0);

        play.attack(player, bottle, false);
        play.attack(player, bottle, false);
        play.pass(UNTIL_IT_IS_GONE.minus(A_MOMENT));

        verify(drops).drop(bottle, player, SHIELD_POTION, 1);
        verifyNoInteractions(spawns);
        play.pass(A_MOMENT);
        verify(spawns).despawn(bottle);
    }

    @Test
    void blow_shouldNotCount_whenItDoesNoDamage() {
        final Attackable brazier = stage.npc(BRAZIER);

        tell(brazier.getTemplate(), new OnAttackableAttack(player, brazier, 0, null, false));
        play.pass(UNTIL_IT_IS_GONE);
        verifyNoInteractions(drops, spawns);

        willRoll(DRAWS, 2);
        willRoll(10, 0);
        play.attack(player, brazier, false);
        verify(drops).drop(brazier, player, SHIELD_POTION, 1);
    }

    @Test
    void bloom_shouldHide_thenShowItselfAndHideAgain() {
        final Attackable bloom = stage.npc(BLOOM);

        play.spawn(bloom);
        verify(scenes).hide(bloom);
        when(bloom.isInvisible()).thenReturn(true);

        willRoll(3, 0);
        play.pass(A_SECOND);
        play.pass(Duration.ofMinutes(2).minus(A_MOMENT));
        verify(scenes, never()).show(bloom);
        play.pass(A_MOMENT);
        verify(scenes).show(bloom);
        when(bloom.isInvisible()).thenReturn(false);

        willRoll(3, 2);
        play.pass(Duration.ofSeconds(5));
        play.pass(Duration.ofMinutes(4).minus(A_MOMENT));
        verify(scenes).hide(bloom);
        play.pass(A_MOMENT);
        verify(scenes, times(2)).hide(bloom);
        verifyNoMoreInteractions(scenes);
    }

    @ParameterizedTest(name = "the coin shows {0}: {3} of {1}")
    @CsvSource({"true, 13032, 0, 1", "true, 13032, 6, 7", "false, 13033, 0, 1", "false, 13033, 6, 7"})
    void bloom_shouldDropPotions_whenKilled(boolean coin, int itemId, int number, int count) {
        final Attackable bloom = stage.npc(BLOOM);
        when(dice.nextBoolean()).thenReturn(coin);
        willRoll(7, number);

        play.kill(player, bloom);

        verify(drops).drop(bloom, player, itemId, count);
        verifyNoMoreInteractions(drops);
    }

    @Test
    void gargos_shouldLaughOnce_aSecondAfterItSeesAPlayer() {
        final Attackable gargos = stage.npc(GARGOS);

        comeIntoView(gargos, stage.npc(BLOOM));
        play.pass(A_SECOND);
        verifyNoInteractions(speech);

        comeIntoView(gargos, player);
        play.pass(A_SECOND.minus(A_MOMENT));
        verifyNoInteractions(speech);
        play.pass(A_MOMENT);
        comeIntoView(gargos, player);
        play.pass(A_SECOND);

        verify(speech).shout(gargos, NpcStringId.OHH_OH_OH);
    }

    @Test
    void zoneExit_shouldLeadBackToTheEntranceASecondLater_eachTime() {
        leaveTheZone(player);
        play.pass(A_SECOND.minus(A_MOMENT));
        verifyNoInteractions(movements);
        play.pass(A_MOMENT);
        verify(movements).teleport(player, ENTRANCE);

        leaveTheZone(player);
        play.pass(A_SECOND);
        verify(movements, times(2)).teleport(player, ENTRANCE);
    }

    @Test
    void zoneExit_shouldLeadBackOnce_whenThePlayerLeavesTwiceWithinASecond() {
        leaveTheZone(player);
        play.pass(Duration.ofMillis(500));
        leaveTheZone(player);
        play.pass(A_SECOND);

        verify(movements).teleport(player, ENTRANCE);
    }

    @ParameterizedTest(name = "dead {0}, in a teleport {1}, in the reflection {2}")
    @CsvSource({"true, false, 300001", "false, true, 300001", "false, false, 0"})
    void zoneExit_shouldLeadNobodyBack(boolean dead, boolean teleporting, int reflection) {
        when(player.isDead()).thenReturn(dead);
        when(player.isTeleporting()).thenReturn(teleporting);
        when(player.getInstanceId()).thenReturn(reflection);

        leaveTheZone(player);
        play.pass(A_SECOND);

        verifyNoInteractions(movements);
    }

    @Test
    void zoneExit_shouldLeadNobodyBack_whenThePlayerLeavesTheTempleWithinTheSecond() {
        leaveTheZone(player);
        when(player.getInstanceId()).thenReturn(OPEN_WORLD);
        play.pass(A_SECOND);

        verifyNoInteractions(movements);
    }

    @Test
    void zoneExit_shouldLeadNobodyBack_whenThePlayerHasLeftTheGame() {
        WorldLoopExtension.runInPass(() -> Lives.end(player));

        leaveTheZone(player);
        play.pass(A_SECOND);

        verifyNoInteractions(movements);
    }

    @Test
    void zoneExit_shouldLeadNobodyBack_whenOnlyTheSummonLeaves() {
        final Summon summon = mock(Summon.class);
        when(summon.asPlayer()).thenReturn(player);
        when(summon.getInstanceId()).thenReturn(INSIDE);

        leaveTheZone(summon);
        play.pass(A_SECOND);

        verifyNoInteractions(movements);
    }

    private void willRoll(int bound, int number) {
        rolls.add(new Roll(bound, number));
    }

    private static void comeIntoView(Attackable npc, Creature seen) {
        tell(npc.getTemplate(), new OnCreatureSee(npc, seen));
    }

    private void leaveTheZone(Creature creature) {
        tell(zoneListeners, new OnCreatureZoneExit(creature, zone));
    }

    private static void tell(ListenersContainer listeners, IBaseEvent event) {
        WorldLoopExtension.runInPass(
                () -> listeners.getListeners(event.getType()).forEach(listener -> listener.executeEvent(event, null)));
    }
}

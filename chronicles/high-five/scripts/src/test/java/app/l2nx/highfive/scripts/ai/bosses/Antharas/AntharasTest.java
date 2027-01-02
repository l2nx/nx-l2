/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Antharas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBosses;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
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

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RAID_BOSS")
class AntharasTest {
    private static final int ANTHARAS = 29068;
    private static final int BEHEMOTH = 29069;
    private static final int HEART = 13001;
    private static final int CUBE = 31859;
    private static final int STONE = 3865;
    private static final Duration SCENE = Duration.ofSeconds(26);

    private final Bag bag = new Bag();
    private final GrandBosses bosses = mock(GrandBosses.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene scene = mock(Scene.class);
    private final Parties parties = mock(Parties.class);
    private final NoRestartZone nest = mock(NoRestartZone.class);
    private final List<Creature> inside = new ArrayList<>();
    private BossStatus status = BossStatus.ALIVE;
    private Runnable comeBack;
    private MockedStatic<ZoneManager> zones;
    private MockedStatic<World> world;
    private final ChangedSetting<RaidBossSettings> settings = ChangedSetting.of(
            GameSettings.RAID_BOSS, "antharas.gathering=30m", "antharas.respawn=264h", "antharas.respawn-spread=72h");
    private Antharas script;
    private ScriptPlay play;
    private Attackable boss;
    private Attackable cube;
    private Player player;

    @BeforeEach
    void setUp() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(anyInt(), eq(NoRestartZone.class))).thenReturn(nest);
        zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(manager);
        world = mockStatic(World.class);
        when(nest.getCharactersInside()).thenAnswer(_ -> List.copyOf(inside));
        when(nest.isCharacterInZone(any())).thenReturn(true);
        when(scenes.in(any())).thenReturn(scene);
        doAnswer(call -> {
                    List.copyOf(inside).stream()
                            .filter(Player.class::isInstance)
                            .map(Player.class::cast)
                            .filter(call.<Predicate<Player>>getArgument(1))
                            .forEach(player -> movements.teleport(
                                    player,
                                    call.<Supplier<Location>>getArgument(2).get()));
                    return null;
                })
                .when(movements)
                .sendAway(any(), any(), any());
        when(scenes.everywhere()).thenReturn(scene);
        when(bosses.status(ANTHARAS)).thenAnswer(_ -> status);
        doAnswer(call -> status = call.getArgument(1)).when(bosses).setStatus(eq(ANTHARAS), any());
        doAnswer(call -> comeBack = call.getArgument(2)).when(bosses).returnAt(eq(ANTHARAS), any(), any());
        doAnswer(call -> {
                    status = BossStatus.DEAD;
                    return comeBack = call.getArgument(2);
                })
                .when(bosses)
                .died(eq(ANTHARAS), any(), any());

        script = new Antharas(
                bosses,
                ScriptPlay.timers(),
                spawns,
                movements,
                ai,
                mock(Casting.class),
                mock(Death.class),
                scenes,
                bag,
                parties);
        play = new ScriptPlay(script);
        boss = play.npc(ANTHARAS);
        when(boss.getMaxHp()).thenReturn(100);
        when(boss.getCurrentHp()).thenReturn(100.0);
        cube = play.npc(CUBE);
        when(bosses.restore(eq(ANTHARAS), any())).thenReturn(boss);
        when(bosses.spawn(eq(ANTHARAS), any())).thenReturn(boss);
        when(bosses.find(ANTHARAS)).thenReturn(boss);
        when(spawns.spawn(eq(CUBE), any())).thenReturn(cube);
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> play.npc(call.getArgument(0)));
        player = play.player();
        when(player.isInsideRadius3D(any(), anyInt())).thenReturn(true);
        when(parties.raidOf(player)).thenReturn(List.of(player));
        when(parties.leadsRaid(player)).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        play.close();
        world.close();
        zones.close();
        settings.close();
    }

    @ParameterizedTest(name = "{0}, {1} inside, leader {2}, stone {3}")
    @CsvSource({
        "DEAD, 0, true, true, 13001-01.html",
        "IN_FIGHT, 0, true, true, 13001-02.html",
        "ALIVE, 200, true, true, 13001-04.html",
        "ALIVE, 0, false, true, 13001-05.html",
        "ALIVE, 0, true, false, 13001-03.html"
    })
    void entry_shouldBeRefused(BossStatus now, int players, boolean leads, boolean stone, String page) {
        play.start();
        status = now;
        when(nest.getPlayerCount()).thenReturn(players);
        when(parties.leadsRaid(player)).thenReturn(leads);
        if (stone) {
            bag.with(STONE, 1);
        }

        play.click(player, HEART, "ENTER");

        assertThat(play.pagesOf(player)).containsExactly(page);
        verify(movements, never()).teleport(eq(player), any());
    }

    @Test
    void firstEntry_shouldBringTheBossAfterTheWaitingTime() {
        play.start();
        enter();
        assertThat(status).isEqualTo(BossStatus.WAITING);

        play.pass(Duration.ofMinutes(29));
        assertThat(status).isEqualTo(BossStatus.WAITING);
        play.pass(Duration.ofMinutes(1));

        assertThat(status).isEqualTo(BossStatus.IN_FIGHT);
        verify(movements).teleport(eq(boss), any());
    }

    @Test
    void secondEntry_shouldNotStartTheWaitingAgain() {
        play.start();
        enter();
        play.pass(Duration.ofMinutes(20));
        enter();

        play.pass(Duration.ofMinutes(10));

        assertThat(status).isEqualTo(BossStatus.IN_FIGHT);
        play.pass(Duration.ofMinutes(20));
        verify(scene, times(1)).sound("BS02_A");
    }

    @Test
    void fight_shouldBeAbandoned_whenNobodyStrikesForAWhile() {
        fight();
        inside.addAll(List.of(boss, player, play.npc(BEHEMOTH)));

        play.pass(Duration.ofMinutes(17));

        assertThat(status).isEqualTo(BossStatus.ALIVE);
        verify(movements).teleport(eq(player), any());
        verify(spawns, never()).despawn(boss);
        verify(ai).giveUp(boss);
    }

    @Test
    void fight_shouldGoOn_whilePlayersStrike() {
        fight();

        for (int i = 0; i < 20; i++) {
            play.pass(Duration.ofMinutes(1));
            play.attack(player, boss, false);
        }

        assertThat(status).isEqualTo(BossStatus.IN_FIGHT);
    }

    @Test
    void timersOfAnEndedFight_shouldNotRunIntoTheNext() {
        fight();
        WorldLoopExtension.runInPass(() -> assertThat(script.abort()).isTrue());
        clearInvocations(spawns);

        play.pass(Duration.ofMinutes(10));

        verify(spawns, never()).spawnNear(anyInt(), any());
    }

    @Test
    void attack_shouldThrowThePlayerOut_whenThereIsNoFight() {
        play.start();

        play.attack(player, boss, false);

        verify(movements).teleport(eq(player), any());
    }

    @Test
    void recovery_shouldBeSlowedInAFight_andLeftAloneAfterIt() {
        fight();
        play.attack(player, boss, false);
        clearInvocations(ai);

        play.pass(Duration.ofMinutes(1));
        verify(ai).castOnSelf(eq(boss), any());
        WorldLoopExtension.runInPass(script::abort);
        play.pass(Duration.ofMinutes(5));

        verify(ai).castOnSelf(eq(boss), any());
    }

    @Test
    void minions_shouldComeEveryFiveMinutes() {
        fight();

        play.attack(player, boss, false);
        play.pass(Duration.ofMinutes(5));

        verify(spawns, atLeastOnce()).spawnNear(eq(BEHEMOTH), any());
    }

    @Test
    void minions_shouldKeepComing_whenPlayersKillThemAll() {
        final List<Attackable> wave = new ArrayList<>();
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            wave.add(play.npc(call.getArgument(0)));
            return wave.getLast();
        });
        fight();

        for (int i = 0; i < 40; i++) {
            wave.forEach(minion -> play.kill(player, minion));
            wave.clear();
            play.attack(player, boss, false);
            play.pass(Duration.ofMinutes(5));
        }

        assertThat(wave).isNotEmpty();
    }

    @Test
    void lastBlow_shouldLeaveThePlayerInTheNest() {
        fight();

        play.die(boss);
        play.attack(player, boss, false);

        verify(movements, never()).teleport(eq(player), any());
    }

    @Test
    void death_shouldStoreTheReturn_andEmptyTheNestLater() {
        fight();

        play.die(boss);
        inside.add(player);

        assertThat(status).isEqualTo(BossStatus.DEAD);
        verify(movements, never()).teleport(eq(player), any());
        play.pass(Duration.ofMinutes(15));
        verify(movements).teleport(eq(player), any());
        verify(spawns).despawn(cube);
    }

    @Test
    void nest_shouldNotBeEmptied_whenTheBossIsBackAlready() {
        fight();
        play.die(boss);
        WorldLoopExtension.runInPass(comeBack);
        inside.add(player);

        play.pass(Duration.ofMinutes(15));

        verify(movements, never()).teleport(eq(player), any());
        verify(spawns).despawn(cube);
    }

    @Test
    void comeBack_shouldBringTheBossAlive() {
        fight();
        play.die(boss);

        WorldLoopExtension.runInPass(comeBack);

        assertThat(status).isEqualTo(BossStatus.ALIVE);
        verify(bosses).spawn(eq(ANTHARAS), any());
    }

    @Test
    void restart_shouldContinueTheFight_whereTheBossStood() {
        status = BossStatus.IN_FIGHT;
        final Location place = new Location(1, 2, 3);
        when(bosses.storedPlace(ANTHARAS)).thenReturn(place);

        play.start();

        verify(bosses).restore(ANTHARAS, place);
        play.pass(Duration.ofMinutes(17));
        assertThat(status).isEqualTo(BossStatus.ALIVE);
    }

    @Test
    void restart_shouldWaitAgain_whenTheRaidWasWaiting() {
        status = BossStatus.WAITING;
        play.start();

        play.pass(Duration.ofMinutes(30));

        assertThat(status).isEqualTo(BossStatus.IN_FIGHT);
    }

    @Test
    void restart_shouldKeepTheDate_whenTheBossIsDead() {
        status = BossStatus.DEAD;
        final Instant date = Instant.parse("2026-01-09T00:00:00Z");
        when(bosses.storedReturn(ANTHARAS)).thenReturn(date);

        play.start();

        verify(bosses).returnAt(eq(ANTHARAS), eq(date), any());
        verify(bosses, never()).restore(anyInt(), any());
    }

    @Test
    void skipWaiting_shouldBringTheBossAtOnce_andOnlyWhileTheRaidWaits() {
        play.start();
        assertThat(WorldLoopExtension.callInPass(script::skipWaiting)).isFalse();
        enter();

        assertThat(WorldLoopExtension.callInPass(script::skipWaiting)).isTrue();

        assertThat(status).isEqualTo(BossStatus.IN_FIGHT);
        assertThat(WorldLoopExtension.callInPass(script::skipWaiting)).isFalse();
    }

    @Test
    void abort_shouldLeaveGameMastersInside() {
        fight();
        final Player master = play.player();
        when(master.isGM()).thenReturn(true);
        inside.addAll(List.of(player, master));

        WorldLoopExtension.runInPass(script::abort);

        verify(movements).teleport(eq(player), any());
        verify(movements, never()).teleport(eq(master), any());
    }

    private void enter() {
        bag.with(STONE, 1);
        play.click(player, HEART, "ENTER");
    }

    /** With the opening scene over; nobody was moved yet. */
    private void fight() {
        play.start();
        enter();
        WorldLoopExtension.runInPass(script::skipWaiting);
        play.pass(SCENE);
        clearInvocations(movements);
    }

    /** A game master has put it up. */
    @Test
    void deathOfASecondOne_shouldNotEndTheFight() {
        fight();

        play.die(play.npc(ANTHARAS));

        assertThat(status).isEqualTo(BossStatus.IN_FIGHT);
        verify(spawns, never()).spawn(eq(CUBE), any());
        play.pass(Duration.ofMinutes(17));
        assertThat(status).as("the fight goes on, and is given up in the end").isEqualTo(BossStatus.ALIVE);
    }
}

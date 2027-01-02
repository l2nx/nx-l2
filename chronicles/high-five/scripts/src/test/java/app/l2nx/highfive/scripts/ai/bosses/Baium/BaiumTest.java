/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Baium;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.bosses.StagedBosses;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RAID_BOSS")
class BaiumTest {
    private static final int BAIUM = 29_020;
    private static final int STATUE = 29_025;
    private static final int VORTEX = 31_862;
    private static final int ARCHANGEL = 29_021;
    private static final int CUBE = 31_842;
    private static final int BLOODED_FABRIC = 4_295;
    private static final int GIFT = 4_136;
    private static final int HEAL_OF_BAIUM = 4_135;
    private static final Location BEFORE_HIM = new Location(115_910, 17_337, 10_105);
    private static final Duration AWAKENING = Duration.ofSeconds(27);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final StagedBosses bosses = new StagedBosses(() -> this.play);
    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene scene = mock(Scene.class);
    private final Speech speech = mock(Speech.class);
    private final Bag bag = new Bag();
    private final NoRestartZone roof = mock(NoRestartZone.class);
    private final List<Creature> inside = new ArrayList<>();
    private final List<Attackable> angels = new ArrayList<>();
    private final List<Npc> statues = new ArrayList<>();
    private final List<Npc> cubes = new ArrayList<>();
    private final ChangedSetting<RaidBossSettings> settings =
            ChangedSetting.of(GameSettings.RAID_BOSS, "baium.respawn=120h", "baium.respawn-spread=3h");
    private MockedStatic<ZoneManager> zones;
    private MockedStatic<World> world;
    private Baium script;
    private ScriptPlay play;
    private Player waker;
    private Player another;
    private int nextHandle = 1_000;

    @BeforeEach
    void setUp() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(anyInt(), eq(NoRestartZone.class))).thenReturn(roof);
        zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(manager);
        when(roof.isInsideZone(any(Creature.class))).thenAnswer(call -> inside.contains(call.<Creature>getArgument(0)));
        when(roof.getCharactersInside()).thenAnswer(_ -> List.copyOf(inside));
        when(roof.getPlayersInside()).thenReturn(List.of());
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
        when(casting.canCast(any(), any())).thenReturn(true);

        when(spawns.spawn(eq(STATUE), any())).thenAnswer(_ -> appear(STATUE, statues));
        when(spawns.spawn(eq(CUBE), any())).thenAnswer(_ -> appear(CUBE, cubes));
        when(spawns.spawn(eq(ARCHANGEL), any(), anyInt(), anyBoolean(), anyBoolean()))
                .thenAnswer(_ -> appear(ARCHANGEL, angels));
        doAnswer(call -> {
                    final Npc gone = call.getArgument(0);
                    inside.remove(gone);
                    Lives.end(gone);
                    return null;
                })
                .when(spawns)
                .despawn(any());

        script = new Baium(bosses.service, ScriptPlay.timers(), spawns, movements, ai, casting, scenes, speech, bag);
        play = new ScriptPlay(script);
        world = mockStatic(World.class);
        world.when(() -> World.forFirstVisibleObjectInRange(any(), any(), anyInt(), any(), any()))
                .thenAnswer(call -> {
                    inside.stream()
                            .filter(call.<Class<?>>getArgument(1)::isInstance)
                            .filter(call.<Predicate<Object>>getArgument(3))
                            .findFirst()
                            .ifPresent(call.<Consumer<Object>>getArgument(4));
                    return null;
                });
        bosses.whenOneComes = baium -> {
            named(baium);
            inside.add(baium);
            when(baium.isInCombat()).thenReturn(true);
            life(baium, 1);
        };
        waker = player("Waker");
        another = player("Another");
    }

    private <T extends Npc> Attackable appear(int id, List<? super Attackable> among) {
        final Attackable npc = play.npc(id);
        Lives.begin(npc);
        named(npc);
        inside.add(npc);
        among.add(npc);
        return npc;
    }

    private <T extends Creature> T named(T creature) {
        final int handle = nextHandle++;
        when(creature.getObjectId()).thenReturn(handle);
        world.when(() -> World.findObject(handle)).thenReturn(creature);
        if (creature instanceof Player player) {
            world.when(() -> World.getPlayer(handle)).thenReturn(player);
        }
        return creature;
    }

    private Player player(String name) {
        final Player player = named(play.player());
        when(player.getName()).thenReturn(name);
        when(player.isInsideRadius3D(any(), anyInt())).thenReturn(true);
        inside.add(player);
        return player;
    }

    private static void life(Attackable npc, double part) {
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getCurrentHp()).thenReturn(1_000 * part);
    }

    @AfterEach
    void close() {
        settings.close();
        play.close();
        world.close();
        zones.close();
    }

    /** From the statue to his first step. */
    private Attackable wake() {
        play.start();
        play.click(waker, statues.getLast(), "WAKE_UP");
        play.pass(AWAKENING);
        return bosses.came.getLast();
    }

    private void leaveTheWorld(Player player) {
        final int handle = player.getObjectId();
        world.when(() -> World.getPlayer(handle)).thenReturn(null);
        world.when(() -> World.findObject(handle)).thenReturn(null);
        inside.remove(player);
    }

    private static SkillHolder skill(int id) {
        return argThat(holder -> (holder != null) && (holder.getSkillId() == id));
    }

    @ParameterizedTest(name = "{0}, with a fabric: {1}")
    @CsvSource({
        "ALIVE, false, 31862-01.html",
        "WAITING, true, 31862-02.html",
        "IN_FIGHT, true, 31862-02.html",
        "DEAD, true, 31862-03.html"
    })
    void vortex_shouldKeepOutWhoComesAtTheWrongTime_andLeaveThemTheFabric(BossStatus now, boolean fabric, String page) {
        bosses.status = now;
        if (fabric) {
            bag.with(BLOODED_FABRIC, 1);
        }

        play.click(waker, VORTEX, "ENTER");

        assertThat(play.pagesOf(waker)).containsExactly(page);
        assertThat(bag.count(waker, BLOODED_FABRIC)).isEqualTo(fabric ? 1 : 0);
        verifyNoInteractions(movements);
    }

    @Test
    void vortex_shouldTakeAFabricForTheWay() {
        bag.with(BLOODED_FABRIC, 2);

        play.click(waker, VORTEX, "ENTER");

        assertThat(bag.content()).isEqualTo(Map.of(BLOODED_FABRIC, 1L));
        verify(movements).teleport(eq(waker), any());
    }

    @Test
    void awakening_shouldEndWithTheDeathOfWhoWokeHim_andFiveAngels() {
        play.start();
        play.click(waker, statues.getFirst(), "WAKE_UP");
        final Attackable baium = bosses.came.getFirst();
        assertThat(bosses.status).isEqualTo(BossStatus.WAITING);
        verify(ai).pause(baium);

        play.pass(Duration.ofMillis(15_900));
        verifyNoInteractions(movements);
        play.pass(Duration.ofMillis(100));
        verify(movements).teleport(waker, BEFORE_HIM);
        play.pass(Duration.ofSeconds(3));
        verify(casting).cast(eq(baium), eq(waker), skill(GIFT));
        verify(speech).say(baium, NpcStringId.HOW_DARE_YOU_WAKE_ME_NOW_YOU_SHALL_DIE, "Waker");
        play.pass(Duration.ofMillis(7_900));
        assertThat(angels).isEmpty();
        play.pass(Duration.ofMillis(100));

        assertThat(angels).hasSize(5);
        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
        verify(ai).resume(baium);
        verify(ai).attack(baium, waker);
    }

    @Test
    void secondClick_shouldNotWakeAnotherOne() {
        play.start();
        final Npc statue = statues.getFirst();
        play.click(waker, statue, "WAKE_UP");
        play.click(another, statue, "WAKE_UP");

        assertThat(bosses.came).hasSize(1);
    }

    @Test
    void anotherPlayer_shouldBeStruckFirst_whenWhoWokeHimHasLeft() {
        play.start();
        play.click(waker, statues.getFirst(), "WAKE_UP");
        leaveTheWorld(waker);
        play.pass(AWAKENING);

        verify(movements).teleport(another, BEFORE_HIM);
        verify(casting).cast(any(), eq(another), skill(GIFT));
        verify(ai).attack(bosses.came.getFirst(), another);
    }

    /** As before: he rises for nobody, and his patience ends as with a raid that has gone. */
    @Test
    void awakening_shouldGoOnToItsEnd_whenNobodyIsLeft() {
        play.start();
        play.click(waker, statues.getFirst(), "WAKE_UP");
        leaveTheWorld(waker);
        leaveTheWorld(another);
        play.pass(AWAKENING);
        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
        assertThat(angels).hasSize(5);

        play.pass(Duration.ofMinutes(29));
        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
        play.pass(Duration.ofMinutes(2));

        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        assertThat(statues).hasSize(2);
    }

    /** Who has paid the fabric has lost it: they stand on the roof before a statue, and may wake him again. */
    @Test
    void restart_shouldMakeHimAStatueAgain_whenItCameDuringHisAwakening() {
        bosses.status = BossStatus.WAITING;

        play.start();

        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        assertThat(statues).hasSize(1);
        assertThat(bosses.came).isEmpty();
    }

    @Test
    void restart_shouldContinueTheFight_whereHeStood() {
        final Location stored = new Location(1, 2, 3);
        when(bosses.service.storedPlace(BAIUM)).thenReturn(stored);
        bosses.status = BossStatus.IN_FIGHT;

        play.start();

        verify(bosses.service).restore(BAIUM, stored);
        assertThat(angels).hasSize(5);
        assertThat(statues).isEmpty();
        play.pass(Duration.ofMinutes(31));
        assertThat(statues).hasSize(1);
    }

    @Test
    void restart_shouldKeepTheDateOfHisReturn() {
        final Instant date = Instant.parse("2027-01-01T00:00:00Z");
        bosses.status = BossStatus.DEAD;
        bosses.comesBack = date;

        play.start();
        assertThat(statues).isEmpty();
        assertThat(bosses.comesBack).isEqualTo(date);

        bosses.comeBack();
        assertThat(statues).hasSize(1);
        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
    }

    @Test
    void death_shouldKeepHimAwayForTheTimeOfTheSettings() {
        final Attackable baium = wake();
        Duration least = Duration.ofDays(365);
        Duration most = Duration.ZERO;
        for (int death = 0; death < 300; death++) {
            play.die(baium);
            final Duration away = bosses.away();
            least = away.compareTo(least) < 0 ? away : least;
            most = away.compareTo(most) > 0 ? away : most;
        }

        assertThat(least).isBetween(Duration.ofHours(117), Duration.ofHours(117).plusMinutes(10));
        assertThat(most).isBetween(Duration.ofHours(123).minusMinutes(10), Duration.ofHours(123));
    }

    @Test
    void roof_shouldBeClearedAQuarterOfAnHourAfterHisDeath() {
        final Attackable baium = wake();
        when(baium.isDead()).thenReturn(true);
        play.die(baium);
        clearInvocations(movements);

        play.pass(Duration.ofMinutes(15).minusSeconds(1));
        verifyNoInteractions(movements);
        play.pass(Duration.ofSeconds(1));

        verify(movements).teleport(eq(waker), any());
        angels.forEach(angel -> verify(spawns).despawn(angel));
        assertThat(inside).doesNotContainAnyElementsOf(cubes);
    }

    @Test
    void roof_shouldNotBeCleared_whenAGameMasterHasCalledHimBack() {
        final Attackable baium = wake();
        when(baium.isDead()).thenReturn(true);
        play.die(baium);
        bosses.comeBack();
        clearInvocations(movements);

        play.pass(Duration.ofMinutes(16));

        assertThat(inside).contains(statues.getLast());
        verifyNoInteractions(movements);
    }

    @Test
    void patience_shouldLast_whileSomebodyStrikesAnAngel() {
        wake();
        play.pass(Duration.ofMinutes(29));
        play.attack(waker, angels.getFirst(), false);
        play.pass(Duration.ofMinutes(29));
        assertThat(statues).hasSize(1);
        play.pass(Duration.ofMinutes(2));

        assertThat(statues).hasSize(2);
        assertThat(inside).doesNotContainAnyElementsOf(angels).doesNotContain(bosses.came.getFirst());
    }

    /** A game master has put up a second one. */
    private Attackable second() {
        final Attackable second = play.npc(BAIUM);
        when(spawns.find(BAIUM)).thenReturn(second);
        return second;
    }

    @Test
    void patience_shouldBeThatOfTheBossWhoFights_whenThereAreTwo() {
        wake();
        second();
        play.pass(Duration.ofMinutes(29));

        play.attack(waker, angels.getFirst(), false);
        play.pass(Duration.ofMinutes(29));

        assertThat(statues).hasSize(1);
    }

    @Test
    void deathOfTheSecondOne_shouldNotEndTheFight() {
        wake();

        play.die(second());

        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
        assertThat(cubes).isEmpty();
    }

    @Test
    void bossWhoFights_shouldBecomeTheStatue_whenThereAreTwo() {
        final Attackable baium = wake();
        final Attackable second = second();
        inside.remove(baium);

        play.pass(Duration.ofMinutes(31));

        assertThat(statues).hasSize(2);
        verify(spawns).despawn(baium);
        verify(spawns, never()).despawn(second);
    }

    @Test
    void baium_shouldBecomeAStatue_alsoWhenTheFightHasLedHimOffTheRoof() {
        final Attackable baium = wake();
        inside.remove(baium);

        play.pass(Duration.ofMinutes(31));

        assertThat(statues).hasSize(2);
        verify(spawns).despawn(baium);
    }

    @Test
    void baium_shouldHealHimself_onlyWoundedAndLeftAlone() {
        final Attackable baium = wake();
        life(baium, 0.75);
        play.pass(Duration.ofMinutes(7));
        verify(casting, never()).cast(any(), any(), skill(HEAL_OF_BAIUM));

        life(baium, 0.74);
        play.attack(waker, baium, false);
        play.pass(Duration.ofMinutes(4));
        verify(casting, never()).cast(any(), any(), skill(HEAL_OF_BAIUM));
        play.pass(Duration.ofMinutes(2));
        verify(casting).cast(eq(baium), eq(baium), skill(HEAL_OF_BAIUM));
    }

    static Stream<Arguments> skillsByHealth() {
        return Stream.of(
                Arguments.of(0.76, List.of(4_127, 4_128, 4_129)),
                Arguments.of(0.75, List.of(4_127, 4_128, 4_129, 4_131)),
                Arguments.of(0.5, List.of(4_127, 4_128, 4_129, 4_130, 4_131)),
                Arguments.of(0.2, List.of(4_127, 4_128, 4_129, 4_130, 4_131)));
    }

    @ParameterizedTest(name = "with {0} of his health: {1}")
    @MethodSource("skillsByHealth")
    void baium_shouldKnowMoreSkills_theWeakerHeIs(double health, List<Integer> skills) {
        final Attackable baium = wake();
        life(baium, health);
        clearInvocations(casting);
        final Map<Integer, Integer> cast = new TreeMap<>();
        doAnswer(call -> cast.merge(call.<SkillHolder>getArgument(2).getSkillId(), 1, Integer::sum))
                .when(casting)
                .cast(any(), any(Creature.class), any());

        for (int blow = 0; blow < 1_000; blow++) {
            play.attack(waker, baium, false);
        }

        assertThat(cast.keySet()).isEqualTo(new TreeSet<>(skills));
        skills.stream()
                .filter(id -> id != 4_127)
                .forEach(id -> assertThat(cast.get(id)).as("casts of " + id).isBetween(40, 150));
    }

    @Test
    void baium_shouldAimAtWhoStrikesHardest_andASwordCountsMoreThanASpell() {
        final Attackable baium = wake();
        play.attack(another, baium, 1_000, mock(Skill.class));
        clearInvocations(casting);

        play.attack(waker, baium, 1_000, null);

        verify(casting).cast(eq(baium), eq(waker), any());
    }

    @Test
    void healerInSight_shouldDrawHimOffTheMore_theWeakerHeIs() {
        final Attackable baium = wake();
        when(another.isInCategory(CategoryType.CLERIC_GROUP)).thenReturn(true);
        life(baium, 0.2);
        play.see(baium, another);
        clearInvocations(casting);
        when(baium.isCastingNow()).thenReturn(false);

        play.see(baium, another);

        verify(casting).cast(eq(baium), eq(another), any());
    }

    @Test
    void baium_shouldNotCast_whileHeRisesOrCasts() {
        play.start();
        play.click(waker, statues.getFirst(), "WAKE_UP");
        final Attackable baium = bosses.came.getFirst();
        when(baium.isCoreAIDisabled()).thenReturn(true);
        play.attack(waker, baium, false);
        when(baium.isCoreAIDisabled()).thenReturn(false);
        when(baium.isCastingNow()).thenReturn(true);
        play.attack(waker, baium, false);

        verifyNoInteractions(casting);
    }

    @Test
    void baium_shouldBeBroughtBack_whenHeCastsOffTheRoof() {
        final Attackable baium = wake();
        clearInvocations(movements);
        play.finishCast(baium, mock(Skill.class));
        verifyNoInteractions(movements);

        inside.remove(baium);
        play.finishCast(baium, mock(Skill.class));

        verify(movements).teleport(eq(baium), any());
    }

    @Test
    void angels_shouldTurnToAPlayer_andToBaiumOnlyWithNobodyNear() {
        final Attackable baium = wake();
        final Attackable angel = angels.getFirst();
        play.pass(Duration.ofSeconds(5));
        verify(ai).attack(angel, waker);

        leaveTheWorld(waker);
        leaveTheWorld(another);
        play.pass(Duration.ofSeconds(5));
        verify(ai).attack(angel, baium);

        when(ai.enemyOf(angel)).thenReturn(another);
        inside.add(another);
        clearInvocations(ai);
        play.pass(Duration.ofSeconds(5));
        verify(ai).attack(angel, another);
        verify(ai, never()).forgetHate(angel);
    }

    @Test
    void gameMaster_shouldAbortTheAwakeningAndTheFight_andCallHimBackOnlyWhenDead() {
        play.start();
        assertThat(inPass(script::abort)).isFalse();
        assertThat(inPass(script::respawn)).isFalse();
        assertThat(inPass(script::removeMinions)).isFalse();
        play.click(waker, statues.getFirst(), "WAKE_UP");
        assertThat(inPass(script::removeMinions)).isFalse();
        assertThat(inPass(script::abort)).isTrue();
        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        play.pass(Duration.ofMinutes(1));
        assertThat(angels).as("his awakening is over").isEmpty();

        play.click(waker, statues.getLast(), "WAKE_UP");
        play.pass(AWAKENING);
        assertThat(inPass(script::removeMinions)).isTrue();
        angels.forEach(angel -> verify(spawns, times(1)).despawn(angel));

        play.die(bosses.came.getLast());
        assertThat(inPass(script::respawn)).isTrue();
        verify(bosses.service).returnNow(BAIUM);
    }

    private static boolean inPass(Supplier<Boolean> command) {
        return WorldLoopExtension.callInPass(command::get);
    }
}

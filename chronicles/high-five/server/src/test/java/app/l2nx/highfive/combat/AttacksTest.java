/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.karma.KarmaSettings;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.KARMA")
class AttacksTest {
    private final Player attacker = WorldTestObjects.player(1);
    private final Player enemy = WorldTestObjects.player(2);
    private boolean inSight = true;
    private boolean hasArrows;

    @BeforeEach
    void bothStandSideBySide() {
        when(attacker.getAI()).thenReturn(mock(PlayerAI.class));
        when(attacker.getStat()).thenReturn(mock(PlayerStat.class));
        when(attacker.isInSurroundingRegion(any())).thenReturn(true);
        when(attacker.getAttackType()).thenReturn(WeaponType.SWORD);
        // A second for a swing.
        when(attacker.getStat().getPAtkSpd()).thenReturn(500.0);
        when(enemy.isTargetable()).thenReturn(true);
    }

    private int flag() {
        return WorldLoopExtension.callInPass(() -> (int) PvpFlag.of(attacker));
    }

    @Test
    void start_shouldLastUntilTheNextSwing() {
        attack(enemy);

        assertThat(WorldLoopExtension.callInPass(() -> Attacks.isAttacking(attacker)))
                .isTrue();
        assertThat(WorldLoopExtension.callInPass(() -> Attacks.isAttacking(enemy)))
                .isFalse();
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        assertThat(WorldLoopExtension.callInPass(() -> Attacks.isAttacking(attacker)))
                .isFalse();
    }

    @Test
    void start_shouldNotBegin_whileTheClientLoadsThePlace() {
        when(attacker.isTeleporting()).thenReturn(true);

        attack(enemy);

        assertThat(WorldLoopExtension.callInPass(() -> Attacks.isAttacking(attacker)))
                .isFalse();
        verify(attacker).tell(ActionCancelled.INSTANCE);
    }

    /** Each question works the stat out anew. */
    @Test
    void start_shouldAskForTheSpeedOnce() {
        attack(enemy);

        verify(attacker.getStat()).getPAtkSpd();
    }

    @ParameterizedTest(name = "in a PvP zone {0}: flagged {1}")
    @CsvSource({"false, 1", "true, 0"})
    void start_shouldFlagWhoAttacksAPlayer_outsideAPvpZone(boolean inside, int flag) {
        when(attacker.isInsideZone(ZoneId.PVP)).thenReturn(inside);

        attack(enemy);

        assertThat(flag()).isEqualTo(flag);
    }

    @Test
    void start_shouldNotFlagTheMaster_whenItAttacksItsOwnSummon() {
        final Summon summon = mock(Summon.class);
        when(summon.isTargetable()).thenReturn(true);
        when(attacker.getSummon()).thenReturn(summon);

        attack(summon);

        assertThat(flag()).isZero();
    }

    @ParameterizedTest(name = "cursed weapon {0}, invulnerable {1}, hero {2} against a cursed one {3}: {4}")
    @CsvSource({
        "true, false, false, false, true",
        "true, true, false, false, false",
        "false, false, true, true, true",
        "false, false, true, false, false",
        "false, false, false, true, false"
    })
    void start_shouldTakeTheCp_betweenACursedWeaponAndItsHunters(
            boolean cursed, boolean invulnerable, boolean hero, boolean enemyIsCursed, boolean taken) {
        WorldLoopExtension.runInPass(() -> Ranks.keep(attacker, false, hero));
        when(enemy.isInvul()).thenReturn(invulnerable);
        WorldLoopExtension.runInPass(() -> {
            enemy.vitals().setCp(100, 100);
            if (cursed) {
                CursedHolders.take(attacker, 8_190);
            }
            if (enemyIsCursed) {
                CursedHolders.take(enemy, 8_190);
            }
        });

        attack(enemy);

        assertThat(WorldLoopExtension.<Double>callInPass(() -> enemy.vitals().cp()))
                .isEqualTo(taken ? 0 : 100);
    }

    @Test
    void start_shouldTryAgainOnce_howeverOftenAnArcherWithoutMpClicks() {
        final Weapon bow = mock(Weapon.class);
        when(bow.isAttackWeapon()).thenReturn(true);
        when(bow.isRange()).thenReturn(true);
        when(bow.isBow()).thenReturn(true);
        when(attacker.getActiveWeaponItem()).thenReturn(bow);
        when(attacker.getAttackType()).thenReturn(WeaponType.BOW);
        hasArrows = true;
        when(attacker.calcStat(eq(Stat.BOW_MP_CONSUME_RATE), anyDouble(), any(), any()))
                .thenReturn(5.0);

        for (int i = 0; i < 10; i++) {
            attack(enemy);
        }
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        verify(attacker.getAI()).notifyActionReadyToAct();

        attack(enemy);
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        verify(attacker.getAI(), times(2)).notifyActionReadyToAct();
    }

    @ParameterizedTest(name = "karma {0} attacks karma {1}: {2}")
    @CsvSource({"0, 100, true", "100, 0, false", "0, 0, false"})
    void start_shouldStrikeInAPeaceZone_onlyARedTarget_whenTheServerAllowsIt(
            int ofTheAttacker, int ofTheEnemy, boolean strikes) {
        final ChangedSetting<KarmaSettings> allowed = ChangedSetting.of(GameSettings.KARMA, "attackable-in-peace=true");
        final InstanceManager instances = mock(InstanceManager.class);
        when(instances.getInstance(anyInt())).thenReturn(mock(Instance.class));
        for (Player player : List.of(attacker, enemy)) {
            when(player.isPlayable()).thenReturn(true);
            when(player.controller()).thenReturn(player);
            when(player.getAccessLevel()).thenReturn(mock(AccessLevel.class));
            when(player.isInsideZone(ZoneId.PEACE)).thenReturn(true);
            when(player.isInsidePeaceZone(any(Player.class))).thenCallRealMethod();
            when(player.isInsidePeaceZone(any(Player.class), any(WorldObject.class)))
                    .thenCallRealMethod();
            when(player.isInsidePeaceZone(any(WorldObject.class), any(WorldObject.class)))
                    .thenCallRealMethod();
        }
        WorldLoopExtension.runInPass(() -> Karma.set(attacker, ofTheAttacker));
        WorldLoopExtension.runInPass(() -> Karma.set(enemy, ofTheEnemy));
        try (MockedStatic<InstanceManager> bridge = mockStatic(InstanceManager.class);
                MockedStatic<TerritoryWarManager> war = mockStatic(TerritoryWarManager.class)) {
            bridge.when(InstanceManager::getInstance).thenReturn(instances);
            war.when(TerritoryWarManager::getInstance).thenReturn(mock(TerritoryWarManager.class));

            attack(enemy);
        } finally {
            allowed.close();
        }

        assertThat(WorldLoopExtension.callInPass(() -> Attacks.isAttacking(attacker)))
                .isEqualTo(strikes);
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                refusal(
                        "the attacker may not attack now",
                        test -> when(test.attacker.isAttackDisabled()).thenReturn(true)),
                refusal(
                        "the target cannot be chosen",
                        test -> when(test.enemy.isTargetable()).thenReturn(false)),
                refusal(
                        "the target is not near",
                        test -> when(test.attacker.isInSurroundingRegion(test.enemy))
                                .thenReturn(false)),
                refusal("the target is dead", test -> when(test.enemy.isDead()).thenReturn(true)),
                refusal("the target is behind a wall", test -> test.inSight = false),
                refusal(
                        "the attacker watches a fight from outside",
                        test -> WorldLoopExtension.runInPass(() -> Observers.begin(test.attacker))),
                refusal("the attacker holds a fishing rod", test -> {
                    final Weapon rod = mock(Weapon.class);
                    when(rod.getItemType()).thenReturn(WeaponType.FISHINGROD);
                    when(test.attacker.getActiveWeaponItem()).thenReturn(rod);
                }),
                refusal("the shape of the attacker cannot fight", test -> {
                    WorldLoopExtension.runInPass(() -> Shapes.set(test.attacker, mock(Transform.class)));
                }));
    }

    private static Arguments refusal(String name, Consumer<AttacksTest> given) {
        return arguments(named(name, given));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void start_shouldNotStrike(Consumer<AttacksTest> given) {
        given.accept(this);

        attack(enemy);

        assertThat(WorldLoopExtension.callInPass(() -> Attacks.isAttacking(attacker)))
                .isFalse();
        assertThat(flag()).isZero();
    }

    /** The bow of the client is drawn as long as the server takes to reload it. */
    @Test
    void start_shouldTakeTheMpOfOneShot_andReloadBeforeTheNext() {
        final PlayerStatus status = takeABow();
        hasArrows = true;

        attack(enemy);
        verify(status).reduceMp(5);

        WorldLoopExtension.passAfter(Duration.ofMillis(2_400));
        attack(enemy);
        verify(status).reduceMp(5);

        WorldLoopExtension.passAfter(Duration.ofMillis(100));
        attack(enemy);
        verify(status, times(2)).reduceMp(5);
    }

    @Test
    void start_shouldStop_whenTheArcherHasNoArrows() {
        final PlayerStatus status = takeABow();

        attack(enemy);

        assertThat(WorldLoopExtension.callInPass(() -> Attacks.isAttacking(attacker)))
                .isFalse();
        verify(status, never()).reduceMp(anyDouble());
        verify(attacker.getAI()).setIntentionIdle();
        verify(attacker).tell(MessageKey.YOU_HAVE_RUN_OUT_OF_ARROWS);
    }

    /** A second for the shot and a second and a half to reload. */
    private PlayerStatus takeABow() {
        final Weapon bow = mock(Weapon.class);
        when(bow.isAttackWeapon()).thenReturn(true);
        when(bow.isRange()).thenReturn(true);
        when(bow.isBow()).thenReturn(true);
        when(bow.getReuseDelay()).thenReturn(2_253);
        final PlayerStatus status = mock(PlayerStatus.class);
        when(attacker.getStatus()).thenReturn(status);
        when(attacker.getActiveWeaponItem()).thenReturn(bow);
        when(attacker.getAttackType()).thenReturn(WeaponType.BOW);
        when(attacker.getCurrentMp()).thenReturn(100.0);
        when(attacker.calcStat(eq(Stat.BOW_MP_CONSUME_RATE), anyDouble(), any(), any()))
                .thenReturn(5.0);
        return status;
    }

    private void attack(Creature target) {
        try (MockedStatic<Geo> geo = mockStatic(Geo.class);
                MockedStatic<Formulas> formulas = mockStatic(Formulas.class);
                MockedStatic<Ammunition> ammunition = mockStatic(Ammunition.class);
                MockedStatic<AttackStanceTaskManager> stances = mockStatic(AttackStanceTaskManager.class)) {
            geo.when(() -> Geo.canSee(attacker, target)).thenReturn(inSight);
            ammunition.when(() -> Ammunition.takeInHand(eq(attacker), any())).thenReturn(hasArrows);
            stances.when(AttackStanceTaskManager::getInstance).thenReturn(mock(AttackStanceTaskManager.class));
            WorldLoopExtension.runInPass(() -> Attacks.start(attacker, target));
        }
    }
}

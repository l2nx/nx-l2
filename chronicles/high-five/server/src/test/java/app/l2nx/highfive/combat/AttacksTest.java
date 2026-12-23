/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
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

import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import java.time.Duration;
import java.util.List;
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
class AttacksTest {
    private final Player attacker = WorldTestObjects.player(1);
    private final Player enemy = WorldTestObjects.player(2);

    @BeforeEach
    void bothStandSideBySide() {
        when(attacker.getAI()).thenReturn(mock(PlayerAI.class));
        when(attacker.getStat()).thenReturn(mock(PlayerStat.class));
        when(attacker.isInSurroundingRegion(any())).thenReturn(true);
        when(attacker.getAttackType()).thenReturn(WeaponType.SWORD);
        when(attacker.calculateTimeBetweenAttacks()).thenReturn(1_000);
        when(enemy.isTargetable()).thenReturn(true);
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

    @ParameterizedTest(name = "in a PvP zone {0}: flagged {1}")
    @CsvSource({"false, 1", "true, 0"})
    void start_shouldFlagWhoAttacksAPlayer_outsideAPvpZone(boolean inside, int times) {
        when(attacker.isInsideZone(ZoneId.PVP)).thenReturn(inside);

        attack(enemy);

        verify(attacker, times(times)).updatePvPStatus(enemy);
    }

    @Test
    void start_shouldNotFlagTheMaster_whenItAttacksItsOwnSummon() {
        final Summon summon = mock(Summon.class);
        when(summon.isTargetable()).thenReturn(true);
        when(attacker.getSummon()).thenReturn(summon);

        attack(summon);

        verify(attacker, never()).updatePvPStatus(any());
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
        when(attacker.isCursedWeaponEquipped()).thenReturn(cursed);
        when(attacker.isHero()).thenReturn(hero);
        when(enemy.isInvul()).thenReturn(invulnerable);
        when(enemy.isCursedWeaponEquipped()).thenReturn(enemyIsCursed);
        WorldLoopExtension.runInPass(() -> enemy.vitals().setCp(100, 100));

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
        when(attacker.checkAndEquipArrows()).thenReturn(true);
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
        final boolean allowed = PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_BE_KILLED_IN_PEACEZONE;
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
        when(attacker.getKarma()).thenReturn(ofTheAttacker);
        when(enemy.getKarma()).thenReturn(ofTheEnemy);
        PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_BE_KILLED_IN_PEACEZONE = true;
        try (MockedStatic<InstanceManager> bridge = mockStatic(InstanceManager.class);
                MockedStatic<TerritoryWarManager> war = mockStatic(TerritoryWarManager.class)) {
            bridge.when(InstanceManager::getInstance).thenReturn(instances);
            war.when(TerritoryWarManager::getInstance).thenReturn(mock(TerritoryWarManager.class));

            attack(enemy);
        } finally {
            PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_BE_KILLED_IN_PEACEZONE = allowed;
        }

        assertThat(WorldLoopExtension.callInPass(() -> Attacks.isAttacking(attacker)))
                .isEqualTo(strikes);
    }

    private void attack(Creature target) {
        try (MockedStatic<Geo> geo = mockStatic(Geo.class);
                MockedStatic<Formulas> formulas = mockStatic(Formulas.class);
                MockedStatic<AttackStanceTaskManager> stances = mockStatic(AttackStanceTaskManager.class)) {
            geo.when(() -> Geo.canSee(attacker, target)).thenReturn(true);
            stances.when(AttackStanceTaskManager::getInstance).thenReturn(mock(AttackStanceTaskManager.class));
            WorldLoopExtension.runInPass(() -> Attacks.start(attacker, target));
        }
    }
}

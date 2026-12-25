/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.OlympiadManager;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.actor.instance.UCTower;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.combat.Disposition;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

/** The whole of it is held by the random cases on the booted server; here is what a failure there would not name. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DamageTest {
    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Test
    void strike_shouldTakeTheHealthOfAMonster_whichRemembersWhoDidIt() {
        WorldLoopExtension.runInPass(() -> {
            final Creature monster = new Monster(template());
            monster.setInvul(false);
            final Creature attacker = new Monster(template());
            Health.fillHpMp(monster);

            Damage.strike(monster, 100, attacker, null);
            monster.getStatus().stopHpMpRegeneration();

            assertThat(monster.getMaxHp() - monster.vitals().hp()).isEqualTo(100.0);
            assertThat(monster.isAttackedBy(attacker)).isTrue();
        });
    }

    @Test
    void strike_shouldLeaveAPeacefulNpcAlone() {
        WorldLoopExtension.runInPass(() -> {
            final Creature peaceful = new OlympiadManager(template());
            Health.fillHpMp(peaceful);

            Damage.strike(peaceful, 100, mock(Creature.class), null);

            assertThat(peaceful.vitals().hp()).isEqualTo(peaceful.getMaxHp());
        });
    }

    @ParameterizedTest(name = "{0}, trade {1}, craft {2}")
    @CsvSource({
        "SELL, true, false, true",
        "PACKAGE_SELL, true, false, true",
        "BUY, true, false, true",
        "MANUFACTURE, false, true, true",
        "SELL, false, true, false",
        "MANUFACTURE, true, false, false"
    })
    void strike_shouldSpareAnOfflineStore_whichItsSettingKeeps(
            PrivateStoreType kind, boolean trade, boolean craft, boolean spared) {
        final boolean noDamage = OfflineTradeConfig.OFFLINE_MODE_NO_DAMAGE;
        final boolean tradeEnabled = OfflineTradeConfig.OFFLINE_TRADE_ENABLE;
        final boolean craftEnabled = OfflineTradeConfig.OFFLINE_CRAFT_ENABLE;
        OfflineTradeConfig.OFFLINE_MODE_NO_DAMAGE = true;
        OfflineTradeConfig.OFFLINE_TRADE_ENABLE = trade;
        OfflineTradeConfig.OFFLINE_CRAFT_ENABLE = craft;
        try {
            final Player trader = player();
            final GameClient client = mock(GameClient.class);
            when(client.isDetached()).thenReturn(true);
            when(trader.getClient()).thenReturn(client);
            final Creature attacker = mock(Creature.class);
            when(attacker.isPlayable()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> {
                PrivateStores.open(trader, kind);
                Damage.strike(trader, 300, attacker, null);

                assertThat(trader.vitals().cp()).isEqualTo(spared ? 1_000.0 : 700.0);
            });
        } finally {
            OfflineTradeConfig.OFFLINE_MODE_NO_DAMAGE = noDamage;
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = tradeEnabled;
            OfflineTradeConfig.OFFLINE_CRAFT_ENABLE = craftEnabled;
        }
    }

    @Test
    void strike_shouldWakeAPlayer_andTakeTheCpFirst() {
        final Player player = player();
        final Creature attacker = mock(Creature.class);
        when(attacker.isPlayable()).thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            Damage.strike(player, 300, attacker, null);

            assertThat(player.vitals().cp()).isEqualTo(700.0);
            assertThat(player.vitals().hp()).isEqualTo(1_000.0);
        });
        verify(player).stopEffectsOnDamage(true);
    }

    @ParameterizedTest(name = "in the game: {0}")
    @CsvSource({"true, 970, 730", "false, 700, 1000"})
    void strike_shouldShareWithACompanion_onlyWhileItIsInTheGame(boolean spawned, double own, double ofTheCompanion) {
        final Player player = player();
        final Player companion = player();
        final Party party = mock(Party.class);
        when(party.containsPlayer(companion)).thenReturn(true);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(List.of(player, companion)))
                .when(party)
                .collectMembers(any());
        when(player.getParty()).thenReturn(party);
        when(companion.getParty()).thenReturn(spawned ? party : null);
        when(companion.isSpawned()).thenReturn(spawned);
        when(companion.getCurrentHp()).thenReturn(1_000.0);
        when(companion.getCurrentCp()).thenReturn(0.0);
        when(player.getTransferingDamageTo()).thenReturn(companion);
        when(player.calcStat(Stat.TRANSFER_DAMAGE_TO_PLAYER, 0, null, null)).thenReturn(90.0);
        final Creature attacker = mock(Creature.class);
        when(attacker.isPlayable()).thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            Damage.strike(player, 300, attacker, null);

            assertThat(player.vitals().cp()).isEqualTo(own);
            assertThat(companion.vitals().cp()).isEqualTo(ofTheCompanion);
        });
    }

    @Test
    void pay_shouldTakeTheHealthOnly_andDisturbNobody() {
        final Player player = player();

        WorldLoopExtension.runInPass(() -> {
            Damage.pay(player, 300);

            assertThat(player.vitals().cp()).isEqualTo(1_000.0);
            assertThat(player.vitals().hp()).isEqualTo(700.0);
        });
        verify(player, never()).stopEffectsOnDamage(true);
        verify(player, never()).doDie(any());
    }

    @Test
    void deal_shouldLeaveATargetAlone_thatRefusesTheDamage() {
        final Door wall = StandIns.withVitals(mock(Door.class));
        when(wall.getMaxHp()).thenReturn(1_000);

        WorldLoopExtension.runInPass(() -> {
            wall.vitals().setHp(1_000, 1_000);

            Damage.strike(wall, 100, mock(Creature.class), null);

            assertThat(wall.vitals().hp()).isEqualTo(1_000.0);
        });
        verify(wall, never()).broadcastStatusUpdate();
    }

    @ParameterizedTest(name = "by {0}: {1}")
    @CsvSource({"BLUE, 0", "RED, 100", ", 0"})
    void strike_shouldHurtATowerOfTheColiseum_onlyByTheOtherTeam(Team team, double taken) {
        final UCTeam blue = mock(UCTeam.class);
        when(blue.getIndex()).thenReturn(1);
        final Creature attacker = team == null ? null : mock(Creature.class);
        if (attacker != null) {
            WorldLoopExtension.runInPass(() -> Teams.set(attacker, team));
        }

        WorldLoopExtension.runInPass(() -> {
            final UCTower tower = new UCTower(blue, template());
            Health.fillHpMp(tower);

            Damage.strike(tower, 100, attacker, null);
            tower.getStatus().stopHpMpRegeneration();

            assertThat(tower.getMaxHp() - tower.vitals().hp()).isEqualTo(taken);
        });
    }

    @ParameterizedTest(name = "advanced {0}: {1} left")
    @CsvSource({"false, 900", "true, 950"})
    void strike_shouldTakeHalf_offAnAdvancedHeadquarters(boolean advanced, double expected) {
        final SiegeFlag flag = StandIns.withVitals(mock(SiegeFlag.class));
        when(flag.getDisposition()).thenReturn(Disposition.FEATURE);
        when(flag.getMaxHp()).thenReturn(1_000);
        ReflectionTestUtils.setField(flag, "advancedHeadquarter", advanced);
        when(flag.canBeHurtBy(any(), anyBoolean(), any())).thenCallRealMethod();
        when(flag.takenOf(100)).thenCallRealMethod();

        WorldLoopExtension.runInPass(() -> {
            flag.vitals().setHp(1_000, 1_000);

            Damage.strike(flag, 100, null, null);

            assertThat(flag.vitals().hp()).isEqualTo(expected);
        });
        verify(flag).struck();
    }

    private static Player player() {
        final Player player = StandIns.withVitals(mock(Player.class));
        when(player.isPlayer()).thenReturn(true);
        when(player.getMaxHp()).thenReturn(1_000);
        when(player.getMaxCp()).thenReturn(2_000);
        WorldLoopExtension.runInPass(() -> {
            player.vitals().setHp(1_000, 1_000);
            player.vitals().setCp(1_000, 2_000);
        });
        return player;
    }

    private static NpcTemplate template() {
        final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", 20_545, "baseHpMax", 1_000)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        return template;
    }
}

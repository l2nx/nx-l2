/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TerritoryStructureTest {
    private static final int FORT = 101;
    private static final int CASTLE = 1;

    private final TerritoryWarManager war = mock(TerritoryWarManager.class);
    private final CastleManager castles = mock(CastleManager.class);
    private final MockedStatic<TerritoryWarManager> warManager = mockStatic(TerritoryWarManager.class);
    private final MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class);
    private final Player player = mock(Player.class);
    private final TerritoryStructure structure = mock(TerritoryStructure.class, CALLS_REAL_METHODS);

    @BeforeEach
    void standInTheFortDuringAWar() {
        warManager.when(TerritoryWarManager::getInstance).thenReturn(war);
        castleManager.when(CastleManager::getInstance).thenReturn(castles);
        when(war.isEnemyField(player, FORT)).thenReturn(true);
        when(player.controller()).thenReturn(player);
        final Fort fort = mock(Fort.class);
        when(fort.getResidenceId()).thenReturn(FORT);
        doReturn(fort).when(structure).getFort();
    }

    @AfterEach
    void close() {
        warManager.close();
        castleManager.close();
    }

    private boolean isHurtBy(Creature attacker) {
        return WorldLoopExtension.callInPass(() -> structure.canBeHurtBy(attacker, false, null));
    }

    @Test
    void canBeHurtBy_shouldRefuseWhoDoesNotFightOverTheFort() {
        when(war.isEnemyField(player, FORT)).thenReturn(false);

        assertThat(isHurtBy(player)).isFalse();
    }

    @Test
    void canBeHurtBy_shouldAllowTheServitorTheSkillAndTheWound_ofAnEnemy() {
        final Servitor servitor = mock(Servitor.class);
        when(servitor.controller()).thenReturn(player);

        assertThat(isHurtBy(servitor)).isTrue();
        assertThat(WorldLoopExtension.callInPass(() -> structure.canBeHurtBy(player, true, mock(Skill.class))))
                .isTrue();
    }

    @Test
    void canBeHurtBy_shouldRefuseNobodyAndAnNpc() {
        assertThat(isHurtBy(null)).isFalse();
        assertThat(isHurtBy(mock(Monster.class))).isFalse();
    }

    @Test
    void canBeHurtBy_shouldAskForTheCastle_whenItStandsThere() {
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(CASTLE);
        when(castles.getCastle(any(WorldObject.class))).thenReturn(castle);

        assertThat(isHurtBy(player)).isFalse();
    }
}

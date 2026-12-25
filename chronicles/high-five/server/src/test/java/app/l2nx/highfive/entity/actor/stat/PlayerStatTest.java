/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.stat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.vitality.NevitSettings;
import app.l2nx.highfive.vitality.model.NevitProgress;
import app.l2nx.highfive.vitality.model.Recommendation;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.NEVIT")
class PlayerStatTest {
    private final ChangedSetting<NevitSettings> nevit = ChangedSetting.of(GameSettings.NEVIT, "enabled=true");
    private final Player player = WorldTestObjects.player(1);
    private final EffectList effects = mock(EffectList.class);
    private final Recommendation recommendation = new Recommendation();
    private PlayerStat stat;

    @BeforeEach
    void setUp() {
        final AccessLevel access = mock(AccessLevel.class);
        when(access.canGainExp()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(access);
        when(player.getEffectList()).thenReturn(effects);
        when(player.getPort()).thenReturn(mock(ClientPort.class));
        stat = spy(new PlayerStat(player));
        doReturn(true).when(stat).addExp(anyLong());
        doReturn(false).when(stat).addSp(anyLong());
        recommendation.setBonusMillisLeft(1_800_000);
        recommendation.setPaused(true);
        WorldLoopExtension.runInPass(() -> {
            Recommendation.KEY.attach(player, recommendation);
            NevitProgress.KEY.attach(player, NevitProgress.NONE);
        });
    }

    @AfterEach
    void restore() {
        nevit.close();
    }

    @Nested
    class AddExpAndSp {
        @Test
        void addExpAndSp_shouldRunTheBonusTimeOn_atTheFirstExperienceAfterAPause() {
            WorldLoopExtension.runInPass(() -> stat.addExpAndSp(1, 0, false));

            assertThat(recommendation.isPaused()).isFalse();
            assertThat((Future<?>) recommendation.getCountdown()).isNotNull();
        }

        @Test
        void addExpAndSp_shouldLeaveTheBonusTimePaused_underNevitsHourglass() {
            when(effects.getFirstEffect(EffectType.NEVITS_HOURGLASS)).thenReturn(mock(BuffInfo.class));

            WorldLoopExtension.runInPass(() -> stat.addExpAndSp(1, 0, false));

            assertThat(recommendation.isPaused()).isTrue();
            assertThat((Future<?>) recommendation.getCountdown()).isNull();
        }
    }
}

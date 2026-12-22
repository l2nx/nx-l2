/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.tasks.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.IllegalActionPunishmentType;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock("GeneralConfig")
class IllegalPlayerActionTaskTest {
    private final long configured = GeneralConfig.DEFAULT_PUNISH_PARAM;

    @AfterEach
    void restore() {
        GeneralConfig.DEFAULT_PUNISH_PARAM = configured;
    }

    @Test
    void run_shouldBanTheAccountForTheConfiguredTime_whenThePunishmentIsKickban() {
        GeneralConfig.DEFAULT_PUNISH_PARAM = 60;
        final UUID accountId = UUID.randomUUID();
        final Player actor = mock(Player.class);
        when(actor.getAccountId()).thenReturn(accountId);
        final PunishmentManager punishments = mock(PunishmentManager.class);

        try (MockedStatic<PunishmentManager> managers = mockStatic(PunishmentManager.class)) {
            managers.when(PunishmentManager::getInstance).thenReturn(punishments);
            managers.when(() -> PunishmentManager.normalizeKey(accountId, PunishmentAffect.ACCOUNT))
                    .thenReturn(accountId);

            new IllegalPlayerActionTask(actor, "cheat", IllegalActionPunishmentType.KICKBAN).run();
        }

        final ArgumentCaptor<PunishmentTask> started = ArgumentCaptor.captor();
        verify(punishments).startPunishment(started.capture());
        assertThat(started.getValue())
                .returns(accountId, PunishmentTask::getKey)
                .returns(PunishmentAffect.ACCOUNT, PunishmentTask::getAffect)
                .returns(PunishmentType.BAN, PunishmentTask::getType)
                .returns(ClockBridge.wallMillis() + 60_000, PunishmentTask::getExpirationTime);
    }
}

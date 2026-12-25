/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.TELEPORT")
class ArrivalProtectionTest {
    private final Player player = mock(Player.class);
    private final ChangedSetting<TeleportSettings> settings =
            ChangedSetting.of(GameSettings.TELEPORT, "protection.after-entry=20s", "protection.after-teleport=10s");

    @BeforeEach
    void begin() {
        WorldLoopExtension.runInPass(
                () -> Arrays.stream(ArrivalProtection.values()).forEach(protection -> protection.begin(player)));
    }

    @AfterEach
    void restore() {
        settings.close();
    }

    @Test
    void isOn_shouldLastAsLongAsItsOwnSetting() {
        assertThat(on()).containsExactly(ArrivalProtection.SPAWN, ArrivalProtection.TELEPORT);
        WorldLoopExtension.passAfter(Duration.ofSeconds(10));
        assertThat(on()).containsExactly(ArrivalProtection.SPAWN);
        WorldLoopExtension.passAfter(Duration.ofSeconds(10));
        assertThat(on()).isEmpty();
    }

    @Test
    void end_shouldLeaveTheOtherOne() {
        WorldLoopExtension.runInPass(() -> ArrivalProtection.SPAWN.end(player));

        assertThat(on()).containsExactly(ArrivalProtection.TELEPORT);
    }

    private List<ArrivalProtection> on() {
        return WorldLoopExtension.callInPass(() -> Arrays.stream(ArrivalProtection.values())
                .filter(protection -> protection.isOn(player))
                .toList());
    }
}

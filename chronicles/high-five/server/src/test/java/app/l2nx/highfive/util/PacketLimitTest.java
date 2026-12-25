/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.FLOOD_PROTECTION")
class PacketLimitTest {
    private final GameClient client = mock(GameClient.class);
    private final ChangedSetting<FloodProtectionSettings> settings =
            ChangedSetting.of(GameSettings.FLOOD_PROTECTION, new String[0]);
    private final FloodProtectors limits = new FloodProtectors(client);

    @AfterEach
    void restoreTheSettings() {
        settings.close();
    }

    @Test
    void admits_shouldLetABurstThroughAndRefillByGameTime_andWhatIsShownTogether() {
        assertThat(admitted(PacketLimit.ROTATION)).isEqualTo(20);
        assertThat(admitted(PacketLimit.GESTURE)).as("all the viewers get").isEqualTo(10);
        assertThat(admitted(PacketLimit.CLAN_ACTION)).as("not for the viewers").isEqualTo(2);

        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        assertThat(admitted(PacketLimit.ROTATION)).as("a second later").isEqualTo(10);
    }

    @Test
    void admits_shouldLetALeaderInviteAWholeParty_thenOneInThreeSeconds() {
        assertThat(admitted(PacketLimit.QUESTION)).isEqualTo(8);

        WorldLoopExtension.passAfter(Duration.ofSeconds(3));
        assertThat(admitted(PacketLimit.QUESTION)).isEqualTo(1);
    }

    /** The defaults, in ticks of 100 ms. */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "ROLL_DICE, 42",
        "SUMMON_BY_ITEM, 16",
        "HERO_VOICE, 100",
        "GLOBAL_CHAT, 5",
        "SUBCLASS, 20",
        "DROP_ITEM, 10",
        "FOLLOW_LINK, 3",
        "MULTISELL, 10",
        "TRANSACTION, 10",
        "CRAFT, 3",
        "CHARACTER_SELECT, 30",
        "ITEM_AUCTION, 9",
        "PLAYER_ACTION, 1"
    })
    void admits_shouldLetOneThroughInTheIntervalOfTheSettings(PacketLimit kind, int ticks) {
        assertThat(admitted(kind)).isEqualTo(1);

        WorldLoopExtension.passAfter(Duration.ofMillis((ticks - 1) * 100L));
        assertThat(admitted(kind)).as("a tick too early").isZero();

        WorldLoopExtension.passAfter(Duration.ofMillis(100));
        assertThat(admitted(kind)).as("in time").isEqualTo(1);
    }

    @Test
    void admits_shouldLetEverythingThrough_whenTheIntervalIsNought() {
        settings.to("drop-item=0");

        assertThat(admitted(PacketLimit.DROP_ITEM)).isEqualTo(40);
    }

    @Test
    void admits_shouldHoldAGameMasterBack_onlyWhereNothingIsSet() {
        final Player master = mock(Player.class);
        when(master.isGM()).thenReturn(true);
        when(client.getPlayer()).thenReturn(master);

        assertThat(admitted(PacketLimit.DROP_ITEM))
                .as("a limit of the settings")
                .isEqualTo(40);
        assertThat(admitted(PacketLimit.CLAN_ACTION)).as("a fixed one").isEqualTo(2);
    }

    /** The client is made on a network thread. */
    @Test
    void constructor_shouldNotAskForTheTimeOfTheGame() {
        ClockBridgeExtension.runBoundToLoops(
                () -> assertThatCode(() -> new FloodProtectors(client)).doesNotThrowAnyException());
    }

    private int admitted(PacketLimit kind) {
        return WorldLoopExtension.callInPass(() ->
                (int) IntStream.range(0, 40).filter(_ -> limits.admits(kind)).count());
    }
}

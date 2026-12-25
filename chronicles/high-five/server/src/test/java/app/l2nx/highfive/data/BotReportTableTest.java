/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.social.BotReportRepository;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
@ResourceLock("GeneralConfig")
class BotReportTableTest {
    private final BotReportTable table = new BotReportTable(mock(BotReportRepository.class));
    private final Player bot = player(1, "10.0.0.1");
    private final Player otherBot = player(2, "10.0.0.2");

    private final boolean enabled = GeneralConfig.BOTREPORT_ENABLE;
    private final String[] resetHour = GeneralConfig.BOTREPORT_RESETPOINT_HOUR;
    private final long delay = GeneralConfig.BOTREPORT_REPORT_DELAY;

    @BeforeEach
    void load() {
        GeneralConfig.BOTREPORT_ENABLE = true;
        GeneralConfig.BOTREPORT_RESETPOINT_HOUR = new String[] {"00", "00"};
        GeneralConfig.BOTREPORT_REPORT_DELAY = Duration.ofMinutes(30).toMillis();
        try (MockedStatic<SkillData> skills = mockStatic(SkillData.class)) {
            final SkillData known = mock(SkillData.class);
            when(known.getSkill(anyInt(), anyInt())).thenReturn(mock(Skill.class));
            skills.when(SkillData::getInstance).thenReturn(known);
            WorldLoopExtension.runInPass(table::load);
        }
    }

    @AfterEach
    void restore() {
        GeneralConfig.BOTREPORT_ENABLE = enabled;
        GeneralConfig.BOTREPORT_RESETPOINT_HOUR = resetHour;
        GeneralConfig.BOTREPORT_REPORT_DELAY = delay;
    }

    @Nested
    class FromOneAddress {
        /** One subscriber has a whole /64 of IPv6, as for a ban. */
        @ParameterizedTest(name = "{0} and {1}")
        @CsvSource({
            "10.0.0.7, 10.0.0.7, false",
            "10.0.0.7, 10.0.0.8, true",
            "2001:db8::1, 2001:db8::2, false",
            "2001:db8::1, 2001:db8:0:1::1, true"
        })
        void reportBot_shouldCountTheAddressOnce(String first, String second, boolean secondCounts) {
            assertThat(report(player(3, first), bot)).isTrue();

            assertThat(report(player(4, second), otherBot)).isEqualTo(secondCounts);
        }
    }

    @Nested
    class Refusals {
        @Test
        void reportBot_shouldSaySo_whenTheReporterHasReportedTheSameOne() {
            final Player reporter = player(3, "10.0.0.7");
            report(reporter, bot);
            WorldLoopExtension.passAfter(Duration.ofMinutes(31));

            assertThat(report(reporter, bot)).isFalse();

            verify(reporter).tell(MessageKey.YOU_CANNOT_REPORT_THIS_PERSON_AGAIN_AT_THIS_TIME);
        }

        @Test
        void reportBot_shouldTellTheMinutesLeft_whenItIsTooSoon() {
            final Player reporter = player(3, "10.0.0.7");
            report(reporter, bot);
            WorldLoopExtension.passAfter(Duration.ofMinutes(10).plusSeconds(1));
            final GameClient elsewhere = client("10.0.0.8");
            when(reporter.getClient()).thenReturn(elsewhere);

            assertThat(report(reporter, otherBot)).isFalse();

            verify(reporter)
                    .tell(MessageShown.builder(
                                    MessageKey
                                            .YOU_CAN_MAKE_ANOTHER_REPORT_IN_S1_MINUTE_S_YOU_HAVE_S2_POINTS_REMAINING_ON_THIS_ACCOUNT)
                            .number(20)
                            .number(6)
                            .build());
        }
    }

    private boolean report(Player reporter, Player target) {
        when(reporter.getTarget()).thenReturn(target);
        return WorldLoopExtension.callInPass(() -> table.reportBot(reporter));
    }

    private static Player player(int handle, String ip) {
        final Player player = WorldTestObjects.player(handle);
        final PlayerStat stat = mock(PlayerStat.class);
        final GameClient client = client(ip);
        when(player.asCreature()).thenReturn(player);
        when(player.getExp()).thenReturn(100L);
        when(player.getStat()).thenReturn(stat);
        when(player.getName()).thenReturn("player" + handle);
        when(player.getClient()).thenReturn(client);
        return player;
    }

    private static GameClient client(String ip) {
        final GameClient client = mock(GameClient.class);
        when(client.getIp()).thenReturn(ip);
        return client;
    }
}

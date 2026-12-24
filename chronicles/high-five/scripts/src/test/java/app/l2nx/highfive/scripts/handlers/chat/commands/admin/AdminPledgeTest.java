/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clan.ClanFounding;
import app.l2nx.highfive.clan.ClanSkills;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.List;
import java.util.function.Consumer;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminPledgeTest {
    private static final int WOLVES = 7;

    private final ClanTable clans = mock(ClanTable.class);
    private final MockedStatic<ClanTable> bridge = mockStatic(ClanTable.class);
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final Player admin = mock(Player.class);
    private final Player leader = mock(Player.class);
    private final Clan wolves = mock(Clan.class);

    @BeforeEach
    void adminTargetsTheLeader() {
        bridge.when(ClanTable::getInstance).thenReturn(clans);
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        when(leader.asPlayer()).thenReturn(leader);
        when(leader.getName()).thenReturn("Bob");
        when(leader.getClan()).thenReturn(wolves);
        when(leader.isClanLeader()).thenReturn(true);
        when(wolves.getId()).thenReturn(WOLVES);
        when(wolves.getLevel()).thenReturn(5);
        when(admin.getTarget()).thenReturn(leader);
    }

    @AfterEach
    void unbind() {
        pages.close();
        bridge.close();
    }

    /** What the line of the audit says about a clan, which no number of the leader shows. */
    @Nested
    class Audit {
        private final RecordedLogs logs = RecordedLogs.of("gmvalues");

        @BeforeEach
        void theLeaderHasABag() {
            when(leader.getInventory()).thenReturn(mock(PlayerInventory.class));
            when(leader.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
            when(wolves.getName()).thenReturn("Wolves");
            when(wolves.getSkills()).thenReturn(mock(ClanSkills.class));
        }

        @AfterEach
        void stopRecording() {
            logs.close();
        }

        @Test
        void alliance_shouldBeInTheLine() {
            doAnswer(call -> when(wolves.getAllyId()).thenReturn(WOLVES))
                    .when(wolves)
                    .setAllyId(WOLVES);

            run("admin_pledge ally Pack");

            assertThat(lines()).singleElement(as(STRING)).endsWith(">admin_pledge ally Pack>alliance: - -> " + WOLVES);
        }

        /** The database answers later whether the name is free. */
        @ParameterizedTest(name = "founded: {0}")
        @CsvSource({"true, clan Pack is founded", "false, 'nothing changed, no clan is founded'"})
        void foundedClan_shouldHaveALineOfItsOwn_whenTheAnswerComes(boolean founded, String answer) {
            final ClanFounding founding = mock(ClanFounding.class);
            final ArgumentCaptor<Consumer<Boolean>> told = ArgumentCaptor.captor();
            try (MockedStatic<ClanFounding> clanFounding = mockStatic(ClanFounding.class)) {
                clanFounding.when(ClanFounding::getInstance).thenReturn(founding);
                run("admin_pledge create Pack");
            }
            verify(founding).found(eq(leader), eq("Pack"), told.capture());

            assertThat(lines()).singleElement(as(STRING)).endsWith(">asked, the answer follows");
            WorldLoopExtension.runInPass(() -> told.getValue().accept(founded));
            assertThat(lines()).hasSize(2).last(as(STRING)).endsWith(">" + answer);
        }

        private void run(String command) {
            WorldLoopExtension.runInPass(
                    () -> ValueDeed.run(admin, leader, command, () -> new AdminPledge().onCommand(command, admin)));
        }

        private List<String> lines() {
            return logs.events().stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .toList();
        }
    }

    @Nested
    class Ally {
        @Test
        void ally_shouldPutTheClanOfTheTargetIntoANewAlliance_andTellTheAdmin() {
            assertThat(command("admin_pledge ally Pack")).isTrue();

            verify(wolves).setAllyId(WOLVES);
            verify(wolves).setAllyName("Pack");
            verify(admin)
                    .tell(ServerTextShown.builder(ServerText.ALLIANCE_CREATED)
                            .text("Pack")
                            .build());
        }

        @Test
        void ally_shouldKeepToTheRulesOfAnAlliance_andTellTheAdminWhyNot() {
            when(wolves.getLevel()).thenReturn(4);

            command("admin_pledge ally Pack");

            verify(wolves, never()).setAllyId(anyInt());
            verify(admin).tell(MessageKey.TO_CREATE_AN_ALLIANCE_YOUR_CLAN_MUST_BE_LEVEL_5_OR_HIGHER);
            verify(leader, never()).tell(any(MessageKey.class));
        }

        @Test
        void ally_shouldBeRefused_whenTheTargetLeadsNoClan() {
            when(leader.isClanLeader()).thenReturn(false);

            assertThat(command("admin_pledge ally Pack")).isFalse();

            verify(wolves, never()).setAllyId(anyInt());
            verify(admin)
                    .tell(MessageShown.builder(MessageKey.S1_IS_NOT_A_CLAN_LEADER)
                            .text("Bob")
                            .build());
        }

        private boolean command(String command) {
            return WorldLoopExtension.callInPass(() -> new AdminPledge().onCommand(command, admin));
        }
    }
}

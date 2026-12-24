/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.handlers.chat.commands.admin.AdminPunishment;
import app.l2nx.highfive.scripts.handlers.chat.commands.voiced.ChatAdmin;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** Who punishes and who pardons is written down whatever the setting of the audit says. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PunishmentLinesTest {
    private static final int BOB = 5;

    private final Player admin = mock(Player.class);
    private final Player bob = mock(Player.class);
    private final PunishmentManager punishments = mock(PunishmentManager.class);
    private final RecordedLogs logs = RecordedLogs.of("gmaudit");
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    @BeforeEach
    void bobIsInTheGame() {
        when(admin.getName()).thenReturn("Gm");
        when(bob.getName()).thenReturn("Bob");
        when(bob.getObjectId()).thenReturn(BOB);
        when(bob.isOnline()).thenReturn(true);
        final CharInfoTable names = mock(CharInfoTable.class);
        when(names.getIdByName("Bob")).thenReturn(BOB);
        when(names.doesCharNameExist("Bob")).thenReturn(true);
        bind(CharInfoTable.class, CharInfoTable::getInstance, names);
        final AdminData rights = mock(AdminData.class);
        when(rights.hasAccess(anyString(), any())).thenReturn(true, false);
        bind(AdminData.class, AdminData::getInstance, rights);
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(), anyString())).thenReturn("");
        bind(HtmCache.class, HtmCache::getInstance, pages);
        when(punishments.startPunishment(any())).thenReturn(true);
        when(punishments.hasPunishment(any(), any(), any())).thenReturn(true);
        bind(PunishmentManager.class, PunishmentManager::getInstance, punishments);
        final MockedStatic<World> world = mockStatic(World.class);
        world.when(() -> World.getPlayer(BOB)).thenReturn(bob);
        bridges.add(world);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    @AfterEach
    void unbind() {
        bridges.forEach(MockedStatic::close);
        logs.close();
    }

    @ParameterizedTest
    @CsvSource({
        "admin_jail Bob, Gm [0]>admin_punishment_add>CHARACTER>Bob JAIL",
        "admin_unjail Bob, Gm [0]>admin_punishment_remove>CHARACTER>Bob JAIL",
        "admin_unban_char Bob, Gm [0]>admin_punishment_remove>CHARACTER>Bob BAN"
    })
    void menu_shouldWriteTheKindOfThePunishment(String command, String line) {
        WorldLoopExtension.runInPass(() -> new AdminPunishment().onCommand(command, admin));

        assertThat(lines()).containsExactly(line);
    }

    @ParameterizedTest
    @CsvSource({"banchat, Bob 10, Gm [0]>.banchat Bob 10>Bob [5]", "unbanchat, Bob, Gm [0]>.unbanchat>Bob [5]"})
    void moderator_shouldLeaveALineToo(String command, String params, String line) {
        WorldLoopExtension.runInPass(() -> new ChatAdmin().onCommand(command, admin, params));

        assertThat(lines()).containsExactly(line);
    }

    private List<String> lines() {
        return logs.events().stream().map(ILoggingEvent::getFormattedMessage).toList();
    }
}

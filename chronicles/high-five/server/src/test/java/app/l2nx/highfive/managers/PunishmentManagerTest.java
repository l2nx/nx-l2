/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.data.sql.CharacterAccessTable;
import app.l2nx.highfive.handler.PunishmentHandler;
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PunishmentManagerTest {

    @Nested
    class NormalizeKey {

        @Test
        void normalizeKey_shouldKeepAccountId_whenAffectIsAccount() {
            final UUID expected = UUID.randomUUID();

            final Object actual = PunishmentManager.normalizeKey(expected, PunishmentAffect.ACCOUNT);

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void normalizeKey_shouldParseAccountId_whenAccountIdIsText() {
            final UUID expected = UUID.randomUUID();

            final Object actual = PunishmentManager.normalizeKey(expected.toString(), PunishmentAffect.ACCOUNT);

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void normalizeKey_shouldReject_whenAccountKeyIsAccountName() {
            assertThatThrownBy(() -> PunishmentManager.normalizeKey("someLogin", PunishmentAffect.ACCOUNT))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void normalizeKey_shouldParseObjectId_whenCharacterKeyIsText() {
            final Object actual = PunishmentManager.normalizeKey("268435457", PunishmentAffect.CHARACTER);

            assertThat(actual).isEqualTo(268435457);
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(
                value = PunishmentAffect.class,
                names = {"IP", "HWID"})
        void normalizeKey_shouldKeepText_whenAffectIsAddress(PunishmentAffect affect) {
            final Object actual = PunishmentManager.normalizeKey("10.0.0.1", affect);

            assertThat(actual).isEqualTo("10.0.0.1");
        }

        @Test
        void normalizeKey_shouldKeyAnIpv6AddressByItsSlash64_whenAffectIsIp() {
            final Object banned = PunishmentManager.normalizeKey("2001:db8::1", PunishmentAffect.IP);

            assertThat(PunishmentManager.normalizeKey("2001:DB8:0:0::2", PunishmentAffect.IP))
                    .isEqualTo(banned);
            assertThat(PunishmentManager.normalizeKey("2001:db8:0:1::1", PunishmentAffect.IP))
                    .isNotEqualTo(banned);
        }
    }

    @Nested
    class IsBanned {
        private static final int CHARACTER = 268_435_457;
        private static final UUID ACCOUNT = UUID.randomUUID();
        private static final String ADDRESS = "10.0.0.1";

        private final PunishmentManager punishments = new PunishmentManager(
                null,
                null,
                mock(CharacterAccessTable.class),
                mock(BackgroundQueries.class),
                null,
                mock(LoginService.class));
        private final GameClient client = mock(GameClient.class);

        @BeforeEach
        void nameTheClient() {
            when(client.getAccountId()).thenReturn(ACCOUNT);
            when(client.getIp()).thenReturn(ADDRESS);
        }

        static Stream<Arguments> bans() {
            return Stream.of(
                    Arguments.of(PunishmentAffect.CHARACTER, CHARACTER),
                    Arguments.of(PunishmentAffect.ACCOUNT, ACCOUNT),
                    Arguments.of(PunishmentAffect.IP, ADDRESS));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("bans")
        void isBanned_shouldFindTheBan(PunishmentAffect affect, Object key) {
            final PunishmentHandler handlers = mock(PunishmentHandler.class);
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<PunishmentHandler> registry = mockStatic(PunishmentHandler.class)) {
                    registry.when(PunishmentHandler::getInstance).thenReturn(handlers);
                    assertThat(punishments.isBanned(client, CHARACTER)).isFalse();

                    punishments.startPunishment(new PunishmentTask(key, affect, PunishmentType.BAN, 0, null, "test"));

                    assertThat(punishments.isBanned(client, CHARACTER)).isTrue();
                }
            });
        }

        @Test
        void isBanned_shouldAskForTheHardware() {
            when(client.isPunishedByHardware(PunishmentType.BAN)).thenReturn(true);

            assertThat(punishments.isBanned(client, CHARACTER)).isTrue();
        }
    }
}

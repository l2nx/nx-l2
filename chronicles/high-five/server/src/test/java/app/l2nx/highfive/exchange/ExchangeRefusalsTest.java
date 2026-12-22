/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SendMessageLocalisationData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class ExchangeRefusalsTest {
    private final Player player = mock(Player.class);
    private final Player partner = mock(Player.class);
    private final MockedStatic<ExchangeRules> rules = mockStatic(ExchangeRules.class);
    private final MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
    private final MockedStatic<SendMessageLocalisationData> texts = mockStatic(SendMessageLocalisationData.class);

    @BeforeEach
    void nothingStandsAgainstIt() {
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn("Partner");
        when(partner.getAppearance()).thenReturn(appearance);
        rules.when(() -> ExchangeRules.areTogether(player, partner)).thenReturn(true);
        texts.when(() -> SendMessageLocalisationData.getLocalisation(any(), anyString()))
                .thenAnswer(call -> call.getArgument(1));
    }

    @AfterEach
    void close() {
        List.of(rules, exchanges, texts).forEach(MockedStatic::close);
    }

    @Test
    void of_shouldBeNull_whenTheTwoMayExchange() {
        assertThat(ExchangeRefusals.of(player, partner)).isNull();
    }

    @Test
    void of_shouldRefuseAnExchangeWithOneself() {
        assertThat(ExchangeRefusals.of(player, player)).isEqualTo(MessageShown.of(MessageKey.INCORRECT_TARGET));
    }

    @Test
    void of_shouldRefuseWhoIsTooFarAway() {
        rules.when(() -> ExchangeRules.areTogether(player, partner)).thenReturn(false);

        assertThat(ExchangeRefusals.of(player, partner)).isEqualTo(MessageShown.of(MessageKey.TARGET_OUT_OF_RANGE));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "NOT_AUTHORIZED, NOT_AUTHORIZED, INVALID_TARGET",
        "REPORTED, REPORTED_AS_ILLEGAL_PROGRAM, OTHER_REPORTED_AS_ILLEGAL_PROGRAM",
        "OFFLINE, NOTHING_HAPPENED, PLAYER_NOT_ONLINE",
        "DEAD, NOTHING_HAPPENED, INVALID_TARGET",
        "TELEPORTING, NOTHING_HAPPENED, INVALID_TARGET",
        "IN_OLYMPIAD, PLAIN_TEXT, PLAIN_TEXT",
        "CHAOTIC, PLAIN_TEXT, PLAIN_TEXT",
        "JAILED, PLAIN_TEXT, PLAIN_TEXT",
        "STORE_OPEN, PRIVATE_STORE_FORBIDS_EXCHANGE, PRIVATE_STORE_FORBIDS_EXCHANGE"
    })
    void of_shouldSayWhatHindersThePlayerOrThePartner(Obstacle obstacle, MessageKey own, MessageKey partners) {
        rules.when(() -> ExchangeRules.obstacleOf(player)).thenReturn(obstacle);
        assertThat(ExchangeRefusals.of(player, partner).key()).isEqualTo(own);

        rules.when(() -> ExchangeRules.obstacleOf(player)).thenReturn(null);
        rules.when(() -> ExchangeRules.obstacleOf(partner)).thenReturn(obstacle);
        assertThat(ExchangeRefusals.of(player, partner).key()).isEqualTo(partners);
    }

    @Test
    void of_shouldRefuse_whenOneOfThemExchangesAlready() {
        exchanges.when(() -> Exchanges.isOpen(partner)).thenReturn(true);
        assertThat(ExchangeRefusals.of(player, partner))
                .isEqualTo(MessageShown.of(MessageKey.EXCHANGES_WITH_ANOTHER, new MessageParam.PlayerName("Partner")));

        exchanges.when(() -> Exchanges.isOpen(player)).thenReturn(true);
        assertThat(ExchangeRefusals.of(player, partner)).isEqualTo(MessageShown.of(MessageKey.EXCHANGING_ALREADY));
    }
}

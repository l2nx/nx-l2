/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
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

    @BeforeEach
    void nothingStandsAgainstIt() {
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn("Partner");
        when(partner.getAppearance()).thenReturn(appearance);
        rules.when(() -> ExchangeRules.areTogether(player, partner)).thenReturn(true);
    }

    @AfterEach
    void close() {
        List.of(rules, exchanges).forEach(MockedStatic::close);
    }

    @Test
    void of_shouldBeNull_whenTheTwoMayExchange() {
        assertThat(ExchangeRefusals.of(player, partner)).isNull();
    }

    @Test
    void of_shouldRefuseAnExchangeWithOneself() {
        assertThat(ExchangeRefusals.of(player, player))
                .isEqualTo(MessageShown.of(MessageKey.THAT_IS_AN_INCORRECT_TARGET));
    }

    @Test
    void of_shouldRefuseWhoIsTooFarAway() {
        rules.when(() -> ExchangeRules.areTogether(player, partner)).thenReturn(false);

        assertThat(ExchangeRefusals.of(player, partner))
                .isEqualTo(MessageShown.of(MessageKey.YOUR_TARGET_IS_OUT_OF_RANGE));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "NOT_AUTHORIZED, YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT, INVALID_TARGET",
        "REPORTED, REPORTED_AS_ILLEGAL_PROGRAM,"
                + " C1_HAS_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_AND_IS_CURRENTLY_BEING_INVESTIGATED",
        "OFFLINE, NOTHING_HAPPENED, PLAYER_NOT_ONLINE",
        "DEAD, NOTHING_HAPPENED, INVALID_TARGET",
        "TELEPORTING, NOTHING_HAPPENED, INVALID_TARGET",
        "IN_OLYMPIAD, CANNOT_TRADE_DURING_OLYMPIAD, CANNOT_TRADE_DURING_OLYMPIAD",
        "CHAOTIC, CANNOT_TRADE_WHILE_CHAOTIC, CANNOT_TRADE_WITH_CHAOTIC_TARGET",
        "JAILED, CANNOT_TRADE_IN_JAIL, CANNOT_TRADE_IN_JAIL",
        "STORE_OPEN, WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM,"
                + " WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM"
    })
    void of_shouldSayWhatHindersThePlayerOrThePartner(Obstacle obstacle, String own, String partners) {
        rules.when(() -> ExchangeRules.obstacleOf(player)).thenReturn(obstacle);
        assertThat(keyOf(ExchangeRefusals.of(player, partner))).isEqualTo(own);

        rules.when(() -> ExchangeRules.obstacleOf(player)).thenReturn(null);
        rules.when(() -> ExchangeRules.obstacleOf(partner)).thenReturn(obstacle);
        assertThat(keyOf(ExchangeRefusals.of(player, partner))).isEqualTo(partners);
    }

    @Test
    void of_shouldRefuse_whenOneOfThemExchangesAlready() {
        exchanges.when(() -> Exchanges.isOpen(partner)).thenReturn(true);
        assertThat(ExchangeRefusals.of(player, partner))
                .isEqualTo(MessageShown.of(
                        MessageKey.C1_IS_ALREADY_TRADING_WITH_ANOTHER_PERSON_PLEASE_TRY_AGAIN_LATER,
                        new MessageParam.PlayerName("Partner")));

        exchanges.when(() -> Exchanges.isOpen(player)).thenReturn(true);
        assertThat(ExchangeRefusals.of(player, partner))
                .isEqualTo(MessageShown.of(MessageKey.YOU_ARE_ALREADY_TRADING_WITH_SOMEONE));
    }

    private static String keyOf(ViewEvent refusal) {
        return switch (refusal) {
            case MessageShown message -> message.key().name();
            case ServerTextShown text -> text.key().name();
            default -> throw new AssertionError(refusal);
        };
    }
}

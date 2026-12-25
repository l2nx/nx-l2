/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import app.l2nx.load.app.integration.client.HastyClient;
import app.l2nx.load.app.integration.client.TutorialClient;
import app.l2nx.load.app.scenario.LoginStormLoadScenario;
import app.l2nx.load.app.scenario.SiegeLoadScenario;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.protocol.c621.C621Settings;
import app.l2nx.load.protocol.p267.P267Protocol;
import app.l2nx.load.protocol.p557.P557Protocol;
import app.l2nx.load.report.model.RunSummary;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** The load bots storm a castle; then clients of protocol 557 and newcomers log in to the same servers. */
@Tag("servers")
@Tag("servers-siege")
@EnabledIfSystemProperty(named = "l2nx.load.test.game-distribution", matches = ".+")
class SiegeScenariosTest extends SeededScenarios {
    private static final Duration TUTORIAL_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration LEAVE_TIMEOUT = Duration.ofSeconds(30);

    @Test
    @Timeout(value = 15, unit = TimeUnit.MINUTES)
    void run_shouldPlayTheSiegeAndTheLogins_onASeededDatabase() throws Exception {
        seed();

        // The attackers walk up from their camp first, strike the gate, and go inside once it is open.
        assertFought(summary(play(
                SiegeLoadScenario.ID,
                "--l2nx.load.siege.castle=giran",
                "--l2nx.load.siege.buffed=true",
                "--l2nx.load.siege.gates-stand=60s",
                "--l2nx.load.siege.measured-inside-within=5m")));

        final RunSummary p557 = summary(playOn(
                P557Protocol.ID,
                LoginStormLoadScenario.ID,
                "--l2nx.load.login-storm.final-state=" + LoadBotState.ENTERING));
        assertThat(p557.reachedFinalState()).as("selected a character").isEqualTo(BOTS);
        assertThat(p557.stoppedShare()).as("stopped").isZero();
        assertThat(p557.rejectedShare()).as("rejected").isZero();

        assertTutorialAnswersClicks();
    }

    private void assertTutorialAnswersClicks() throws Exception {
        // The profile of the seed creates the account of a player who comes for the first time.
        servers.startLogin("tutorial", "load,load-seed");
        servers.startGame("tutorial", "load");
        final P557Protocol protocol = new P557Protocol(C621Settings.builder()
                .login(new InetSocketAddress("127.0.0.1", servers.loginPort()))
                .serverId(servers.serverId())
                .connectTimeout(Duration.ofSeconds(5))
                .build());
        try (EventLoopGroup group = new MultiThreadIoEventLoopGroup(1, protocol.ioHandlerFactory());
                TutorialClient client = new TutorialClient(group.next(), "newcomer")) {
            client.enter(protocol);
            assertThat(client.answer(TUTORIAL_TIMEOUT)).as("the first page").contains("link tutorial_close_2");

            client.click("tutorial_close_2");
            assertThat(client.answer(TUTORIAL_TIMEOUT)).as("the second page").contains("Exit the Tutorial");

            // Again and again: the server drops a click that comes too soon after the last one.
            String answer = null;
            for (int clicks = 0; (answer == null) && (clicks < 10); clicks++) {
                client.click("close");
                answer = client.answer(Duration.ofSeconds(1));
            }
            assertThat(answer).as("the answer to the close button").isEqualTo(TutorialClient.CLOSED);
        }
        assertEveryRequestToLeaveIsAnswered();
        stopServers();
    }

    /** Asked in the moment of the entry: until the character is in the world the server refuses, then it lets it go. */
    private void assertEveryRequestToLeaveIsAnswered() throws Exception {
        final P267Protocol protocol = new P267Protocol(C621Settings.builder()
                .login(new InetSocketAddress("127.0.0.1", servers.loginPort()))
                .serverId(servers.serverId())
                .connectTimeout(Duration.ofSeconds(5))
                .build());
        try (EventLoopGroup group = new MultiThreadIoEventLoopGroup(1, protocol.ioHandlerFactory())) {
            final HastyClient back =
                    new HastyClient(group.next(), "hastyone", HastyClient.BACK_TO_THE_CHARACTERS, true);
            back.enter(protocol).get(LEAVE_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            assertThat(back.answers())
                    .as("back to the characters before the entry")
                    .startsWith(HastyClient.Answer.REFUSED)
                    .contains(HastyClient.Answer.IN_THE_WORLD);

            final HastyClient out = new HastyClient(group.next(), "hastytwo", HastyClient.OUT_OF_THE_GAME, true);
            out.enter(protocol).get(LEAVE_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            assertThat(out.answers())
                    .as("out of the game before the entry")
                    .startsWith(HastyClient.Answer.CANCELLED)
                    .contains(HastyClient.Answer.IN_THE_WORLD);

            final HastyClient backAtOnce =
                    new HastyClient(group.next(), "hastythree", HastyClient.BACK_TO_THE_CHARACTERS, false);
            backAtOnce.enter(protocol);
            await("back to the characters right behind the entry")
                    .atMost(LEAVE_TIMEOUT)
                    .until(() -> backAtOnce.answers().contains(HastyClient.Answer.ACCEPTED));

            final HastyClient outAtOnce =
                    new HastyClient(group.next(), "hastyfour", HastyClient.OUT_OF_THE_GAME, false);
            outAtOnce.enter(protocol);
            outAtOnce.stopped().get(LEAVE_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        }
    }
}

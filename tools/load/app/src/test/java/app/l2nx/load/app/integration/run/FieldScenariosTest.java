/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import app.l2nx.load.app.scenario.CrowdPvpLoadScenario;
import app.l2nx.load.app.scenario.PveLoadScenario;
import app.l2nx.load.app.scenario.RoamLoadScenario;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.report.ReportWriter;
import app.l2nx.load.report.model.RunSummary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** The load bots walk about, hunt, and fight each other. */
@Tag("servers")
@Tag("servers-fields")
@EnabledIfSystemProperty(named = "l2nx.load.test.game-distribution", matches = ".+")
class FieldScenariosTest extends SeededScenarios {
    @Test
    @Timeout(value = 15, unit = TimeUnit.MINUTES)
    void run_shouldPlayTheScenariosOfTheFields_onASeededDatabase() throws Exception {
        seed();

        final Path roam = play(RoamLoadScenario.ID);
        final RunSummary actual = summary(roam);
        assertThat(actual.reachedFinalState()).as("all in the game").isEqualTo(BOTS);
        assertThat(actual.stoppedShare()).as("stopped").isZero();
        assertThat(actual.timeoutShare()).as("timed out").isLessThan(MAX_TIMEOUT_SHARE);
        assertThat(actual.rejectedShare())
                .as("rejected; a monster may hold a load bot, and the server refuses its walks")
                .isLessThan(MAX_TIMEOUT_SHARE);
        assertThat(actual.loggedOut())
                .as("logged out; the server keeps whoever a monster has just hit")
                .isPositive();
        assertThat(actual.intents().get(IntentKind.MOVE_TO).acknowledged()).isPositive();
        assertThat(actual.intents().get(IntentKind.SAY).acknowledged()).isPositive();
        assertThat(actual.inboundFrames()).isNotNull();
        assertThat(actual.inboundFrames().frames()).isPositive();
        assertThat(actual.server()).as("server meters").isNotNull();
        assertThat(actual.server().loops()).containsKey("world");
        assertThat(roam.resolve(ReportWriter.metricsFile("game", "start"))).isNotEmptyFile();
        assertThat(roam.resolve(ReportWriter.metricsFile("game", "end"))).isNotEmptyFile();
        assertThat(roam.resolve(ReportWriter.metricsFile("login", "start"))).isNotEmptyFile();
        assertThat(roam.resolve(ReportWriter.metricsFile("login", "end"))).isNotEmptyFile();
        final Path gameEnd = roam.resolve(ReportWriter.metricsFile("game", "end"));
        assertThat(bucketBounds(gameEnd, "l2nx_session_input_seconds_bucket"))
                .as("the input time buckets of the profile load")
                .anySatisfy(bound -> assertThat(bound).isCloseTo(25e-6, within(1e-12)))
                .anySatisfy(bound -> assertThat(bound).isCloseTo(1.25e-3, within(1e-12)));
        assertThat(bucketBounds(gameEnd, "l2nx_engine_pass_seconds_bucket"))
                .as("the pass buckets of the profile load")
                .anySatisfy(bound -> assertThat(bound).isCloseTo(0.25e-3, within(1e-12)))
                .anySatisfy(bound -> assertThat(bound).isCloseTo(4.75e-3, within(1e-12)));
        assertThat(Files.readString(gameEnd)).contains("l2nx_engine_pass_phase_seconds_count{");
        assertThat(bucketBounds(gameEnd, "l2nx_engine_pass_phase_seconds_bucket"))
                .as("the phases take no pass bounds")
                .isEmpty();

        assertFought(summary(play(PveLoadScenario.ID)));
        final RunSummary crowd = summary(play(CrowdPvpLoadScenario.ID));
        assertFought(crowd);
        // Monsters of the hunting spot die before a cast is due, characters of the same level do not.
        assertThat(crowd.intents().get(IntentKind.USE_SKILL).acknowledged())
                .as("casts")
                .isPositive();
    }
}

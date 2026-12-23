/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.aggregate.PersistenceProperties;
import app.l2nx.network.config.NetworkProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.autoconfigure.context.LifecycleProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/** Whoever runs the server must not kill it before it has said what it could not save. */
class StopTimeoutTest {
    private static final Path ROOT = Path.of("..", "..", "..");
    private static final Binder DEFAULTS = new Binder(new MapConfigurationPropertySource());

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource(delimiter = '|', textBlock = """
            compose.yaml                 | (?s)\\n  game-server:.*?stop_grace_period: (\\d+)s
            docs/public/en/operations.md | --name game-server --stop-timeout (\\d+)
            docs/public/ru/operations.md | --name game-server --stop-timeout (\\d+)
            docs/public/en/operations.md | TimeoutStopSec=(\\d+)
            docs/public/ru/operations.md | TimeoutStopSec=(\\d+)
            docs/public/en/operations.md | docker stop --time (\\d+)
            docs/public/ru/operations.md | docker stop --time (\\d+)
            """)
    void stopTimeout_shouldLeaveRoomForTheSavesAndTheFarewells(String file, String pattern) throws IOException {
        final Matcher timeout = Pattern.compile(pattern).matcher(Files.readString(ROOT.resolve(file)));

        assertThat(timeout.find()).as("%s in %s", pattern, file).isTrue();

        assertThat(Duration.ofSeconds(Long.parseLong(timeout.group(1)))).isGreaterThan(longestStop());
    }

    /** The saves, then the clients, the GS-link, the drains of the sessions, the event loops and the executor of a stuck save. */
    private static Duration longestStop() {
        final NetworkProperties network = DEFAULTS.bindOrCreate("l2nx.network", NetworkProperties.class);
        return DEFAULTS.bindOrCreate("l2nx.persistence", PersistenceProperties.class)
                .lastSavesTimeout()
                .plus(network.shutdownTimeout().multipliedBy(4))
                .plus(network.shutdownQuietPeriod())
                .plusSeconds(1)
                .plus(new LifecycleProperties().getTimeoutPerShutdownPhase());
    }
}

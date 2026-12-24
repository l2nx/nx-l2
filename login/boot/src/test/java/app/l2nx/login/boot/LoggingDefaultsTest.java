/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.boot;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URISyntaxException;
import java.net.URL;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.async.AsyncLoggerContext;
import org.apache.logging.log4j.core.impl.Log4jLogEvent;
import org.apache.logging.log4j.message.SimpleMessage;
import org.apache.logging.log4j.util.Constants;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LoggingDefaultsTest {
    private static AsyncLoggerContext context;

    @BeforeAll
    static void startContext() throws URISyntaxException {
        final URL configuration = LoggingDefaultsTest.class.getResource("/log4j2-spring.xml");
        context = new AsyncLoggerContext("logging-defaults", null, configuration.toURI());
        context.start();
    }

    @AfterAll
    static void stopContext() {
        context.stop();
    }

    @Nested
    class ComponentProperties {
        @Test
        void componentProperties_shouldReuseEventsInAPinnedRing_whenTheServletClassIsPresent() {
            assertThat(Constants.ENABLE_THREADLOCALS).isTrue();
            assertThat(context.createRingBufferAdmin().getBufferSize()).isEqualTo(4096);
        }
    }

    @Nested
    class Channels {
        @ParameterizedTest
        @ValueSource(strings = {"chat", "gmaudit", "gmvalues"})
        void channel_shouldWriteOneLine_whenTheClientSentLineBreaks(String name) {
            final Log4jLogEvent event = Log4jLogEvent.newBuilder()
                    .setLoggerName(name)
                    .setLevel(Level.INFO)
                    .setMessage(new SimpleMessage("Gm [1]>admin_announce a\r\nOther [2]>b>c"))
                    .build();

            final Appender channel = context.getConfiguration().getAppender(name);
            final String actual = channel.getLayout().toSerializable(event).toString();

            assertThat(actual).endsWith("] Gm [1]>admin_announce a\\r\\nOther [2]>b>c" + System.lineSeparator());
        }
    }
}

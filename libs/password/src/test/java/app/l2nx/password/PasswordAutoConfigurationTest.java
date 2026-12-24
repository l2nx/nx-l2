/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.password;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class PasswordAutoConfigurationTest {
    private static final PasswordEncoder ENCODER = PasswordAutoConfiguration.argon2id();

    @Nested
    class Bind {
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"l2nx.password.max-concurrent-hashes=-1", "l2nx.password.max-queued-hashes=0"})
        void bind_shouldFailStartup_whenALimitIsNotPositive(String property) {
            new ApplicationContextRunner()
                    .withConfiguration(AutoConfigurations.of(PasswordAutoConfiguration.class))
                    .withBean(SimpleMeterRegistry.class)
                    .withPropertyValues(
                            "l2nx.password.max-concurrent-hashes=1", "l2nx.password.max-queued-hashes=1", property)
                    .run(context -> assertThat(context)
                            .hasFailed()
                            .getFailure()
                            .rootCause()
                            .isInstanceOf(BindValidationException.class));
        }
    }

    @Nested
    class Encode {
        @Test
        void encode_shouldWriteArgon2idWithTheOwaspMinimum() {
            final String actual = ENCODER.encode("secret");

            assertThat(actual).startsWith("{argon2}$argon2id$v=19$m=19456,t=2,p=1$");
        }
    }

    @Nested
    class Matches {
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"{sha1}5en6G6MezRroT3XKqkdPOmY/BfQ=", "5en6G6MezRroT3XKqkdPOmY/BfQ="})
        void matches_shouldRefuse_whenTheHashIsNotArgon2(String hash) {
            assertThatThrownBy(() -> ENCODER.matches("secret", hash)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class UpgradeEncoding {
        @Test
        void upgradeEncoding_shouldBeTrue_whenTheHashHasTheOldSpringDefaults() {
            assertThat(ENCODER.upgradeEncoding("{argon2}"
                            + Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()
                                    .encode("secret")))
                    .isTrue();
        }
    }
}

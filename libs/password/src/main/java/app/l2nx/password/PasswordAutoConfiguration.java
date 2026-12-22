/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.password;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@AutoConfiguration
@EnableConfigurationProperties(PasswordProperties.class)
public class PasswordAutoConfiguration {
    private static final String ARGON2 = "argon2";
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;
    // The OWASP Password Storage Cheat Sheet minimum for Argon2id: do not go lower.
    private static final int LANES = 1;
    private static final int MEMORY_KIB = 19 * 1024;
    private static final int ITERATIONS = 2;

    @Bean
    PasswordHashing passwordHashing(PasswordProperties properties, MeterRegistry registry) {
        return new PasswordHashing(properties, registry);
    }

    @Bean
    PasswordEncoder passwordEncoder(PasswordHashing hashing) {
        return new BoundedPasswordEncoder(argon2id(), hashing);
    }

    /**
     * Unbounded: only for work already running on {@link PasswordHashing}. The {@code {id}} prefix lets another
     * algorithm be added later without migrating stored hashes.
     */
    public static PasswordEncoder argon2id() {
        return new DelegatingPasswordEncoder(
                ARGON2,
                Map.of(ARGON2, new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, LANES, MEMORY_KIB, ITERATIONS)));
    }
}

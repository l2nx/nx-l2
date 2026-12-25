/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

class UnknownSettingsTest {
    private final StandardEnvironment environment = new StandardEnvironment();

    @ParameterizedTest
    @ValueSource(
            strings = {
                "l2nx.trial.port",
                "l2nx.trial.rate-limit",
                "l2nx.trial.rateLimit",
                "l2nx.trial.addresses[0]",
                "l2nx.trial.weights.sword",
                "spring.anything",
                "l2nxother.port"
            })
    void check_shouldPass_forASettingTheServerHas(String name) {
        inTheFile(name);

        assertThatCode(this::check).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"l2nx.trial.prot", "l2nx.trail.port", "l2nx.trial.port.number", "l2nx.port"})
    void check_shouldNameTheSetting_whenTheServerHasNone(String name) {
        inTheFile(name);

        assertThatThrownBy(this::check)
                .isInstanceOf(UnknownSettingException.class)
                .hasMessageContaining(name);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"L2NX_TRIAL_PORT", "L2NX_TRIAL_RATELIMIT", "L2NX_TRIAL_ADDRESSES_0", "L2NX_HOME", "L2NX_CI_TOKEN"
            })
    void check_shouldPass_forAVariableOfTheMachine(String name) {
        onTheMachine(name);

        assertThatCode(this::check).doesNotThrowAnyException();
    }

    @Test
    void check_shouldNameTheVariable_whenItsGroupIsOurs() {
        onTheMachine("L2NX_TRIAL_PROT");

        assertThatThrownBy(this::check).hasMessageContaining("l2nx.trial.prot");
    }

    @Test
    @ResourceLock("logging system")
    void server_shouldNotStart_withASettingItDoesNotHave() {
        final SpringApplicationBuilder server = new SpringApplicationBuilder(Nothing.class)
                .web(WebApplicationType.NONE)
                .properties("l2nx.trial.prot=1");

        assertThatThrownBy(server::run).isInstanceOf(UnknownSettingException.class);
    }

    static class Nothing {}

    private void inTheFile(String name) {
        environment.getPropertySources().addFirst(new MapPropertySource("file", Map.of(name, "1")));
    }

    private void onTheMachine(String name) {
        // Boot knows the variables by the name of their source.
        environment
                .getPropertySources()
                .replace(
                        StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                        new SystemEnvironmentPropertySource(
                                StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, Map.of(name, "1")));
    }

    private void check() {
        UnknownSettings.check(environment, getClass().getClassLoader());
    }
}

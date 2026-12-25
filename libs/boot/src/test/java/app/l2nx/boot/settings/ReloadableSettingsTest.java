/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

@ResourceLock("logging system")
class ReloadableSettingsTest {
    private final Setting<Trial> trial = Setting.of(Trial.class);
    private final ReloadableSettings settings = new ReloadableSettings(List.of(trial), new PortsArePositive());

    @TempDir
    Path folder;

    private ConfigurableEnvironment running;

    @ConfigurationProperties("l2nx.trial")
    record Trial(
            @DefaultValue("7777") int port,
            @DefaultValue("none") List<String> addresses) {}

    private static final class PortsArePositive implements Validator {
        @Override
        public boolean supports(Class<?> type) {
            return type == Trial.class;
        }

        @Override
        public void validate(Object target, Errors errors) {
            if (((Trial) target).port() < 0) {
                errors.rejectValue("port", "negative", "must not be negative");
            }
        }
    }

    static class Nothing {}

    @BeforeEach
    void start() throws IOException {
        write("l2nx.trial.port: 1", "l2nx.trial.weights.sword: 3");
        try (ConfigurableApplicationContext server = new SpringApplicationBuilder(Nothing.class)
                .web(WebApplicationType.NONE)
                .run("--spring.config.location=file:" + folder + "/", "--l2nx.trial.addresses=first")) {
            running = server.getEnvironment();
        }
        settings.read(running).putInPlace().run();
    }

    @Test
    void get_shouldBeTheDefault_beforeTheStart() {
        assertThat(Setting.of(Trial.class).get()).isEqualTo(new Trial(7777, List.of("none")));
    }

    @Test
    void readAgain_shouldTakeTheNewFile_butKeepWhatTheCommandLineSays() throws IOException {
        write("l2nx.trial.port: 2", "l2nx.trial.addresses: second");

        final ReloadableSettings.Read actual = again();

        assertThat(trial.get().port()).as("before it is put in place").isEqualTo(1);
        actual.putInPlace().run();
        assertThat(trial.get()).isEqualTo(new Trial(2, List.of("first")));
    }

    @Test
    void readAgain_shouldChangeNothing_whenAValueIsBad() throws IOException {
        for (String bad : List.of("-5", "many")) {
            write("l2nx.trial.port: " + bad);

            assertThatThrownBy(this::again).hasStackTraceContaining("l2nx.trial");
        }

        assertThat(trial.get().port()).isEqualTo(1);
    }

    @Test
    void readAgain_shouldRefuseANameThatNoSettingHas() throws IOException {
        write("l2nx.trial.prot: 2");

        assertThatThrownBy(this::again).isInstanceOf(UnknownSettingException.class);
    }

    @Test
    void readAgain_shouldNameWhatNeedsAStart() throws IOException {
        write("l2nx.trial.port: 2", "l2nx.fixed.folder: other");

        assertThat(again().start()).containsExactly("l2nx.fixed.folder");
    }

    private ReloadableSettings.Read again() {
        return settings.readAgain(running, getClass().getClassLoader());
    }

    private void write(String... lines) throws IOException {
        Files.write(folder.resolve("application.yaml"), List.of(lines));
    }
}

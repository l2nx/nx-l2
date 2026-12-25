/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import app.l2nx.boot.settings.MovedSettings;
import app.l2nx.boot.settings.ReloadableSettings;
import app.l2nx.boot.settings.Setting;
import jakarta.validation.Validation;
import java.nio.file.Path;
import java.util.List;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;

/** The settings of the game that are no {@code .ini} files any more, in place before the first bean is made. */
public class GameSettings implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    public static final Setting<DevelopmentSettings> DEVELOPMENT = Setting.of(DevelopmentSettings.class);

    static final List<Setting<?>> RELOADABLE = List.of(DEVELOPMENT);

    private static final Path FOLDER = Path.of("config");
    static final String MOVED = "moved-settings.csv";

    // Asked by the background part of a reload.
    private static volatile ConfigurableEnvironment environment = new StandardEnvironment();

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        MovedSettings.read(context.getClassLoader(), MOVED).check(FOLDER);
        environment = context.getEnvironment();
        settings().read(environment).putInPlace().run();
    }

    static ReloadableSettings.Read readAgain() {
        return settings().readAgain(environment, GameSettings.class.getClassLoader());
    }

    private static ReloadableSettings settings() {
        return new ReloadableSettings(
                RELOADABLE,
                new SpringValidatorAdapter(
                        Validation.buildDefaultValidatorFactory().getValidator()));
    }
}

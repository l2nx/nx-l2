/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What a client says about the computer it runs on. Only a modified client sends it.
 *
 * @param enabled whether anybody is asked for it
 * @param required who sends none has to leave
 * @param maxPlayers of one computer, 0 for no limit; a limit makes the hardware id required
 * @param fresh it has to come at every entry, one from an earlier entry does not count
 * @param checkDelay after the entry, the time the client has to send it
 */
@Validated
@ConfigurationProperties("l2nx.game.hardware-id")
public record HardwareIdSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("false") boolean required,
        @DefaultValue("0") @PositiveOrZero int maxPlayers,
        @DefaultValue("false") boolean fresh,
        @DefaultValue("5s") @NotNull @DurationMin Duration checkDelay) {
    @Override
    public boolean required() {
        return required || (maxPlayers > 0);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * A player who has just spoken to an NPC stands for a while.
 *
 * @param lasts so long, 0 for no pause; game masters walk on
 */
@Validated
@ConfigurationProperties("l2nx.movement.talk-pause")
public record TalkPauseSettings(
        @DefaultValue("0s") @NotNull @DurationMin Duration lasts) {}

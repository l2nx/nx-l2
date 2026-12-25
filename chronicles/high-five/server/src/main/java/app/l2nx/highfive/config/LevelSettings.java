/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Levels of players.
 *
 * @param last one a player can reach, 85 at most: there the table of experience ends
 */
@Validated
@ConfigurationProperties("l2nx.level")
public record LevelSettings(@DefaultValue("85") @Positive byte last) {
    /** The tables hold one level more, for the experience on the way to it. */
    public byte end() {
        return (byte) (last + 1);
    }
}

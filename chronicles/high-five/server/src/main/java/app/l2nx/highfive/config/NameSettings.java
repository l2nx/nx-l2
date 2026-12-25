/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import java.util.regex.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * What a name must look like, besides the letters and digits the server allows anyway.
 *
 * @param clan its subunits among them
 */
@ConfigurationProperties("l2nx.game.names")
public record NameSettings(
        @DefaultValue(".*") Pattern character,
        @DefaultValue(".*") Pattern pet,
        @DefaultValue(".*") Pattern clan) {}

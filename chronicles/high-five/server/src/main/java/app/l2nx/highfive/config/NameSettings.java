/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What a name must look like, besides the letters and digits the server allows anyway.
 *
 * @param character a regular expression, {@code "[A-Z][a-z]*"} for a capital first and no digits
 * @param pet the same for a pet
 * @param clan the same for a clan and its subunits
 * @param forbidden parts of a name no new character may have, in any case of the letters
 */
@Validated
@ConfigurationProperties("l2nx.game.names")
public record NameSettings(
        @DefaultValue(".*") Pattern character,
        @DefaultValue(".*") Pattern pet,
        @DefaultValue(".*") Pattern clan,

        @DefaultValue({"annou", "ammou", "amnou", "anmou", "anou", "amou"})
        List<@NotBlank String> forbidden) {}

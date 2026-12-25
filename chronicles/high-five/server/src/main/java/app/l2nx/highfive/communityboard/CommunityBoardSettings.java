/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The community board of the client.
 *
 * @param enabled whether it opens
 * @param firstPage the command of the page it opens with
 */
@Validated
@ConfigurationProperties("l2nx.community-board")
public record CommunityBoardSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("_bbshome") @NotBlank String firstPage) {}

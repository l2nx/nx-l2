/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Chat bans by voiced commands.
 *
 * @param commands {@code .banchat} and {@code .unbanchat}, for those whose access level has them
 */
@ConfigurationProperties("l2nx.chat.moderation")
public record ChatModerationSettings(@DefaultValue("true") boolean commands) {}

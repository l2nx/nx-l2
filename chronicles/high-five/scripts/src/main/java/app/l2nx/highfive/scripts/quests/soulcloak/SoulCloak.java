/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.soulcloak;

import java.util.List;
import lombok.Builder;

/** What differs between the quests for an embroidered soul cloak. */
@Builder(toBuilder = true)
public record SoulCloak(int questId, int minLevel, List<Integer> bosses, int fragment, int cloak) {}

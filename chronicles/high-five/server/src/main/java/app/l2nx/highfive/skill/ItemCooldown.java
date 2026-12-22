/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import java.util.UUID;
import lombok.Builder;

/**
 * @param itemHandle finds the item among those the character holds, but may have passed to another one: compare the id
 * @param group the items of one group are not ready together, zero or less for none
 */
@Builder(toBuilder = true)
public record ItemCooldown(UUID itemId, int itemHandle, int itemTemplateId, int group, Cooldown time) {}

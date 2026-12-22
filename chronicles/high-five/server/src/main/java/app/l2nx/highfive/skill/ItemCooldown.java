/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

/** @param group the items of one group are not ready together, zero or less for none */
public record ItemCooldown(int itemHandle, int itemTemplateId, int group, Cooldown time) {}

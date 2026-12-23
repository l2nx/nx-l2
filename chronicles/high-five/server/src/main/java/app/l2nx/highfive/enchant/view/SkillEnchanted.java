/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param succeeded always, but for an enchant that failed */
public record SkillEnchanted(boolean succeeded) implements ViewEvent {}

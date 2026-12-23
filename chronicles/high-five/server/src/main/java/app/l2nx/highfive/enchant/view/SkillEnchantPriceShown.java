/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.enchant.SkillEnchantKind;
import lombok.Builder;

/**
 * What a step costs.
 *
 * @param sp for {@link SkillEnchantKind#UNTRAIN} what the player gets back
 * @param chance in percent
 * @param bookTemplateId the book of this kind, also when none is needed
 */
@Builder(toBuilder = true)
public record SkillEnchantPriceShown(
        SkillEnchantKind kind, int skillId, int level, long sp, int chance, int adena, int bookTemplateId, int books)
        implements ViewEvent {}

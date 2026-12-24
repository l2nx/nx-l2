/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.intent;

/** @param targetObjectId {@code null} for whoever is selected already, or for a skill on oneself */
public record UseSkill(int skillId, Integer targetObjectId) implements Intent {
    public UseSkill(int skillId) {
        this(skillId, null);
    }

    @Override
    public IntentKind kind() {
        return IntentKind.USE_SKILL;
    }

    @Override
    public Object correlation() {
        return skillId;
    }
}

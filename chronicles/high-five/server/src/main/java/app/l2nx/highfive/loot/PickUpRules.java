/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.partition.WorldSystem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PickUpRules implements WorldSystem {
    // Static bridge for callers that are no beans, bound in the startup pass of the world loop.
    private static PickUpRules current = new PickUpRules(List.of());

    private final List<PickUpRule> rules;

    public PickUpRules(List<PickUpRule> rules) {
        this.rules = List.copyOf(rules);
    }

    /** @return {@code null} for an ordinary item */
    static PickUpRule of(int itemTemplateId) {
        for (PickUpRule rule : current.rules) {
            if (rule.covers(itemTemplateId)) {
                return rule;
            }
        }
        return null;
    }

    @Override
    public void install(Loop loop) {
        current = this;
    }
}

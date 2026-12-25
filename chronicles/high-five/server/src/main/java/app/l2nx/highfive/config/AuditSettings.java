/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.item.Inventory;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What the server writes to the files of {@code log} besides what it always writes.
 *
 * @param chat what players say, to {@code chat.log}
 * @param items the items whose every change goes to {@code item.log}; valuable are Adena and what can be worn
 * @param listedItems ids of items whose changes go there as well
 * @param itemEnchants every scroll used on an item, to {@code enchant-items.log}
 * @param skillEnchants every enchantment of a skill, to {@code enchant-skills.log}
 * @param gameMasters every command of a game master and every item one makes, changes or destroys, to {@code gmaudit.log};
 *     commands that give or take values are always written, to {@code gmvalues.log}
 */
@Validated
@ConfigurationProperties("l2nx.audit")
public record AuditSettings(
        @DefaultValue("false") boolean chat,
        @DefaultValue("none") Items items,
        @DefaultValue Set<Integer> listedItems,
        @DefaultValue("false") boolean itemEnchants,
        @DefaultValue("false") boolean skillEnchants,
        @DefaultValue("false") boolean gameMasters) {
    public enum Items {
        NONE,
        VALUABLE,
        ALL
    }

    public boolean writes(ItemTemplate item) {
        return switch (items) {
                    case NONE -> false;
                    case VALUABLE -> item.isEquipable() || (item.getId() == Inventory.ADENA_ID);
                    case ALL -> true;
                }
                || listedItems.contains(item.getId());
    }
}

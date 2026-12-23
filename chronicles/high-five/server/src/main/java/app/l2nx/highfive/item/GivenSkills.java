/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.skill.Skill;
import java.util.List;
import lombok.Builder;

/**
 * @param skills all that the giver gives from now on
 * @param putOn the items put on just now: an active skill the player had not from the giver waits the delay of its item
 * @param anew every active skill counts as one the player had not
 */
@Builder(toBuilder = true)
public record GivenSkills(Giver giver, List<Skill> skills, List<Item> putOn, boolean anew) {
    public enum Giver {
        WORN,
        RUNES
    }

    public GivenSkills {
        putOn = putOn == null ? List.of() : putOn;
    }
}

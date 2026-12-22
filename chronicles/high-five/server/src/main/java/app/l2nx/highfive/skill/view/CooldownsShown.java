/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.skill.Cooldowns;
import java.time.Duration;
import java.util.List;
import lombok.Builder;

/** Every skill of the player that is on cooldown. */
public record CooldownsShown(List<Entry> skills) implements ViewEvent {
    public CooldownsShown {
        skills = List.copyOf(skills);
    }

    public static CooldownsShown of(Player player) {
        return new CooldownsShown(Cooldowns.ofSkills(player, ClockBridge.gameMillis()).stream()
                .map(skill -> Entry.builder()
                        .skillId(skill.skillId())
                        .skillLevel(skill.skillLevel())
                        .whole(Duration.ofMillis(skill.time().wholeMillis()))
                        .left(Duration.ofMillis(skill.time().leftMillis()))
                        .build())
                .toList());
    }

    /** @param skillLevel above 100 for an enchanted skill: the route in hundreds and the enchant level */
    @Builder(toBuilder = true)
    public record Entry(int skillId, int skillLevel, Duration whole, Duration left) {}
}

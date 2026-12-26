/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.AuditLog;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.playerclass.PlayerClasses;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * @author DS
 */
@Component
public class CertificateCheck implements PlayerLifecycle {
    private static final Set<Integer> EMERGENT_SKILLS = Set.of(631, 632, 633, 634);
    private static final Set<Integer> EMERGENT_BOOKS = Set.of(10280);

    private static final Map<Integer, Set<Integer>> SKILLS = Map.ofEntries(
            Map.entry(65, EMERGENT_SKILLS),
            Map.entry(70, EMERGENT_SKILLS),
            Map.entry(
                    75,
                    Set.of(
                            637, 638, 639, 640, 641, 642, 643, 644, 645, 646, 647, 648, 650, 651, 652, 653, 654, 655,
                            799, 800, 801, 802, 803, 804, 1489, 1490, 1491)),
            Map.entry(80, Set.of(656, 657, 658, 659, 660, 661, 662)));

    private static final Map<Integer, Set<Integer>> BOOKS = Map.ofEntries(
            Map.entry(65, EMERGENT_BOOKS),
            Map.entry(70, EMERGENT_BOOKS),
            Map.entry(75, Set.of(10612, 10281, 10282, 10283, 10284, 10285, 10286, 10287)),
            Map.entry(80, Set.of(10288, 10289, 10290, 10291, 10292, 10293, 10294)));

    @Override
    public void entered(Player player) {
        final SkillCheckSettings settings = GameSettings.SKILL_CHECK.get();
        if (!settings.enabled() || player.isInOfflineMode() || (player.isGM() && !settings.gameMasters())) {
            return;
        }

        final List<Skill> learned = Skills.from(player, SkillSource.LEARNED).values().stream()
                .filter(skill -> SKILLS.values().stream().anyMatch(ids -> ids.contains(skill.getId())))
                .toList();
        if (PlayerClasses.of(player).isSubclassInPlay()) {
            for (Skill skill : learned) {
                AuditLog.found(
                        player,
                        player + " has cert skill on subclass :" + label(skill) + ", class:"
                                + PlayerClasses.nameInPlay(player));
                takeAway(player, skill, settings);
            }
        } else {
            checkSkills(player, learned, settings);
            checkBooks(player);
        }
    }

    private static void checkSkills(Player player, List<Skill> learned, SkillCheckSettings settings) {
        final Map<Integer, Integer> certified = new HashMap<>();
        Certificates.of(player).forEach((certificate, proof) -> {
            if (proof instanceof CertificateProof.Taught(int skillId)) {
                certified.merge(skillId, 1, Integer::sum);
                if (learned.stream().noneMatch(skill -> skill.getId() == skillId)) {
                    report(player, certificate, proof, "skill not found");
                } else if (!SKILLS.get(certificate.level()).contains(skillId)) {
                    report(player, certificate, proof, "skill does not match certificate level");
                }
            }
        });

        for (Skill skill : learned) {
            final int certificates = certified.getOrDefault(skill.getId(), 0);
            if (skill.getLevel() > certificates) {
                AuditLog.found(
                        player,
                        player + " has invalid cert skill :" + label(skill)
                                + (certificates == 0 ? "" : ", level too high"));
                takeAway(player, skill, settings);
            } else if (skill.getLevel() < certificates) {
                AuditLog.found(player, "Invalid cert skill :" + label(skill) + ", level too low");
            }
        }
    }

    /** Books of one kind lie in one stack, so several certificates may name the same item. */
    private static void checkBooks(Player player) {
        final Map<Item, Integer> certified = new HashMap<>();
        Certificates.of(player).forEach((certificate, proof) -> {
            if (proof instanceof CertificateProof.Book book) {
                final Item held = Certificates.find(player.getInventory(), book);
                if (held == null) {
                    report(player, certificate, proof, "item not found");
                    return;
                }
                certified.merge(held, 1, Integer::sum);
                if (!BOOKS.get(certificate.level()).contains(held.getId())) {
                    report(player, certificate, proof, "item found but does not match certificate level");
                }
            }
        });

        for (Item item : player.getInventory().getItems()) {
            if (Certificates.BOOKS.contains(item.getId()) && (item.getCount() != certified.getOrDefault(item, 0))) {
                AuditLog.found(player, "Invalid cert item without variable or with wrong count:" + item.getObjectId());
            }
        }
    }

    private static void takeAway(Player player, Skill skill, SkillCheckSettings settings) {
        if (settings.takesAway()) {
            LearnedSkills.forget(player, skill.getId());
        }
    }

    private static void report(Player player, Certificate certificate, CertificateProof proof, String reason) {
        AuditLog.found(player, "Invalid " + certificate + " with " + proof + " - " + reason);
    }

    private static String label(Skill skill) {
        return skill.getName() + "(" + skill.getId() + "/" + skill.getLevel() + ")";
    }
}

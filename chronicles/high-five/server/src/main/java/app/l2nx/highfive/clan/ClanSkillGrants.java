/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.skill.Cooldowns;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/** Gives members the skills of their clan and takes them away. They are never stored with the player. */
@Slf4j
public final class ClanSkillGrants {
    private ClanSkillGrants() {}

    /** The whole clan learns it. */
    public static void learn(Clan clan, Skill skill) {
        learn(clan, ClanSkills.CLAN_WIDE, skill);
    }

    /** @param unit 0 for the main unit */
    public static void learn(Clan clan, int unit, Skill skill) {
        WorldPartition.assertOwner();
        if (!clan.getSkills().add(unit, skill)) {
            log.warn("Clan {} has no subunit {} to learn a skill", clan, unit);
            return;
        }
        WorldPartition.writeBehind().join(clan.getPersistentId());
        for (Player member : clan.getOnlineMembers(0)) {
            final boolean entitled = unit == ClanSkills.CLAN_WIDE
                    ? skill.getMinPledgeClass() <= SocialClasses.of(member)
                    : ClanMemberships.subunitOf(member) == unit;
            if (entitled) {
                member.addSkill(skill, false);
                member.tell(MessageShown.builder(MessageKey.THE_CLAN_SKILL_S1_HAS_BEEN_ADDED)
                        .skill(skill.getId(), 1)
                        .build());
                member.sendSkillList();
            }
        }
    }

    /** Of the clan they are in, as far as their social class allows. */
    public static void give(Player player) {
        WorldPartition.assertOwner();
        final Clan clan = player.getClan();
        final int socialClass = SocialClasses.of(player) + 1;
        for (Skill skill : clan.getSkills().getOfTheClan()) {
            if (allows(SkillTreeData.getInstance().getPledgeSkill(skill.getId(), skill.getLevel()), socialClass)) {
                player.addSkill(skill, false);
            }
        }
        final int unit = ClanMemberships.subunitOf(player);
        for (Skill skill : clan.getSkills().getOfUnit(unit)) {
            if ((unit != 0)
                    || allows(
                            SkillTreeData.getInstance().getSubPledgeSkill(skill.getId(), skill.getLevel()),
                            socialClass)) {
                player.addSkill(skill, false);
            }
        }
        if (clan.getReputationScore() < 0) {
            holdBack(player, true);
        }
    }

    private static boolean allows(SkillLearn learn, int socialClass) {
        return (learn == null)
                || (learn.getSocialClass() == null)
                || (socialClass >= learn.getSocialClass().ordinal());
    }

    public static void take(Player player) {
        take(player, player.getClan(), ClanMemberships.subunitOf(player));
    }

    /** From one who may have left the clan already. */
    public static void take(Player player, Clan clan, int unit) {
        WorldPartition.assertOwner();
        clan.getSkills().getOfTheClan().forEach(skill -> player.removeSkill(skill, false));
        clan.getSkills().getOfUnit(unit).forEach(skill -> player.removeSkill(skill, false));
    }

    /** @param held while the reputation of the clan is below zero */
    public static void holdBack(Player player, boolean held) {
        WorldPartition.assertOwner();
        final ClanSkills skills = player.getClan().getSkills();
        holdBack(player, skills.getOfTheClan(), held);
        holdBack(player, skills.getOfUnit(ClanMemberships.subunitOf(player)), held);
    }

    private static void holdBack(Player player, List<Skill> skills, boolean held) {
        for (Skill skill : skills) {
            if (held) {
                Cooldowns.holdBack(player, skill);
            } else {
                Cooldowns.end(player, skill);
            }
        }
    }
}

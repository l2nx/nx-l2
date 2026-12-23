/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.skill.Cooldowns;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Gives members the skills of their clan and takes them away. They are never stored with the player. */
public final class ClanSkillGrants {
    private ClanSkillGrants() {}

    /** The whole clan learns it. */
    public static void learn(Clan clan, Skill skill) {
        learn(clan, ClanSkills.CLAN_WIDE, skill);
    }

    /** @param unit 0 for the main unit */
    public static void learn(Clan clan, int unit, Skill skill) {
        WorldPartition.assertOwner();
        clan.getSkills().add(unit, skill);
        WorldPartition.writeBehind().join(clan.getPersistentId());
        final MessageShown learned = MessageShown.builder(MessageKey.THE_CLAN_SKILL_S1_HAS_BEEN_ADDED)
                .skill(skill.getId(), 1)
                .build();
        clan.getOnlineMembers(0).stream()
                .filter(member -> (unit == ClanSkills.CLAN_WIDE) || (ClanMemberships.subunitOf(member) == unit))
                .forEach(member -> member.tell(learned));
        refresh(clan);
    }

    /** Of the clan they are in, as far as their social class allows. Who plays an Olympiad game gets them after it. */
    public static void give(Player player) {
        WorldPartition.assertOwner();
        if (player.isInOlympiadMode()) {
            return;
        }
        allowed(player).values().forEach(skill -> player.addSkill(skill, false));
        if (player.getClan().getReputationScore() < 0) {
            holdBack(player, true);
        }
    }

    /** Every member: the clan has learned, or its level has moved their social classes. One in its turn. */
    public static void refresh(Clan clan) {
        WorldPartition.assertOwner();
        for (Player member : clan.getOnlineMembers(0)) {
            MassWork.run(Kind.CROWD, () -> refresh(member));
        }
    }

    /**
     * To be called when the social class or the subunit of a player may have changed: they have at once what the next login
     * would give them, no more and no less.
     */
    public static void refresh(Player player) {
        WorldPartition.assertOwner();
        if ((player.getClan() == null) || player.isInOlympiadMode()) {
            return;
        }
        final Map<Integer, Skill> allowed = allowed(player);
        final List<Skill> surplus = player.getClan().getSkills().getAll().stream()
                .filter(skill -> !allowed.containsKey(skill.getId()) && (player.getKnownSkill(skill.getId()) != null))
                .toList();
        final boolean missing =
                allowed.values().stream().anyMatch(skill -> player.getSkillLevel(skill.getId()) != skill.getLevel());
        if (surplus.isEmpty() && !missing) {
            return;
        }
        surplus.forEach(skill -> player.removeSkill(skill, false));
        give(player);
        player.sendSkillList();
    }

    /** Nothing for a member who is not in the game, or for {@code null}. */
    public static void refresh(ClanMember member) {
        WorldPartition.assertOwner();
        if ((member != null) && (member.getPlayer() != null)) {
            refresh(member.getPlayer());
        }
    }

    private static Map<Integer, Skill> allowed(Player player) {
        final ClanSkills skills = player.getClan().getSkills();
        final SkillTreeData trees = SkillTreeData.getInstance();
        final int socialClass = SocialClasses.of(player) + 1;
        final Map<Integer, Skill> allowed = new LinkedHashMap<>();
        for (Skill skill : skills.getOfTheClan()) {
            if (allows(trees.getPledgeSkill(skill.getId(), skill.getLevel()), socialClass)) {
                allowed.put(skill.getId(), skill);
            }
        }
        final int unit = ClanMemberships.subunitOf(player);
        for (Skill skill : skills.getOfUnit(unit)) {
            if ((unit != 0) || allows(trees.getSubPledgeSkill(skill.getId(), skill.getLevel()), socialClass)) {
                allowed.put(skill.getId(), skill);
            }
        }
        return allowed;
    }

    private static boolean allows(SkillLearn learn, int socialClass) {
        return (learn == null)
                || (learn.getSocialClass() == null)
                || (socialClass >= learn.getSocialClass().ordinal());
    }

    /** All of them, whatever unit the player was in when they got them. */
    public static void take(Player player, Clan clan) {
        WorldPartition.assertOwner();
        clan.getSkills().getAll().forEach(skill -> player.removeSkill(skill, false));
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

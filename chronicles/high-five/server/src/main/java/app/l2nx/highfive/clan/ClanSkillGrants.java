/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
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
        Replication.tell(
                clan.getOnlineMembers(0).stream()
                        .filter(member -> (unit == ClanSkills.CLAN_WIDE) || (ClanMemberships.subunitOf(member) == unit))
                        .toList(),
                learned);
        refresh(clan);
    }

    /**
     * Of the clan they are in, as far as their social class allows. Who plays an Olympiad game gets them after it.
     *
     * @return whether the player has other skills of the clan than before
     */
    public static boolean give(Player player) {
        WorldPartition.assertOwner();
        if (OlympiadMatches.isInArena(player)) {
            return false;
        }
        final boolean changed =
                Skills.grant(player, SkillSource.CLAN, allowed(player).values());
        if (areHeldBack(player.getClan())) {
            switchSkills(player, true);
        }
        return changed;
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
        if (player.getClan() == null) {
            return;
        }
        if (give(player)) {
            SkillList.showSoon(player);
        }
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

    public static void take(Player player) {
        WorldPartition.assertOwner();
        Skills.revoke(player, SkillSource.CLAN);
    }

    /**
     * To be called for each member when the reputation has crossed zero. In its turn, as the whole clan is asked at once: what
     * counts is the score of that moment, and by then a player may be in another clan, whose reputation counts for it.
     */
    public static void followReputation(Player player) {
        WorldPartition.assertOwner();
        final Clan clan = player.getClan();
        MassWork.run(Kind.CROWD, () -> {
            if (player.getClan() == clan) {
                switchSkills(player, areHeldBack(clan));
                SkillList.showSoon(player);
            }
        });
    }

    private static boolean areHeldBack(Clan clan) {
        return clan.getReputationScore() < 0;
    }

    private static void switchSkills(Player player, boolean held) {
        final ClanSkills skills = player.getClan().getSkills();
        switchSkills(player, skills.getOfTheClan(), held);
        switchSkills(player, skills.getOfUnit(ClanMemberships.subunitOf(player)), held);
    }

    // A cooldown holds back a cast, and the skills of a clan are passive: their effects go and come with it.
    private static void switchSkills(Player player, List<Skill> skills, boolean held) {
        for (Skill skill : skills) {
            if (held) {
                Cooldowns.holdBack(player, skill);
                player.stopSkillEffects(SkillFinishType.SILENT, skill.getId());
            } else {
                Cooldowns.end(player, skill);
                Skills.renew(player, skill.getId());
            }
        }
    }
}

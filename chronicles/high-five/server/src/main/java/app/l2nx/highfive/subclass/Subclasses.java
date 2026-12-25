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
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.autoplay.AutoPlayChoices;
import app.l2nx.highfive.clan.ClanSkillGrants;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.combat.view.StatusIconsShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.RebirthConfig;
import app.l2nx.highfive.data.sql.SummonEffectTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.inventory.view.StorageLimitsShown;
import app.l2nx.highfive.managers.RebirthManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionCancel;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillSaves;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.penalty.GradePenalty;
import app.l2nx.highfive.penalty.LoadPenalty;
import app.l2nx.highfive.playerclass.PlayedClasses;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerclass.Subclass;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.skill.Charges;
import app.l2nx.highfive.skill.ClassSkills;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.Cubics;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.view.CooldownsShown;
import app.l2nx.highfive.subclass.view.ClassesShown;
import app.l2nx.highfive.subclass.view.ClassesShown.ShownClass;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/**
 * The subclasses of a character: a new one, another one in play, another one in the place of one it has. Each action
 * finishes the work that waits for the player before it decides: that may hurt or transform the player, and its
 * experience was earned by the class still in play.
 */
@Slf4j
public final class Subclasses {
    private Subclasses() {}

    public static ClassesShown shown(Player player) {
        final PlayedClasses classes = PlayerClasses.of(player);
        final List<ShownClass> shown = new ArrayList<>();
        shown.add(new ShownClass(
                PlayedClasses.BASE_INDEX,
                PlayerClass.getPlayerClass(classes.getBase()),
                player.getStat().getBaseLevel()));
        for (Subclass subclass : classes.getAll()) {
            shown.add(new ShownClass(subclass.getClassIndex(), subclass.getPlayerClass(), subclass.getLevel()));
        }
        return new ClassesShown(player.getPlayerClass(), player.getRace(), shown);
    }

    /**
     * @param activeClassId the class in play as it is stored
     * @param classIndex the index of the subclass that is of this class, 0 when there is none
     */
    public static void load(
            Player player, int baseClassId, int activeClassId, int classIndex, List<CharacterSubclass> stored) {
        PlayerClasses.setBase(player, baseClassId);
        for (CharacterSubclass row : stored) {
            final Subclass subClass = new Subclass();
            subClass.setPlayerClass(row.classId());
            subClass.setLevel((byte) row.level());
            subClass.setExp(row.exp());
            subClass.setSp(row.sp());
            subClass.setClassIndex(row.id().classIndex());

            PlayerClasses.put(player, subClass);
        }
        if ((activeClassId != baseClassId) && (classIndex == PlayedClasses.BASE_INDEX)) {
            // It learns the skills of the class, and the stored ones are read later and win.
            LearnedSkills.load(player, Map.of());
            ClassTransfers.apply(player, baseClassId);
            log.warn("{} reverted to base class. Possibly has tried a relogin exploit while subclassing.", player);
            return;
        }
        PlayerClasses.setIndex(player, classIndex);
        PlayerClasses.setActive(player, activeClassId);
    }

    /**
     * Puts the subclass at the first free index and the character into it.
     *
     * @return {@code false} when nothing changed
     */
    public static boolean add(Player player, int classId) {
        MassWork.finish(player);
        final PlayedClasses classes = PlayerClasses.of(player);
        if (!mayPlay(player, classId)
                || (classes.getAll().size() >= GameSettings.SUBCLASS.get().most())) {
            return false;
        }
        final int classIndex = firstFreeIndex(classes);
        final Collection<Skill> skills = firstSkillsOf(classId);
        step(player, classIndex, classId, () -> put(player, classIndex, classId, skills));
        return true;
    }

    /**
     * Another subclass in the place of the one at the index, and the character into it.
     *
     * @return {@code false} when nothing changed
     */
    public static boolean replace(Player player, int classIndex, int classId) {
        MassWork.finish(player);
        final Subclass replaced = PlayerClasses.of(player).get(classIndex);
        if ((replaced == null) || !mayPlay(player, classId)) {
            return false;
        }
        final Collection<Skill> skills = firstSkillsOf(classId);
        // In the same step of the world: a save in between would leave the new class with the items of the old one.
        EventDispatcher.getInstance().notifyEvent(new OnPlayerProfessionCancel(player, replaced.getId()), player);
        step(player, classIndex, classId, () -> {
            // After leaving: what the class in play leaves is kept under its index, which may be this one.
            forget(player, classIndex);
            put(player, classIndex, classId, skills);
        });
        return true;
    }

    /** @return {@code false} when nothing changed */
    public static boolean change(Player player, int classIndex) {
        MassWork.finish(player);
        final PlayedClasses classes = PlayerClasses.of(player);
        final Subclass subclass = classes.get(classIndex);
        if ((subclass == null) && (classIndex != PlayedClasses.BASE_INDEX)) {
            return false;
        }
        final int classId = subclass == null ? classes.getBase() : subclass.getId();
        if (!mayPlay(player, classId)) {
            return false;
        }
        step(player, classIndex, classId, () -> {});
        return true;
    }

    private static int firstFreeIndex(PlayedClasses classes) {
        int classIndex = PlayedClasses.BASE_INDEX + 1;
        while (classes.get(classIndex) != null) {
            classIndex++;
        }
        return classIndex;
    }

    /** Asked before anything changes: a change that stops halfway would be stored like that. */
    private static boolean mayPlay(Player player, int classId) {
        return !PlayerClasses.of(player).isChanging() && (Shapes.of(player) == null) && ClassTransfers.isKnown(classId);
    }

    /** What a subclass can do when it begins, at level 40. */
    private static Collection<Skill> firstSkillsOf(int classId) {
        final Map<Integer, Skill> best = new HashMap<>();
        for (SkillLearn learn : SkillTreeData.getInstance()
                .getCompleteClassSkillTree(PlayerClass.getPlayerClass(classId))
                .values()) {
            if (learn.getGetLevel() <= 40) {
                final Skill skill = SkillData.getInstance().getSkill(learn.getSkillId(), learn.getSkillLevel());
                best.merge(skill.getId(), skill, (one, other) -> one.getLevel() > other.getLevel() ? one : other);
            }
        }
        return best.values();
    }

    private static void put(Player player, int classIndex, int classId, Collection<Skill> skills) {
        PlayerClasses.put(player, new Subclass(classId, classIndex));
        LearnedSkills.learn(player, classIndex, skills);
    }

    private static void forget(Player player, int classIndex) {
        PlayerClasses.remove(player, classIndex);
        LearnedSkills.forgetClass(player, classIndex);
        SkillSaves.forgetClass(player, classIndex);
        SummonEffectTable.getInstance().forgetClass(player, classIndex);
        Shortcuts.forgetClass(player, classIndex);
        PlayerLifecycles.current().classRemoved(player, classIndex);
    }

    /** @param between what happens to the classes while the character is in none of them */
    private static void step(Player player, int classIndex, int classId, Runnable between) {
        PlayerClasses.setChanging(player, true);
        try {
            leave(player);
            between.run();
            enter(player, classIndex, classId);
        } finally {
            PlayerClasses.setChanging(player, false);
        }
        ClassTransfers.announce(player);
    }

    /** Ends what the class in play began, and keeps what it gets back. */
    private static void leave(Player player) {
        player.abortCast();

        if (player.isChannelized()) {
            player.getSkillChannelized().abortChannelization();
        }

        SkillSaves.leave(player);
        Cooldowns.endOfSkills(player);
        Charges.drop(player);
        if (player.hasServitor()) {
            player.getSummon().unSummon(player);
        }
    }

    /** What depends on the class in play beside the learned skills. */
    public static void regiveTemporarySkills(Player player) {
        if (Ranks.isHero(player)) {
            RankChanges.setHero(player, true);
        }

        if (player.getClan() != null) {
            // The change of a class ends what is held back below zero reputation too.
            ClanSkillGrants.give(player);
        }

        if (RebirthConfig.REBIRTH_ALLOW_REBIRTH) {
            RebirthManager.getInstance().grantRebirthSkills(player);
        }

        player.getInventory().wearAnew();
    }

    private static void enter(Player player, int classIndex, int classId) {
        ClassTransfers.become(player, classId);
        PlayerClasses.setIndex(player, classIndex);
        SkillLearning.forgetClass(player);

        if (player.isInParty()) {
            player.getParty().recalculatePartyLevel();
        }

        AutoPlayChoices.useOf(player).clearAutoSkills();
        AutoPlayChoices.useOf(player).clearAutoBuffs();

        player.stopAllEffectsExceptThoseThatLastThroughDeath();
        player.stopAllEffectsNotStayOnSubclassChange();
        player.getEffectList().stopAllToggles();
        Cubics.dismissAll(player);

        LearnedSkills.restore(player);
        ClassSkills.grant(player);
        regiveTemporarySkills(player);

        player.restoreEffects();

        player.getPort().emit(StatusIconsShown.of(player));

        final QuestState st = player.getQuestState("Q00422_RepentYourSins");
        if (st != null) {
            st.exitQuest(true);
        }

        PlayerLifecycles.current().classChanged(player);
        if (player.getCurrentHp() > player.getMaxHp()) {
            Health.setHp(player, player.getMaxHp());
        }

        if (player.getCurrentMp() > player.getMaxMp()) {
            Health.setMp(player, player.getMaxMp());
        }

        if (player.getCurrentCp() > player.getMaxCp()) {
            Health.setCp(player, player.getMaxCp());
        }

        LoadPenalty.refresh(player);
        GradePenalty.refresh(player);
        player.broadcastUserInfo();

        LostExp.forget(player);

        Shortcuts.show(player);
        Replication.emit(player, GestureShown.of(player, GestureShown.LEVEL_UP));
        player.tell(CooldownsShown.of(player));
        player.tell(StorageLimitsShown.of(player));
    }
}

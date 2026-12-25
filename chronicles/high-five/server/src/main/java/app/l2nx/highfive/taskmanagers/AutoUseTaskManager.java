/*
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
package app.l2nx.highfive.taskmanagers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.autoplay.AutoPlayChoices;
import app.l2nx.highfive.autoplay.AutoPlayers;
import app.l2nx.highfive.character.OfflinePlays;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.PetSkillData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.IntSnapshot;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.Charges;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.world.casting.PressedSkills;
import app.l2nx.highfive.world.combat.Hostility;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius
 */
@SingleWriter
public class AutoUseTaskManager {
    private static final int POOL_SIZE = 200;
    private static final int TASK_DELAY = 300;
    private static final int REUSE_MARGIN_TIME = 3;

    private final List<ObjectLinkedOpenHashSet<Player>> pools = new ArrayList<>();

    protected AutoUseTaskManager() {}

    @SingleWriter
    private class AutoUse implements Runnable {
        private final ObjectLinkedOpenHashSet<Player> players;

        public AutoUse(ObjectLinkedOpenHashSet<Player> players) {
            this.players = players;
        }

        @Override
        public void run() {
            WorldPartition.assertOwner();
            if (players.isEmpty()) {
                return;
            }

            try (ScratchBuffers.Snapshot<Player> toUse = ScratchBuffers.snapshot(players)) {
                for (Player player : toUse) {
                    // Stopping auto use, here or in a callback for another player, leaves the pool.
                    if (!players.contains(player)) {
                        continue;
                    }

                    if (!player.isOnline() || (player.isInOfflineMode() && !OfflinePlays.isOn(player))) {
                        stopAutoUseTask(player);
                        continue;
                    }

                    if (Seats.isSitting(player)
                            || player.isStunned()
                            || player.isSleeping()
                            || player.isParalyzed()
                            || player.isControlBlocked()
                            || player.isAlikeDead()
                            || player.isMounted()
                            || (Shapes.isTransformed(player)
                                    && Shapes.of(player).isRiding())) {
                        continue;
                    }

                    final boolean isInPeaceZone = player.isInsideZone(ZoneId.PEACE);

                    if (GameSettings.AUTO_HUNT.get().usesItems() && !isInPeaceZone) {
                        try (IntSnapshot itemIds = ScratchBuffers.intEmpty()) {
                            AutoPlayChoices.useOf(player).collectAutoSupplyItems(itemIds);
                            ITEMS:
                            for (int i = 0; i < itemIds.size(); i++) {
                                final int itemId = itemIds.getInt(i);
                                if (player.isTeleporting()) {
                                    break ITEMS;
                                }

                                final Item item = player.getInventory().getItemByItemId(itemId);
                                if (item == null) {
                                    if (!player.getInventory().holdsIncludingPending(itemId)) {
                                        AutoPlayChoices.useOf(player).removeAutoSupplyItem(itemId);
                                    }

                                    continue ITEMS;
                                }

                                if (item.isOlyRestrictedItem() && OlympiadMatches.isInArena(player)) {
                                    AutoPlayChoices.useOf(player).removeAutoSupplyItem(itemId);
                                    continue ITEMS;
                                }

                                final ItemTemplate template = item.getTemplate();
                                if ((template == null) || !template.checkCondition(player, player, false)) {
                                    continue ITEMS;
                                }

                                final SkillHolder[] skills = item.getTemplate().getSkills();
                                if (skills != null) {
                                    ITEM_SKILL:
                                    for (SkillHolder itemSkillHolder : skills) {
                                        final Skill skill = itemSkillHolder.getSkill();
                                        if (!skill.isActive()) {
                                            continue ITEM_SKILL;
                                        }

                                        if (player.isAffectedBySkill(skill.getId())
                                                || Cooldowns.leftMillis(player, skill) > 0
                                                || !skill.checkCondition(player, player, false)) {
                                            continue ITEMS;
                                        }
                                    }
                                }

                                final int reuseDelay = item.getReuseDelay();
                                if ((reuseDelay <= 0) || (Cooldowns.leftMillis(player, item) <= 0)) {
                                    final IItemHandler handler =
                                            ItemHandler.getInstance().getHandler(item.getEtcItem());
                                    if ((handler != null)
                                            && handler.onItemUse(player, item, false)
                                            && (reuseDelay > 0)) {
                                        Cooldowns.start(player, item, reuseDelay);
                                    }
                                }
                            }
                        }
                    }

                    if (GameSettings.AUTO_HUNT.get().usesPotions()
                            && !isInPeaceZone
                            && (player.getCurrentHpPercent()
                                    < AutoPlayChoices.huntOf(player).getAutoPotionPercent())) {
                        final int itemId = AutoPlayChoices.useOf(player).getAutoPotionItem();
                        if (itemId > 0) {
                            final Item item = player.getInventory().getItemByItemId(itemId);
                            if (item == null) {
                                if (!player.getInventory().holdsIncludingPending(itemId)) {
                                    AutoPlayChoices.useOf(player).setAutoPotionItem(0);
                                }
                            } else {
                                final int reuseDelay = item.getReuseDelay();
                                if ((reuseDelay <= 0) || (Cooldowns.leftMillis(player, item) <= 0)) {
                                    final EtcItem etcItem = item.getEtcItem();
                                    final IItemHandler handler =
                                            ItemHandler.getInstance().getHandler(etcItem);
                                    if ((handler != null)
                                            && handler.onItemUse(player, item, false)
                                            && (reuseDelay > 0)) {
                                        Cooldowns.start(player, item, reuseDelay);
                                    }
                                }
                            }
                        }
                    }

                    if (GameSettings.AUTO_HUNT.get().usesSkills()) {
                        try (IntSnapshot buffIds = ScratchBuffers.intEmpty()) {
                            AutoPlayChoices.useOf(player).collectAutoBuffs(buffIds);
                            BUFFS:
                            for (int i = 0; i < buffIds.size(); i++) {
                                final int skillId = buffIds.getInt(i);
                                if (isInPeaceZone) {
                                    break BUFFS;
                                }

                                if (player.isCastingNow()) {
                                    break BUFFS;
                                }

                                if (player.isAttackingNow()) {
                                    break BUFFS;
                                }

                                if (player.isTeleporting()) {
                                    break BUFFS;
                                }

                                Playable pet = null;
                                Skill skill = player.getKnownSkill(skillId);
                                if (skill == null) {
                                    if (player.hasServitor() || player.hasPet()) {
                                        final Summon summon = player.getSummon();
                                        skill = summon.getKnownSkill(skillId);
                                        if (skill == null) {
                                            skill = PetSkillData.getInstance().getKnownSkill(summon, skillId);
                                        }

                                        if (skill != null) {
                                            pet = summon;
                                        }
                                    }

                                    if (skill == null) {
                                        AutoPlayChoices.useOf(player).removeAutoBuff(skillId);
                                        continue BUFFS;
                                    }
                                }

                                final WorldObject target = player.getTarget();
                                if (!canCastBuff(player, target, skill)) {
                                    continue BUFFS;
                                }

                                final Playable caster = pet != null ? pet : player;
                                if ((target != null) && (target.isPlayable())) {
                                    final Player targetPlayer = target.controller();
                                    if (((PvpFlag.of(targetPlayer) == 0) && (Karma.of(targetPlayer) <= 0))
                                            || (targetPlayer.getParty() == caster.getParty())) {
                                        caster.doCast(skill);
                                    } else {
                                        if (!caster.getEffectList().isAffectedBySkill(skill.getId())) {
                                            final WorldObject savedTarget = target;
                                            caster.setTarget(caster);
                                            caster.doCast(skill);
                                            caster.setTarget(savedTarget);
                                        }
                                    }
                                } else {
                                    final WorldObject savedTarget = target;
                                    caster.setTarget(caster);
                                    caster.doCast(skill);
                                    caster.setTarget(savedTarget);
                                }
                            }
                        }

                        if (!AutoPlayers.isPlaying(player)) {
                            continue;
                        }

                        final int count = AutoPlayChoices.useOf(player).getAutoSkillCount();
                        SKILLS:
                        for (int i = 0; i < count; i++) {
                            if (player.isCastingNow()) {
                                break SKILLS;
                            }

                            if (player.isTeleporting()) {
                                break SKILLS;
                            }

                            Playable pet = null;
                            final WorldObject target = player.getTarget();
                            final int skillId = AutoPlayChoices.useOf(player).getNextSkillId();
                            Skill skill = player.getKnownSkill(skillId);
                            if (skill == null) {
                                if (player.hasServitor() || player.hasPet()) {
                                    final Summon summon = player.getSummon();
                                    skill = summon.getKnownSkill(skillId);
                                    if (skill == null) {
                                        skill = PetSkillData.getInstance().getKnownSkill(summon, skillId);
                                    }

                                    if (skill != null) {
                                        pet = summon;
                                        pet.setTarget(target);
                                    }
                                }

                                if (skill == null) {
                                    AutoPlayChoices.useOf(player).removeAutoSkill(skillId);
                                    AutoPlayChoices.useOf(player).resetSkillOrder();
                                    break SKILLS;
                                }
                            }

                            // Casting on self stops movement.
                            if (target == player) {
                                break SKILLS;
                            }

                            if (!(target instanceof Damageable aim) || aim.isDead()) {
                                PressedSkills.forgetNext(player);
                                break SKILLS;
                            }

                            if (target.isInsideZone(ZoneId.PEACE) || !Hostility.attacksOnClick(player, target)) {
                                break SKILLS;
                            }

                            if (target instanceof Guard) {
                                final int targetMode =
                                        AutoPlayChoices.huntOf(player).getNextTargetMode();
                                if ((targetMode != 3 /* NPC */) && (targetMode != 0 /* Any Target */)) {
                                    break SKILLS;
                                }
                            }

                            AutoPlayChoices.useOf(player).incrementSkillOrder();

                            final Playable caster = pet != null ? pet : player;
                            if (!canUseMagic(caster, target, skill)) {
                                continue SKILLS;
                            }

                            caster.useMagic(skill, true, false);

                            break SKILLS;
                        }
                    }
                }
            }
        }

        private boolean canCastBuff(Player player, WorldObject target, Skill skill) {
            if ((target != null)
                    && target.isCreature()
                    && target.asCreature().isAlikeDead()
                    && (skill.getTargetType() != TargetType.SELF)
                    && (skill.getTargetType() != TargetType.PC_BODY)) {
                return false;
            }

            final Playable playableTarget =
                    (target == null) || !target.isPlayable() || (skill.getTargetType() == TargetType.SELF)
                            ? player
                            : target.asPlayable();
            if ((player != playableTarget) && (player.calculateDistance3D(playableTarget) > skill.getCastRange())) {
                return false;
            }

            if (!canUseMagic(player, playableTarget, skill)) {
                return false;
            }

            final BuffInfo buffInfo = playableTarget.getEffectList().getBuffInfoBySkillId(skill.getId());
            final BuffInfo abnormalBuffInfo =
                    playableTarget.getEffectList().getBuffInfoByAbnormalType(skill.getAbnormalType());
            if (abnormalBuffInfo != null) {
                if (buffInfo != null) {
                    return (abnormalBuffInfo.getSkill().getId()
                                    == buffInfo.getSkill().getId())
                            && ((buffInfo.getTime() <= REUSE_MARGIN_TIME)
                                    || (buffInfo.getSkill().getLevel() < skill.getLevel()));
                }

                return (abnormalBuffInfo.getSkill().getAbnormalLevel() < skill.getAbnormalLevel())
                        || abnormalBuffInfo.isAbnormalType(AbnormalType.NONE);
            }

            return buffInfo == null;
        }

        private boolean canUseMagic(Playable playable, WorldObject target, Skill skill) {
            if ((skill.getItemConsumeCount() > 0)
                    && (playable.getInventory().getInventoryItemCount(skill.getItemConsumeId(), -1)
                            < skill.getItemConsumeCount())) {
                return false;
            }

            if ((playable instanceof Player playablePlayer)
                    && (Charges.of(playablePlayer) < skill.getChargeConsumeCount())) {
                return false;
            }

            final int mpConsume = skill.getMpInitialConsume() + skill.getMpConsume();
            if ((mpConsume > 0) && (playable.getCurrentMp() < mpConsume)) {
                return false;
            }

            // Check if monster is spoiled to avoid Spoil (254) skill recast.
            if ((skill.getId() == 254)
                    && (target != null)
                    && target.isMonster()
                    && target.asMonster().isSpoiled()) {
                return false;
            }

            return !playable.isSkillDisabled(skill) && skill.checkCondition(playable, target, false);
        }
    }

    public void startAutoUseTask(Player player) {
        WorldPartition.assertOwner();
        for (ObjectLinkedOpenHashSet<Player> pool : pools) {
            if (pool.contains(player)) {
                return;
            }
        }

        for (ObjectLinkedOpenHashSet<Player> pool : pools) {
            if (pool.size() < POOL_SIZE) {
                pool.add(player);
                return;
            }
        }

        final ObjectLinkedOpenHashSet<Player> pool = new ObjectLinkedOpenHashSet<>(POOL_SIZE);
        pool.add(player);
        WorldPartition.loop().scheduleAtFixedRate(new AutoUse(pool), TASK_DELAY, TASK_DELAY, TimeUnit.MILLISECONDS);
        pools.add(pool);
    }

    public void stopAutoUseTask(Player player) {
        WorldPartition.assertOwner();
        AutoPlayChoices.useOf(player).resetSkillOrder();
        for (ObjectLinkedOpenHashSet<Player> pool : pools) {
            if (pool.remove(player)) {
                return;
            }
        }
    }

    public static AutoUseTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AutoUseTaskManager INSTANCE = new AutoUseTaskManager();
    }
}

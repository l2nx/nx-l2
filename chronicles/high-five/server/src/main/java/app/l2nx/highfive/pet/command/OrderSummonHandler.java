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
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.SummonAI;
import app.l2nx.highfive.character.ReportedBots;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.PetSkillData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.BabyPet;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.pet.SummonOrder;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

/** Every refusal is told: the client waits for an answer. */
@Component
class OrderSummonHandler implements ContextCommandHandler<Player, OrderSummon> {
    private static final int SIN_EATER = 12564;
    private static final int MOST_LEVELS_ABOVE_THE_OWNER = 20;
    private static final float HUNGRY_PERCENT = 40;

    private static final NpcStringId[] SIN_EATER_LINES = {
        NpcStringId.USING_A_SPECIAL_SKILL_HERE_COULD_TRIGGER_A_BLOODBATH,
        NpcStringId.HEY_WHAT_DO_YOU_EXPECT_OF_ME,
        NpcStringId.UGGGGGH_PUSH_IT_S_NOT_COMING_OUT,
        NpcStringId.AH_I_MISSED_THE_MARK
    };

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, OrderSummon command) {
        final SummonOrder order = command.order();
        if (player.isAlikeDead()
                || player.isOutOfControl()
                || (Shapes.isTransformed(player) && !order.isForTheTransformed())) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (ReportedBots.mayNot(player, order.number())) {
            refuse(player, MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
            return;
        }
        switch (order) {
            case SummonOrder.Mount _ -> Mounts.mountOrDismount(player, player.getSummon());
            case SummonOrder.Simple simple -> {
                if (obeys(player, simple.isForPet())) {
                    carryOut(player, player.getSummon(), simple.kind(), command.force());
                }
            }
            case SummonOrder.UseSkill skill -> {
                if (obeys(player, skill.isForPet())) {
                    useSkill(player, player.getSummon(), skill, command);
                }
            }
        }
    }

    // A servitor obeys the orders to a pet too: the client sends them for it, from the action bar and by /petattack.
    private static boolean obeys(Player player, boolean isForPet) {
        final Summon summon = player.getSummon();
        if (summon == null || !(summon.isServitor() || isForPet)) {
            refuse(player, isForPet ? MessageKey.YOU_DO_NOT_HAVE_A_PET : MessageKey.YOU_DO_NOT_HAVE_A_SERVITOR);
            return false;
        }
        if (summon.isPet() && summon.asPet().isUncontrollable()) {
            refuse(player, MessageKey.YOUR_PET_IS_STARVING_AND_WILL_NOT_OBEY_UNTIL_IT_GETS_IT_S_FOOD_FEED_YOUR_PET);
            return false;
        }
        if (summon.isBetrayed()) {
            refuse(player, MessageKey.YOUR_PET_SERVITOR_IS_UNRESPONSIVE_AND_WILL_NOT_OBEY_ANY_ORDERS);
            return false;
        }
        return true;
    }

    private static void carryOut(Player player, Summon summon, SummonOrder.Kind kind, boolean force) {
        switch (kind) {
            case FOLLOW_OR_STAY -> ((SummonAI) summon.getAI()).notifyFollowStatusChange();
            case ATTACK -> attack(player, summon, force);
            case STOP -> stop(player, summon);
            case MOVE -> move(player, summon);
            case SEND_AWAY -> sendAway(player, summon);
            case SPEAK -> speak(player, summon);
            case SWITCH_STATE -> switchState(player, summon);
        }
    }

    private static void attack(Player player, Summon summon, boolean force) {
        if (player.getTarget() == null) {
            refuse(player, MessageKey.SELECT_TARGET);
        } else if (!isBusy(summon) && summon.canAttack(force) && canReach(summon, player.getTarget())) {
            player.onActionRequest();
            summon.doSummonAttack(player.getTarget());
        } else {
            // It has said why, but not always.
            player.tell(ActionCancelled.INSTANCE);
        }
    }

    private static boolean isBusy(Summon summon) {
        return summon.isCastingNow() || summon.isAllSkillsDisabled();
    }

    private static boolean canReach(Summon summon, WorldObject target) {
        return target instanceof Damageable && Routes.canReach(summon, target);
    }

    private static void stop(Player player, Summon summon) {
        if (summon.isMovementDisabled()) {
            player.tell(ActionCancelled.INSTANCE);
        } else {
            summon.cancelAction();
        }
    }

    private static void move(Player player, Summon summon) {
        final WorldObject target = player.getTarget();
        if (target == null) {
            refuse(player, MessageKey.SELECT_TARGET);
        } else if (target == summon || isBusy(summon) || summon.isMovementDisabled()) {
            player.tell(ActionCancelled.INSTANCE);
        } else {
            summon.setFollowStatus(false);
            summon.getAI().setIntentionMoveTo(target.getLocation());
        }
    }

    private static void sendAway(Player player, Summon summon) {
        if (summon.isPet() && summon.isDead()) {
            refuse(player, MessageKey.DEAD_PETS_CANNOT_BE_RETURNED_TO_THEIR_SUMMONING_ITEM);
        } else if (summon.isMovementDisabled()) {
            refuse(player, MessageKey.YOUR_PET_SERVITOR_IS_CURRENTLY_IN_A_STATE_OF_DISTRESS);
        } else if (summon.isAttackingNow() || summon.isInCombat()) {
            refuse(
                    player,
                    summon.isPet()
                            ? MessageKey.A_PET_CANNOT_BE_UNSUMMONED_DURING_BATTLE
                            : MessageKey.A_SERVITOR_WHOM_IS_ENGAGED_IN_BATTLE_CANNOT_BE_DE_ACTIVATED);
        } else if (summon.isPet() && isHungry(summon.asPet())) {
            refuse(player, MessageKey.YOU_MAY_NOT_RESTORE_A_HUNGRY_PET);
        } else {
            summon.unSummon(player);
        }
    }

    private static boolean isHungry(Pet pet) {
        return pet.getCurrentFed() * 100f / pet.getPetLevelData().getPetMaxFeed() < HUNGRY_PERCENT;
    }

    private static void speak(Player player, Summon summon) {
        if (summon.getId() == SIN_EATER
                && player.getClient().getFloodProtectors().admits(PacketLimit.GESTURE)) {
            summon.say(
                    ChatType.NPC_GENERAL, SIN_EATER_LINES[ClockBridge.random().nextInt(SIN_EATER_LINES.length)]);
        } else {
            player.tell(ActionCancelled.INSTANCE);
        }
    }

    private static void useSkill(Player player, Summon summon, SummonOrder.UseSkill order, OrderSummon command) {
        if (summon instanceof BabyPet baby && !baby.isInSupportMode()) {
            refuse(player, MessageKey.A_PET_ON_AUXILIARY_MODE_CANNOT_USE_SKILLS);
            return;
        }
        if (summon.isPet() && summon.getLevel() - player.getLevel() > MOST_LEVELS_ABOVE_THE_OWNER) {
            refuse(player, MessageKey.YOUR_PET_IS_TOO_HIGH_LEVEL_TO_CONTROL);
            return;
        }
        final WorldObject target = order.aim() == SummonOrder.Aim.OWNER ? player : player.getTarget();
        if (!isAimedWell(order.aim(), target)) {
            refuse(player, MessageKey.INVALID_TARGET);
            return;
        }
        final Skill skill = order.name() == null ? learned(summon, order.id()) : ofTheNpc(summon, order.name());
        if (skill == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        // As with a skill of its own.
        player.onActionRequest();
        summon.setTarget(target);
        if (!summon.useMagic(skill, command.force(), command.standStill())) {
            player.tell(ActionCancelled.INSTANCE);
        }
    }

    /** No skill to cast, though it has one: the data gives it to no pet. */
    private static void switchState(Player player, Summon summon) {
        if (summon instanceof BabyPet baby) {
            baby.switchMode();
        } else {
            player.tell(ActionCancelled.INSTANCE);
        }
    }

    private static boolean isAimedWell(SummonOrder.Aim aim, WorldObject target) {
        return switch (aim) {
            case TARGET, OWNER -> true;
            case DOOR -> target != null && target.isDoor();
            case WALL -> target != null && (target.isDoor() || target instanceof SiegeFlag);
        };
    }

    /** @return {@code null} for a skill it does not have at its level */
    private static Skill learned(Summon summon, int id) {
        final int level = summon.isPet()
                ? PetDataTable.getInstance().getPetData(summon.getId()).getAvailableLevel(id, summon.getLevel())
                : PetSkillData.getInstance().getAvailableLevel(summon, id);
        return level > 0 ? SkillData.getInstance().getSkill(id, level) : null;
    }

    /** @return {@code null} when the template has no skill of the name */
    private static Skill ofTheNpc(Summon summon, String name) {
        final SkillHolder holder = summon.getTemplate().getParameters().getSkillHolder(name);
        return holder == null ? null : holder.getSkill();
    }

    private static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }
}

/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.scripts.handlers.items;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.skill.Cooldowns;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;

/**
 * Template for item skills handler.
 * @author Zoey76
 */
@Slf4j
public class ItemSkillsTemplate implements IItemHandler {
    @Override
    public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
        if (!playable.isPlayer() && !playable.isPet()) {
            return false;
        }

        if (EventPlayers.isOn(playable)) {
            playable.tell(ActionCancelled.INSTANCE);
            return false;
        }

        // Pets can use items only when they are tradable.
        if (playable.isPet() && !item.isTradeable()) {
            playable.tell(MessageKey.YOUR_PET_CANNOT_CARRY_THIS_ITEM);
            return false;
        }

        // Verify that item is not under reuse.
        if (!checkReuse(playable, null, item)) {
            return false;
        }

        if (item.getEtcItem().getSkills() == null) {
            log.info("Item {} does not have registered any skill for handler.", item);
            return false;
        }

        final List<Skill> skills = Arrays.stream(item.getEtcItem().getSkills())
                .filter(Objects::nonNull)
                .map(SkillHolder::getSkill)
                .filter(Objects::nonNull)
                .toList();
        // The skill of a scroll takes the scroll itself, even when it had to wait for another cast.
        final boolean takenHere = isTakenHere(item.getTemplate(), skills);
        // All before the first cast: an item that is kept must not have given a part of its skills.
        for (Skill skill : skills) {
            if (!canCast(playable, item, skill, takenHere)) {
                return false;
            }
        }

        for (Skill skill : skills) {
            // Send message to the master.
            if (playable.isPet()) {
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOUR_PET_USES_S1);
                sm.skill(skill.getId(), skill.getLevel());
                playable.tell(sm.build());
            }

            if (isCastBeside(item, skill) || (takenHere && isInstant(skill))) {
                playable.doSimultaneousCast(skill);
            } else {
                playable.getAI().setIntentionIdle();
                if (!playable.useMagic(skill, forceUse, false)) {
                    return false;
                }
            }
        }

        if (takenHere && !playable.useUp(ItemProcessType.NONE, item, 1)) {
            playable.tell(MessageKey.INCORRECT_ITEM_COUNT);
            return false;
        }

        return true;
    }

    private boolean canCast(Playable playable, Item item, Skill skill, boolean takenHere) {
        if (!skill.checkCondition(playable, playable.getTarget(), false)
                || !checkReuse(playable, skill, item)
                || playable.isSkillDisabled(skill)) {
            return false;
        }

        if (isCastBeside(item, skill) && !isInstant(skill) && playable.isCastingSimultaneouslyNow()) {
            playable.tell(ActionCancelled.INSTANCE);
            return false;
        }

        if (takenHere) {
            // A skill in the queue would run after the item was kept, one that is refused would waste it.
            if (!isCastBeside(item, skill) && playable.isCastingNow()) {
                playable.tell(ActionCancelled.INSTANCE);
                return false;
            }
            if ((skill.getTargetType() == TargetType.NONE) || !playable.checkDoCastConditions(skill)) {
                return false;
            }
        }

        return item.isPotion() || item.isElixir() || item.isScroll() || !playable.isCastingNow();
    }

    /** Whether the handler takes the item. If not, its skill has to name the item among what it takes, or the item stays. */
    static boolean isTakenHere(ItemTemplate item, List<Skill> skills) {
        final ActionType action = item.getDefaultAction();
        return ((action == ActionType.CAPSULE) || (action == ActionType.SKILL_REDUCE))
                && item.hasImmediateEffect()
                && skills.stream().noneMatch(skill -> skill.getItemConsumeId() > 0);
    }

    /** Such a skill is cast next to another one and does not wait for it. */
    private static boolean isCastBeside(Item item, Skill skill) {
        final boolean immediate =
                item.getTemplate().hasImmediateEffect() || item.getTemplate().hasExImmediateEffect();
        return skill.isSimultaneousCast() || (immediate && skill.isStatic());
    }

    /**
     * The skills of a cocktail: in the middle of a swing each of them would wait for its end, and only one fits into the
     * queue.
     */
    private static boolean isInstant(Skill skill) {
        return (skill.getHitTime() + skill.getCoolTime()) == 0;
    }

    /**
     * @param playable the character using the item or skill
     * @param skill the skill being used, can be null
     * @param item the item being used
     * @return {@code true} if the the item or skill to check is available, {@code false} otherwise
     */
    private boolean checkReuse(Playable playable, Skill skill, Item item) {
        final long remainingTime =
                (skill != null) ? Cooldowns.leftMillis(playable, skill) : Cooldowns.leftMillis(playable, item);
        final boolean isAvailable = remainingTime <= 0;
        if (playable.isPlayer() && !isAvailable) {
            final int hours = (int) (remainingTime / 3600000);
            final int minutes = (int) (remainingTime % 3600000) / 60000;
            final int seconds = (int) ((remainingTime / 1000) % 60);
            MessageShownBuilder sm = null;
            if (hours > 0) {
                sm = MessageShown.builder(
                        MessageKey.THERE_ARE_S2_HOUR_S_S3_MINUTE_S_AND_S4_SECOND_S_REMAINING_IN_S1_S_RE_USE_TIME);
                if ((skill == null) || skill.isStatic()) {
                    sm.item(item.getId());
                } else {
                    sm.skill(skill.getId(), skill.getLevel());
                }

                sm.number(hours);
                sm.number(minutes);
            } else if (minutes > 0) {
                sm = MessageShown.builder(MessageKey.THERE_ARE_S2_MINUTE_S_S3_SECOND_S_REMAINING_IN_S1_S_RE_USE_TIME);
                if ((skill == null) || skill.isStatic()) {
                    sm.item(item.getId());
                } else {
                    sm.skill(skill.getId(), skill.getLevel());
                }

                sm.number(minutes);
            } else {
                sm = MessageShown.builder(MessageKey.THERE_ARE_S2_SECOND_S_REMAINING_IN_S1_S_RE_USE_TIME);
                if ((skill == null) || skill.isStatic()) {
                    sm.item(item.getId());
                } else {
                    sm.skill(skill.getId(), skill.getLevel());
                }
            }

            sm.number(seconds);
            playable.tell(sm.build());
        }

        return isAvailable;
    }
}

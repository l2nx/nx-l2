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
package app.l2nx.highfive.scripts.handlers.items;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.ArenaParticipantsHolder;
import app.l2nx.highfive.entity.actor.instance.Block;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.minigame.BlockChecker;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class EventItem implements IItemHandler {
    @Override
    public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
        if (!playable.isPlayer()) {
            playable.tell(MessageKey.YOUR_PET_CANNOT_CARRY_THIS_ITEM);
            return false;
        }

        boolean used = false;

        final Player player = playable.asPlayer();
        final int itemId = item.getId();
        switch (itemId) {
            case 13787: // Handy's Block Checker Bond
            {
                used = useBlockCheckerItem(player, item);
                break;
            }
            case 13788: // Handy's Block Checker Land Mine
            {
                used = useBlockCheckerItem(player, item);
                break;
            }
            default: {
                log.warn("EventItemHandler: Item with id: {} is not handled", itemId);
            }
        }

        return used;
    }

    private boolean useBlockCheckerItem(Player caster, Item item) {
        if (!BlockChecker.isPlaying(caster)) {
            final MessageShownBuilder msg = MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
            msg.item(item.getId());
            caster.tell(msg.build());
            return false;
        }

        final Skill sk = item.getEtcItem().getSkills()[0].getSkill();
        if (sk == null) {
            return false;
        }

        if (!Items.charge(ItemProcessType.NONE, caster, item, 1, caster)) {
            return false;
        }

        final Block block = (Block) caster.getTarget();
        final ArenaParticipantsHolder holder =
                HandysBlockCheckerManager.getInstance().getHolder(BlockChecker.arenaOf(caster));
        if (holder != null) {
            final int team = holder.getPlayerTeam(caster);
            World.forEachVisibleObjectInRange(block, Player.class, sk.getEffectRange(), pc -> {
                final int enemyTeam = holder.getPlayerTeam(pc);
                if ((enemyTeam != -1) && (enemyTeam != team)) {
                    sk.applyEffects(caster, pc);
                }
            });

            return true;
        }

        log.warn("Char: {}[{}] has unknown block checker arena", caster.getName(), caster.getObjectId());
        return false;
    }
}

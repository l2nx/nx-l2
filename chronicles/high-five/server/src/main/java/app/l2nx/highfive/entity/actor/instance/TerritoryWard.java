/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.combat.DamageRule;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.world.combat.Disposition;
import app.l2nx.highfive.world.combat.Hostility;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class TerritoryWard extends Attackable implements DamageRule {
    public TerritoryWard(NpcTemplate template) {
        super(template);
        setDisposition(Disposition.FEATURE);

        disableCoreAI(true);
    }

    @Override
    public boolean hasRandomAnimation() {
        WorldPartition.assertOwner();
        return false;
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        super.onSpawn();

        if (getCastle() == null) {
            log.warn("TerritoryWard({}) spawned outside Castle Zone!", getName());
        }
    }

    @Override
    public boolean canBeHurtBy(Creature attacker, boolean overTime, Skill skill) {
        WorldPartition.assertOwner();
        if (overTime
                || (skill != null)
                || (attacker == null)
                || !TerritoryWarManager.getInstance().isTWInProgress()) {
            return false;
        }

        final Player actingPlayer = attacker.controller();
        if (actingPlayer == null) {
            return false;
        }

        if (CombatFlags.isHeldBy(actingPlayer)) {
            return false;
        }

        if (TerritoryWarManager.getInstance().getRegisteredTerritoryId(actingPlayer) == 0) {
            return false;
        }

        if (getCastle() == null) {
            return false;
        }

        if (TerritoryWarManager.getInstance()
                .isAllyField(actingPlayer, getCastle().getResidenceId())) {
            return false;
        }

        return true;
    }

    @Override
    protected boolean die(Creature killer) {
        WorldPartition.assertOwner();
        if (!super.die(killer)
                || (getCastle() == null)
                || !TerritoryWarManager.getInstance().isTWInProgress()) {
            return false;
        }

        final app.l2nx.highfive.mechanics.siege.TerritoryWard ward =
                TerritoryWarManager.getInstance().getTerritoryWard(getId() - 36491);
        final Player player = killer == null ? null : killer.controller();
        // The owner of a servitor may be dead by now.
        if ((player != null)
                && !player.isDead()
                && (TerritoryWarManager.getInstance().getRegisteredTerritoryId(player) > 0)
                && !CombatFlags.isHeldBy(player)) {
            if (ward.activate(player, ItemTransfers.give(ItemProcessType.PICKUP, player, getId() - 23012, 1, null))) {
                final MessageShownBuilder sm =
                        MessageShown.builder(MessageKey.THE_S1_WARD_HAS_BEEN_DESTROYED_C2_NOW_HAS_THE_TERRITORY_WARD);
                sm.text(getName().replace(" Ward", ""));
                sm.player(player.getAppearance().getVisibleName());
                TerritoryWarManager.getInstance().announceToParticipants(sm.build(), 0, 0);
            }
        } else {
            ward.spawnMe();
        }

        decayMe();
        return true;
    }

    @Override
    public void onForcedAttack(Player player) {
        WorldPartition.assertOwner();
        onAction(player);
    }

    @Override
    public void onAction(Player player, boolean interact) {
        WorldPartition.assertOwner();
        if ((player == null) || !canTarget(player)) {
            return;
        }

        if (this != player.getTarget()) {
            player.setTarget(this);
        } else if (interact) {
            if (Hostility.attacksOnClick(player, this) && (Math.abs(player.getZ() - getZ()) < 100)) {
                player.getAI().setIntentionAttack(this);
            } else {
                player.getPort().emit(ActionCancelled.INSTANCE);
            }
        }
    }
}

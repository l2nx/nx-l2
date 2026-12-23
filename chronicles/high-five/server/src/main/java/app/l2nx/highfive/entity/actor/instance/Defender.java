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
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.SiegeGuardAI;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.world.combat.Disposition;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class Defender extends Attackable {
    private static final int RESIDENCE_RANGE = 10_000;

    private Castle castle = null;
    private Fort fort = null;
    private SiegableHall hall = null;
    private final Set<Integer> allies = new HashSet<>();

    /** Of the residence it guards; {@code null} until it is asked for the first time. */
    private Siegable siege;

    public Defender(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.Defender);
        setDisposition(Disposition.DEFENDER);
    }

    public boolean isResidenceUnderSiege() {
        WorldPartition.assertOwner();
        return ((fort != null) && fort.getZone().isActive())
                || ((castle != null) && castle.getZone().isActive())
                || ((hall != null) && hall.getSiegeZone().isActive());
    }

    public int getDefendedResidenceId() {
        WorldPartition.assertOwner();
        if (fort != null) {
            return fort.getResidenceId();
        }
        if (castle != null) {
            return castle.getResidenceId();
        }
        return hall != null ? hall.getId() : 0;
    }

    @Override
    protected CreatureAI initAI() {
        return new SiegeGuardAI(this);
    }

    /** Who holds the castle or the fort, and those for whom a hall has hired this guard. */
    public boolean spares(Player player) {
        WorldPartition.assertOwner();
        return allies.contains(player.getObjectId()) || siege().checkIsDefender(player.getClan());
    }

    /** The residence in whose zone it stands, or else the nearest: the zones of a hall and a fort lie side by side. */
    private Siegable siege() {
        if (siege == null) {
            siege = siegeHere();
        }
        return siege;
    }

    private Siegable siegeHere() {
        if (fort != null) {
            return fort.getSiege();
        }
        if (castle != null) {
            return castle.getSiege();
        }

        final SiegableHall nearHall = getConquerableHall();
        if (nearHall != null) {
            return nearHall.getSiege();
        }
        final Castle nearCastle = getCastle(RESIDENCE_RANGE);
        return nearCastle != null ? nearCastle.getSiege() : getFort().getSiege();
    }

    /** The players for whom a conquerable hall has hired it. */
    public void serve(Collection<Integer> players) {
        WorldPartition.assertOwner();
        allies.addAll(players);
    }

    @Override
    public boolean hasRandomAnimation() {
        WorldPartition.assertOwner();
        return false;
    }

    @Override
    public void returnHome() {
        WorldPartition.assertOwner();
        if (getWalkSpeed() <= 0) {
            return;
        }

        if (getSpawn() == null) {
            return;
        }

        if (!isInsideRadius2D(getSpawn(), strayRange())) {
            clearAggroList();

            if (hasAI()) {
                getAI().setIntentionMoveTo(getSpawn().getLocation());
            }
        }
    }

    /** How far from its place it need not go back. */
    protected int strayRange() {
        return 40;
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        super.onSpawn();

        fort = FortManager.getInstance().getFort(getX(), getY(), getZ());
        castle = CastleManager.getInstance().getCastle(getX(), getY(), getZ());
        hall = getConquerableHall();
        if ((fort == null) && (castle == null) && (hall == null)) {
            log.warn(
                    "Defender spawned outside of Fortress, Castle or Siegable hall Zone! NpcId: {} x={} y={} z={}",
                    getId(),
                    getX(),
                    getY(),
                    getZ());
        }
    }

    // Does not call super: guards must decide between interact and attack on click.
    @Override
    public void onAction(Player player, boolean interact) {
        WorldPartition.assertOwner();
        if (!canTarget(player)) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        if (this != player.getTarget()) {
            player.setTarget(this);
        } else if (interact) {
            if (Hostility.attacksOnClick(player, this) && !isAlikeDead() && (Math.abs(player.getZ() - getZ()) < 600)) {
                player.getAI().setIntentionAttack(this);
            }

            if (!Hostility.attacksOnClick(player, this) && !canInteract(player)) {
                player.getAI().setIntentionInteract(this);
            }
        }

        player.getPort().emit(ActionCancelled.INSTANCE);
    }

    @Override
    public void addDamageHate(Creature attacker, long damage, long aggro) {
        WorldPartition.assertOwner();
        if (attacker == null) {
            return;
        }

        if (!(attacker instanceof Defender)) {
            if ((damage == 0) && (aggro <= 1) && attacker.isPlayable()) {
                final Player player = attacker.controller();

                if (((fort != null) && fort.getZone().isActive())
                        || ((castle != null) && castle.getZone().isActive())
                        || ((hall != null) && hall.getSiegeZone().isActive())) {
                    final int activeSiegeId = (fort != null
                            ? fort.getResidenceId()
                            : (castle != null ? castle.getResidenceId() : (hall != null ? hall.getId() : 0)));

                    if (SiegeSides.of(player, activeSiegeId) == SiegeSide.DEFENDER) {
                        return;
                    }
                }
            }

            super.addDamageHate(attacker, damage, aggro);
        }
    }
}

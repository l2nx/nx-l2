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
package app.l2nx.highfive.entity.actor;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.combat.DamageRule;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.stat.CreatureStat;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.DerivedStats;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import app.l2nx.highfive.siege.Gates;

@SingleWriter
public final class Door extends Damageable implements DamageRule {
    public static final byte OPEN_BY_CLICK = 1;
    public static final byte OPEN_BY_TIME = 2;
    public static final byte OPEN_BY_ITEM = 4;
    public static final byte OPEN_BY_SKILL = 8;
    public static final byte OPEN_BY_CYCLE = 16;

    private final DoorTemplate template;
    /** What the lord of the castle has paid for: so many times the health. */
    private int hpRatio = 1;

    private int castleIndex = -2;
    private int fortIndex = -2;

    private ClanHall clanHall;

    boolean open = false;

    private boolean attackableDoor = false;

    private boolean targetable;

    private int meshIndex = 1;

    public Door(DoorTemplate template) {
        super(IdManager.getInstance().getNextId());
        this.template = template;
        setInstanceType(InstanceType.Door);
        open = template.isOpenByDefault();
        attackableDoor = template.isAttackable();
        targetable = template.isTargetable();
        Doors.startClock(this);

        final int clanhallId = template.getClanHallId();
        if (clanhallId > 0) {
            final ClanHall hall = ClanHallTable.getInstance().getClanHallById(clanhallId);
            if (hall != null) {
                setClanHall(hall);
                hall.addDoor(this);
            }
        }
    }

    public ClanHall getClanHall() {
        WorldPartition.assertOwner();
        return clanHall;
    }

    public void setClanHall(ClanHall clanHall) {
        WorldPartition.assertOwner();
        this.clanHall = clanHall;
    }

    public boolean isOpen() {
        WorldPartition.assertOwner();
        return open;
    }

    public boolean isAttackableDoor() {
        WorldPartition.assertOwner();
        return attackableDoor;
    }

    @Override
    public boolean isTargetable() {
        WorldPartition.assertOwner();
        return targetable;
    }

    public int getMeshIndex() {
        WorldPartition.assertOwner();
        return meshIndex;
    }

    public void setMeshIndex(int meshIndex) {
        WorldPartition.assertOwner();
        this.meshIndex = meshIndex;
    }

    @Override
    public DoorTemplate getTemplate() {
        WorldPartition.assertOwner();
        return template;
    }

    public boolean isOpenableBySkill() {
        WorldPartition.assertOwner();
        return (getTemplate().getOpenType() & OPEN_BY_SKILL) == OPEN_BY_SKILL;
    }

    public boolean isOpenableByItem() {
        WorldPartition.assertOwner();
        return (getTemplate().getOpenType() & OPEN_BY_ITEM) == OPEN_BY_ITEM;
    }

    public boolean isOpenableByClick() {
        WorldPartition.assertOwner();
        return (getTemplate().getOpenType() & OPEN_BY_CLICK) == OPEN_BY_CLICK;
    }

    public boolean isOpenableByTime() {
        WorldPartition.assertOwner();
        return (getTemplate().getOpenType() & OPEN_BY_TIME) == OPEN_BY_TIME;
    }

    public boolean isOpenableByCycle() {
        WorldPartition.assertOwner();
        return (getTemplate().getOpenType() & OPEN_BY_CYCLE) == OPEN_BY_CYCLE;
    }

    @Override
    public boolean isAlikeDead() {
        WorldPartition.assertOwner();
        return vitals().isDead();
    }

    @Override
    public boolean isInvul() {
        WorldPartition.assertOwner();
        return false;
    }

    @Override
    public int getMaxHp() {
        WorldPartition.assertOwner();
        return (int) template.getBaseHpMax() * hpRatio;
    }

    public int getHpRatio() {
        WorldPartition.assertOwner();
        return hpRatio;
    }

    public void setHpRatio(int value) {
        WorldPartition.assertOwner();
        hpRatio = value;
    }

    @Override
    public double getPDef(Damageable attacker) {
        WorldPartition.assertOwner();
        return template.getBasePDef() * Gates.pDefMultiplier();
    }

    @Override
    public double getMDef(Damageable attacker, Skill skill) {
        WorldPartition.assertOwner();
        return template.getBaseMDef() * CreatureStat.defenceAgainst(attacker, skill) * Gates.mDefMultiplier();
    }

    @Override
    public int getShldDef() {
        WorldPartition.assertOwner();
        return 0;
    }

    @Override
    public int getEvasionRate(Damageable attacker) {
        WorldPartition.assertOwner();
        return (int) Math.min(
                Math.round(DerivedStats.evasion(0, template.getBaseDEX(), getLevel())), PlayerConfig.MAX_EVASION);
    }

    @Override
    public int getDefenseElementValue(byte element) {
        WorldPartition.assertOwner();
        return 0;
    }

    /** Nothing changes a stat of a door. */
    @Override
    public double calcStat(Stat stat, double base, Damageable target, Skill skill) {
        WorldPartition.assertOwner();
        return base;
    }

    @Override
    public int getLevel() {
        WorldPartition.assertOwner();
        return getTemplate().getLevel();
    }

    @Override
    public int getId() {
        WorldPartition.assertOwner();
        return getTemplate().getId();
    }

    /** The bare state: {@link Doors} opens and closes. */
    public void setOpen(boolean open) {
        WorldPartition.assertOwner();
        this.open = open;
    }

    public boolean isShowHp() {
        WorldPartition.assertOwner();
        return getTemplate().isShowHp();
    }

    public void setIsAttackableDoor(boolean value) {
        WorldPartition.assertOwner();
        attackableDoor = value;
    }

    public int getDamage() {
        WorldPartition.assertOwner();
        final int dmg = 6 - (int) Math.ceil((getCurrentHp() / getMaxHp()) * 6);
        if (dmg > 6) {
            return 6;
        }

        if (dmg < 0) {
            return 0;
        }

        return dmg;
    }

    public Castle getCastle() {
        WorldPartition.assertOwner();
        if (castleIndex < 0) {
            castleIndex = CastleManager.getInstance().getCastleIndex(this);
        }

        if (castleIndex < 0) {
            return null;
        }

        return CastleManager.getInstance().getCastles().get(castleIndex);
    }

    public Fort getFort() {
        WorldPartition.assertOwner();
        if (fortIndex < 0) {
            fortIndex = FortManager.getInstance().getFortIndex(this);
        }

        if (fortIndex < 0) {
            return null;
        }

        return FortManager.getInstance().getForts().get(fortIndex);
    }

    /** Every viewer sees the HP of a door, so it waits with the appearances, not with the players' own HP. */
    public void broadcastStatusUpdate() {
        WorldPartition.assertOwner();
        Replication.markChanged(this, StateChange.APPEARANCE);
    }

    public String getDoorName() {
        WorldPartition.assertOwner();
        return getTemplate().getName();
    }

    public int getX(int i) {
        WorldPartition.assertOwner();
        return getTemplate().getNodeX()[i];
    }

    public int getY(int i) {
        WorldPartition.assertOwner();
        return getTemplate().getNodeY()[i];
    }

    public int getDepthSide() {
        WorldPartition.assertOwner();
        return getTemplate().getDepthSide();
    }

    public int getZMin() {
        WorldPartition.assertOwner();
        return getTemplate().getNodeZ();
    }

    public int getZMax() {
        WorldPartition.assertOwner();
        return getTemplate().getNodeZ() + getTemplate().getHeight();
    }

    public int getEmitter() {
        WorldPartition.assertOwner();
        return getTemplate().getEmmiter();
    }

    public boolean isWall() {
        WorldPartition.assertOwner();
        return getTemplate().isWall();
    }

    public String getGroupName() {
        WorldPartition.assertOwner();
        return getTemplate().getGroupName();
    }

    public int getChildId() {
        WorldPartition.assertOwner();
        return getTemplate().getChildDoorId();
    }

    @Override
    public boolean canBeHurtBy(Creature attacker, boolean overTime, Skill skill) {
        WorldPartition.assertOwner();
        return !overTime && Gates.canHurt(attacker, this);
    }

    public void callGuards(Creature attacker) {
        WorldPartition.assertOwner();
        Gates.callGuards(this, attacker);
    }

    public void destroy() {
        WorldPartition.assertOwner();
        Health.setHp(this, 0);
        vitals().setDead(true);
        Gates.destroyed(this);
    }

    /** It stands again; nothing for one that does. */
    public void rebuild(int hp) {
        WorldPartition.assertOwner();
        if (!isDead()) {
            return;
        }
        vitals().setDead(false);
        Health.setHp(this, hp);
        Replication.sendStatus(this);
        Replication.emit(this, new Revived(getObjectId()));
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        if (isVisibleFor(player)) {
            player.getPort().emit(DoorShown.of(this, isTargetable() || player.isGM(), Gates.isEnemy(this)));
            if (getEmitter() > 0) {
                player.getPort().emit(emitterSwitched());
            }
        }
    }

    private EmitterSwitched emitterSwitched() {
        return new EmitterSwitched(getEmitter(), !open);
    }

    /** Only a game master may target every door, so the viewers are up to two groups, each with a frame of its own. */
    public void showToViewers() {
        WorldPartition.assertOwner();
        if (isTargetable()) {
            Replication.emit(this, DoorShown.of(this, true, Gates.isEnemy(this)));
        } else {
            showTo(false);
            showTo(true);
        }
        if (getEmitter() > 0) {
            Replication.emit(this, emitterSwitched());
        }
    }

    private void showTo(boolean gameMasters) {
        Audience.emit(
                DoorShown.of(this, gameMasters, Gates.isEnemy(this)),
                send -> forEachViewer(viewer -> {
                    if (viewer.isGM() == gameMasters) {
                        send.accept(viewer.getPort());
                    }
                }));
    }

    public void setTargetable(boolean value) {
        WorldPartition.assertOwner();
        targetable = value;
        broadcastStatusUpdate();
    }

    public boolean checkCollision() {
        WorldPartition.assertOwner();
        return getTemplate().isCheckCollision();
    }

    @Override
    public boolean isDoor() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public Door asDoor() {
        WorldPartition.assertOwner();
        return this;
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append('[');
        sb.append(template.getId());
        sb.append("](");
        sb.append(uncheckedObjectId());
        sb.append(')');
        return sb.toString();
    }
}

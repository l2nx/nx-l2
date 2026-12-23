/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;

/** What a siege makes of the doors and walls of a castle, a fort and a clan hall. */
public final class Gates {
    private Gates() {}

    /** The client draws the HP of an enemy's door. */
    public static boolean isEnemy(Door door) {
        final Castle castle = door.getCastle();
        final Fort fort = door.getFort();
        return door.isShowHp()
                && (((castle != null)
                                && (castle.getResidenceId() > 0)
                                && castle.getZone().isActive())
                        || ((fort != null)
                                && (fort.getResidenceId() > 0)
                                && fort.getZone().isActive())
                        || ((door.getClanHall() instanceof SiegableHall hall)
                                && hall.getSiegeZone().isActive()));
    }

    /** Only siege weapons break a wall; in an instance everybody does. */
    public static boolean canHurt(Creature attacker, Door door) {
        return !door.isWall()
                || door.isInInstance()
                || (attacker.isServitor() && (attacker.getTemplate().getRace() == Race.SIEGE_WEAPON));
    }

    public static double pDefMultiplier() {
        return ofSealOfStrife(
                FeatureConfig.ALT_SIEGE_DAWN_GATES_PDEF_MULT, FeatureConfig.ALT_SIEGE_DUSK_GATES_PDEF_MULT);
    }

    public static double mDefMultiplier() {
        return ofSealOfStrife(
                FeatureConfig.ALT_SIEGE_DAWN_GATES_MDEF_MULT, FeatureConfig.ALT_SIEGE_DUSK_GATES_MDEF_MULT);
    }

    /** The gates depend on who holds the Seal of Strife. */
    private static double ofSealOfStrife(double dawn, double dusk) {
        return switch (SevenSigns.getInstance().getSealOwner(SevenSigns.SEAL_STRIFE)) {
            case SevenSigns.CABAL_DAWN -> dawn;
            case SevenSigns.CABAL_DUSK -> dusk;
            default -> 1;
        };
    }

    /** In the zone of a siege that goes on. */
    public static boolean isUnderSiege(Door door) {
        final SiegeZone zone = ZoneManager.getInstance().getZone(door, SiegeZone.class);
        return (zone != null) && zone.isActive();
    }

    /** Those of the castle who are near enough come for who strikes its gate. */
    public static void callGuards(Door door, Creature attacker) {
        WorldPartition.loop()
                .execute(() -> World.forEachVisibleObject(door, Defender.class, guard -> {
                    if (guard.isInsideRadius3D(door, guard.getTemplate().getClanHelpRange())) {
                        guard.getAI().notifyActionAggression(attacker, 15);
                    }
                }));
    }

    public static void destroyed(Door door) {
        final Castle castle = door.getCastle();
        final Fort fort = door.getFort();
        if (((castle != null)
                        && (castle.getResidenceId() > 0)
                        && castle.getSiege().isInProgress())
                || ((fort != null)
                        && (fort.getResidenceId() > 0)
                        && fort.getSiege().isInProgress())
                || ((door.getClanHall() instanceof SiegableHall hall) && hall.isInSiege())) {
            Replication.emit(door, MessageShown.of(MessageKey.THE_CASTLE_GATE_HAS_BEEN_DESTROYED));
        }
    }
}

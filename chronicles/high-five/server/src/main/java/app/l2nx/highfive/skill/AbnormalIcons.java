/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.skill.view.AbnormalsShown;
import app.l2nx.highfive.skill.view.ParticipantAbnormalsShown;
import app.l2nx.highfive.skill.view.PartyMemberAbnormalsShown;
import app.l2nx.highfive.skill.view.PartyMemberAbnormalsShown.Kind;

/** Who sees the icons of the effects on a creature. Called once in a pass for each whose effects have changed. */
public final class AbnormalIcons {
    private AbnormalIcons() {}

    public static void show(Creature creature) {
        WorldPartition.assertOwner();
        if (creature instanceof Player player) {
            final EffectList effects = player.getEffectList();
            final BuffInfo potion = effects.healingPotion();
            if (potion != null) {
                effects.shortBuffStatusUpdate(potion);
            }
            player.tell(new AbnormalsShown(effects.icons(true)));
        }
        showToOthers(creature);
    }

    /** Without the player itself. */
    public static void showToOthers(Creature creature) {
        WorldPartition.assertOwner();
        if (creature instanceof Player player) {
            if (player.isInParty()) {
                player.getParty().tell(iconsOf(player, Kind.PLAYER, false));
            }
            showToSpectators(player);
        } else if (creature instanceof Summon summon && summon.getOwner() != null) {
            final Player owner = summon.getOwner();
            final Kind kind = summon.isServitor() ? Kind.SERVITOR : Kind.PET;
            if (owner.isInParty()) {
                owner.getParty().broadcastToPartyMembers(owner, iconsOf(summon, kind, false));
            }
            owner.tell(iconsOf(summon, kind, true));
        }
    }

    // A toggle is no business of the party.
    private static PartyMemberAbnormalsShown iconsOf(Creature creature, Kind kind, boolean withToggles) {
        return new PartyMemberAbnormalsShown(
                creature.getObjectId(), kind, creature.getEffectList().icons(withToggles));
    }

    private static void showToSpectators(Player player) {
        if (!player.isInOlympiadMode() || !player.isOlympiadStart()) {
            return;
        }
        final OlympiadGameTask game = OlympiadGameManager.getInstance().getOlympiadTask(player.getOlympiadGameId());
        if ((game != null) && game.isBattleStarted()) {
            game.getZone()
                    .tellSpectators(new ParticipantAbnormalsShown(
                            player.getObjectId(), player.getEffectList().icons(true)));
        }
    }
}

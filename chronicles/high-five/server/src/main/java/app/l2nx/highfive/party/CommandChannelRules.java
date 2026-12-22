/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.highfive.clan.SocialClasses;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;

/** Whose party may bring another one into a command channel. Asked for the invitation and again for the answer. */
public final class CommandChannelRules {
    private static final int CLAN_LEVEL = 5;
    private static final int BARON = 5;
    private static final int STRATEGY_GUIDE = 8871;
    private static final int CLAN_IMPERIUM = 391;

    private CommandChannelRules() {}

    // TODO: Should the guide be destroyed after a successful invitation?
    public static boolean hasTheRight(Player inviter) {
        return (inviter.isClanLeader() && (inviter.getClan().getLevel() >= CLAN_LEVEL))
                || (inviter.getInventory().getItemByItemId(STRATEGY_GUIDE) != null)
                || ((SocialClasses.of(inviter) >= BARON) && (inviter.getKnownSkill(CLAN_IMPERIUM) != null));
    }

    /** Both speak for their party, and the invited party is free. */
    public static boolean mayJoin(Player inviter, Player invited) {
        final Party inviting = inviter.getParty();
        final Party joining = invited.getParty();
        return (inviting != null)
                && (joining != null)
                && inviting.isLeader(inviter)
                && joining.isLeader(invited)
                && !joining.isInCommandChannel()
                && (!inviting.isInCommandChannel()
                        || inviting.getCommandChannel().isLeader(inviter))
                && hasTheRight(inviter);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.util.StatSet;
import java.util.Collection;

/** What the owner of tamed beasts tells them with the Beast Handler's Whip. */
public class BeastOrder extends AbstractEffect {
    private enum Order {
        ACCOMPANY,
        USE_ABILITY,
        RELEASE,
        RELEASE_ALL
    }

    private final Order order;

    public BeastOrder(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);

        order = params.getEnum("order", Order.class);
    }

    @Override
    public boolean isInstant() {
        return true;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        final Player player = effector.asPlayer();
        if (player == null) {
            return;
        }

        if (order == Order.RELEASE_ALL) {
            final Collection<TamedBeast> beasts = player.getTrainedBeasts();
            if (beasts != null) {
                beasts.forEach(TamedBeast::deleteMe);
            }
        } else if (!(effected instanceof TamedBeast beast) || (beast.getOwner() != player) || !obeys(beast)) {
            player.tell(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
        }
    }

    private boolean obeys(TamedBeast beast) {
        return switch (order) {
            case ACCOMPANY -> {
                beast.getAI().setIntentionFollow(beast.getOwner());
                yield true;
            }
            case USE_ABILITY -> beast.useAbility();
            case RELEASE -> beast.deleteMe();
            case RELEASE_ALL -> false;
        };
    }
}

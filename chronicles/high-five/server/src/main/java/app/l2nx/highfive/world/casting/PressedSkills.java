/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.casting;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillUseHolder;

/** What a player has pressed: the skill it casts or walks to cast, the one that comes after it, and the point on the ground. */
public final class PressedSkills {
    private static final ComponentKey<Pressed> PRESSED = ComponentKey.of(Pressed.class);

    private PressedSkills() {}

    private static final class Pressed {
        private SkillUseHolder current;
        private SkillUseHolder next;
        private Location point;
    }

    /**
     * During another cast the skill waits for its end.
     *
     * @param forced also at whom a click does not attack
     * @param standing without a step to get in reach
     * @return whether the player goes to cast it now; else the client was told why not
     */
    public static boolean use(Player player, Skill skill, boolean forced, boolean standing) {
        final boolean casts = player.isCastingNow();
        if (skill.isPassive() || casts) {
            if (casts && !skill.isPassive() && !isCurrent(player, skill) && !player.isSkillDisabled(skill)) {
                pressed(player).next = new SkillUseHolder(skill, forced, standing);
            }
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        final Pressed pressed = pressed(player);
        pressed.current = new SkillUseHolder(skill, forced, standing);
        pressed.next = null;
        if (!CastRules.allow(player, skill, forced, standing)) {
            return false;
        }
        player.getAI().setIntentionCast(skill, targetOf(player, skill));
        return true;
    }

    private static boolean isCurrent(Player player, Skill skill) {
        final SkillUseHolder current = current(player);
        return (current != null) && (current.getSkillId() == skill.getId());
    }

    private static WorldObject targetOf(Player player, Skill skill) {
        return switch (skill.getTargetType()) {
            // Cast even when nobody is found.
            case AURA, FRONT_AURA, BEHIND_AURA, GROUND, SELF, AURA_CORPSE_MOB, COMMAND_CHANNEL, AURA_FRIENDLY -> player;
            default -> skill.getFirstOfTargetList(player);
        };
    }

    /** {@code null} while the player casts nothing it has pressed. */
    public static SkillUseHolder current(Player player) {
        final Pressed pressed = PRESSED.get(player);
        return pressed == null ? null : pressed.current;
    }

    /** {@code null} when nothing waits. */
    public static SkillUseHolder next(Player player) {
        final Pressed pressed = PRESSED.get(player);
        return pressed == null ? null : pressed.next;
    }

    /** The cast is over. */
    public static void forgetCurrent(Player player) {
        final Pressed pressed = PRESSED.get(player);
        if (pressed != null) {
            pressed.current = null;
        }
    }

    public static void forgetNext(Player player) {
        final Pressed pressed = PRESSED.get(player);
        if (pressed != null) {
            pressed.next = null;
        }
    }

    /** {@code null} before the first skill that is cast on the ground. */
    public static Location point(Player player) {
        final Pressed pressed = PRESSED.get(player);
        return pressed == null ? null : pressed.point;
    }

    public static void aimAt(Player player, Location point) {
        pressed(player).point = point;
    }

    private static Pressed pressed(Player player) {
        Pressed pressed = PRESSED.get(player);
        if (pressed == null) {
            pressed = new Pressed();
            PRESSED.attach(player, pressed);
        }
        return pressed;
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.world.ai;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Monsters;
import app.l2nx.highfive.world.combat.Disposition;
import org.springframework.stereotype.Component;

@Component
public class NpcAi {
    private static final int DETERMINED = 999;

    /** With hate that no blow of somebody else outweighs soon. */
    public void attack(Npc npc, Creature target) {
        attack(npc, target, DETERMINED);
    }

    /**
     * Also one the NPC would not fight by itself, as a monster another monster. When it cannot get there it gives up, and fights those
     * who strike it.
     *
     * @param hate how much damage by others it takes to draw the NPC off
     */
    public void attack(Npc npc, Creature target, int hate) {
        if (npc.isAttackable()) {
            npc.asAttackable().attackByOrder(target, hate);
        }
        npc.setRunning();
        npc.getAI().setIntentionAttack(target);
    }

    /** So much that no blow of somebody else outweighs it soon. What the NPC does about it is up to itself. */
    public void hate(Npc npc, Creature target) {
        hate(npc, target, DETERMINED);
    }

    /**
     * Adds to the hate the NPC has for the target already. What it does about it is up to itself.
     *
     * @param target {@code null} for nobody
     */
    public void hate(Npc npc, Creature target, int hate) {
        if (npc.isAttackable()) {
            npc.asAttackable().addDamageHate(target, 0, hate);
        }
    }

    /** Whom its next skill is meant for. */
    public void aimAt(Npc npc, Creature target) {
        npc.setTarget(target);
    }

    /** Whom the NPC sides with: who attacks it, and whether that harms it. */
    public void takeSide(Npc npc, Disposition side) {
        npc.setDisposition(side);
    }

    /** Monsters may strike it, and it does nothing about it. */
    public void standStill(QuestGuard guard) {
        guard.setPassive(true);
    }

    /** The NPC does nothing by itself any more: it neither fights, walks home nor follows its leader, and forgets nobody. */
    public void pause(Npc npc) {
        npc.disableCoreAI(true);
    }

    public void resume(Npc npc) {
        npc.disableCoreAI(false);
    }

    /** The blow and the skill it is at come to nothing. */
    public void breakOff(Npc npc) {
        npc.abortAttack();
        npc.abortCast();
    }

    /** It attacks nobody for what was done to it before. Who has done it still gets the share when it dies. */
    public void forgetHate(Npc npc) {
        Monsters.needed(npc, npc.asAttackable()).stopHatingEverybody();
    }

    /** The fight is over and nobody has won it: whoever has wounded the NPC has no share when it dies in another one. */
    public void giveUp(Npc npc) {
        Monsters.needed(npc, npc.asAttackable()).clearAggroList();
    }

    /** It forgets what this one has done to it. */
    public void forgive(Npc npc, Creature one) {
        Monsters.needed(npc, npc.asAttackable()).stopHating(one);
    }

    /** @return whom it hates most; {@code null} while it fights nobody */
    public Creature enemyOf(Npc npc) {
        return Monsters.needed(npc, npc.asAttackable()).getMostHated();
    }

    public Intention intentionOf(Npc npc) {
        return npc.getAI().getIntention();
    }

    public void letWander(Npc npc, boolean wanders) {
        npc.setRandomWalking(wanders);
    }

    /** However far a fight led it from its spawn. */
    public void neverReturn(Npc npc) {
        Monsters.needed(npc, npc.asAttackable()).setCanReturnToSpawnPoint(false);
    }

    public void castOnSelf(Npc npc, SkillHolder skill) {
        npc.getAI().setIntentionCast(skill.getSkill(), npc);
    }

    /** As soon as the NPC is free to; {@code Casting} casts at once. */
    public void cast(Npc npc, Creature target, SkillHolder skill, int hate) {
        hate(npc, target, hate);
        npc.setTarget(target);
        npc.getAI().setIntentionCast(skill.getSkill(), target);
    }

    /** For a friend: without hate, and only when it can now. It comes near enough first. */
    public void help(Npc npc, Creature friend, SkillHolder skill) {
        npc.setTarget(friend);
        Monsters.needed(npc, npc.asAttackable()).useMagic(skill.getSkill());
    }
}

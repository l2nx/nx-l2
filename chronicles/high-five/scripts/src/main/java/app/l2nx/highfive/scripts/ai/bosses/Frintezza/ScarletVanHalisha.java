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
package app.l2nx.highfive.scripts.ai.bosses.Frintezza;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.List;

/**
 * @author Micr0, Zerox, Mobius
 */
public class ScarletVanHalisha extends Script {
    // NPCs
    private static final int HALISHA2 = 29046;
    private static final int HALISHA3 = 29047;

    // Skills
    private static final int FRINTEZZA_DAEMON_ATTACK = 5014;
    private static final int FRINTEZZA_DAEMON_CHARGE = 5015;
    private static final int YOKE_OF_SCARLET = 5016;
    private static final int FRINTEZZA_DAEMON_MORPH = 5018;
    private static final int FRINTEZZA_DAEMON_FIELD = 5019;

    // Misc
    private static final int RANGED_SKILL_MIN_COOLTIME = 60000; // 1 minute
    /** Each instance has its own Halisha. */
    private final ScriptState<Aim> aims = ScriptState.of(Aim.class, Aim::new);

    private static final class Aim {
        private Creature target;
        private Skill skill;
        private long lastRangedSkillTime;
    }

    public ScarletVanHalisha() {
        addAttackId(HALISHA2, HALISHA3);
        addKillId(HALISHA2, HALISHA3);
        addSpellFinishedId(HALISHA2, HALISHA3);
        addAttackId(HALISHA2, HALISHA3);
        addKillId(HALISHA2, HALISHA3);
        addSpellFinishedId(HALISHA2, HALISHA3);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        switch (event) {
            case "ATTACK": {
                if (npc != null) {
                    getSkillAI(npc);
                }
                break;
            }
            case "RANDOM_TARGET": {
                aims.of(npc).target = getRandomTarget(npc, null);
                break;
            }
        }

        return super.onEvent(event, npc, player);
    }

    @Override
    public void onSpellFinished(Npc npc, Player player, Skill skill) {
        getSkillAI(npc);
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon) {
        startQuestTimer("RANDOM_TARGET", 5000, npc, null, true);
        startQuestTimer("ATTACK", 500, npc, null, true);
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        cancelQuestTimer("ATTACK", npc, null);
        cancelQuestTimer("RANDOM_TARGET", npc, null);
    }

    private Skill getRndSkills(Npc npc) {
        switch (npc.getId()) {
            case HALISHA2: {
                if (getRandom(100) < 10) {
                    return SkillData.getInstance().getSkill(FRINTEZZA_DAEMON_CHARGE, 2);
                } else if (getRandom(100) < 10) {
                    return SkillData.getInstance().getSkill(FRINTEZZA_DAEMON_CHARGE, 5);
                } else if (getRandom(100) < 2) {
                    return SkillData.getInstance().getSkill(YOKE_OF_SCARLET, 1);
                } else {
                    return SkillData.getInstance().getSkill(FRINTEZZA_DAEMON_ATTACK, 2);
                }
            }
            case HALISHA3: {
                if (getRandom(100) < 10) {
                    return SkillData.getInstance().getSkill(FRINTEZZA_DAEMON_CHARGE, 3);
                } else if (getRandom(100) < 10) {
                    return SkillData.getInstance().getSkill(FRINTEZZA_DAEMON_CHARGE, 6);
                } else if (getRandom(100) < 10) {
                    return SkillData.getInstance().getSkill(FRINTEZZA_DAEMON_CHARGE, 2);
                } else if (((aims.of(npc).lastRangedSkillTime + RANGED_SKILL_MIN_COOLTIME) < ClockBridge.gameMillis())
                        && (getRandom(100) < 10)) {
                    return SkillData.getInstance().getSkill(FRINTEZZA_DAEMON_FIELD, 1);
                } else if (((aims.of(npc).lastRangedSkillTime + RANGED_SKILL_MIN_COOLTIME) < ClockBridge.gameMillis())
                        && (getRandom(100) < 10)) {
                    return SkillData.getInstance().getSkill(FRINTEZZA_DAEMON_MORPH, 1);
                } else if (getRandom(100) < 2) {
                    return SkillData.getInstance().getSkill(YOKE_OF_SCARLET, 1);
                } else {
                    return SkillData.getInstance().getSkill(FRINTEZZA_DAEMON_ATTACK, 3);
                }
            }
        }

        return SkillData.getInstance().getSkill(FRINTEZZA_DAEMON_ATTACK, 1);
    }

    private void getSkillAI(Npc npc) {
        if (npc.isInvul() || npc.isCastingNow()) {
            return;
        }

        final Aim aim = aims.of(npc);
        if ((getRandom(100) < 30) || (aim.target == null) || aim.target.isDead()) {
            aim.skill = getRndSkills(npc);
            aim.target = getRandomTarget(npc, aim.skill);
        }

        Skill skill = aim.skill;
        if (skill == null) {
            skill = getRndSkills(npc);
        }

        if (npc.isPhysicalMuted()) {
            return;
        }

        final Creature target = aim.target;
        if ((target == null) || target.isDead()) {
            return;
        }

        if (LocationUtil.checkIfInRange(skill.getCastRange(), npc, target, true)) {
            npc.getAI().setIntentionIdle();
            npc.setTarget(target);
            aim.target = null;
            npc.doCast(skill);
        } else {
            npc.getAI().setIntentionFollow(target);
            npc.getAI().setIntentionAttack(target);
        }
    }

    private Creature getRandomTarget(Npc npc, Skill skill) {
        final List<Creature> result = new ArrayList<>();
        for (Player obj : InstanceManager.getInstance().getWorld(npc).getAllowed()) {
            if (obj.isPlayer() && obj.asPlayer().isInvisible()) {
                continue;
            }

            if (((obj.getZ() < (npc.getZ() - 100)) && (obj.getZ() > (npc.getZ() + 100))) || !Geo.canSee(obj, npc)) {
                continue;
            }

            int skillRange = 150;
            if (skill != null) {
                switch (skill.getId()) {
                    case FRINTEZZA_DAEMON_ATTACK: {
                        skillRange = 150;
                        break;
                    }
                    case FRINTEZZA_DAEMON_CHARGE: {
                        skillRange = 400;
                        break;
                    }
                    case YOKE_OF_SCARLET: {
                        skillRange = 200;
                        break;
                    }
                    case FRINTEZZA_DAEMON_MORPH:
                    case FRINTEZZA_DAEMON_FIELD: {
                        aims.of(npc).lastRangedSkillTime = ClockBridge.gameMillis();
                        skillRange = 550;
                        break;
                    }
                }

                if (LocationUtil.checkIfInRange(skillRange, npc, obj, true)
                        && !obj.asCreature().isDead()) {
                    result.add(obj);
                }
            }
        }

        return getRandomEntry(result);
    }

    public static void main(String[] args) {
        new ScarletVanHalisha();
    }
}

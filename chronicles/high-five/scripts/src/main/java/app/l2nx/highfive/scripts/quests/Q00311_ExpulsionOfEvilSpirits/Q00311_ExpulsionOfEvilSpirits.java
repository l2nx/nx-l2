/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00311_ExpulsionOfEvilSpirits;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.util.LocationUtil;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;

/**
 * Expulsion of Evil Spirits (311)
 * @author Zoey76
 */
public class Q00311_ExpulsionOfEvilSpirits extends Quest {
    // NPCs
    private static final int CHAIREN = 32655;
    private static final int ALTAR = 18811;
    private static final int VARANGKA = 18808;

    // Items
    private static final int PROTECTION_SOULS_PENDANT = 14848;
    private static final int SOUL_CORE_CONTAINING_EVIL_SPIRIT = 14881;
    private static final int RAGNA_ORCS_AMULET = 14882;

    // Monsters
    private static final Map<Integer, Double> MONSTERS = new HashMap<>();

    static {
        MONSTERS.put(22691, 0.694); // Ragna Orc
        MONSTERS.put(22692, 0.716); // Ragna Orc Warrior
        MONSTERS.put(22693, 0.736); // Ragna Orc Hero
        MONSTERS.put(22694, 0.712); // Ragna Orc Commander
        MONSTERS.put(22695, 0.698); // Ragna Orc Healer
        MONSTERS.put(22696, 0.692); // Ragna Orc Shaman
        MONSTERS.put(22697, 0.640); // Ragna Orc Seer
        MONSTERS.put(22698, 0.716); // Ragna Orc Archer
        MONSTERS.put(22699, 0.752); // Ragna Orc Sniper
        MONSTERS.put(22701, 0.716); // Varangka's Dre Vanul
        MONSTERS.put(22702, 0.662); // Varangka's Destroyer
        MONSTERS.put(18808, 0.7);
        MONSTERS.put(18809, 0.694);
        MONSTERS.put(18810, 0.694);
    }

    // Misc
    private static final int MIN_LEVEL = 80;
    private static final int SOUL_CORE_COUNT = 10;
    private static final int RAGNA_ORCS_KILLS_COUNT = 100;
    private static final int RAGNA_ORCS_AMULET_COUNT = 10;
    private static final int ALTAR_ZONE_ID = 20201;
    protected static Npc altar;
    private static Npc varangka;
    private static Npc varangkaMinion1;
    private static Npc varangkaMinion2;
    private static long respawnTime = 0;

    private static ZoneType altarZone() {
        return ZoneManager.getInstance().getZoneById(ALTAR_ZONE_ID);
    }

    public Q00311_ExpulsionOfEvilSpirits() {
        super(311);
        addStartNpc(CHAIREN);
        addTalkId(CHAIREN);
        addKillId(MONSTERS.keySet());
        registerQuestItems(SOUL_CORE_CONTAINING_EVIL_SPIRIT, RAGNA_ORCS_AMULET);
        addEnterZoneId(ALTAR_ZONE_ID);
        addAttackId(ALTAR);
    }

    @Override
    public void onActivate() {
        try {
            respawnTime = GlobalVariablesManager.getInstance().getLong("VarangkaRespawn", 0);
        } catch (Exception e) {

        }

        GlobalVariablesManager.getInstance().set("VarangkaRespawn", respawnTime);
        if ((respawnTime == 0) || ((respawnTime - ClockBridge.wallMillis()) < 0)) {
            startQuestTimer("altarSpawn", 5000, null, null);
        } else {
            startQuestTimer("altarSpawn", respawnTime - ClockBridge.wallMillis(), null, null);
        }
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (event.equalsIgnoreCase("altarSpawn")) {
            if (!checkIfSpawned(ALTAR)) {
                altar = addSpawn(ALTAR, 74120, -101920, -960, 32760, false, 0);
                altar.setInvul(true);
                GlobalVariablesManager.getInstance().set("VarangkaRespawn", 0);
                if (LocationUtil.checkIfInRange(1200, npc, player, true)) {
                    WorldPartition.loop().schedule(new zoneCheck(player), 1000, TimeUnit.MILLISECONDS);
                }
            }

            return null;
        } else if (event.equalsIgnoreCase("minion1") && checkIfSpawned(VARANGKA)) {
            if (!checkIfSpawned(VARANGKA + 1) && checkIfSpawned(VARANGKA)) {
                final RandomGenerator random = ClockBridge.random();
                varangkaMinion1 = addSpawn(
                        VARANGKA + 1,
                        player.getX() + random.nextInt(10, 51),
                        player.getY() + random.nextInt(10, 51),
                        -967,
                        0,
                        false,
                        0);
                varangkaMinion1.setRunning();

                final Player targetPlayer = varangka.getTarget().asPlayer();
                varangkaMinion1.asAttackable().addDamageHate(targetPlayer, 1, 99999);
                varangkaMinion1.getAI().setIntentionAttack(targetPlayer);
            }

            return null;
        } else if (event.equalsIgnoreCase("minion2")) {
            if (!checkIfSpawned(VARANGKA + 2) && checkIfSpawned(VARANGKA)) {
                final RandomGenerator random = ClockBridge.random();
                varangkaMinion2 = addSpawn(
                        VARANGKA + 2,
                        player.getX() + random.nextInt(10, 51),
                        player.getY() + random.nextInt(10, 51),
                        -967,
                        0,
                        false,
                        0);
                varangkaMinion2.setRunning();

                final Player targetPlayer = varangka.getTarget().asPlayer();
                varangkaMinion2.asAttackable().addDamageHate(targetPlayer, 1, 99999);
                varangkaMinion2.getAI().setIntentionAttack(targetPlayer);
            }

            return null;
        }

        final QuestState qs = getQuestState(player, false);
        if (qs == null) {
            return null;
        }

        String htmltext = null;
        if (player.getLevel() < MIN_LEVEL) {
            return null;
        }

        switch (event) {
            case "32655-03.htm":
            case "32655-15.html": {
                htmltext = event;
                break;
            }
            case "32655-04.htm": {
                qs.startQuest();
                htmltext = event;
                break;
            }
            case "32655-11.html": {
                if (getQuestItemsCount(player, SOUL_CORE_CONTAINING_EVIL_SPIRIT) >= SOUL_CORE_COUNT) {
                    takeItems(player, SOUL_CORE_CONTAINING_EVIL_SPIRIT, SOUL_CORE_COUNT);
                    giveItems(player, PROTECTION_SOULS_PENDANT, 1);
                    htmltext = event;
                } else {
                    htmltext = "32655-12.html";
                }
                break;
            }
            case "32655-13.html": {
                if (!hasQuestItems(player, SOUL_CORE_CONTAINING_EVIL_SPIRIT)
                        && (getQuestItemsCount(player, RAGNA_ORCS_AMULET) >= RAGNA_ORCS_AMULET_COUNT)) {
                    qs.exitQuest(true, true);
                    htmltext = event;
                } else {
                    htmltext = "32655-14.html";
                }
                break;
            }
        }

        return htmltext;
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        final QuestState qs = getRandomPartyMemberState(killer, 1, 2, npc);
        // They are gone whoever killed them, also a player without the quest: else nobody could call them again.
        if (npc.getId() == VARANGKA) {
            endTheFightAtTheAltar(killer);
            if (qs != null) {
                takeItems(qs.getPlayer(), PROTECTION_SOULS_PENDANT, 1);
            }
            return;
        } else if (npc.getId() == (VARANGKA + 1)) {
            varangkaMinion1 = null;
            startTimerAfterDeath("minion1", ClockBridge.random().nextInt(60000, 120001), npc, killer);
            return;
        } else if (npc.getId() == (VARANGKA + 2)) {
            varangkaMinion2 = null;
            startTimerAfterDeath("minion2", ClockBridge.random().nextInt(60000, 120001), npc, killer);
            return;
        }

        if (qs != null) {
            final Player member = qs.getPlayer();
            final int count = qs.getMemoStateEx(1) + 1;
            if ((count >= RAGNA_ORCS_KILLS_COUNT) && (getRandom(20) < ((count % 100) + 1))) {
                qs.setMemoStateEx(1, 0);
                collectItems(member, SOUL_CORE_CONTAINING_EVIL_SPIRIT, 1);
                playSound(member, QuestSound.ITEMSOUND_QUEST_ITEMGET);
            } else {
                qs.setMemoStateEx(1, count);
            }

            if (MONSTERS.get(npc.getId()) < ClockBridge.random().nextDouble()) {
                collectItems(member, RAGNA_ORCS_AMULET, 1);
            }
        }
    }

    private void endTheFightAtTheAltar(Player killer) {
        // A game master may have spawned Varangka without it.
        if (altar != null) {
            altar.doDie(killer);
            altar = null;
        }
        varangka = null;
        if (varangkaMinion1 != null) {
            varangkaMinion1.doDie(killer);
        }

        if (varangkaMinion2 != null) {
            varangkaMinion2.doDie(killer);
        }

        cancelQuestTimers("minion1");
        cancelQuestTimers("minion2");
        varangkaMinion1 = null;
        varangkaMinion2 = null;
        final long respawn = ClockBridge.random().nextInt(14400000, 28800001);
        GlobalVariablesManager.getInstance().set("VarangkaRespawn", ClockBridge.wallMillis() + respawn);
        startQuestTimer("altarSpawn", respawn, null, null);
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        if (qs.isCreated()) {
            htmltext = (player.getLevel() >= MIN_LEVEL) ? "32655-01.htm" : "32655-02.htm";
        } else if (qs.isStarted()) {
            htmltext = hasAtLeastOneQuestItem(player, RAGNA_ORCS_AMULET, SOUL_CORE_CONTAINING_EVIL_SPIRIT)
                    ? "32655-06.html"
                    : "32655-05.html";
        }

        return htmltext;
    }

    @Override
    public void onAttack(Npc npc, Player player, int damage, boolean isPet) {
        QuestState qs = player.getQuestState(Q00311_ExpulsionOfEvilSpirits.class.getSimpleName());
        if (qs == null) {
            return;
        }

        final RandomGenerator random = ClockBridge.random();
        if (hasQuestItems(player, PROTECTION_SOULS_PENDANT) && (random.nextInt(100) < 20)) {
            if ((varangka == null) && !checkIfSpawned(VARANGKA)) {
                varangka = addSpawn(VARANGKA, 74914, -101922, -967, 0, false, 0);
                if ((varangkaMinion1 == null) && !checkIfSpawned(VARANGKA + 1)) {
                    varangkaMinion1 = addSpawn(
                            VARANGKA + 1,
                            74914 + random.nextInt(10, 51),
                            -101922 + random.nextInt(10, 51),
                            -967,
                            0,
                            false,
                            0);
                }

                if ((varangkaMinion2 == null) && !checkIfSpawned(VARANGKA + 2)) {
                    varangkaMinion2 = addSpawn(
                            VARANGKA + 2,
                            74914 + random.nextInt(10, 51),
                            -101922 + random.nextInt(10, 51),
                            -967,
                            0,
                            false,
                            0);
                }

                for (Creature creature : altarZone().getCharactersInside()) {
                    if ((creature instanceof Attackable)
                            && (creature.getId() >= VARANGKA)
                            && (creature.getId() <= (VARANGKA + 2))) {
                        creature.setRunning();
                        creature.asAttackable().addDamageHate(player, 1, 99999);
                        creature.getAI().setIntentionAttack(player);
                    }
                }
            }
        } else if (!hasQuestItems(player, PROTECTION_SOULS_PENDANT)) {
            WorldPartition.loop().schedule(new zoneCheck(player), 1000, TimeUnit.MILLISECONDS);
        }
    }

    @Override
    public void onEnterZone(Creature creature, ZoneType zone) {
        if (creature.isPlayer()) {
            WorldPartition.loop().schedule(new zoneCheck(creature.asPlayer()), 1000, TimeUnit.MILLISECONDS);
        }
    }

    private class zoneCheck implements Runnable {
        private static final int DEBUFF_SKILL_ID = 6148;
        private static final int DEBUFF_SKILL_LEVEL = 1;

        private final Player player;

        protected zoneCheck(Player player) {
            this.player = player;
        }

        @Override
        public void run() {
            if ((altar != null) && altarZone().isCharacterInZone(player)) {
                final QuestState qs = player.getQuestState(Q00311_ExpulsionOfEvilSpirits.class.getSimpleName());
                if (qs == null) {
                    castDebuff(player);
                    WorldPartition.loop().schedule(new zoneCheck(player), 3000, TimeUnit.MILLISECONDS);
                } else if (!hasQuestItems(player, PROTECTION_SOULS_PENDANT)) {
                    castDebuff(player);
                    WorldPartition.loop().schedule(new zoneCheck(player), 3000, TimeUnit.MILLISECONDS);
                }
            }
        }

        private void castDebuff(Player player) {
            player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, DEBUFF_SKILL_ID);

            Replication.emit(altar, SkillAnimationPlayed.of(altar, player, DEBUFF_SKILL_ID, DEBUFF_SKILL_LEVEL, 1000));
            SkillData.getInstance().getSkill(DEBUFF_SKILL_ID, 1).applyEffects(altar, player);
        }
    }

    private boolean checkIfSpawned(int npcId) {
        for (Creature creature : altarZone().getCharactersInside()) {
            if (creature.getId() == npcId) {
                return true;
            }
        }

        return false;
    }
}

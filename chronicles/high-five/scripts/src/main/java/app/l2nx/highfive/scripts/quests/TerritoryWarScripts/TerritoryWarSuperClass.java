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
package app.l2nx.highfive.scripts.quests.TerritoryWarScripts;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.TerritoryWarManager.TerritoryNPCSpawn;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.siege.TerritoryWard;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.scripts.quests.Q00147_PathtoBecominganEliteMercenary.Q00147_PathtoBecominganEliteMercenary;
import app.l2nx.highfive.scripts.quests.Q00148_PathtoBecominganExaltedMercenary.Q00148_PathtoBecominganExaltedMercenary;
import app.l2nx.highfive.scripts.quests.Q00176_StepsForHonor.Q00176_StepsForHonor;
import app.l2nx.highfive.util.LocationUtil;
import java.time.Duration;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ArrayUtils;
import org.slf4j.LoggerFactory;

/**
 * Territory War quests superclass.
 * @author Gigiikun
 */
@Slf4j
public class TerritoryWarSuperClass extends Quest {
    /** The day a "Kill The ..." quest gave its reward, by the number of the quest. */
    private static final Map<Integer, CharacterValue> REWARDED_ON = Map.of(
            734, CharacterValue.named("TerritoryWar", "rewardedOn734"),
            735, CharacterValue.named("TerritoryWar", "rewardedOn735"),
            736, CharacterValue.named("TerritoryWar", "rewardedOn736"),
            737, CharacterValue.named("TerritoryWar", "rewardedOn737"),
            738, CharacterValue.named("TerritoryWar", "rewardedOn738"));

    // "For the Sake of the Territory ..." quests variables
    public int CATAPULT_ID;
    public int TERRITORY_ID;
    public int[] LEADER_IDS;
    public int[] GUARD_IDS;
    public NpcStringId[] npcString = {};

    // "Protect the ..." quests variables
    public int[] NPC_IDS;

    // "Kill The ..."
    public int[] CLASS_IDS;
    public int RANDOM_MIN;
    public int RANDOM_MAX;

    public TerritoryWarSuperClass(int questId) {
        super(questId);

        if (questId < 0) {
            // Outpost and Ward handled by the Super Class script.
            addSkillSeeId(36590);
        }
    }

    @Override
    public void onActivate() {
        if (getId() < 0) {
            TerritoryWarManager.getInstance().takeUp();
            LoggerFactory.getLogger(getClass())
                    .info(
                            "Siege date: {}",
                            TerritoryWarManager.getInstance().getTWStart().getTime());
        }
    }

    public int getTerritoryIdForThisNPCId(int npcid) {
        return 0; // TODO: Implement this.
    }

    private void handleKillTheQuest(Player player) {
        // Not with the quest, which the reward ends.
        final CharacterValue rewardedOn = REWARDED_ON.get(getId());
        if (rewardedOn.of(player) == today()) {
            return;
        }

        final QuestState qs = getQuestState(player, true);
        int kill = 1;
        final int max;
        if (qs.isStarted()) {
            kill = qs.getInt("kill") + 1;
            max = qs.getInt("max");
        } else {
            qs.setState(State.STARTED);
            qs.setCond(1);
            max = getRandom(RANDOM_MIN, RANDOM_MAX);
            qs.set("max", String.valueOf(max));
        }

        if (kill >= max) {
            rewardedOn.set(player, today());
            TerritoryWarManager.getInstance().giveTWQuestPoint(player);
            addExpAndSp(player, 534000, 51000);
            qs.exitQuest(true);
            player.tell(ScreenLineShown.of(npcString[1], Duration.ofSeconds(10)));
        } else {
            qs.set("kill", String.valueOf(kill));

            player.tell(ScreenLineShown.of(
                    npcString[0], Duration.ofSeconds(10), String.valueOf(max), String.valueOf(kill)));
        }
    }

    /** The day of the server, which ends at midnight. */
    private static long today() {
        final Calendar now = ClockBridge.calendar();
        return (now.get(Calendar.YEAR) * 1_000L) + now.get(Calendar.DAY_OF_YEAR);
    }

    @Override
    public void onAttack(Npc npc, Player player, int damage, boolean isSummon) {
        // The first blow of its life; the HP are no sign of it, for they are taken before a script hears of the blow.
        if (npc.isScriptValue(0) && ArrayUtils.contains(NPC_IDS, npc.getId())) {
            npc.setScriptValue(1);
            final int territoryId = getTerritoryIdForThisNPCId(npc.getId());
            if ((territoryId >= 81) && (territoryId <= 89)) {
                for (Player pl : World.getPlayers()) {
                    if (territoryOf(pl) == territoryId && !isStartedFor(pl)) {
                        MassWork.run(Kind.CROWD, pl, () -> {
                            final QuestState qs = stateOf(pl, this);
                            if (!qs.isStarted()) {
                                qs.setState(State.STARTED, false);
                                qs.setCond(1);
                            }
                        });
                    }
                }
            }
        }
    }

    @Override
    public void onDeath(Creature killer, Creature victim, QuestState qs) {
        if ((killer == victim) || !victim.isPlayer() || (victim.getLevel() < 61)) {
            return;
        }

        final Player actingPlayer = killer.asPlayer();
        if ((actingPlayer != null) && (qs.getPlayer() != null)) {
            if (actingPlayer.getParty() != null) {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    actingPlayer.getParty().collectMembers(members);
                    for (Player pl : members) {
                        if ((territoryOf(pl) == territoryOf(qs.getPlayer()))
                                || (territoryOf(pl) == 0)
                                || !LocationUtil.checkIfInRange(2000, killer, pl, false)) {
                            continue;
                        }

                        if (pl == actingPlayer) {
                            handleStepsForHonor(actingPlayer);
                            handleBecomeMercenaryQuest(actingPlayer, false);
                        }

                        handleKillTheQuest(pl);
                    }
                }
            } else if ((territoryOf(actingPlayer) != territoryOf(qs.getPlayer())) && (territoryOf(actingPlayer) > 0)) {
                handleKillTheQuest(actingPlayer);
                handleStepsForHonor(actingPlayer);
                handleBecomeMercenaryQuest(actingPlayer, false);
            }

            TerritoryWarManager.getInstance().giveTWPoint(actingPlayer, territoryOf(qs.getPlayer()), 1);
        }
    }

    @Override
    public void onEnterWorld(Player player) {
        final int territoryId = TerritoryWarManager.getInstance().getRegisteredTerritoryId(player);
        if (territoryId > 0) {
            begin(player, TerritoryWarSuperClassLoader.getForTheSakeScripts().get(territoryId));
        }
    }

    private static void begin(Player player, TerritoryWarSuperClass territoryQuest) {
        final QuestState territory = stateOf(player, territoryQuest);
        territory.setState(State.STARTED, false);
        territory.setCond(1);

        if (player.getLevel() >= 61) {
            final int classId = player.getPlayerClass().getId();
            final TerritoryWarSuperClass killthe =
                    TerritoryWarSuperClassLoader.getKillTheScripts().get(classId);
            if (killthe == null) {
                log.warn("TerritoryWar: Missing Kill the quest for {} whose class id: {}", player, classId);
                return;
            }
            QuestLog.askOfDeath(player, stateOf(player, killthe).getQuestName());
        }
    }

    private static void end(Player player, TerritoryWarSuperClass territoryQuest) {
        stateOf(player, territoryQuest).exitQuest(false);
        for (Quest protect : TerritoryWarSuperClassLoader.getProtectTheScripts().values()) {
            final QuestState state = player.getQuestState(protect.getName());
            if (state != null) {
                state.exitQuest(false);
            }
        }

        // Of every class: it may have changed since the war began.
        for (Quest killthe : TerritoryWarSuperClassLoader.getKillTheScripts().values()) {
            QuestLog.forgetDeathOf(player, killthe.getName());
        }
    }

    private static int territoryOf(Player player) {
        return TerritoryWarManager.getInstance().getRegisteredTerritoryId(player);
    }

    private boolean isStartedFor(Player player) {
        final QuestState state = player.getQuestState(getName());
        return state != null && state.isStarted();
    }

    private static QuestState stateOf(Player player, Quest quest) {
        final QuestState state = player.getQuestState(quest.getName());
        return state == null ? quest.newQuestState(player) : state;
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        final TerritoryWarManager manager = TerritoryWarManager.getInstance();
        if (npc.getId() == CATAPULT_ID) {
            manager.territoryCatapultDestroyed(TERRITORY_ID - 80);
            manager.giveTWPoint(killer, TERRITORY_ID, 4);
            manager.announceToParticipants(ScreenLineShown.of(npcString[0], Duration.ofSeconds(10)), 135000, 13500);
            handleBecomeMercenaryQuest(killer, true);
        } else if (ArrayUtils.contains(LEADER_IDS, npc.getId())) {
            manager.giveTWPoint(killer, TERRITORY_ID, 3);
        }

        if ((territoryOf(killer) != TERRITORY_ID)
                && (TerritoryWarManager.getInstance().getTerritory(territoryOf(killer) - 80) != null)) {
            manager.getTerritory(territoryOf(killer) - 80).getQuestDone()[0]++;
        }
    }

    @Override
    public void onSkillSee(Npc npc, Player caster, Skill skill, List<WorldObject> targets, boolean isSummon) {
        if (targets.contains(npc)) {
            if (skill.getId() == 845) {
                if (TerritoryWarManager.getInstance().getHQForClan(caster.getClan()) != npc) {
                    return;
                }

                npc.deleteMe();
                TerritoryWarManager.getInstance().setHQForClan(caster.getClan(), null);
            } else if (skill.getId() == 847) {
                // A clan can lose its castle while one of it carries a ward.
                if (territoryOf(caster) == 0) {
                    caster.tell(MessageKey.INVALID_TARGET);
                    return;
                }

                if (TerritoryWarManager.getInstance().getHQForTerritory(territoryOf(caster)) != npc) {
                    return;
                }

                final TerritoryWard ward = TerritoryWarManager.getInstance().getTerritoryWard(caster);
                if (ward == null) {
                    return;
                }

                if ((territoryOf(caster) - 80) == ward.getOwnerCastleId()) {
                    for (TerritoryNPCSpawn wardSpawn : TerritoryWarManager.getInstance()
                            .getTerritory(ward.getOwnerCastleId())
                            .getOwnedWard()) {
                        if (wardSpawn.getId() == ward.getTerritoryId()) {
                            wardSpawn.setNPC(wardSpawn.getNpc().getSpawn().doSpawn(false));
                            ward.unSpawnMe();
                            ward.setNpc(wardSpawn.getNpc());
                        }
                    }
                } else {
                    ward.unSpawnMe();
                    ward.setNpc(TerritoryWarManager.getInstance()
                            .addTerritoryWard(
                                    ward.getTerritoryId(), territoryOf(caster) - 80, ward.getOwnerCastleId(), true));
                    ward.setOwnerCastleId(territoryOf(caster) - 80);
                    TerritoryWarManager.getInstance()
                            .getTerritory(territoryOf(caster) - 80)
                            .getQuestDone()[1]++;
                }
            }
        }
    }

    // Used to register NPCs "For the Sake of the Territory ..." quests
    public void registerKillIds() {
        addKillId(CATAPULT_ID);
        for (int mobid : LEADER_IDS) {
            addKillId(mobid);
        }

        for (int mobid : GUARD_IDS) {
            addKillId(mobid);
        }
    }

    @Override
    public void setOnEnterWorld(boolean value) {
        super.setOnEnterWorld(value);

        // One after another: the world does not wait for the quests of thousands.
        for (Player player : World.getPlayers()) {
            final TerritoryWarSuperClass territoryQuest =
                    TerritoryWarSuperClassLoader.getForTheSakeScripts().get(territoryOf(player));
            if (territoryQuest != null) {
                MassWork.run(Kind.CROWD, player, () -> {
                    if (value) {
                        begin(player, territoryQuest);
                    } else {
                        end(player, territoryQuest);
                    }
                });
            }
        }
    }

    private void handleBecomeMercenaryQuest(Player player, boolean catapult) {
        int enemyCount = 10;
        int catapultCount = 1;
        QuestState qs = player.getQuestState(Q00147_PathtoBecominganEliteMercenary.class.getSimpleName());
        if ((qs != null) && qs.isCompleted()) {
            qs = player.getQuestState(Q00148_PathtoBecominganExaltedMercenary.class.getSimpleName());
            enemyCount = 30;
            catapultCount = 2;
        }

        if ((qs != null) && qs.isStarted()) {
            final int cond = qs.getCond();
            if (catapult) {
                if ((cond == 1) || (cond == 2)) {
                    final int count = qs.getInt("catapult") + 1;
                    qs.set("catapult", String.valueOf(count));
                    if (count >= catapultCount) {
                        qs.setCond((cond == 1) ? 3 : 4);
                    }
                }
            } else if ((cond == 1) || (cond == 3)) {
                final int kills = qs.getInt("kills") + 1;
                qs.set("kills", Integer.toString(kills));
                if (kills >= enemyCount) {
                    qs.setCond((cond == 1) ? 2 : 4);
                }
            }
        }
    }

    private void handleStepsForHonor(Player player) {
        final QuestState q176 = player.getQuestState(Q00176_StepsForHonor.class.getSimpleName());
        if ((q176 != null) && q176.isStarted()) {
            final int cond = q176.getCond();
            if ((cond == 1) || (cond == 3) || (cond == 5) || (cond == 7)) {
                final int kills = q176.getInt("kills") + 1;
                q176.set("kills", kills);
                if ((cond == 1) && (kills >= 9)) {
                    q176.setCond(2);
                    q176.set("kills", "0");
                } else if ((cond == 3) && (kills >= 18)) {
                    q176.setCond(4);
                    q176.set("kills", "0");
                } else if ((cond == 5) && (kills >= 27)) {
                    q176.setCond(6);
                    q176.set("kills", "0");
                } else if ((cond == 7) && (kills >= 36)) {
                    q176.setCond(8);
                    q176.unset("kills");
                }
            }
        }
    }
}

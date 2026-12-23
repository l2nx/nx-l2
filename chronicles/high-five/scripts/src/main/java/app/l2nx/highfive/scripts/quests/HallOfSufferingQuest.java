/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.reflection.Reentries;

/** What Tepios gives at the end of a Hall of Suffering, whether it was attacked or defended. */
public abstract class HallOfSufferingQuest extends Quest {
    /** The chests stand in a row, the best one for the fastest run first, and so do the pages. */
    private static final int FIRST_CHEST = 13777;

    private static final int LAST_CHEST = 13786;
    private static final int SCROLL_OF_ESCAPE = 736;
    private static final int TIME_TO_LEAVE = 5 * 60_000;

    protected HallOfSufferingQuest(int questId) {
        super(questId);
    }

    /** Whoever has left the party of the others speaks for themselves. */
    protected final String talkAtTheEnd(Npc tepios, Player speaker, int templateId) {
        final InstanceWorld run = InstanceManager.getInstance().getWorld(tepios);
        if ((run == null) || (run.getTemplateId() != templateId) || !hasPlayed(speaker, run)) {
            return "32530-11.html";
        }
        // Set by the script of the hall when the twins are dead.
        final int chest = run.getParameters().getInt("tag", -1);
        if ((chest < FIRST_CHEST) || (chest > LAST_CHEST)) {
            return "32530-11.html";
        }
        final Party party = speaker.getParty();
        if ((party != null) && !party.isLeader(speaker)) {
            return "32530-10.html";
        }

        // First: whoever has the reward belongs to the run no more.
        Reentries.lockAll(run);
        if (party == null) {
            end(speaker, run, chest);
        } else {
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                party.collectMembers(members);
                for (Player member : members) {
                    if (hasPlayed(member, run)) {
                        end(member, run, chest);
                    }
                }
            }
        }
        final Instance hall = InstanceManager.getInstance().getInstance(run.getInstanceId());
        hall.setDuration(TIME_TO_LEAVE);
        hall.setEmptyDestroyTime(0);
        return "32530-0" + (chest - FIRST_CHEST) + ".html";
    }

    private boolean hasPlayed(Player player, InstanceWorld run) {
        final QuestState qs = player.getQuestState(getName());
        return run.isAllowed(player)
                && (player.getInstanceId() == run.getInstanceId())
                && (qs != null)
                && qs.isStarted();
    }

    /** Once: with the quest begun anew the player would still find the way back into the hall. */
    private void end(Player player, InstanceWorld run, int chest) {
        reward(player, chest);
        run.removeAllowed(player);
        final QuestState qs = player.getQuestState(getName());
        qs.unset("cond");
        qs.exitQuest(true);
        playSound(player, "ItemSound.quest_finish");
    }

    protected void reward(Player player, int chest) {
        giveItems(player, chest, 1);
        giveItems(player, SCROLL_OF_ESCAPE, 1);
    }
}

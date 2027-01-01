/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.pailaka;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionSettings;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import java.util.function.Function;
import org.mockito.MockedStatic;

/** A quest inside its Pailaka: players and NPCs stand in one reflection of the template. */
public final class PailakaStage implements AutoCloseable {
    public static final int INSIDE = 300_001;
    public static final int FINISH_MILLIS = 240_000;

    public final Bag bag = spy(new Bag());
    public final Quests quests = spy(new Quests());
    public final Reflections reflections = new Reflections();
    public final PailakaSmith smith = new PailakaSmith(bag);
    public final Spawns spawns = mock(Spawns.class);
    public final Casting casting = mock(Casting.class);
    public final InstanceManager manager = mock(InstanceManager.class);
    public final Instance reflection = mock(Instance.class);
    public final ScriptPlay play;
    public final Player player;

    private final MockedStatic<InstanceManager> instances = mockStatic(InstanceManager.class);
    private final ChangedSetting<ReflectionSettings> settings =
            ChangedSetting.of(GameSettings.REFLECTION, "closes-after=" + FINISH_MILLIS + "ms");
    private final String quest;

    public PailakaStage(int template, Class<? extends Script> quest, Function<PailakaStage, Script> script) {
        this.quest = quest.getSimpleName();
        doNothing().when(bag).reward(any(), anyInt(), anyLong());
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(manager.getInstance(INSIDE)).thenReturn(reflection);
        when(manager.getWorld(INSIDE)).thenReturn(mock(InstanceWorld.class));
        when(manager.createDynamicInstance(template)).thenReturn(reflection);
        when(reflection.getId()).thenReturn(INSIDE);
        when(reflection.getTemplateId()).thenReturn(template);
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        try {
            play = new ScriptPlay(script.apply(this));
        } catch (RuntimeException | AssertionError e) {
            instances.close();
            settings.close();
            throw e;
        }
        player = person();
    }

    public Player person() {
        final Player made = play.player();
        when(made.getInstanceId()).thenReturn(INSIDE);
        return made;
    }

    public Attackable npc(int npcId) {
        final Attackable npc = play.npc(npcId);
        when(npc.getInstanceId()).thenReturn(INSIDE);
        return npc;
    }

    public static void formAParty(Player... members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
            when(member.isInParty()).thenReturn(true);
        }
    }

    public void beginAt(int step) {
        play.startQuest(player, quest, step);
    }

    /** As an old script does it. */
    public void advanceTo(int step) {
        WorldLoopExtension.runInPass(() -> player.getQuestState(quest).setCond(step, true));
    }

    public int step() {
        return play.stepOf(player, quest);
    }

    public boolean isCompleted() {
        return WorldLoopExtension.callInPass(() -> player.getQuestState(quest).isCompleted());
    }

    public void giveUp() {
        WorldLoopExtension.runInPass(() -> player.getQuestState(quest).exitQuest(true));
    }

    /** What the end of the quest takes from the player, whatever way it ends. */
    public int[] itemsOfTheQuest() {
        return WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(quest).getRegisteredItemIds());
    }

    public void talk(int npcId) {
        play.talk(player, npc(npcId));
    }

    public void talkTwice(int npcId) {
        talk(npcId);
        talk(npcId);
    }

    public void click(int npcId, String link) {
        play.click(player, npc(npcId), link);
    }

    public void clickTwice(int npcId, String link) {
        click(npcId, link);
        click(npcId, link);
    }

    public void kill(int npcId) {
        play.kill(player, npc(npcId));
    }

    public void killTwice(int npcId) {
        kill(npcId);
        kill(npcId);
    }

    public List<String> pages() {
        return play.pagesOf(player);
    }

    @Override
    public void close() {
        play.close();
        instances.close();
        settings.close();
    }
}

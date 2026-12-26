/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.lordship;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00708_PathToBecomingALordGludio.Q00708_PathToBecomingALordGludio;
import app.l2nx.highfive.scripts.quests.Q00709_PathToBecomingALordDion.Q00709_PathToBecomingALordDion;
import app.l2nx.highfive.scripts.quests.Q00710_PathToBecomingALordGiran.Q00710_PathToBecomingALordGiran;
import app.l2nx.highfive.scripts.quests.Q00711_PathToBecomingALordInnadril.Q00711_PathToBecomingALordInnadril;
import app.l2nx.highfive.scripts.quests.Q00712_PathToBecomingALordOren.Q00712_PathToBecomingALordOren;
import app.l2nx.highfive.scripts.quests.Q00713_PathToBecomingALordAden.Q00713_PathToBecomingALordAden;
import app.l2nx.highfive.scripts.quests.Q00714_PathToBecomingALordSchuttgart.Q00714_PathToBecomingALordSchuttgart;
import app.l2nx.highfive.scripts.quests.Q00715_PathToBecomingALordGoddard.Q00715_PathToBecomingALordGoddard;
import app.l2nx.highfive.scripts.quests.Q00716_PathToBecomingALordRune.Q00716_PathToBecomingALordRune;
import app.l2nx.highfive.siege.FortContracts;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.random.RandomGenerator;
import org.mockito.MockedStatic;

/** The test class that uses it must bind the world loop and the clock. */
public final class LordPlay implements AutoCloseable {
    public static final String NOTHING_HERE = "noquest.htm";

    public final Bag bag = new Bag();
    public final Quests quests = new Quests();
    public final Speech speech = mock(Speech.class);
    public final Spawns spawns = mock(Spawns.class);
    public final RandomGenerator random = mock(RandomGenerator.class);

    public final CastleLords lords;
    public final Confidants confidants;
    public final Ringleaders ringleaders;

    public final List<Attackable> spawned = new ArrayList<>();

    public final ScriptPlay play;
    public final Player lord;
    public final Player first;
    public final Player second;
    public final Player stranger;

    private final Castle castle = mock(Castle.class);
    private final Clan clan = mock(Clan.class);
    private final Map<Player, ClanMember> members = new LinkedHashMap<>();
    private final List<Player> everybody = new ArrayList<>();
    private final IdManager ids = mock(IdManager.class);
    private final FortContracts contracts = mock(FortContracts.class);
    private final MockedStatic<ClockBridge> clock;
    private final int castleId;
    private final String quest;

    public static LordPlay gludio() {
        return new LordPlay(
                1,
                castle -> new Q00708_PathToBecomingALordGludio(
                        castle.quests, castle.bag, castle.speech, castle.lords, castle.confidants, castle.ringleaders));
    }

    public static LordPlay dion() {
        return new LordPlay(
                2,
                castle -> new Q00709_PathToBecomingALordDion(
                        castle.quests, castle.bag, castle.lords, castle.confidants, castle.ringleaders));
    }

    public static LordPlay giran() {
        return new LordPlay(3, castle -> new Q00710_PathToBecomingALordGiran(castle.quests, castle.bag, castle.lords));
    }

    public static LordPlay innadril() {
        return new LordPlay(
                6, castle -> new Q00711_PathToBecomingALordInnadril(castle.quests, castle.lords, castle.confidants));
    }

    public static LordPlay oren() {
        return new LordPlay(4, castle -> new Q00712_PathToBecomingALordOren(castle.quests, castle.bag, castle.lords));
    }

    public static LordPlay aden() {
        return new LordPlay(5, castle -> new Q00713_PathToBecomingALordAden(castle.quests, castle.lords));
    }

    public static LordPlay schuttgart() {
        return new LordPlay(
                9, castle -> new Q00714_PathToBecomingALordSchuttgart(castle.quests, castle.bag, castle.lords));
    }

    public static LordPlay goddard() {
        return new LordPlay(7, castle -> new Q00715_PathToBecomingALordGoddard(castle.quests, castle.lords));
    }

    public static LordPlay rune() {
        return new LordPlay(
                8, castle -> new Q00716_PathToBecomingALordRune(castle.quests, castle.lords, castle.confidants));
    }

    private LordPlay(int castleId, Function<LordPlay, Script> script) {
        this.castleId = castleId;
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);

        final Castle anyOther = mock(Castle.class);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleById(anyInt())).thenReturn(anyOther);
        when(castles.getCastleById(castleId)).thenReturn(castle);
        when(castle.getOwner()).thenReturn(clan);
        when(clan.getMembers()).thenAnswer(_ -> List.copyOf(members.values()));
        when(ids.findId(anyInt()))
                .thenAnswer(call -> everybody.stream()
                        .filter(player -> player.getObjectId() == call.<Integer>getArgument(0))
                        .map(Player::getCharacterId)
                        .findFirst());

        lords = new CastleLords(castles, contracts, quests, speech);
        confidants = new Confidants(lords, ids);
        ringleaders = new Ringleaders(quests, bag, spawns, ScriptPlay.timers());
        try {
            final Script played = script.apply(this);
            quest = played.name();
            play = new ScriptPlay(played);
        } catch (RuntimeException | AssertionError e) {
            clock.close();
            throw e;
        }

        lord = player(11, clan);
        first = player(12, clan);
        second = player(13, clan);
        stranger = player(14, mock(Clan.class));
        when(lord.getName()).thenReturn("Lord");
        when(clan.getLeaderPlayer()).thenReturn(lord);
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            Lives.begin(npc);
            spawned.add(npc);
            return npc;
        });
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
    }

    /** @param clan {@code null} for none */
    public Player player(int handle, Clan clan) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(handle);
        when(player.getCharacterId()).thenReturn(new UUID(0, handle));
        when(player.getClan()).thenReturn(clan);
        everybody.add(player);
        if (clan == this.clan) {
            members.put(player, memberOf(player));
        }
        return player;
    }

    private static ClanMember memberOf(Player player) {
        final ClanMember member = mock(ClanMember.class);
        when(member.getObjectId()).thenAnswer(_ -> player.getObjectId());
        when(member.getPlayer()).thenAnswer(_ -> player.isOnline() ? player : null);
        return member;
    }

    public Player member(int handle) {
        return player(handle, clan);
    }

    public void swapHandlesOfTheMembers() {
        when(first.getObjectId()).thenReturn(13);
        when(second.getObjectId()).thenReturn(12);
    }

    public void leavesTheClan(Player member) {
        when(member.getClan()).thenReturn(null);
        members.remove(member);
    }

    public void leavesTheGame(Player member) {
        when(member.isOnline()).thenReturn(false);
    }

    public void lordLeavesTheGame() {
        when(clan.getLeaderPlayer()).thenReturn(null);
    }

    public void lordReturns() {
        when(clan.getLeaderPlayer()).thenReturn(lord);
    }

    /** @param owner {@code null} for nobody */
    public void castleGoesTo(Clan owner) {
        when(castle.getOwner()).thenReturn(owner);
    }

    public void castleComesBack() {
        castleGoesTo(clan);
    }

    public void bindAFortress() {
        when(contracts.hasAny(castleId)).thenReturn(true);
    }

    public void together(Player... players) {
        final Party party = mock(Party.class);
        doAnswer(call -> {
                    call.<List<Player>>getArgument(0).addAll(List.of(players));
                    return null;
                })
                .when(party)
                .collectMembers(any());
        for (Player player : players) {
            when(player.getParty()).thenReturn(party);
        }
    }

    public void lordStandsAt(int step) {
        play.startQuest(lord, quest, step);
    }

    /** Unlike {@link #lordStandsAt}, keeps the quest state and with it the chosen confidant. */
    public void lordStandsAtWithTheConfidant(int step) {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance()
                .getScript(quest)
                .getQuestState(lord, false)
                .setCond(step));
    }

    public int step() {
        return play.stepOf(lord, quest);
    }

    public void hasTheQuestWithoutAStep(Player member) {
        hasBegunTheQuest(member, 0);
    }

    public void hasBegunTheQuest(Player member, int step) {
        play.startQuest(member, quest, step);
    }

    public Npc chamberlain(int npcId, double distanceOfTheLord) {
        final Npc npc = play.npc(npcId);
        when(npc.calculateDistance2D(any(ILocational.class))).thenReturn(distanceOfTheLord);
        return npc;
    }

    public List<Integer> itemsOfTheQuest() {
        final int[] items = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(quest).getRegisteredItemIds());
        return items == null ? List.of() : Arrays.stream(items).boxed().toList();
    }

    /** A quest that is asked about, without its script. */
    public void knowQuest(int id, String name) {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(id, name)));
    }

    public void kill(Player killer, int npcId, int times) {
        for (int i = 0; i < times; i++) {
            play.kill(killer, npcId);
        }
    }

    public void verifyNoShout() {
        verifyNoInteractions(speech);
    }

    public void verifyCrowned(NpcStringId line) {
        verify(speech).shout(any(), eq(line), eq("Lord"));
    }

    @Override
    public void close() {
        play.close();
        clock.close();
    }
}

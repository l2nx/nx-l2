/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00227_TestOfTheReformer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00227_TestOfTheReformerTest {
    private static final String NAME = "Q00227_TestOfTheReformer";
    private static final int PUPINA = 30118;
    private static final int SLA = 30666;
    private static final int RAMUS = 30667;
    private static final int KATARI = 30668;
    private static final int KAKAN = 30669;
    private static final int NYAKURI = 30670;
    private static final int PILGRIM = 30732;
    private static final int BETRAYER = 27130;
    private static final int WEREWOLF = 27131;
    private static final int REVENANT = 27099;
    private static final int ARURAUNE = 27128;
    private static final int MARK = 2821;
    private static final int BOOK = 2822;
    private static final int INTRODUCTION = 2823;
    private static final int SLAS_LETTER = 2824;
    private static final int GREETINGS = 2825;
    private static final int MONEY = 2826;
    private static final int LETTER_OF_KATARI = 2827;
    private static final int LETTER_OF_NYAKURI = 2828;
    private static final int UNDEAD_LIST = 2829;
    private static final int LETTER_OF_RAMUS = 2830;
    private static final int DIARY = 2831;
    private static final int NAIL = 2832;
    private static final int LETTER_OF_BETRAYER = 2833;
    private static final int FIRST_BONE = 2834;
    private static final int LAST_BONE = 2838;
    private static final int LETTER_OF_KAKAN = 3037;
    private static final int GREETINGS_1 = 5567;
    private static final int GREETINGS_2 = 5568;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;
    private static final int DISRUPT_UNDEAD = 1031;
    private static final int SLEEP = 1069;
    private static final int OTHER_SKILL = 3;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> called = new ArrayList<>();
    private final Map<Integer, Attackable> residents = new HashMap<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> call(call.getArgument(0)));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> call(call.getArgument(0)));
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new Q00227_TestOfTheReformer(
                quests, bag, spawns, ScriptPlay.timers(), ai, movements, speech, new Parties()));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({
        "WIZARD, 39, 30118-02.html",
        "CLERIC, 38, 30118-01.html",
        "CLERIC, 39, 30118-03.htm",
        "SHILLIEN_ORACLE, 39, 30118-03.htm"
    })
    void pupina_shouldAskClericsAndShillienOraclesOfLevel39(PlayerClass type, int level, String page) {
        be(type, level);

        play.talk(player, PUPINA);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void yes_shouldGiveTheBookAndTheDiamonds() {
        be(PlayerClass.CLERIC, 39);

        clickTwice(PUPINA, "ACCEPT");

        assertThat(bag.content()).isEqualTo(Map.of(BOOK, 1L, DIAMOND, 60L));
        assertThat(play.pagesOf(player)).containsExactly("30118-04b.htm");
    }

    @Test
    void revenant_shouldGiveItsDiary_onlyWhenItsLastSkillWasDisruptUndead() {
        startedAt(1);

        play.kill(player, REVENANT);
        final Attackable wrong = play.npc(REVENANT);
        strike(player, wrong, DISRUPT_UNDEAD);
        strike(player, wrong, OTHER_SKILL);
        play.kill(player, wrong);
        assertThat(bag.content()).isEmpty();
        final Attackable right = play.npc(REVENANT);
        strike(player, right, OTHER_SKILL);
        strike(player, right, DISRUPT_UNDEAD);
        play.attack(player, right, false);
        play.kill(player, right);

        assertThat(bag.content()).isEqualTo(Map.of(DIARY, 1L));
        assertThat(bag.chanceOf(DIARY)).isEqualTo(1.0);
    }

    @Test
    void aruraune_shouldComeWithTheSeventhRevenant_andAgainWhenSheIsGone() {
        startedAt(1);

        layToRest(6);
        assertThat(called).isEmpty();
        assertThat(bag.content()).isEqualTo(Map.of(DIARY, 6L));
        layToRest(1);
        assertThat(called).extracting(Npc::getId).containsExactly(ARURAUNE);
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(2);
        play.pass(Duration.ofMinutes(10));
        verify(spawns).despawn(called.getFirst());

        layToRest(7);
        assertThat(called).hasSize(2);
        play.kill(player, called.getLast());
        play.kill(player, called.getLast());

        assertThat(bag.content()).isEqualTo(Map.of(NAIL, 1L));
        assertThat(step()).isEqualTo(3);
        layToRest(1);
        assertThat(bag.content()).isEqualTo(Map.of(NAIL, 1L));
    }

    @Test
    void lostNail_shouldBeWonAgain() {
        startedAt(3);

        play.talk(player, PUPINA);
        layToRest(7);
        play.kill(player, called.getLast());
        play.talk(player, PUPINA);
        clickTwice(PUPINA, "30118-06.html");

        assertThat(play.pagesOf(player)).containsExactly("30118-04a.html", "30118-05.html", "30118-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(INTRODUCTION, 1L));
        assertThat(step()).isEqualTo(4);
    }

    @Test
    void nail_shouldGoToWhoHasCalledAruraune_andNobodyFallsBack() {
        startedAt(1);
        layToRest(7);
        final Player further = player(12);
        play.startQuest(further, NAME, 10);

        play.kill(further, called.getFirst());
        assertThat(play.stepOf(further, NAME)).isEqualTo(10);
        assertThat(bag.content()).isEmpty();
        final Party party = partyOf(further, player);
        when(further.getParty()).thenReturn(party);
        play.kill(further, called.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(NAIL, 1L));
        assertThat(step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "step {0}, the NPC {1}")
    @CsvSource({
        "6, 30668, , 27129, -4034, 40201, -3665, -4015, 40141, -3664, 7",
        "11, 30669, 30669-03.html, 27131, -9382, -89852, -2333, -9282, -89975, -2331, 13",
        "14, 30670, 30670-03.html, 27132, 126019, -179983, -1781, 125947, -180049, -1778, 16"
    })
    void enemy_shouldAttackAPilgrim_andComeAgainWhenItIsGone(
            int step,
            int disciple,
            String link,
            int enemy,
            int x,
            int y,
            int z,
            int pilgrimX,
            int pilgrimY,
            int pilgrimZ,
            int next) {
        startedAt(step);

        ask(disciple, link);
        ask(disciple, link);
        assertThat(called).extracting(Npc::getId).containsExactly(PILGRIM, enemy);
        verify(spawns).spawn(enemy, new Location(x, y, z));
        verify(spawns).spawn(PILGRIM, new Location(pilgrimX, pilgrimY, pilgrimZ));
        verify(ai).attack(called.getLast(), called.getFirst(), 99_999);
        play.pass(Duration.ofSeconds(304));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.getFirst());
        verify(spawns).despawn(called.getLast());

        ask(disciple, link);
        assertThat(called).hasSize(4);
        when(called.getLast().isDead()).thenReturn(true);
        play.pass(Duration.ofSeconds(305));
        verify(spawns, never()).despawn(called.getLast());
        play.kill(player, called.getLast());

        assertThat(step()).isEqualTo(next);
    }

    @Test
    void enemy_shouldBelongToWhoHasCalledIt_whoeverOfThePartyKills() {
        startedAt(15);
        final Player other = player(12);
        play.startQuest(other, NAME, 15);
        play.click(player, resident(NYAKURI), "30670-03.html");

        play.kill(other, called.getLast());
        assertThat(play.stepOf(other, NAME)).isEqualTo(15);
        final Party party = partyOf(other, player);
        when(other.getParty()).thenReturn(party);
        play.kill(other, called.getLast());

        assertThat(step()).isEqualTo(16);
        assertThat(play.stepOf(other, NAME)).isEqualTo(15);
    }

    @Test
    void pilgrim_shouldThankWhoHasCalledHim_once() {
        startedAt(6);
        play.talk(player, resident(KATARI));
        final Attackable pilgrim = called.getFirst();
        play.kill(player, called.getLast());
        final Player other = player(12);
        play.startQuest(other, NAME, 7);

        play.talk(other, pilgrim);
        assertThat(bag.content()).isEmpty();
        play.talk(player, pilgrim);
        play.talk(player, pilgrim);

        assertThat(play.pagesOf(other)).containsExactly("noquest.htm");
        assertThat(play.pagesOf(player)).containsExactly("30668-01.html", "30732-01.html", "noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(MONEY, 1L));
    }

    @Test
    void betrayer_shouldRunAnew_whenKatariIsAskedAgain() {
        startedAt(7);

        play.talk(player, resident(KATARI));
        final Attackable first = called.getFirst();
        play.talk(player, resident(KATARI));

        assertThat(called).extracting(Npc::getId).containsExactly(BETRAYER, BETRAYER);
        verify(spawns).despawn(first);
        verify(movements).run(called.getLast());
        verify(movements).moveTo(called.getLast(), new Location(36787, -3709, 10000));
        play.kill(player, called.getLast());
        play.kill(player, called.getLast());
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_BETRAYER, 1L));
        assertThat(step()).isEqualTo(9);
        talkTwice(KATARI);

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_KATARI, 1L));
        assertThat(step()).isEqualTo(10);
    }

    @Test
    void betrayer_shouldStayDead_whileHisKillIsStillToBeTold() {
        startedAt(7);
        play.talk(player, resident(KATARI));
        final Attackable betrayer = called.getFirst();
        dieUntold(betrayer);

        play.talk(player, resident(KATARI));
        assertThat(called).hasSize(1);
        verify(spawns, never()).despawn(any());
        play.kill(player, betrayer);

        assertThat(step()).isEqualTo(9);
    }

    @Test
    void lostLetterOfTheBetrayer_shouldSendAfterAnotherOne() {
        startedAt(9);

        play.talk(player, resident(KATARI));
        play.kill(player, called.getLast());
        play.talk(player, resident(KATARI));

        assertThat(play.pagesOf(player)).containsExactly("30668-02.html", "30668-03.html");
        assertThat(step()).isEqualTo(10);
    }

    @Test
    void werewolf_shouldFleeFromABlow_butNotFromMagic() {
        startedAt(12);
        play.click(player, resident(KAKAN), "30669-03.html");
        final Attackable werewolf = called.getLast();
        assertThat(werewolf.getId()).isEqualTo(WEREWOLF);

        strike(player, werewolf, SLEEP);
        strike(player, werewolf, DISRUPT_UNDEAD);
        verify(spawns, never()).despawn(any());
        strike(player, werewolf, OTHER_SKILL);

        verify(speech).say(werewolf, NpcStringId.COWARDLY_GUY);
        verify(spawns).despawn(werewolf);
        play.click(player, resident(KAKAN), "30669-03.html");
        play.attack(player, called.getLast(), false);
        verify(spawns).despawn(called.getLast());
    }

    @Test
    void werewolf_shouldNotFleeFromAPasserBy() {
        startedAt(12);
        play.click(player, resident(KAKAN), "30669-03.html");

        play.attack(player(12), called.getLast(), false);

        verify(spawns, never()).despawn(any());
    }

    @Test
    void werewolf_shouldNotFleeFromAStranger_onTheSameQuest() {
        startedAt(12);
        play.click(player, resident(KAKAN), "30669-03.html");
        final Player stranger = player(12);
        play.startQuest(stranger, NAME, 12);

        play.attack(stranger, called.getLast(), false);

        verify(spawns, never()).despawn(any());
    }

    @Test
    void werewolf_shouldFleeFromAMemberOfThePartyOfItsCaller() {
        startedAt(12);
        play.click(player, resident(KAKAN), "30669-03.html");
        final Player member = player(12);
        play.startQuest(member, NAME, 12);
        final Party party = partyOf(member, player);
        when(member.getParty()).thenReturn(party);

        play.attack(member, called.getLast(), false);

        verify(spawns).despawn(called.getLast());
    }

    @Test
    void enemy_shouldWaitForThePlayer_whoLeavesTheGameAndComesBack() {
        startedAt(6);
        play.talk(player, resident(KATARI));
        final Player back = player(11);
        play.startQuest(back, NAME, 6);

        play.talk(back, resident(KATARI));

        assertThat(called).hasSize(2);
    }

    @Test
    void enemy_shouldNotComeTwice_whileTheKillIsStillToBeTold() {
        startedAt(6);
        play.talk(player, resident(KATARI));
        dieUntold(called.getLast());

        play.talk(player, resident(KATARI));

        assertThat(called).hasSize(2);
    }

    @Test
    void werewolf_shouldCount_whenOneBlowKillsIt() {
        startedAt(12);
        play.click(player, resident(KAKAN), "30669-03.html");
        final Attackable werewolf = called.getLast();
        when(werewolf.isDead()).thenReturn(true);

        play.attack(player, werewolf, false);
        play.kill(player, werewolf);

        verify(spawns, never()).despawn(any());
        assertThat(step()).isEqualTo(13);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"20404, 2834", "20104, 2835", "20102, 2836", "20022, 2837", "20100, 2838"})
    void bones_shouldComeFromEachUndead_theLastOneSendsBack(int monster, int bone) {
        startedAt(18);
        for (int other = FIRST_BONE; other <= LAST_BONE; other++) {
            if (other != bone) {
                bag.with(other, 1);
            }
        }

        play.talk(player, RAMUS);
        assertThat(bag.content()).hasSize(5).containsEntry(UNDEAD_LIST, 1L);
        play.kill(player, monster);
        play.kill(player, monster);
        assertThat(bag.count(player, bone)).isEqualTo(1);
        assertThat(step()).isEqualTo(19);
        play.talk(player, RAMUS);

        assertThat(play.pagesOf(player)).containsExactly("30667-02.html", "30667-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_RAMUS, 1L));
        assertThat(step()).isEqualTo(20);
    }

    /** Each talk and each link twice: the second time gives nothing. */
    @Test
    void letters_shouldLeadFromSlaToHerDisciples() {
        startedAt(4);
        bag.with(INTRODUCTION, 1);

        clickTwice(SLA, "30666-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(SLAS_LETTER, 1L));
        play.talk(player, resident(KATARI));
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(6);
        startedAt(10);
        bag.with(MONEY, 1);
        talkTwice(SLA);
        assertThat(bag.content()).isEqualTo(Map.of(GREETINGS, 1L, GREETINGS_1, 1L, GREETINGS_2, 1L));
        startedAt(13);
        talkTwice(KAKAN);
        startedAt(16);
        talkTwice(NYAKURI);
        talkTwice(RAMUS);

        assertThat(step()).isEqualTo(18);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_KAKAN, 1L, LETTER_OF_NYAKURI, 1L, UNDEAD_LIST, 1L));
    }

    @ParameterizedTest(name = "without the letter {0}")
    @ValueSource(ints = {LETTER_OF_KATARI, LETTER_OF_KAKAN, LETTER_OF_NYAKURI, LETTER_OF_RAMUS})
    void sla_shouldPayOnce_forAllFourLetters(int missing) {
        startedAt(20);
        for (int letter : new int[] {LETTER_OF_KATARI, LETTER_OF_KAKAN, LETTER_OF_NYAKURI, LETTER_OF_RAMUS}) {
            if (letter != missing) {
                bag.with(letter, 1);
            }
        }

        play.talk(player, SLA);
        assertThat(bag.content()).hasSize(3);
        bag.with(missing, 1);
        talkTwice(SLA);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "30666-07.html", "noquest.htm");
        assertThat(bag.count(player, MARK)).isEqualTo(1);
        assertThat(bag.count(player, ADENA)).isEqualTo(226_528);
        verify(quests).rewardExperience(player, 1_252_844, 85_972);
    }

    /** @param link {@code null} when the talk itself brings the enemy */
    private void ask(int npc, String link) {
        if (link == null) {
            play.talk(player, resident(npc));
        } else {
            play.click(player, resident(npc), link);
        }
    }

    private void layToRest(int revenants) {
        for (int slain = 0; slain < revenants; slain++) {
            final Attackable revenant = play.npc(REVENANT);
            strike(player, revenant, DISRUPT_UNDEAD);
            play.kill(player, revenant);
        }
    }

    private void strike(Player attacker, Attackable npc, int skillId) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(skillId);
        final OnAttackableAttack hit = OnAttackableAttack.builder()
                .attacker(attacker)
                .target(npc)
                .damage(1)
                .skill(skill)
                .build();
        WorldLoopExtension.runInPass(() -> npc.getTemplate()
                .getListeners(EventType.ON_ATTACKABLE_ATTACK)
                .forEach(listener -> listener.executeEvent(hit, null)));
    }

    private static Party partyOf(Player first, Player second) {
        final Party party = mock(Party.class);
        when(party.getMembers()).thenReturn(List.of(first, second));
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(first, second)))
                .when(party)
                .collectMembers(any());
        return party;
    }

    /** The scripts hear of a kill seconds after the death. */
    private static void dieUntold(Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        when(npc.isKillUntold()).thenReturn(true);
    }

    private Attackable call(int npcId) {
        called.add(play.npc(npcId));
        return called.getLast();
    }

    /** The one who keeps those they have called; {@code play.npc} is another one each time. */
    private Attackable resident(int npcId) {
        return residents.computeIfAbsent(npcId, play::npc);
    }

    private void be(PlayerClass type, int level) {
        when(player.getPlayerClass()).thenReturn(type);
        when(player.getLevel()).thenReturn(level);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        WorldLoopExtension.runInPass(() -> Lives.begin(made));
        return made;
    }

    private void clickTwice(int npc, String link) {
        play.click(player, resident(npc), link);
        play.click(player, resident(npc), link);
    }

    private void talkTwice(int npc) {
        play.talk(player, resident(npc));
        play.talk(player, resident(npc));
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}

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
package app.l2nx.highfive.pet.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.SummonAI;
import app.l2nx.highfive.character.CharacterAction;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.holders.PetLevelData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.PetSkillData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.instance.BabyPet;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pet.SummonOrder;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OrderSummonHandlerTest {
    private static final int FOLLOW_OR_STAY = 21;
    private static final int ATTACK = 22;
    private static final int STOP = 23;
    private static final int SEND_AWAY = 52;
    private static final int MOVE = 53;
    private static final int ATTACK_OF_A_PET = 16;
    private static final int SEND_AWAY_A_PET = 19;
    private static final int MOUNT = 38;
    private static final int SIEGE_HAMMER = 1000;
    private static final int BLESSING_OF_QUEEN = 1007;
    private static final int WOLF_HOWL = 1045;
    private static final int WILD_CANNON = 41;
    private static final int BUSTER = 1001;
    private static final int SWITCH_STATE = 1084;
    private static final int PANTHER_CANCEL = 1086;

    private final Player player = mock(Player.class);
    private final Servitor servitor = mock(Servitor.class, RETURNS_DEEP_STUBS);
    private final Pet pet = mock(Pet.class);
    private final PetLevelData level = mock(PetLevelData.class);
    private final SummonAI mind = mock(SummonAI.class);
    private final EffectList effects = mock(EffectList.class);
    private final Npc target = mock(Npc.class);
    private MockedStatic<Routes> routes;
    private MockedStatic<ClockBridge> clock;

    @BeforeEach
    void setUp() {
        when(player.getEffectList()).thenReturn(effects);
        when(player.getLevel()).thenReturn(40);
        when(player.getTarget()).thenReturn(target);
        when(servitor.isServitor()).thenReturn(true);
        when(servitor.getAI()).thenReturn(mind);
        when(pet.isPet()).thenReturn(true);
        when(pet.asPet()).thenReturn(pet);
        when(pet.getAI()).thenReturn(mind);
        when(pet.getLevel()).thenReturn(40);
        when(pet.getPetLevelData()).thenReturn(level);
        when(level.getPetMaxFeed()).thenReturn(100);
        when(pet.getCurrentFed()).thenReturn(100);
        when(player.getSummon()).thenReturn(servitor);
        when(target.asCreature()).thenReturn(target);
        routes = mockStatic(Routes.class);
        routes.when(() -> Routes.canReach(any(), any())).thenReturn(true);
    }

    @AfterEach
    void closeRoutes() {
        routes.close();
        if (clock != null) {
            clock.close();
        }
    }

    private void order(int number) {
        order(number, false);
    }

    private void order(int number, boolean force) {
        WorldLoopExtension.runInPass(() ->
                new OrderSummonHandler().handle(player, new OrderSummon(SummonOrder.byNumber(number), force, false)));
    }

    private void verifyRefused(MessageKey reason) {
        final InOrder order = inOrder(player);
        order.verify(player).tell(reason);
        order.verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void handle_shouldCarryOutTheSimpleOrders() {
        final Location there = new Location(1, 2, 3);
        when(target.getLocation()).thenReturn(there);
        when(servitor.canAttack(true)).thenReturn(true);

        order(FOLLOW_OR_STAY);
        order(ATTACK, true);
        order(STOP);
        order(MOVE);
        order(SEND_AWAY);

        verify(mind).notifyFollowStatusChange();
        verify(servitor).doSummonAttack(target);
        verify(servitor).cancelAction();
        verify(servitor).setFollowStatus(false);
        verify(mind).setIntentionMoveTo(there);
        verify(servitor).unSummon(player);
        verify(player, never()).tell(any(ActionCancelled.class));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(ints = {ATTACK, MOVE})
    void handle_shouldAskForATarget(int number) {
        when(player.getTarget()).thenReturn(null);

        order(number);

        verifyRefused(MessageKey.SELECT_TARGET);
    }

    /** Else nothing hurts the owner after its arrival while the servitor fights for it. */
    @ParameterizedTest(name = "{0}: {1} times")
    @CsvSource({ATTACK + ", 1", MOVE + ", 0", STOP + ", 0"})
    void handle_shouldEndTheProtectionOfTheOwner_whoLetsItFight(int number, int times) {
        when(target.getLocation()).thenReturn(new Location(1, 2, 3));
        when(servitor.canAttack(false)).thenReturn(true);

        order(number);

        verify(player, times(times)).onActionRequest();
    }

    /** The attack does not always say why. */
    @Test
    void handle_shouldAnswer_whenTheSummonMayNotAttack() {
        order(ATTACK);

        verify(player).tell(ActionCancelled.INSTANCE);
        verify(servitor, never()).doSummonAttack(any());
    }

    @Test
    void handle_shouldRefuse_whenThereIsNobodyToObey() {
        when(player.getSummon()).thenReturn(null);
        order(ATTACK);
        verifyRefused(MessageKey.YOU_DO_NOT_HAVE_A_SERVITOR);

        clearInvocations(player);
        order(ATTACK_OF_A_PET);
        verifyRefused(MessageKey.YOU_DO_NOT_HAVE_A_PET);

        clearInvocations(player);
        when(player.getSummon()).thenReturn(pet);
        order(ATTACK);
        verifyRefused(MessageKey.YOU_DO_NOT_HAVE_A_SERVITOR);
    }

    @Test
    void handle_shouldRefuse_whenTheSummonDoesNotObey() {
        when(servitor.isBetrayed()).thenReturn(true);
        order(STOP);
        verifyRefused(MessageKey.YOUR_PET_SERVITOR_IS_UNRESPONSIVE_AND_WILL_NOT_OBEY_ANY_ORDERS);

        clearInvocations(player);
        when(player.getSummon()).thenReturn(pet);
        when(pet.isUncontrollable()).thenReturn(true);
        order(ATTACK_OF_A_PET);
        verifyRefused(MessageKey.YOUR_PET_IS_STARVING_AND_WILL_NOT_OBEY_UNTIL_IT_GETS_IT_S_FOOD_FEED_YOUR_PET);
    }

    @Test
    void handle_shouldRefuse_whenThePlayerCannotGiveOrders() {
        when(player.isAlikeDead()).thenReturn(true);
        order(STOP);
        when(player.isAlikeDead()).thenReturn(false);
        when(player.isOutOfControl()).thenReturn(true);
        order(STOP);
        when(player.isOutOfControl()).thenReturn(false);
        WorldLoopExtension.runInPass(() -> Shapes.set(player, mock(Transform.class)));
        try (MockedStatic<Mounts> mounts = mockStatic(Mounts.class)) {
            order(MOUNT);
            mounts.verifyNoInteractions();
        }
        order(PANTHER_CANCEL);

        verify(player, times(4)).tell(ActionCancelled.INSTANCE);
        verify(servitor, never()).cancelAction();

        order(STOP);
        verify(servitor).cancelAction();
    }

    @Test
    void handle_shouldRefuse_whatThePenaltyOfAReportedBotForbids() {
        final BuffInfo penalty = mock(BuffInfo.class);
        final AbstractEffect effect = mock(AbstractEffect.class);
        when(effects.getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY)).thenReturn(penalty);
        when(penalty.getEffects()).thenReturn(List.of(effect));
        when(effect.checkCondition(any())).thenReturn(true);
        when(effect.checkCondition(ATTACK)).thenReturn(false);

        order(ATTACK);

        verifyRefused(MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
    }

    @Test
    void handle_shouldLeaveTheAnswerToTheMount() {
        when(player.getSummon()).thenReturn(pet);

        try (MockedStatic<Mounts> mounts = mockStatic(Mounts.class)) {
            order(MOUNT);

            mounts.verify(() -> Mounts.mountOrDismount(player, pet));
        }
    }

    /** From the window of the pet a servitor obeys too. */
    @Test
    void handle_shouldSendAServitorAway_byTheOrderToAPet() {
        order(SEND_AWAY_A_PET);

        verify(servitor).unSummon(player);
    }

    @Test
    void handle_shouldAnswer_whenTheSummonIsBusyOrHeld() {
        when(servitor.canAttack(false)).thenReturn(true);
        when(servitor.isCastingNow()).thenReturn(true);
        order(ATTACK);
        order(MOVE);
        when(servitor.isCastingNow()).thenReturn(false);
        when(servitor.isMovementDisabled()).thenReturn(true);
        order(MOVE);
        order(STOP);
        when(servitor.isMovementDisabled()).thenReturn(false);
        when(player.getTarget()).thenReturn(servitor);
        order(MOVE);

        verify(player, times(5)).tell(ActionCancelled.INSTANCE);
        verify(servitor, never()).doSummonAttack(any());
        verify(servitor, never()).cancelAction();
        verify(mind, never()).setIntentionMoveTo(any());
    }

    @Test
    void handle_shouldAnswer_whenTheTargetIsOutOfReach() {
        when(servitor.canAttack(false)).thenReturn(true);
        routes.when(() -> Routes.canReach(servitor, target)).thenReturn(false);

        order(ATTACK);

        verify(player).tell(ActionCancelled.INSTANCE);
        verify(servitor, never()).doSummonAttack(any());
    }

    @Test
    void handle_shouldLetTheSinEaterSpeak_notTooOften() {
        clock = mockStatic(ClockBridge.class);
        clock.when(ClockBridge::random).thenReturn(new Random(1));
        final GameClient client = mock(GameClient.class);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(player.getClient()).thenReturn(client);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.GESTURE)).thenReturn(true, false);
        when(player.getSummon()).thenReturn(pet);
        when(pet.getId()).thenReturn(12564);

        order(BUSTER);
        verify(pet).say(eq(ChatType.NPC_GENERAL), any(NpcStringId.class));

        order(BUSTER);
        verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Nested
    class SendAway {
        @Test
        void handle_shouldKeepAServitor_thatFightsOrCannotMove() {
            when(servitor.isInCombat()).thenReturn(true);
            order(SEND_AWAY);
            verifyRefused(MessageKey.A_SERVITOR_WHOM_IS_ENGAGED_IN_BATTLE_CANNOT_BE_DE_ACTIVATED);

            clearInvocations(player);
            when(servitor.isMovementDisabled()).thenReturn(true);
            order(SEND_AWAY);
            verifyRefused(MessageKey.YOUR_PET_SERVITOR_IS_CURRENTLY_IN_A_STATE_OF_DISTRESS);

            verify(servitor, never()).unSummon(any());
        }

        @Test
        void handle_shouldKeepAPet_thatIsDeadFightsOrIsHungry() {
            when(player.getSummon()).thenReturn(pet);
            when(pet.getCurrentFed()).thenReturn(39);
            order(SEND_AWAY_A_PET);
            verifyRefused(MessageKey.YOU_MAY_NOT_RESTORE_A_HUNGRY_PET);

            clearInvocations(player);
            when(pet.isAttackingNow()).thenReturn(true);
            order(SEND_AWAY_A_PET);
            verifyRefused(MessageKey.A_PET_CANNOT_BE_UNSUMMONED_DURING_BATTLE);

            clearInvocations(player);
            when(pet.isDead()).thenReturn(true);
            order(SEND_AWAY_A_PET);
            verifyRefused(MessageKey.DEAD_PETS_CANNOT_BE_RETURNED_TO_THEIR_SUMMONING_ITEM);

            verify(pet, never()).unSummon(any());
        }

        @Test
        void handle_shouldSendAPetAway_thatHasEatenEnough() {
            when(player.getSummon()).thenReturn(pet);
            when(pet.getCurrentFed()).thenReturn(40);

            order(SEND_AWAY_A_PET);

            verify(pet).unSummon(player);
        }
    }

    @Nested
    class Skills {
        private final Skill skill = mock(Skill.class);
        private final SkillData skills = mock(SkillData.class);
        private final PetSkillData ofServitors = mock(PetSkillData.class);
        private final PetDataTable ofPets = mock(PetDataTable.class, RETURNS_DEEP_STUBS);
        private final List<MockedStatic<?>> statics = new ArrayList<>();

        @BeforeEach
        void teach() {
            bind(SkillData.class, SkillData::getInstance, skills);
            bind(PetSkillData.class, PetSkillData::getInstance, ofServitors);
            bind(PetDataTable.class, PetDataTable::getInstance, ofPets);
            when(skills.getSkill(anyInt(), anyInt())).thenReturn(skill);
            when(servitor.useMagic(any(), anyBoolean(), anyBoolean())).thenReturn(true);
            when(pet.useMagic(any(), anyBoolean(), anyBoolean())).thenReturn(true);
        }

        private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
            final MockedStatic<T> bound = mockStatic(type);
            bound.when(getInstance).thenReturn(instance);
            statics.add(bound);
        }

        @AfterEach
        void close() {
            statics.forEach(MockedStatic::close);
        }

        @Test
        void handle_shouldUseTheSkillOfTheTemplate_onTheOwnerWhenItIsForHim() {
            final SkillHolder holder = mock(SkillHolder.class);
            when(holder.getSkill()).thenReturn(skill);
            when(servitor.getTemplate().getParameters().getSkillHolder("Buff1")).thenReturn(holder);

            order(BLESSING_OF_QUEEN, true);

            verify(servitor).setTarget(player);
            verify(servitor).useMagic(skill, true, false);
        }

        @Test
        void handle_shouldHammerOnlyADoor() {
            when(ofServitors.getAvailableLevel(servitor, 4079)).thenReturn(3);
            order(SIEGE_HAMMER);
            verifyRefused(MessageKey.INVALID_TARGET);
            verify(player, never()).onActionRequest();

            when(target.isDoor()).thenReturn(true);
            order(SIEGE_HAMMER);
            verify(skills).getSkill(4079, 3);
            verify(servitor).useMagic(skill, false, false);
            verify(player).onActionRequest();
        }

        @Test
        void handle_shouldFireTheCannonAtAFlagToo_andAnswerWhenTheSkillIsNotUsed() {
            when(ofServitors.getAvailableLevel(servitor, 4230)).thenReturn(1);
            when(player.getTarget()).thenReturn(mock(SiegeFlag.class));
            when(servitor.useMagic(any(), anyBoolean(), anyBoolean())).thenReturn(false);

            order(WILD_CANNON);

            verify(servitor).useMagic(skill, false, false);
            verify(player).tell(ActionCancelled.INSTANCE);
        }

        @Test
        void handle_shouldAnswer_whenTheSummonHasNotLearnedTheSkill() {
            when(player.getSummon()).thenReturn(pet);

            order(WOLF_HOWL);

            verify(player).tell(ActionCancelled.INSTANCE);
            verify(pet, never()).useMagic(any(), anyBoolean(), anyBoolean());
        }

        @Test
        void handle_shouldRefuse_whenThePetIsFarAboveItsOwner() {
            when(player.getSummon()).thenReturn(pet);
            when(pet.getLevel()).thenReturn(61);

            order(WOLF_HOWL);

            verifyRefused(MessageKey.YOUR_PET_IS_TOO_HIGH_LEVEL_TO_CONTROL);
        }

        @Test
        void handle_shouldSwitchTheStateOfABabyPet_alsoBack() {
            final BabyPet baby = mock(BabyPet.class);
            when(baby.isPet()).thenReturn(true);
            when(baby.asPet()).thenReturn(baby);
            when(player.getSummon()).thenReturn(baby);

            order(SWITCH_STATE);
            verify(baby).switchMode();

            order(WOLF_HOWL);
            verifyRefused(MessageKey.A_PET_ON_AUXILIARY_MODE_CANNOT_USE_SKILLS);
        }
    }

    private static Stream<SummonOrder.UseSkill> skillOrders() {
        return IntStream.rangeClosed(0, 6000)
                .mapToObj(SummonOrder::byNumber)
                .filter(SummonOrder.UseSkill.class::isInstance)
                .map(SummonOrder.UseSkill.class::cast);
    }

    /** By the files of the datapack: a skill under a wrong name or id, or one of a pet given to a servitor, is found nowhere. */
    @Test
    void byNumber_shouldNameSkillsThatASummonOfTheKindHas() throws Exception {
        final Set<String> had = SummonSkillsOfTheDatapack.read();

        // Wolf Howl and Strider Roar, which no pet has learned (#576).
        assertThat(skillOrders())
                .filteredOn(order -> !had.contains(
                        (order.isForPet() ? "pet " : "servitor ") + (order.name() == null ? order.id() : order.name())))
                .extracting(SummonOrder.UseSkill::number)
                .containsExactly(1045, 1046);
    }

    @Test
    void byNumber_shouldAimAtTheOwner_onlyWhatHelpsHim() {
        assertThat(skillOrders().filter(order -> order.aim() != SummonOrder.Aim.TARGET))
                .extracting(order -> order.number() + " " + order.aim())
                .containsExactly(
                        "41 WALL",
                        "45 OWNER",
                        "1000 DOOR",
                        "1004 OWNER",
                        "1006 OWNER",
                        "1007 OWNER",
                        "1008 OWNER",
                        "1010 OWNER",
                        "1011 OWNER");
    }

    /** All that the High Five client knows; the 557 client has the same numbers. */
    @Test
    void byNumber_shouldKnowEveryOrder_andNothingElse() {
        final List<Integer> actual = IntStream.rangeClosed(0, 6000)
                .filter(number -> SummonOrder.byNumber(number) != null)
                .boxed()
                .toList();

        final List<Integer> expected = Stream.of(
                        IntStream.of(15, 16, 17, 19, 21, 22, 23, 32, 36, 38, 39),
                        IntStream.rangeClosed(41, 48),
                        IntStream.rangeClosed(52, 54),
                        IntStream.of(1000, 1001),
                        IntStream.rangeClosed(1003, 1017),
                        IntStream.rangeClosed(1031, 1084),
                        IntStream.rangeClosed(1086, 1098),
                        IntStream.rangeClosed(5000, 5015))
                .flatMapToInt(numbers -> numbers)
                .boxed()
                .toList();
        assertThat(actual).isEqualTo(expected);
        assertThat(actual).allMatch(number -> CharacterAction.byNumber(number) == null);
    }
}

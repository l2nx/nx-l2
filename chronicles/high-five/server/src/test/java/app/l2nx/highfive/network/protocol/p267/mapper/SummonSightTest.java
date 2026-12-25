/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.SummonAnimation;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.replication.view.OwnSummonLeft;
import app.l2nx.highfive.replication.view.OwnSummonShown;
import app.l2nx.highfive.replication.view.SummonShown;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** What the clients get for a pet and for a servitor, byte by byte. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SummonSightTest {
    private static final String PET_OF_ANOTHER =
            "0c010000106d710f000100000056e9feffdff00300e0f3ffff00400000000000004d010000bc01000078000000500000"
                    + "003c0000002800000000000000000000000000000000000000000000000000f43f000000000000f83f00000000000023"
                    + "400000000000403840e9030000ea030000000000000101010001ffffffff5200650078000000ffffffff4f0077006e00"
                    + "650072000000010000000100000005000000100000000000000000000000000000000000000000020000000000002340"
                    + "00000000004038400400000000000000000000000300000001012000000000000000";

    private static final String OWN_PET =
            "b202000000010000106d710f000000000056e9feffdff00300e0f3ffff00400000000000004d010000bc010000780000"
                    + "00500000003c0000002800000000000000000000000000000000000000000000000000f43f000000000000f83f000000"
                    + "00000023400000000000403840e9030000ea030000000000000101010001ffffffff5200650078000000ffffffff4f00"
                    + "77006e006500720000000100000001000000050000002d0100002e010000f5010000f6010000f7010000f8010000bd02"
                    + "000046000000bc020000000000005802000000000000200300000000000091010000920100000b0000000c0000000d00"
                    + "00000e0000000f000000100000001100000096000000bc0100004d010000100000000100000000020200000003000000"
                    + "0300000020000000";

    private static final String STATUS_OF_THE_PET =
            "b6020000000100001056e9feffdff00300e0f3ffff4f0077006e006500720000002d0100002e010000f5010000f60100"
                    + "00f7010000f801000046000000bc0200000000000058020000000000002003000000000000";

    private static final String SERVITOR_OF_ANOTHER =
            "0c010000106d710f000100000056e9feffdff00300e0f3ffff00400000000000004d010000bc01000078000000500000"
                    + "003c0000002800000078000000500000007800000050000000000000000000f43f000000000000f83f00000000000023"
                    + "4000000000004038400000000000000000000000000101010002ffffffff47006f006c0065006d000000ffffffff4f00"
                    + "77006e006500720000000100000001000000050000001000000000000000000000000000000000000000020200000000"
                    + "0000234000000000004038400400000001000000000000000000000001012000000000000000";

    private static final String OWN_SERVITOR =
            "b201000000010000106d710f000000000056e9feffdff00300e0f3ffff00400000000000004d010000bc010000780000"
                    + "00500000003c0000002800000078000000500000007800000050000000000000000000f43f000000000000f83f000000"
                    + "000000234000000000004038400000000000000000000000000101010002ffffffff47006f006c0065006d000000ffff"
                    + "ffff4f0077006e006500720000000100000001000000050000002f01000030010000f5010000f6010000f7010000f801"
                    + "0000bd02000046000000bc020000000000005802000000000000200300000000000000000000920100000b0000000c00"
                    + "00000d0000000e0000000f000000100000001100000096000000bc0100004d0100001000000000000200000202000000"
                    + "030000000000000020000000";

    private static final String STATUS_OF_THE_SERVITOR =
            "b6010000000100001056e9feffdff00300e0f3ffff4f0077006e006500720000002f01000030010000f5010000f60100"
                    + "00f7010000f801000046000000bc0200000000000058020000000000002003000000000000";

    @Test
    void summonShown_shouldDrawAPetThatChanged() {
        final Summon pet = pet();

        assertThat(bytes(() -> SummonShown.of(pet, true, false))).containsExactly(PET_OF_ANOTHER);
    }

    @Test
    void summonShown_shouldDrawAServitorThatIsJustSummoned() {
        final Summon servitor = servitor();

        assertThat(bytes(() -> SummonShown.of(servitor, true, true))).containsExactly(SERVITOR_OF_ANOTHER);
    }

    @Test
    void summonShown_shouldLeaveTheNameOfAServitorToTheClient() {
        final Summon servitor = servitor();
        when(servitor.getTemplate().isUsingServerSideName()).thenReturn(false);

        assertThat(SummonShown.of(servitor, true, true).looks().name()).isNull();
    }

    @Test
    void ownSummonShown_shouldFillTheWindowOfAPet() {
        final Summon pet = pet();

        assertThat(bytes(() -> OwnSummonShown.of(pet, false))).containsExactly(OWN_PET, STATUS_OF_THE_PET);
    }

    @Test
    void ownSummonShown_shouldFillTheWindowOfAServitor() {
        final Summon servitor = servitor();

        assertThat(bytes(() -> OwnSummonShown.of(servitor, true)))
                .containsExactly(OWN_SERVITOR, STATUS_OF_THE_SERVITOR);
    }

    @Test
    void ownSummonLeft_shouldCloseTheWindowOfItsKind() {
        assertThat(bytes(() -> new OwnSummonLeft(7, true))).containsExactly("b70200000007000000");
        assertThat(bytes(() -> new OwnSummonLeft(7, false))).containsExactly("b70100000007000000");
    }

    private static List<String> bytes(Supplier<ViewEvent> event) {
        final List<ByteBuf> frames =
                WorldLoopExtension.callInPass(() -> new P267Mappers(List.of(), List.of(new ReplicationMappers()))
                        .serialize(event.get(), mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT));
        try {
            return frames.stream()
                    .map(frame -> ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2))
                    .toList();
        } finally {
            frames.forEach(ByteBuf::release);
        }
    }

    private static Summon pet() {
        final Pet pet = mock(Pet.class, RETURNS_DEEP_STUBS);
        common(pet);
        when(pet.isPet()).thenReturn(true);
        when(pet.asPet()).thenReturn(pet);
        when(pet.getName()).thenReturn("Rex");
        when(pet.getWeapon()).thenReturn(1_001);
        when(pet.getArmor()).thenReturn(1_002);
        when(pet.getCurrentFed()).thenReturn(301);
        when(pet.getMaxFed()).thenReturn(302);
        when(pet.isMountable()).thenReturn(true);
        when(pet.getFormId()).thenReturn(3);
        when(pet.getInventory().getTotalWeight()).thenReturn(401);
        return pet;
    }

    private static Summon servitor() {
        final Servitor servitor = mock(Servitor.class, RETURNS_DEEP_STUBS);
        common(servitor);
        when(servitor.asServitor()).thenReturn(servitor);
        when(servitor.getName()).thenReturn("Golem");
        when(servitor.getTemplate().isUsingServerSideName()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> SummonAnimation.show(servitor));
        when(servitor.isFlying()).thenReturn(true);
        when(servitor.getLifeTimeRemaining()).thenReturn(303);
        when(servitor.getLifeTime()).thenReturn(304);
        return servitor;
    }

    private static void common(Summon summon) {
        when(summon.getObjectId()).thenReturn(0x10000001);
        when(summon.getTemplate().getDisplayId()).thenReturn(12_077);
        when(summon.getTemplate().getFCollisionRadius()).thenReturn(9.5f);
        when(summon.getTemplate().getFCollisionHeight()).thenReturn(24.25f);
        when(summon.getTemplate().getWeaponEnchant()).thenReturn(4);
        when(summon.getOwner().isOnline()).thenReturn(true);
        when(summon.getOwner().getName()).thenReturn("Owner");
        WorldLoopExtension.runInPass(() -> Teams.set(summon.getOwner(), Team.RED));
        when(summon.getX()).thenReturn(-71_338);
        when(summon.getY()).thenReturn(258_271);
        when(summon.getZ()).thenReturn(-3_104);
        when(summon.getHeading()).thenReturn(16_384);
        final Player owner = summon.getOwner();
        when(summon.controller()).thenReturn(owner);
        WorldLoopExtension.runInPass(() -> PvpFlag.set(owner, 1));
        WorldLoopExtension.runInPass(() -> Karma.set(owner, 5));
        when(summon.getMAtkSpd()).thenReturn(333);
        when(summon.getPAtkSpd()).thenReturn(444.9);
        when(summon.getMovementSpeedMultiplier()).thenReturn(1.25);
        when(summon.getRunSpeed()).thenReturn(150.0);
        when(summon.getWalkSpeed()).thenReturn(100.0);
        when(summon.getSwimRunSpeed()).thenReturn(75.0);
        when(summon.getSwimWalkSpeed()).thenReturn(50.0);
        when(summon.getAttackSpeedMultiplier()).thenReturn(1.5f);
        when(summon.isRunning()).thenReturn(true);
        when(summon.isInCombat()).thenReturn(true);
        WorldLoopExtension.runInPass(() ->
                VisualEffects.start(summon, false, AbnormalVisualEffect.DOT_WIND, AbnormalVisualEffect.CHANGE_HAIR_P));
        when(summon.getCurrentHp()).thenReturn(501.5);
        when(summon.getMaxHp()).thenReturn(502);
        when(summon.getCurrentMp()).thenReturn(503.5);
        when(summon.getMaxMp()).thenReturn(504);
        when(summon.getLevel()).thenReturn(70);
        when(summon.getStat().getExp()).thenReturn(700L);
        when(summon.getStat().getSp()).thenReturn(701L);
        when(summon.getExpForThisLevel()).thenReturn(600L);
        when(summon.getExpForNextLevel()).thenReturn(800L);
        when(summon.getMaxLoad()).thenReturn(402);
        when(summon.getPAtk(any())).thenReturn(11.5);
        when(summon.getPDef(any())).thenReturn(12.5);
        when(summon.getMAtk(any(), any())).thenReturn(13.5);
        when(summon.getMDef(any(), any())).thenReturn(14.5);
        when(summon.getAccuracy()).thenReturn(15);
        when(summon.getEvasionRate(any())).thenReturn(16);
        when(summon.getCriticalHit(any(), any())).thenReturn(17);
        when(summon.getSoulShotsPerHit()).thenReturn((short) 2);
        when(summon.getSpiritShotsPerHit()).thenReturn((short) 3);
    }
}

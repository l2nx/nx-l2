/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.fishing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.FishingMonstersData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.fishing.FishFights.FishFight;
import app.l2nx.highfive.fishing.view.FishFought;
import app.l2nx.highfive.fishing.view.FishFought.Action;
import app.l2nx.highfive.fishing.view.FishFought.Outcome;
import app.l2nx.highfive.fishing.view.LineReeledIn;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.fishing.Fish;
import app.l2nx.highfive.mechanics.fishing.FishingMonster;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import java.util.random.RandomGenerator;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

@ExtendWith(ClockBridgeExtension.class)
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class FishFightsTest {
    private static final int HEALTH = 100;
    private static final int FISH = 6411;
    private static final int MONSTER = 18_319;

    private final HeldItems items = new HeldItems();
    private final Player player = WorldTestObjects.player(1);
    private final ClientPort port = mock(ClientPort.class);
    private final Fish fish = mock(Fish.class);
    private final EtcItem lure = mock(EtcItem.class);
    private final RandomGenerator random = mock(RandomGenerator.class);
    private MockedStatic<ClockBridge> clock;

    @BeforeEach
    void hookAFish() {
        items.template(FISH, "is_stackable", true);
        items.giveBag(player, 80, 20, 1_000);
        when(player.getPort()).thenReturn(port);
        doCallRealMethod().when(port).emitShared(any());
        when(fish.getFishHp()).thenReturn(HEALTH);
        when(fish.getHpRegen()).thenReturn(7.0);
        when(fish.getCombatDuration()).thenReturn(3);
        when(fish.getFishGrade()).thenReturn(1);
        when(fish.getItemId()).thenReturn(FISH);
        // A roll of 0 changes no mood: the fish rests and pretends nothing.
        clock = mockStatic(ClockBridge.class);
        clock.when(ClockBridge::random).thenReturn(random);
        WorldLoopExtension.runInPass(() -> {
            FishingPlayers.startFishing(player);
            FishFights.start(player, fish, lure);
        });
    }

    @AfterEach
    void releaseTheClock() {
        clock.close();
        WorldLoopExtension.runInPass(() -> FishFights.stop(player));
        items.close();
    }

    private FishFight fight() {
        return WorldLoopExtension.callInPass(() -> FishFights.FISH_FIGHT.get(player));
    }

    private List<ViewEvent> shown() {
        final ArgumentCaptor<ViewEvent> events = ArgumentCaptor.forClass(ViewEvent.class);
        verify(port, atLeast(0)).emit(events.capture());
        return events.getAllValues();
    }

    @Nested
    class Act {
        @ParameterizedTest(name = "{0}, struggling {1}, deceptive {2}: {3}")
        @CsvSource({
            "PUMPING, false, false, HURT",
            "PUMPING, false, true, HEALED",
            "PUMPING, true, false, HEALED",
            "PUMPING, true, true, HURT",
            "REELING, true, false, HURT",
            "REELING, true, true, HEALED",
            "REELING, false, false, HEALED",
            "REELING, false, true, HURT"
        })
        void act_shouldHurtTheFish_whenItSuitsTheMood(
                Action action, boolean struggling, boolean deceptive, Outcome expected) {
            final FishFight fight = fight();
            fight.setStruggling(struggling);
            fight.setDeceptive(deceptive);

            WorldLoopExtension.runInPass(() -> {
                if (action == Action.PUMPING) {
                    FishFights.pump(player, 30, 2);
                } else {
                    FishFights.reel(player, 30, 2);
                }
            });

            assertThat(shown())
                    .endsWith(FishFought.builder()
                            .handle(player.getObjectId())
                            .secondsLeft(3)
                            .health(expected == Outcome.HURT ? 70 : 130)
                            .struggling(struggling)
                            .deceptive(deceptive)
                            .action(action)
                            .outcome(expected)
                            .penalty(2)
                            .build());
        }

        @Test
        void act_shouldChangeNothing_whenTheFishResists() {
            when(random.nextInt(100)).thenReturn(91);

            WorldLoopExtension.runInPass(() -> FishFights.pump(player, 30, 0));

            assertThat(fight().getHealth()).isEqualTo(HEALTH);
            assertThat(shown()).contains(MessageShown.of(MessageKey.FISH_RESISTS));
        }

        /** Of the lowest levels no monster is known, of the others one that never comes. */
        @ParameterizedTest(name = "a monster for the level: {0}")
        @ValueSource(booleans = {false, true})
        void act_shouldCatchTheFish_whenItHasNoHealthLeft(boolean known) {
            final FishingMonster monster = mock(FishingMonster.class);
            when(monster.getProbability()).thenReturn(-1);
            final FishingMonstersData monsters = mock(FishingMonstersData.class);
            when(monsters.getFishingMonster(anyInt())).thenReturn(known ? monster : null);
            final FishingChampionshipManager championship = mock(FishingChampionshipManager.class);
            try (MockedStatic<FishingMonstersData> data = mockStatic(FishingMonstersData.class);
                    MockedStatic<FishingChampionshipManager> manager = mockStatic(FishingChampionshipManager.class)) {
                data.when(FishingMonstersData::getInstance).thenReturn(monsters);
                manager.when(FishingChampionshipManager::getInstance).thenReturn(championship);

                WorldLoopExtension.runInPass(() -> FishFights.pump(player, 500, 0));
            }

            assertThat(WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(FISH, -1)))
                    .isEqualTo(1);
            verify(championship).newFish(any(), anyInt());
            assertThat(fight()).isNull();
            assertThat(shown())
                    .contains(new LineReeledIn(player.getObjectId(), true))
                    .doesNotContain(MessageShown.of(MessageKey.FISHING_BAIT_LOST));
        }

        @Test
        void act_shouldBringAMonsterThatTurnsToThePlayer_inPlaceOfTheFish() {
            final FishingMonster monster = mock(FishingMonster.class);
            when(monster.getFishingMonsterId()).thenReturn(MONSTER);
            when(monster.getProbability()).thenReturn(100);
            final FishingMonstersData monsters = mock(FishingMonstersData.class);
            when(monsters.getFishingMonster(anyInt())).thenReturn(monster);
            final NpcData npcs = mock(NpcData.class);
            when(npcs.getTemplate(MONSTER)).thenReturn(mock(NpcTemplate.class));
            final Npc fromTheSea = mock(Npc.class);
            when(player.getLocation()).thenReturn(new Location(10, 20, -30, 500));
            try (MockedStatic<FishingMonstersData> data = mockStatic(FishingMonstersData.class);
                    MockedStatic<NpcData> npcData = mockStatic(NpcData.class);
                    MockedConstruction<Spawn> spawns = mockConstruction(Spawn.class, (spawn, made) -> {
                        assertThat(made.arguments()).isEqualTo(List.of(MONSTER));
                        when(spawn.doSpawn(false)).thenReturn(fromTheSea);
                    })) {
                data.when(FishingMonstersData::getInstance).thenReturn(monsters);
                npcData.when(NpcData::getInstance).thenReturn(npcs);

                WorldLoopExtension.runInPass(() -> FishFights.pump(player, 500, 0));

                final Spawn spawn = spawns.constructed().getFirst();
                verify(spawn).setXYZ(10, 20, -30);
                verify(spawn).setHeading(500);
            }

            verify(fromTheSea).setTarget(player);
            assertThat(WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(FISH, -1)))
                    .isZero();
            assertThat(shown()).contains(MessageShown.of(MessageKey.FISHED_UP_A_MONSTER));
        }
    }

    @Nested
    class Tick {
        @Test
        void tick_shouldLoseTheFish_whenTheTimeIsUp() {
            for (int second = 0; second < 4; second++) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }

            assertThat(fight()).isNull();
            assertThat(shown())
                    .contains(
                            MessageShown.of(MessageKey.FISH_SPAT_OUT_THE_HOOK),
                            new LineReeledIn(player.getObjectId(), false));
        }

        @Test
        void tick_shouldGiveHealthToAStrugglingFish() {
            fight().setStruggling(true);

            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            assertThat(fight().getHealth()).isEqualTo(HEALTH + 7);
        }

        @Test
        void tick_shouldStop_onceThePlayerLeaves() {
            WorldLoopExtension.runInPass(() -> new Angling().leaving(player));
            final int before = shown().size();

            WorldLoopExtension.passAfter(Duration.ofSeconds(10));

            assertThat(shown()).hasSize(before);
        }
    }
}

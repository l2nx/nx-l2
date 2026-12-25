/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.highfive.autoplay.AutoPlayChoices;
import app.l2nx.highfive.autoplay.AutoPlayers;
import app.l2nx.highfive.block.SilenceSettings;
import app.l2nx.highfive.boot.integration.recording.Ground;
import app.l2nx.highfive.boot.integration.recording.KarmaDeath;
import app.l2nx.highfive.boot.integration.recording.RecordedFight;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.ExperienceSwitch;
import app.l2nx.highfive.character.OfflinePlays;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.character.command.EndMovie;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.chat.Whispers;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.combat.RestartPoints;
import app.l2nx.highfive.combat.Resurrections;
import app.l2nx.highfive.combat.Unkillable;
import app.l2nx.highfive.combat.view.StatusIconsShown;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.AutoPlayConfig;
import app.l2nx.highfive.config.custom.OfflinePlayConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.FenceData;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.GameMasterStates;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.DungeonGatekeeper;
import app.l2nx.highfive.entity.actor.instance.Fence;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.entity.actor.instance.Trainer;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.auction.ItemAuctionState;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.entity.zone.type.FortZone;
import app.l2nx.highfive.entity.zone.type.JailZone;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.entity.zone.type.ResidenceZone;
import app.l2nx.highfive.entity.zone.type.SiegableHallZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.faction.FactionSides;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.handler.ActionClickHandler;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.handler.BypassHandler;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.itemauction.ItemAuction;
import app.l2nx.highfive.itemauction.ItemAuctionInstance;
import app.l2nx.highfive.itemauction.ItemAuctionManager;
import app.l2nx.highfive.itemauction.command.ShowItemAuction;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.DimensionalRiftManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerExpEarned;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.krateisCube.KrateiArena;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.QuestTimer;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.minigame.KrateiCube;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.movement.MoveInput;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.movement.command.MoveTo;
import app.l2nx.highfive.movement.command.ReportPosition;
import app.l2nx.highfive.network.LoginWarmUp;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.SceneLoop;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.Faction;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.highfive.shop.Shops;
import app.l2nx.highfive.shop.command.SellToShop;
import app.l2nx.highfive.shop.command.TakeRefund;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.skill.Souls;
import app.l2nx.highfive.skill.command.ShowSkills;
import app.l2nx.highfive.subclass.Subclasses;
import app.l2nx.highfive.taskmanagers.AutoPlayTaskManager;
import app.l2nx.highfive.teleport.EntryPlace;
import app.l2nx.highfive.teleport.Observations;
import app.l2nx.highfive.teleport.TeleportSettings;
import app.l2nx.highfive.world.combat.CreatureDied;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.stubbing.Stubber;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationListener;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What happens to one player: an entry, a death, a ride. */
abstract class PlayerScenes extends HighFiveServerTest {
    private static final int GREEN_LURE = 6_519;

    private static final int WIND_WALK = 1_204;

    /** A character that has left the game and come back is another object with the same number. */
    @Nested
    class BackInTheGame {
        private static final int HIGH_PRIEST = 22_163;
        private static final int POISON = 129;
        private static final int SHIELD_OF_FAITH = 528;

        @Test
        void monster_shouldGoForTheCharacterThatIsInTheGame_andCountWhatItsPoisonStillDoes() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.DUELIST, 80, 0);
                    final Monster monster = fight.monster("monster", HIGH_PRIEST, 30);
                    monster.disableCoreAI(true);
                    // Past the chance to land.
                    final Skill poison = SkillData.getInstance().getSkill(POISON, 1);
                    final BuffInfo bite = new BuffInfo(hero, monster, poison);
                    poison.applyEffectScope(EffectScope.GENERAL, bite, false, true);
                    monster.getEffectList().add(bite);
                    assertThat(monster.isAffectedBySkill(POISON)).isTrue();
                    monster.addDamageHate(hero, 1_000, 1_000);
                    fight.reenter("hero", StatScenario::saved);
                });
                fight.act(() -> {
                    final Monster monster = fight.creature("monster");
                    assertThat(monster.getMainDamageDealer())
                            .as("before it strikes again")
                            .isSameAs(fight.creature("hero"));
                    monster.addDamageHate(fight.creature("hero"), 10, 10);
                });

                fight.play(Duration.ofSeconds(12));

                fight.act(() -> {
                    final Monster monster = fight.creature("monster");
                    final Player hero = fight.creature("hero");
                    assertThat(monster.getAggroInfo(hero).getDamage())
                            .as("the poison goes on")
                            .isGreaterThan(1_010);
                    assertThat(monster.getMostHated()).isSameAs(hero);
                    assertThat(monster.getMainDamageDealer()).isSameAs(hero);
                });
            }));
        }

        @Test
        void strike_shouldHurtWhoWasUnderAShield_whenTheOneWhoGaveItHasComeBack() {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.DUELIST, 80, 0);
                    final Player knight = fight.player("knight", PlayerClass.PHOENIX_KNIGHT, 80, 20);
                    fight.monster("monster", HIGH_PRIEST, 30).disableCoreAI(true);
                    party(hero, knight);
                    SkillData.getInstance().getSkill(SHIELD_OF_FAITH, 1).applyEffects(knight, hero);
                    assertThat(hero.getTransferingDamageTo()).isSameAs(knight);
                    knight.leaveParty();
                    party(hero, fight.reenter("knight", StatScenario::saved));
                });

                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    assertThat(hero.isAffectedBySkill(SHIELD_OF_FAITH)).isTrue();
                    final double before = hero.getCurrentHp();

                    Damage.strike(hero, 500, fight.creature("monster"), null);

                    assertThat(before - hero.getCurrentHp()).isEqualTo(500);
                });
            }));
        }

        private static void party(Player leader, Player member) {
            if (leader.getParty() == null) {
                leader.setParty(new Party(leader, PartyDistributionType.FINDERS_KEEPERS));
            }
            member.joinParty(leader.getParty());
        }
    }

    /** What of a character comes back with the next login, and what keeps them from leaving. */
    @Nested
    @Order(3)
    class ComingBack {
        private void played(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1));
                fight.play(Duration.ofSeconds(1));
                scene.accept(fight);
            }));
        }

        private static Faction storedFaction(RecordedFight fight) {
            final Faction[] faction = new Faction[1];
            fight.act(() ->
                    faction[0] = fight.<Player>creature("hero").characterRow().faction());
            return faction[0];
        }

        private static boolean mayLeave(RecordedFight fight) {
            final boolean[] may = new boolean[1];
            fight.act(() -> may[0] = fight.<Player>creature("hero").canLogout());
            return may[0];
        }

        /** What is worn and the effects raise the maximums on the way in, and the values with them or not. */
        @Test
        void vitals_shouldBeThoseOfTheLogout_howeverTheyChangeOnTheWayIn() {
            played(fight -> {
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    Health.setHp(hero, 500);
                    Health.setMp(hero, 200);
                    Health.setCp(hero, 100);
                });
                fight.act(() -> {
                    fight.reenter("hero", StatScenario::saved);
                    final Player hero = fight.creature("hero");
                    Health.setHp(hero, 1);
                    Health.setMp(hero, 1);
                    Health.setCp(hero, 1);
                    hero.onPlayerEnter();
                });

                fight.play(Duration.ofMillis(400));

                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    assertThat(hero.getCurrentHp()).isBetween(499.0, 550.0);
                    assertThat(hero.getCurrentMp()).isBetween(199.0, 230.0);
                    assertThat(hero.getCurrentCp()).isBetween(99.0, 150.0);
                });
            });
        }

        @Test
        void faction_shouldBeStoredAndComeBack() {
            played(fight -> {
                assertThat(storedFaction(fight)).isNull();

                fight.act(() -> FactionSides.join(fight.creature("hero"), Faction.GOOD));
                assertThat(storedFaction(fight)).isEqualTo(Faction.GOOD);

                fight.act(() -> FactionSides.join(fight.creature("hero"), Faction.EVIL));
                fight.act(() -> fight.reenter("hero", StatScenario::saved));
                assertThat(storedFaction(fight)).isEqualTo(Faction.EVIL);
            });
        }

        @Test
        void eventPlayer_shouldStay_untilTheEventLetsThemGo() {
            played(fight -> {
                assertThat(mayLeave(fight)).isTrue();

                fight.act(() -> EventPlayers.register(fight.creature("hero")));
                assertThat(mayLeave(fight)).as("registered").isFalse();

                fight.act(() -> EventPlayers.enter(fight.creature("hero")));
                assertThat(mayLeave(fight)).as("on the event").isFalse();

                fight.act(() -> EventPlayers.leave(fight.creature("hero")));
                assertThat(mayLeave(fight)).isTrue();
            });
        }
    }

    /** What listens to a death comes to its end also when the killer dies in the same pass. */
    @Nested
    @Order(3)
    class Deaths {
        private static final int LONG_SWORD = 2;
        private static final int DEATH_PENALTY = 5_076;

        @Test
        void doDie_shouldReelTheLinesIn_whenTwoFishingPlayersKillEachOther() {
            killEachOther(
                    (first, second) -> List.of(first, second).forEach(player -> {
                        final Item lure =
                                player.getInventory().addItem(ItemProcessType.REWARD, GREEN_LURE, 1, player, null);
                        Angling.cast(player, lure, new Location(200, 1, 0), false);
                        assertThat(Angling.isFishing(player)).isTrue();
                    }),
                    (first, second) -> assertThat(List.of(first, second))
                            .noneMatch(Angling::isFishing)
                            .noneMatch(Creature::isImmobilized));
        }

        @Test
        void doDie_shouldGivePointsAndRespawn_whenTwoPlayersOfKrateisCubeKillEachOther() {
            final KrateiArena arena = mock(KrateiArena.class);

            killEachOther(
                    (first, second) -> {
                        KrateiCube.enter(first, arena);
                        KrateiCube.enter(second, arena);
                    },
                    (first, second) -> {
                        verify(arena).setRespawnTask(first);
                        verify(arena).setRespawnTask(second);
                        verify(arena).addPoints(first, true);
                        verify(arena).addPoints(second, true);
                    });
        }

        @Test
        void doDie_shouldTellBothTeams_whenTwoPlayersOfTheUndergroundColiseumKillEachOther() {
            final UCTeam teamOfTheFirst = mock(UCTeam.class);
            final UCTeam teamOfTheSecond = mock(UCTeam.class);

            killEachOther(
                    (first, second) -> {
                        first.setParty(partyOf(teamOfTheFirst));
                        second.setParty(partyOf(teamOfTheSecond));
                    },
                    (first, second) -> {
                        verify(teamOfTheFirst).onKill(first, second);
                        verify(teamOfTheSecond).onKill(second, first);
                        first.setParty(null);
                        second.setParty(null);
                    });
        }

        @Test
        void doDie_shouldAnnounceTheDeathOnceAndWithTheEffectsStillOn_whenAPlayerIsKilledTwice() {
            final List<Boolean> hadTheBuff = new ArrayList<>();
            final ApplicationListener<PayloadApplicationEvent<CreatureDied>> listener = new ApplicationListener<>() {
                @Override
                public void onApplicationEvent(PayloadApplicationEvent<CreatureDied> event) {
                    final Creature dead = event.getPayload().creature();
                    hadTheBuff.add(dead.isDead() && dead.isAffectedBySkill(WIND_WALK));
                }
            };
            context.addApplicationListener(listener);
            try {
                killEachOther(
                        (first, second) ->
                                SkillData.getInstance().getSkill(WIND_WALK, 1).applyEffects(first, first),
                        (first, second) -> {
                            first.doDie(second);
                            assertThat(first.isAffectedBySkill(WIND_WALK)).isFalse();
                        });
            } finally {
                context.removeApplicationListener(listener);
            }

            assertThat(hadTheBuff).containsExactly(true, false);
        }

        @Test
        void onTeleported_shouldRaiseThePlayer_whenItWasResurrectedOnTheWay() {
            moveTheDead(player -> {
                player.doRevive();
                assertThat(player.isDead()).isTrue();

                player.onTeleported();
                assertThat(player.isDead()).isFalse();
            });
        }

        @Test
        void onTeleported_shouldShowTheWindowOfTheDeathAgain_whenThePlayerIsStillDead() {
            assertThat(moveTheDead(Player::onTeleported)).anyMatch(line -> line.contains("moved gets 00<moved>01"));
        }

        @Test
        void doDie_shouldForgetTheExperienceOfAnEarlierDeath_whenNobodyKilledThePlayer() {
            onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player player = fight.player("dead", PlayerClass.WARRIOR, 1);
                        LostExp.load(player, player.getExp() + 1_000);

                        player.doDie(null);

                        assertThat(LostExp.of(player)).isZero();
                    })));
        }

        @Test
        void doRevive_shouldGiveBackTheExperience_toWhoeverRefusesThatOfKills() {
            onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player player = fight.player("dead", PlayerClass.WARRIOR, 1);
                        final long before = player.getExp();
                        final long sp = player.getSp();
                        ExperienceSwitch.turnOff(player);

                        player.addExpAndSp(1_000, 10);
                        assertThat(List.of(player.getExp(), player.getSp())).containsExactly(before, sp + 10);

                        player.doDie(null);
                        LostExp.load(player, before + 1_000);
                        player.doRevive(100);
                        assertThat(player.getExp()).isEqualTo(before + 1_000);
                    })));
        }

        /** Souls are counted from what is earned, and who refuses experience refuses that and nothing else. */
        @Test
        void experience_shouldBeEarnedByKillsAndRewards_notByGmsAndResurrections() {
            final Map<String, Consumer<Player>> ways = new LinkedHashMap<>();
            ways.put("a kill or a contest", player -> player.addExpAndSp(1_000, 0, true));
            ways.put("a quest", player -> Quest.addExpAndSp(player, 1_000, 0));
            ways.put("a GM adds experience", player -> command(player, "admin_add_exp_sp 1000 0"));
            ways.put("a GM sets the level", player -> command(player, "admin_set_level " + (player.getLevel() + 1)));
            ways.put("a resurrection", player -> {
                LostExp.load(player, player.getExp() + 1_000);
                LostExp.giveBack(player, 100);
            });
            final List<String> earned = new ArrayList<>();
            final List<String> refused = new ArrayList<>();

            onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player player = fight.player("hunter", PlayerClass.WARRIOR, 1);
                        ExperienceSwitch.turnOff(player);
                        ways.forEach((way, give) -> {
                            final AbstractEventListener listener = new ConsumerEventListener(
                                    player,
                                    EventType.ON_PLAYER_EXP_EARNED,
                                    (OnPlayerExpEarned event) -> earned.add(way),
                                    this);
                            player.addListener(listener);
                            final long before = player.getExp();
                            give.accept(player);
                            player.removeListener(listener);
                            if (player.getExp() == before) {
                                refused.add(way);
                            }
                        });
                    })));

            assertThat(earned).containsExactly("a kill or a contest", "a quest");
            assertThat(refused).isEqualTo(earned);
        }

        /** The target of the command is the GM itself. */
        private static void command(Player player, String command) {
            player.setTarget(player);
            AdminCommandHandler.getInstance()
                    .getHandler(command.substring(0, command.indexOf(' ')))
                    .onCommand(command, player);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void soulEating_shouldTakeASoulForEveryKill_whetherTheExperienceIsRefusedOrNot(boolean refused) {
            final int souls = onLoop(() -> {
                final AtomicInteger held = new AtomicInteger();
                RecordedFight.stage(
                        context,
                        StatScenario::player,
                        1,
                        fight -> fight.act(() -> {
                            final Player player = fight.player("hunter", PlayerClass.TROOPER, 1);
                            Skills.add(
                                    player,
                                    SkillSource.LEARNED,
                                    SkillData.getInstance().getSkill(467, 1));
                            if (refused) {
                                ExperienceSwitch.turnOff(player);
                            }
                            player.addExpAndSp(1_000, 0, true);
                            player.addExpAndSp(1_000, 0, true);
                            held.set(Souls.of(player));
                        }));
                return held.get();
            });

            assertThat(souls).isEqualTo(2);
        }

        /** The penalty of the death would take it. */
        @Test
        void doDie_shouldFirstGiveWhatAnEarlierKillHasBrought() {
            final List<Boolean> deadWhenPaid = new ArrayList<>();
            onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player player = fight.player("dead", PlayerClass.WARRIOR, 1);
                        final AtomicLong nanos = new AtomicLong();
                        final MassWork previous = MassWork.swap(new MassWork(() -> nanos.addAndGet(1_000_000_000)));
                        try {
                            MassWork.run(MassWork.Kind.LOOT, () -> {});
                            MassWork.run(MassWork.Kind.LOOT, player, () -> deadWhenPaid.add(player.isDead()));

                            player.doDie(null);
                        } finally {
                            MassWork.swap(previous);
                        }
                    })));

            assertThat(deadWhenPaid).containsExactly(false);
        }

        /** What falls and the penalty are reckoned from the karma the player had, so the karma goes last. */
        @Test
        void doDie_shouldTakeItsStepsInTheirOrder() {
            final List<String> steps = new ArrayList<>();
            final Player[] dying = new Player[1];
            final ApplicationListener<PayloadApplicationEvent<CreatureDied>> marked = new ApplicationListener<>() {
                @Override
                public void onApplicationEvent(PayloadApplicationEvent<CreatureDied> event) {
                    if (event.getPayload().creature() == dying[0]) {
                        steps.add("marked dead: " + costsOf(dying[0]));
                    }
                }
            };
            context.addApplicationListener(marked);
            try {
                onLoop(() -> RecordedFight.stage(
                        context,
                        StatScenario::player,
                        1,
                        fight -> KarmaDeath.sure(() -> fight.act(() -> {
                            final Player dead = fight.player("dead", PlayerClass.WARRIOR, 1);
                            final Player killer = fight.player("killer", PlayerClass.WARRIOR, 20);
                            dying[0] = dead;
                            KarmaDeath.prepare(dead);
                            fight.give(dead, LONG_SWORD, 1);
                            SkillData.getInstance().getSkill(WIND_WALK, 1).applyEffects(dead, dead);
                            dead.addListener(new ConsumerEventListener(
                                    dead,
                                    EventType.ON_CREATURE_DEATH,
                                    (OnCreatureDeath _) -> steps.add("scripts: " + costsOf(dead)),
                                    this));
                            final AtomicLong nanos = new AtomicLong();
                            final MassWork previous = MassWork.swap(new MassWork(() -> nanos.addAndGet(1_000_000_000)));
                            try {
                                MassWork.run(MassWork.Kind.LOOT, () -> {});
                                MassWork.run(
                                        MassWork.Kind.LOOT,
                                        dead,
                                        () -> steps.add("what was due to it: " + costsOf(dead)));

                                dead.doDie(killer);
                            } finally {
                                MassWork.swap(previous);
                            }
                            steps.add("over: " + costsOf(dead));
                        }))));
            } finally {
                context.removeApplicationListener(marked);
            }

            assertThat(steps)
                    .containsExactly(
                            "what was due to it: alive, buff on, sword held, experience whole, karma 150, penalty 0",
                            "scripts: alive, buff on, sword held, experience whole, karma 150, penalty 0",
                            "marked dead: dead, buff on, sword held, experience whole, karma 150, penalty 0",
                            "over: dead, buff off, sword lost, experience less, karma 0, penalty 1");
        }

        /** A clan without reputation has none to give to the other, but the loser still pays. */
        @ParameterizedTest(name = "at war {0}, reputation of the loser {1}: given {2}, taken {3}")
        @CsvSource({"true, 100, true, true", "true, 0, false, true", "false, 100, false, false"})
        void doDie_shouldCostTheClanReputation_whenItIsAtWarWithThatOfTheKiller(
                boolean atWar, int reputation, boolean given, boolean taken) {
            onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player dead = fight.player("dead", PlayerClass.WARRIOR, 1);
                        final Player killer = fight.player("killer", PlayerClass.WARRIOR, 20);
                        final Clan loser = clanOf(dead, 1_001, reputation);
                        final Clan winner = clanOf(killer, 1_002, 100);
                        when(loser.isAtWarWith(1_002)).thenReturn(atWar);
                        when(winner.isAtWarWith(1_001)).thenReturn(atWar);
                        final UUID idOfTheLoser =
                                joinsItsSave(doAnswer -> doAnswer.when(loser).takeReputationScore(anyInt()));
                        final UUID idOfTheWinner =
                                joinsItsSave(doAnswer -> doAnswer.when(winner).addReputationScore(anyInt()));
                        try {
                            dead.doDie(killer);
                        } finally {
                            dead.setClan(null);
                            killer.setClan(null);
                            // Out of a clan that is only a mock, so nobody else says it.
                            RelationUpdates.changedBothWays(dead);
                            RelationUpdates.changedBothWays(killer);
                        }

                        verify(winner, times(given ? 1 : 0))
                                .addReputationScore(
                                        GameSettings.CLAN.get().reputation().kill());
                        verify(loser, times(taken ? 1 : 0))
                                .takeReputationScore(
                                        GameSettings.CLAN.get().reputation().kill());
                        // The players keep saves of their own, or a siege would tie everybody in it together.
                        assertThat(Stream.of(
                                                idOfTheLoser,
                                                idOfTheWinner,
                                                dead.getCharacterId(),
                                                killer.getCharacterId())
                                        .filter(WorldPartition.writeBehind()::isLinked))
                                .isEqualTo(given && taken ? List.of(idOfTheLoser, idOfTheWinner) : List.of());
                    })));
        }

        /** As a clan does with each change of its reputation. */
        private static UUID joinsItsSave(Consumer<Stubber> change) {
            final UUID id = EntityIds.next();
            change.accept(doAnswer(_ -> {
                WorldPartition.writeBehind().join(id);
                return null;
            }));
            return id;
        }

        static Clan clanOf(Player member, int handle, int reputation) {
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(handle);
            when(clan.getName()).thenReturn("Clan" + handle);
            when(clan.isMember(member.getObjectId())).thenReturn(true);
            when(clan.getReputationScore()).thenReturn(reputation);
            member.setClan(clan);
            return clan;
        }

        private static String costsOf(Player player) {
            return "%s, buff %s, sword %s, experience %s, karma %d, penalty %d"
                    .formatted(
                            player.isDead() ? "dead" : "alive",
                            player.isAffectedBySkill(WIND_WALK) ? "on" : "off",
                            player.getInventory().getItemByItemId(LONG_SWORD) == null ? "lost" : "held",
                            player.getExp() == KarmaDeath.expBefore(player) ? "whole" : "less",
                            Karma.of(player),
                            player.getSkillLevel(DEATH_PENALTY));
        }

        /** Returns what the client gets from the arrival on. */
        private List<String> moveTheDead(Consumer<Player> onTheWay) {
            return onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player player = fight.player("moved", PlayerClass.WARRIOR, 1);
                    player.doDie(null);
                    player.teleToLocation(200, 1, 0);
                });
                fight.record();
                fight.act(() -> onTheWay.accept(fight.creature("moved")));
            }));
        }

        private static Party partyOf(UCTeam team) {
            final Party party = mock(Party.class);
            when(party.getUCState()).thenReturn(team);
            return party;
        }

        private void killEachOther(BiConsumer<Player, Player> before, BiConsumer<Player, Player> after) {
            onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Player first = fight.player("first", PlayerClass.WARRIOR, 1);
                        final Player second = fight.player("second", PlayerClass.WARRIOR, 20);
                        before.accept(first, second);
                        first.doDie(second);
                        second.doDie(first);
                        assertThat(List.of(first, second)).allMatch(Creature::isDead);
                        after.accept(first, second);
                    })));
        }
    }

    /** The server remembers over a logout who is in a dungeon of the Seven Signs, and lets nobody without a cabal wake up in it. */
    @Nested
    @Order(3)
    class DungeonOfTheSevenSigns {
        private static final int ZIGGURAT_AT_THE_GATE = 31_095;
        private static final int ZIGGURAT_INSIDE = 31_103;

        private void withAGuest(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final boolean open = FeatureConfig.ALT_SEVENSIGNS_OPEN_NECROPOLIS;
                FeatureConfig.ALT_SEVENSIGNS_OPEN_NECROPOLIS = true;
                try {
                    fight.act(() -> fight.player("guest", PlayerClass.WARRIOR, 1));
                    fight.record();
                    scene.accept(fight);
                } finally {
                    FeatureConfig.ALT_SEVENSIGNS_OPEN_NECROPOLIS = open;
                }
            }));
        }

        private static void ask(RecordedFight fight, int ziggurat, String command) {
            fight.act(() -> {
                final Player guest = fight.creature("guest");
                new DungeonGatekeeper(NpcData.getInstance().getTemplate(ziggurat)).onBypassFeedback(guest, command);
                guest.onTeleported();
            });
        }

        private static boolean isSentToTownAtLogin(RecordedFight fight) {
            fight.act(() -> {
                fight.<Player>creature("guest").stopAllTasks();
                EntryPlace.leaveWhatHasClosedSince(fight.reenter("guest", StatScenario::saved));
            });
            return fight.read("guest", "You have been teleported to the nearest town");
        }

        @Test
        void guest_shouldBeSentToTown_whenTheyComeBackIntoTheDungeon() {
            withAGuest(fight -> {
                ask(fight, ZIGGURAT_AT_THE_GATE, "necro 0");

                assertThat(isSentToTownAtLogin(fight)).isTrue();
            });
        }

        @Test
        void guest_shouldStay_whenTheyHaveLeftTheDungeonBefore() {
            withAGuest(fight -> {
                ask(fight, ZIGGURAT_AT_THE_GATE, "necro 0");
                ask(fight, ZIGGURAT_INSIDE, "exit 0");

                assertThat(isSentToTownAtLogin(fight)).isFalse();
            });
        }
    }

    /** Whoever logs in inside a residence of somebody else comes into the game in the town of that place. */
    @Nested
    @Order(3)
    class EntryPlaces {
        private static final int GIRAN = 3;
        private static final int SEED_OF_DESTRUCTION = 60_009;
        private static final int SEED_OF_INFINITY = 60_010;
        /** The template of the Last Imperial Tomb. */
        private static final int TOMB = 136;

        @Test
        void town_shouldLieOutsideEveryResidence_forWhoeverIsSentOutOfOne() {
            final List<String> sentIntoAnother = onLoop(() -> {
                final Player player = StatScenario.player(PlayerClass.DUELIST, 80);
                final List<ResidenceZone> residences = Stream.of(
                                CastleZone.class, FortZone.class, ClanHallZone.class, SiegableHallZone.class)
                        .flatMap(type -> ZoneManager.getInstance().getAllZones(type).stream())
                        .map(ResidenceZone.class::cast)
                        .toList();
                assertThat(residences).hasSizeGreaterThan(70);
                final List<String> wrong = new ArrayList<>();
                for (ResidenceZone residence : residences) {
                    final Location inside = residence.getZone().getRandomPoint();
                    player.setXYZ(inside.getX(), inside.getY(), inside.getZ());
                    final Location town = MapRegionData.getInstance().getTeleToLocation(player, TeleportWhereType.TOWN);
                    if (ZoneManager.getInstance().getZones(town).stream().anyMatch(ResidenceZone.class::isInstance)) {
                        wrong.add(residence.getName() + " to " + town);
                    }
                }
                return wrong;
            });

            assertThat(sentIntoAnother).isEmpty();
        }

        /** A teleport right after the entry has the client load a second place while it loads the first one. */
        @Test
        void entry_shouldTeleportNobody_whereverTheCharacterWasSaved() {
            final Set<String> closed = onLoop(() -> {
                final ZoneManager all = ZoneManager.getInstance();
                final List<ZoneType> zones = Stream.concat(
                                Stream.of(NoRestartZone.class, BossZone.class, JailZone.class)
                                        .flatMap(type -> all.getAllZones(type).stream())
                                        .map(ZoneType.class::cast),
                                Stream.of(SEED_OF_DESTRUCTION, SEED_OF_INFINITY).map(all::getZoneById))
                        .toList();
                final Map<String, Location> places = new LinkedHashMap<>();
                zones.forEach(zone -> places.put(
                        zone.getClass().getSimpleName() + " " + zone.getId(),
                        zone.getZone().getRandomPoint()));
                places.put(
                        "rift",
                        DimensionalRiftManager.getInstance()
                                .getRoom((byte) 1, (byte) 1)
                                .getTeleportCoorinates());
                final Set<String> moved = new HashSet<>();
                final List<String> teleported = new ArrayList<>();
                for (Map.Entry<String, Location> place : places.entrySet()) {
                    final Player player = StatScenario.player(PlayerClass.DUELIST, 80);
                    PlayTimes.startWith(player, 0, Instant.EPOCH);
                    final Location saved = place.getValue();
                    player.setXYZ(saved.getX(), saved.getY(), saved.getZ());

                    EntryPlace.settle(player);
                    if ((player.getX() != saved.getX()) || (player.getY() != saved.getY())) {
                        moved.add(place.getKey().split(" ")[0]);
                    }
                    player.setOnline(true);
                    // Not into the world: that wakes the monsters around for the scenes of others.
                    final List<ZoneType> entered = all.getZones(player.getX(), player.getY(), player.getZ());
                    entered.forEach(zone -> zone.revalidateInZone(player));
                    EntryPlace.leaveWhatHasClosedSince(player);

                    if (player.isTeleporting()) {
                        teleported.add(place.getKey() + " at " + saved);
                    }
                    entered.forEach(zone -> zone.removeCharacter(player));
                    player.setOnline(false);
                }
                assertThat(teleported).isEmpty();
                return moved;
            });

            assertThat(closed)
                    .as("kinds of places that were closed")
                    .contains("NoRestartZone", "BossZone", "JailZone", "rift");
        }

        /** Left alive, closed meanwhile, and gone with the server: only the first one is there to come back to. */
        @Test
        void entry_shouldBringThePlayerBack_onlyIntoAnInstanceThatLives() {
            final Location inside = new Location(-87_780, -147_400, -9_100);
            final List<Supplier<Player>> saves = new ArrayList<>();
            final Instance instance = onLoop(() -> {
                final Instance made = InstanceManager.getInstance().createDynamicInstance(TOMB);
                final Player player = StatScenario.player("diver", PlayerClass.DUELIST, 80);
                player.setInstanceId(made.getId());
                player.setXYZ(inside.getX(), inside.getY(), inside.getZ());
                player.setOnline(true);
                saves.add(StatScenario.saved(player));
                player.leaveWorld();
                saves.add(StatScenario.saved(player));

                final Player back = saves.getLast().get();
                assertThat(placeOf(back)).as("stored").isEqualTo(placeOf(made.getExitLoc()));
                EntryPlace.settle(back);
                assertThat(placeOf(back)).as("back inside").isEqualTo(placeOf(inside));
                final CharacterEntity row = back.characterRow();
                assertThat(List.of(row.x(), row.y(), row.z()))
                        .as("stored while the client loads")
                        .isEqualTo(placeOf(made.getExitLoc()));
                InstanceManager.getInstance().destroyInstance(made.getId());
                return made;
            });
            await().until(() -> onLoop(() -> InstanceManager.getInstance().getInstance(instance.getId()) == null));

            for (Supplier<Player> save : saves) {
                onLoop(() -> {
                    final Player late = save.get();
                    EntryPlace.settle(late);
                    assertThat(placeOf(late)).isEqualTo(placeOf(instance.getExitLoc()));
                    return null;
                });
            }
        }

        /** A game master has called it while it was away: what is stored counts, not the place it left. */
        @Test
        void entry_shouldLeaveThePlayerWhereItWasCalledTo_whenItsInstanceHasForgottenIt() {
            onLoop(() -> {
                final Instance made = InstanceManager.getInstance().createDynamicInstance(TOMB);
                final Player player = StatScenario.player("called", PlayerClass.DUELIST, 80);
                player.setInstanceId(made.getId());
                player.setOnline(true);
                player.setXYZ(-87_780, -147_400, -9_100);
                player.leaveWorld();
                final Player back = StatScenario.saved(player).get();
                final Location called = new Location(83_400, 148_600, -3_400);
                back.setXYZ(called.getX(), called.getY(), called.getZ());

                InstanceManager.getInstance().forgetPlayer(player.getObjectId());
                EntryPlace.settle(back);

                assertThat(placeOf(back)).isEqualTo(placeOf(called));
                assertThat(InstanceManager.getInstance().findByPlayer(player.getObjectId()))
                        .as("the instance it enters")
                        .isNull();
                InstanceManager.getInstance().destroyInstance(made.getId());
                return null;
            });
        }

        private static List<Integer> placeOf(ILocational place) {
            return List.of(place.getX(), place.getY(), place.getZ());
        }

        /** The one place where a logout and a crash could differ: what is saved is where the player stands. */
        @Test
        void leaveWorld_shouldSaveWhatACrashWouldLeave_onTheFieldOfACastle() {
            onLoop(() -> {
                final SiegeZone field =
                        CastleManager.getInstance().getCastleById(GIRAN).getZone();
                final Player player = StatScenario.player(PlayerClass.DUELIST, 80);
                final Location place = field.getZone().getRandomPoint();
                player.setOnline(true);
                player.spawnMe(place.getX(), place.getY(), place.getZ());
                assertThat(field.isCharacterInZone(player))
                        .as("is on the field")
                        .isTrue();
                final CharacterEntity afterACrash = player.characterRow();

                player.leaveWorld();

                final CharacterEntity saved = player.characterRow();
                assertThat(List.of(saved.x(), saved.y(), saved.z()))
                        .isEqualTo(List.of(afterACrash.x(), afterACrash.y(), afterACrash.z()));
                return null;
            });
        }
    }

    /** Who is a murderer, who has won a fight, and who may be attacked by everybody after a blow. */
    @Nested
    @Order(3)
    class FightsOfPlayers {
        private static final int ONE_DUEL = 1;
        private static final int ANOTHER_DUEL = 2;
        private static final int BOT_PENALTY = 6_040;

        /** One fight: the first deals the blow. The words say what is unusual about the two. */
        private static final class Pair {
            private final Player first;
            private final Player second;

            private Pair(RecordedFight fight, String words) {
                first = fight.player("first", PlayerClass.WARRIOR, 1);
                second = fight.player("second", PlayerClass.WARRIOR, 20);
                for (String word : words.split(", ")) {
                    prepare(word);
                }
            }

            private void prepare(String word) {
                switch (word) {
                    case "nothing" -> {}
                    case "second flagged" -> PvpFlag.set(second, 1);
                    case "second with karma" -> Karma.set(second, 500);
                    case "first with karma" -> Karma.set(first, 500);
                    case "first in an arena" -> first.setInsideZone(ZoneId.PVP, true);
                    case "second in an arena" -> second.setInsideZone(ZoneId.PVP, true);
                    case "first in a siege" -> first.setInsideZone(ZoneId.SIEGE, true);
                    case "second in a siege" -> second.setInsideZone(ZoneId.SIEGE, true);
                    case "first in a duel" -> Duels.begin(first, ONE_DUEL);
                    case "second in the same duel" -> Duels.begin(second, ONE_DUEL);
                    case "second in another duel" -> Duels.begin(second, ANOTHER_DUEL);
                    case "war of the first" -> war(true, false);
                    case "war of the second" -> war(false, true);
                    case "war of both" -> war(true, true);
                    default -> Kills.setMurders(first, Integer.parseInt(word.replace(" murders before", "")));
                }
            }

            private void war(boolean ofTheFirst, boolean ofTheSecond) {
                final Clan one = Deaths.clanOf(first, 1_001, 0);
                final Clan other = Deaths.clanOf(second, 1_002, 0);
                when(one.isAtWarWith(1_002)).thenReturn(ofTheFirst);
                when(other.isAtWarWith(1_001)).thenReturn(ofTheSecond);
            }

            private void leave() {
                Duels.end(first, ONE_DUEL);
                Duels.end(second, ONE_DUEL);
                Duels.end(second, ANOTHER_DUEL);
                for (Player player : List.of(first, second)) {
                    if (player.getClan() != null) {
                        player.setClan(null);
                        // Out of a clan that is only a mock, so nobody else says it.
                        RelationUpdates.changedBothWays(player);
                    }
                }
            }
        }

        private String after(String words, Function<Pair, String> deed) {
            final AtomicReference<String> result = new AtomicReference<>();
            onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> fight.act(() -> {
                        final Pair pair = new Pair(fight, words);
                        try {
                            result.set(deed.apply(pair));
                        } finally {
                            pair.leave();
                        }
                    })));
            return result.get();
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource(delimiter = '|', textBlock = """
                nothing                                          | 0 won, 1 murders, karma 720
                10 murders before                                | 0 won, 11 murders, karma 4320
                98 murders before                                | 0 won, 99 murders, karma 36000
                99 murders before                                | 0 won, 100 murders, karma 36090
                180 murders before                               | 0 won, 181 murders, karma 43200
                second flagged                                   | 1 won, 0 murders, karma 0
                second with karma                                | 0 won, 0 murders, karma 0
                second flagged, second with karma                | 0 won, 0 murders, karma 0
                first with karma                                 | 0 won, 1 murders, karma 1220
                first with karma, second flagged                 | 0 won, 0 murders, karma 500
                first in an arena                                | 0 won, 0 murders, karma 0
                second in an arena                               | 0 won, 0 murders, karma 0
                first in a siege, second in a siege              | 0 won, 0 murders, karma 0
                first in a siege                                 | 0 won, 1 murders, karma 720
                second in a siege                                | 0 won, 1 murders, karma 720
                war of both                                      | 1 won, 0 murders, karma 0
                war of both, second flagged                      | 1 won, 0 murders, karma 0
                war of the first                                 | 0 won, 1 murders, karma 720
                war of the second                                | 0 won, 1 murders, karma 720
                first in a duel, second in the same duel         | 0 won, 0 murders, karma 0
                first in a duel, second in another duel          | 0 won, 1 murders, karma 720
                first in a duel                                  | 0 won, 1 murders, karma 720
                """)
        void kill_shouldCountAsAFightOrAsAMurder(String words, String expected) {
            assertThat(after(words, pair -> {
                        pair.second.doDie(pair.first);
                        return "%d won, %d murders, karma %d"
                                .formatted(Kills.won(pair.first), Kills.murders(pair.first), Karma.of(pair.first));
                    }))
                    .isEqualTo(expected);
        }

        /** The more, the lower the level; what a little experience is worth rounds to nothing. */
        @ParameterizedTest(name = "{0} experience, {1}: {2} left")
        @CsvSource({
            "10000, first with karma, 475",
            "100, first with karma, 500",
            "10000000, first with karma, 0",
            "10000, 'first with karma, first in an arena', 500",
            "10000, nothing, 0"
        })
        void experience_shouldWorkKarmaOff(long exp, String words, String left) {
            assertThat(after(words, pair -> {
                        pair.first.getStat().addExp(exp);
                        return Integer.toString(Karma.of(pair.first));
                    }))
                    .isEqualTo(left);
        }

        /** Seconds, 0 for no flag. */
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource(delimiter = '|', textBlock = """
                nothing                                          | 120
                second flagged                                   | 60
                second with karma                                | 0
                first with karma, second flagged                 | 120
                first in an arena, second in an arena            | 0
                first in an arena                                | 120
                second in an arena                               | 120
                first in a siege, second in a siege              | 120
                war of both                                      | 120
                first in a duel, second in the same duel         | 0
                first in a duel, second in another duel          | 120
                """)
        void blow_shouldFlagWhoDealsIt(String words, long seconds) {
            assertThat(after(words, pair -> {
                        PvpFlag.raiseAgainst(pair.first, pair.second);
                        return flagOf(pair.first);
                    }))
                    .isEqualTo(Long.toString(seconds));
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource(delimiter = '|', textBlock = """
                second flagged                                           | 120
                second flagged, first in an arena                        | 0
                second flagged, second in an arena                       | 120
                second flagged, first in a duel, second in the same duel | 120
                """)
        void help_shouldFlagWhoGivesIt(String words, long seconds) {
            assertThat(after(words, pair -> {
                        PvpFlag.raise(pair.first);
                        return flagOf(pair.first);
                    }))
                    .isEqualTo(Long.toString(seconds));
        }

        /** The time of the last blow counts, also when it is the shorter one. */
        @Test
        void secondBlow_shouldSetTheTimeAnew() {
            assertThat(after("nothing", pair -> {
                        PvpFlag.raiseAgainst(pair.first, pair.second);
                        PvpFlag.set(pair.second, 1);
                        PvpFlag.raiseAgainst(pair.first, pair.second);
                        return flagOf(pair.first);
                    }))
                    .isEqualTo("60");
        }

        /** Five minutes, whatever blow was dealt before; it goes on through death, and one laid over another is still one. */
        @Test
        void penaltyOfABot_shouldKeepTheFlag_asLongAsItLasts() {
            final List<String> flags = new ArrayList<>();
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final Runnable punish = () -> {
                    final Player player = fight.creature("reported");
                    SkillData.getInstance().getSkill(BOT_PENALTY, 1).applyEffects(player, player);
                };
                fight.act(() -> {
                    final Player player = fight.player("reported", PlayerClass.WARRIOR, 1);
                    PvpFlag.raiseAgainst(player, fight.player("other", PlayerClass.WARRIOR, 20));
                    punish.run();
                });
                fight.play(Duration.ofMinutes(1));
                fight.act(punish);
                fight.play(Duration.ofMinutes(3));
                fight.act(() -> {
                    final Player player = fight.creature("reported");
                    flags.add("after the time of the blow " + PvpFlag.of(player));
                    player.doDie(null);
                });
                fight.play(Duration.ofMinutes(1));
                fight.act(() -> flags.add("dead " + PvpFlag.of(fight.<Player>creature("reported"))));
                fight.play(Duration.ofMinutes(2));
                fight.act(() -> flags.add("after the penalty " + PvpFlag.of(fight.<Player>creature("reported"))));
            }));

            assertThat(flags).containsExactly("after the time of the blow 1", "dead 1", "after the penalty 0");
        }

        private static String flagOf(Player player) {
            return Long.toString(
                    PvpFlag.of(player) == 0 ? 0 : (PvpFlag.until(player) - ClockBridge.gameMillis()) / 1000);
        }
    }

    @Nested
    @Order(3)
    class FirstLogin {
        @Autowired
        LoginWarmUp warmUp;

        @Autowired
        CharacterLoader loader;

        @Autowired
        DataSource database;

        @Autowired
        MeterRegistry meters;

        private Map<String, Integer> held() {
            final Loop loop = WorldPartition.loop();
            return Map.of(
                    "objects",
                    World.getVisibleObjectsCount(),
                    "players",
                    World.getPlayersCount(),
                    "items",
                    LiveItems.size(),
                    "handles",
                    IdManager.getInstance().getAllocatedIdCount(),
                    "aggregates",
                    WorldPartition.writeBehind().aggregates().size(),
                    "in flight",
                    WorldPartition.inFlightAggregates().aggregates().size(),
                    "busy characters",
                    WorldPartition.loadedCharacters().busy().size(),
                    "timers",
                    loop.timers(TimeBase.GAME).size()
                            + loop.timers(TimeBase.WALL).size(),
                    "mass work",
                    meters.get("l2nx.mass.work.waiting").gauges().stream()
                            .mapToInt(waiting -> (int) waiting.value())
                            .sum());
        }

        private List<Integer> rows() {
            final JdbcClient jdbc = JdbcClient.create(database);
            return Stream.of("characters", "items", "character_skills", "account_prime_points", "account_hardware")
                    .map(table -> jdbc.sql("SELECT count(*) FROM game." + table)
                            .query(Integer.class)
                            .single())
                    .toList();
        }

        /** The character does not exist: no player, no save and no later pass may meet it. */
        @Test
        void warmUp_shouldLeaveNothingBehind() {
            final List<Integer> rowsBefore = rows();

            // In one pass, so nothing else changes the numbers meanwhile.
            final List<Map<String, Integer>> actual = onLoop(() -> {
                spendTheShare();
                final Map<String, Integer> before = held();
                assertThat(warmUp.run()).as("went through").isTrue();
                return List.of(before, held());
            });

            assertThat(actual.get(1)).isEqualTo(actual.get(0));
            assertThat(rows()).isEqualTo(rowsBefore);
            assertThat(isKnown("The warm-up of the login")).isFalse();
        }

        /** From now on every piece waits for its turn, as on a machine that is slow. */
        private static void spendTheShare() {
            MassWork.run(MassWork.Kind.FLAG, () -> {
                final long end = System.nanoTime() + Duration.ofMillis(20).toNanos();
                while (System.nanoTime() < end) {
                    Thread.onSpinWait();
                }
            });
        }

        /** With an item of no known template, which gets a handle all the same. */
        @Test
        void rehearse_shouldLeaveNothingBehind_whenItFails() {
            final StoredCharacter sample = StatScenario.stored("Rehearsal", PlayerClass.DUELIST, 80).toBuilder()
                    .inventory(List.of(item(57), item(999_999)))
                    .build();

            final List<Map<String, Integer>> actual = onLoop(() -> {
                final Map<String, Integer> before = held();
                assertThatThrownBy(() -> loader.rehearse(sample, _ -> {
                            throw new IllegalStateException("a window failed");
                        }))
                        .hasMessage("a window failed");
                return List.of(before, held());
            });

            assertThat(actual.get(1)).isEqualTo(actual.get(0));
            assertThat(isKnown("Rehearsal")).isFalse();
        }

        /** The warm-up spends the time of its pass, so what it had left in a queue would wait for a later one. */
        @Test
        void warmUp_shouldLeaveNothingToTheNextPass() {
            final double failedBefore = failures();
            final List<Player> built = new ArrayList<>();
            onLoop(() -> {
                warmUp.run();
                loader.rehearse(StatScenario.stored("Rehearsal", PlayerClass.DUELIST, 80), built::add);
                return null;
            });

            final boolean waits = onLoop(() -> {
                final Player player = built.getFirst();
                return player.getStats().isMarked()
                        || Arrays.stream(ReplicationLane.values())
                                .anyMatch(receivers ->
                                        !player.changedState(receivers).isEmpty());
            });

            assertThat(waits).as("waits in a queue").isFalse();
            assertThat(failures()).as("work of the loop that threw").isEqualTo(failedBefore);
            assertThat(isKnown("Rehearsal")).isFalse();
            assertThat(isKnown("The warm-up of the login")).isFalse();
        }

        private double failures() {
            return meters.get("l2nx.engine.failures").tag("loop", "world").counters().stream()
                    .mapToDouble(Counter::count)
                    .sum();
        }

        // Whoever is found by name can be blocked, invited and written to.
        private boolean isKnown(String name) {
            return onLoop(() -> CharInfoTable.getInstance().doesCharNameExist(name));
        }

        private ItemEntity item(int templateId) {
            return ItemEntity.builder()
                    .id(EntityIds.next())
                    .itemTemplateId(templateId)
                    .count(1)
                    .location(ItemLocation.INVENTORY)
                    .build();
        }
    }

    /** A character that hunts by itself, with its player and without. */
    @Nested
    @Order(3)
    class HuntOfTheCharacter {
        private static final int ATTACK = 2;

        private static boolean aimsAtTheMonster(RecordedFight fight) {
            return fight.<Player>creature("hero").getTarget() == fight.creature("monster");
        }

        /** One scene: the hunts of all players share a timer, which is of the loop it was begun on. */
        @Test
        void character_shouldHuntByItself_untilItIsToldToStop_andGoOnWithoutItsPlayer() {
            final boolean enabled = AutoPlayConfig.ENABLE_AUTO_PLAY;
            final boolean kept = OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS;
            AutoPlayConfig.ENABLE_AUTO_PLAY = true;
            OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS = true;
            try {
                onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 1, fight -> {
                    fight.act(() -> {
                        fight.player("hero", PlayerClass.WARRIOR, 1);
                        Unkillable.begin(fight.monster("monster", 100));
                    });
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        AutoPlayChoices.useOf(hero).addAutoAction(ATTACK);
                        AutoPlayTaskManager.getInstance().startAutoPlay(hero);
                        assertThat(AutoPlayers.isPlaying(hero)).isTrue();
                    });

                    fight.playUntil(() -> aimsAtTheMonster(fight)
                            && fight.<Player>creature("hero").isAttackingNow());

                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        AutoPlayTaskManager.getInstance().stopAutoPlay(hero);
                        assertThat(AutoPlayers.isPlaying(hero)).isFalse();
                        hero.setTarget(null);
                        hero.getAI().setIntentionIdle();
                    });
                    fight.play(Duration.ofSeconds(2));
                    fight.act(() -> assertThat(aimsAtTheMonster(fight)).isFalse());

                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        AutoPlayTaskManager.getInstance().startAutoPlay(hero);
                        assertThat(OfflinePlays.settingRowsOf(hero)).isEmpty();
                        OfflinePlays.leave(hero);
                        assertThat(hero.isInOfflineMode()).isTrue();
                        assertThat(OfflinePlays.settingRowsOf(hero)).hasSize(1);
                    });
                    fight.playUntil(() -> aimsAtTheMonster(fight)
                            && fight.<Player>creature("hero").isAttackingNow());

                    // As its owner does who selects it again.
                    fight.act(() -> OfflinePlays.end(fight.<Player>creature("hero")));
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        assertThat(AutoPlayers.isPlaying(hero)).isFalse();
                        assertThat(OfflinePlays.settingRowsOf(hero)).isEmpty();
                    });
                }));
            } finally {
                AutoPlayConfig.ENABLE_AUTO_PLAY = enabled;
                OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS = kept;
            }
        }
    }

    /** Small things the server knows of a player only while they are in the game. */
    @Nested
    @Order(3)
    class KnownWhileInTheGame {
        private static final int ADVICE_TO_TAKE_A_BREAK = 764;

        private void alone(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1));
                fight.record();
                scene.accept(fight);
            }));
        }

        private static Player hero(RecordedFight fight) {
            return fight.creature("hero");
        }

        private static boolean isTicking(RecordedFight fight, Quest quest, String timer) {
            final boolean[] ticking = new boolean[1];
            fight.act(() -> {
                final QuestTimer found = quest.getQuestTimer(timer, null, hero(fight));
                ticking[0] = (found != null) && found.isActive();
            });
            return ticking[0];
        }

        @Test
        void timerOfAQuest_shouldEnd_whenItsPlayerLeaves() {
            alone(fight -> {
                final Quest[] script = new Quest[1];
                fight.act(() -> {
                    final Quest quest = ScriptManager.getInstance().getScript("Q00192_SevenSignsSeriesOfDoubt");
                    script[0] = quest;
                    quest.startQuestTimer("first", 60_000, null, hero(fight));
                    quest.startQuestTimer("second", 60_000, null, hero(fight), true);
                    quest.startQuestTimer("given up", 60_000, null, hero(fight));
                    quest.cancelQuestTimer("given up", null, hero(fight));
                });
                assertThat(isTicking(fight, script[0], "first")).isTrue();
                assertThat(isTicking(fight, script[0], "second")).isTrue();
                assertThat(isTicking(fight, script[0], "given up")).isFalse();

                fight.act(() -> hero(fight).stopAllTasks());
                assertThat(isTicking(fight, script[0], "first")).isFalse();
                assertThat(isTicking(fight, script[0], "second")).isFalse();
            });
        }

        @Test
        void break_shouldBeAdvised_twoHoursAfterTheEntry_unlessThePlayerHasLeft() {
            final String advice = "62%08x".formatted(Integer.reverseBytes(ADVICE_TO_TAKE_A_BREAK));
            alone(fight -> {
                fight.act(() -> hero(fight).onPlayerEnter());
                fight.skip(Duration.ofMinutes(119));
                assertThat(fight.got("hero", advice)).isFalse();
                fight.skip(Duration.ofMinutes(1));
                assertThat(fight.got("hero", advice)).isTrue();
            });
            alone(fight -> {
                fight.act(() -> hero(fight).onPlayerEnter());
                fight.act(() -> hero(fight).stopAllTimers());
                fight.skip(Duration.ofMinutes(121));
                assertThat(fight.got("hero", advice)).isFalse();
            });
        }

        @Test
        void auction_shouldNotOpenAgain_whileItsWindowAsksForNews() {
            alone(fight -> {
                final Npc auctioneer = mock(Npc.class);
                final ItemAuctionInstance auctions = mock(ItemAuctionInstance.class);
                final ItemAuction auction = mock(ItemAuction.class);
                fight.act(() -> {
                    final ItemView goods = ItemViews.of(fight.give(hero(fight), 57, 1));
                    when(auction.getItem()).thenReturn(goods);
                });
                when(auction.getAuctionState()).thenReturn(ItemAuctionState.CREATED);

                assertThat(opens(fight, auctioneer, auctions)).isTrue();

                when(auctions.getCurrentAuction()).thenReturn(auction);
                askForNews(fight, auctions);
                when(auctions.getCurrentAuction()).thenReturn(null);
                assertThat(opens(fight, auctioneer, auctions)).isFalse();

                fight.skip(Duration.ofSeconds(2));
                assertThat(opens(fight, auctioneer, auctions)).isTrue();
            });
        }

        private static void withAuctions(RecordedFight fight, ItemAuctionInstance auctions, Runnable work) {
            fight.act(() -> {
                try (MockedStatic<ItemAuctionManager> managers = mockStatic(ItemAuctionManager.class)) {
                    final ItemAuctionManager manager = mock(ItemAuctionManager.class);
                    when(manager.getManagerInstance(anyInt())).thenReturn(auctions);
                    managers.when(ItemAuctionManager::getInstance).thenReturn(manager);
                    work.run();
                }
            });
        }

        /** Between two auctions the NPC only says so. */
        private static boolean opens(RecordedFight fight, Npc auctioneer, ItemAuctionInstance auctions) {
            final boolean[] answered = new boolean[1];
            withAuctions(
                    fight,
                    auctions,
                    () -> answered[0] = BypassHandler.getInstance()
                            .getHandler("ItemAuction")
                            .onCommand("ItemAuction show", hero(fight), auctioneer));
            return answered[0];
        }

        @SuppressWarnings("unchecked")
        private void askForNews(RecordedFight fight, ItemAuctionInstance auctions) {
            withAuctions(
                    fight,
                    auctions,
                    () -> ((ContextCommandHandler<Player, ShowItemAuction>)
                                    context.getBean(ShowItemAuction.class.getPackageName() + ".ShowItemAuctionHandler"))
                            .handle(hero(fight), new ShowItemAuction(1)));
        }

        private static void goTo(RecordedFight fight, Location place) {
            fight.act(() -> {
                hero(fight).teleToLocation(place, 0, 0);
                hero(fight).onTeleported();
            });
            fight.play(Duration.ofSeconds(1));
        }

        @Test
        void mapOfHellbound_shouldBeShown_toWhoBringsItThere() {
            final Location hellbound = new Location(-11_272, 236_464, -3_248);
            final Location outside = new Location(-16_555, 209_375, -3_670);
            final List<String> lines = onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                // Nobody else may enter before the island is open.
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1).setAccessLevel(100));
                goTo(fight, hellbound);
                fight.record();
                fight.act(() -> hero(fight).getPort().emit(OwnStateShown.of(hero(fight))));

                goTo(fight, outside);
                fight.act(() -> fight.give(hero(fight), 9_994, 1));
                goTo(fight, hellbound);
                fight.act(() -> hero(fight).getPort().emit(OwnStateShown.of(hero(fight))));
            }));

            final List<String> ownStates = lines.stream()
                    .filter(line -> line.contains(" hero gets 32"))
                    .map(line -> line.substring(line.indexOf(" gets ")))
                    .toList();
            final String before = ownStates.getFirst();
            final String after = ownStates.getLast();
            assertThat(after).hasSameSizeAs(before);
            assertThat(IntStream.range(0, before.length())
                            .filter(at -> before.charAt(at) != after.charAt(at))
                            .mapToObj(at -> before.charAt(at) + " to " + after.charAt(at)))
                    .containsExactly("0 to 1");
        }
    }

    /** What a player carries slows them down in steps, and more than the most they can carry holds them. */
    @Nested
    @Order(3)
    class LoadCarried {
        private static final int POTION = 1_060;
        private static final int WEIGHT_OF_A_POTION = 5;

        private static void carry(RecordedFight fight, int permille) {
            fight.act(() -> {
                final Player porter = fight.creature("porter");
                final long wanted = Math.ceilDiv((long) porter.getMaxLoad() * permille, 1_000L * WEIGHT_OF_A_POTION);
                final long held = porter.getInventory().getInventoryItemCount(POTION, -1);
                if (wanted > held) {
                    fight.give(porter, POTION, wanted - held);
                } else {
                    Items.charge(ItemProcessType.DESTROY, porter, POTION, held - wanted, null);
                }
            });
        }

        private static String penalty(RecordedFight fight) {
            final String[] penalty = new String[1];
            fight.act(() -> {
                final Player porter = fight.creature("porter");
                penalty[0] = Skills.levelFrom(porter, SkillSource.WEIGHT, CommonSkill.WEIGHT_PENALTY.getId())
                        + (porter.isOverloaded() ? " held" : "");
            });
            return penalty[0];
        }

        @Test
        void penalty_shouldFollowTheLoad_upAndDown() {
            final List<String> penalties = new ArrayList<>();
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("porter", PlayerClass.WARRIOR, 1));
                for (int permille : new int[] {490, 510, 660, 670, 790, 810, 990, 1_100, 990, 700, 510, 490}) {
                    carry(fight, permille);
                    penalties.add(permille + ": " + penalty(fight));
                }
            }));

            assertThat(penalties)
                    .containsExactly(
                            "490: 0",
                            "510: 1",
                            "660: 1",
                            "670: 2",
                            "790: 2",
                            "810: 3",
                            "990: 3",
                            "1100: 4 held",
                            "990: 3",
                            "700: 2",
                            "510: 1",
                            "490: 0");
        }

        @Test
        void penalty_shouldNotBeOfAGameMasterOnADiet() {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> GameMasterStates.setDiet(fight.player("porter", PlayerClass.WARRIOR, 1), true));
                carry(fight, 1_100);
                assertThat(penalty(fight)).isEqualTo("0");
            }));
        }
    }

    /** What scripts plan for after a death, and later than the body stays. */
    @Nested
    @Order(3)
    class LongAfterADeath {
        /** Far from everybody whom the server has brought. */
        private static final Location PLACE = new Location(50_000, -10_000, -3_000);

        private static final Location ALTAR = new Location(74_914, -101_922, -967);

        @ParameterizedTest(name = "raid {0}")
        @CsvSource({"25283, -10111", "25286, -13102"})
        void spirit_shouldComeToLeadOutOfTheNecropolis(int raid, int y) {
            afterTheDeathOf(raid, new Location(184_410, y, -5_488), fight -> {
                fight.play(Duration.ofSeconds(4));
                fight.require(
                        "the spirit takes its time",
                        () -> standing(fight, 31_112).isEmpty());
                fight.play(Duration.ofSeconds(6));
                fight.require("and comes", () -> standing(fight, 31_112).size() == 1);
            });
        }

        @Test
        void doorsOfTheBaseTower_shouldCloseAMinuteAfterGuzensDeath() {
            final Door door = onLoop(() -> {
                final Door first = DoorData.getInstance().getDoor(20_260_004);
                Doors.close(first);
                return first;
            });
            afterTheDeathOf(22_362, PLACE, fight -> {
                fight.require("his death opens them", door::isOpen);
                fight.play(Duration.ofMinutes(1));
                fight.require("for a minute", () -> !door.isOpen());
                fight.act(() -> Doors.open(door));
            });
        }

        @ParameterizedTest(name = "helper {0}")
        @ValueSource(ints = {18_809, 18_810})
        void helperOfVarangka_shouldComeBack_whileSheLives(int helper) {
            final int varangka = 18_808;
            afterTheDeathOf(helper, ALTAR, fight -> {
                // The first one died before she came: only the death of the second one is told while she lives.
                fight.act(() -> {
                    ((Attackable) Quest.addSpawn(varangka, ALTAR)).disableCoreAI(true);
                    final Npc second = Quest.addSpawn(helper, ALTAR);
                    second.reduceCurrentHp(second.getMaxHp() + 1, hero(fight), null);
                });
                try {
                    fight.play(Duration.ofSeconds(50));
                    fight.require(
                            "not within a minute", () -> standing(fight, helper).isEmpty());
                    fight.play(Duration.ofSeconds(71));
                    fight.require("but within two", () -> World.getNpc(helper) != null);
                } finally {
                    fight.act(() -> Stream.of(World.getNpc(helper), World.getNpc(varangka))
                            .filter(Objects::nonNull)
                            .forEach(Npc::deleteMe));
                }
            });
        }

        @Test
        void heralds_shouldSpeakAndLeave_afterEachVictoryOverADragon() {
            final int herald = 4_326;
            final String saying = "30";
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Npc[] antharas = new Npc[1];
                fight.act(() -> {
                    // A scene in which a dragon has fallen leaves its heralds behind, and they keep the clock of that
                    // scene.
                    World.getVisibleObjects().stream()
                            .filter(object -> (object instanceof Npc npc) && (npc.getId() == herald))
                            .map(Npc.class::cast)
                            .toList()
                            .forEach(Npc::deleteMe);
                    antharas[0] = Quest.addSpawn(29_068, PLACE);
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    hero.teleToLocation(new Location(81_925, 148_302, -3_464), 0, 0);
                    hero.onTeleported();
                });
                try {
                    for (int victory = 0; victory < 2; victory++) {
                        fight.act(() -> EventDispatcher.getInstance()
                                .notifyEvent(
                                        OnAttackableKill.builder()
                                                .attacker(hero(fight))
                                                .target((Attackable) antharas[0])
                                                .build(),
                                        antharas[0]));
                        fight.require("one stands in each town", () -> everywhere(herald) == 11);
                        fight.record();
                        fight.play(Duration.ofSeconds(4));
                        fight.require("and speaks", () -> fight.got("hero", saying));
                        fight.skip(Duration.ofHours(4));
                        fight.require("for four hours", () -> everywhere(herald) == 0);
                    }
                } finally {
                    fight.act(() -> antharas[0].deleteMe());
                }
            }));
        }

        private static long everywhere(int id) {
            return World.getVisibleObjects().stream()
                    .filter(object -> (object instanceof Npc npc) && (npc.getId() == id))
                    .count();
        }

        @Test
        void spawn_shouldBringNobody_intoAnInstanceThatIsClosed() {
            onLoop(() -> {
                final int instance =
                        InstanceManager.getInstance().createDynamicInstance(119).getId();
                InstanceManager.getInstance().destroyInstance(instance);

                final Npc npc = Quest.addSpawn(null, 18_708, 1_000, 1_000, -1_000, 0, false, 0, false, instance);

                try {
                    assertThat(npc).isNull();
                } finally {
                    if (npc != null) {
                        npc.deleteMe();
                    }
                }
                return null;
            });
        }

        /** It dies at that place by the hand of the hero; the script knows of it when the rest is played. */
        private void afterTheDeathOf(int id, Location place, Consumer<RecordedFight> rest) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(place, 0, 0);
                    hero.onTeleported();
                    final Npc npc = Quest.addSpawn(id, place);
                    npc.reduceCurrentHp(npc.getMaxHp() + 1, hero, null);
                });
                try {
                    fight.play(Duration.ofSeconds(4));
                    rest.accept(fight);
                } finally {
                    fight.act(() -> {
                        World.getVisibleObjectsInRange(hero(fight), Npc.class, 500)
                                .forEach(Npc::deleteMe);
                        forget(hero(fight));
                    });
                }
            }));
        }

        private static List<Npc> standing(RecordedFight fight, int id) {
            return World.getVisibleObjectsInRange(hero(fight), Npc.class, 500).stream()
                    .filter(npc -> (npc.getId() == id) && !npc.isDead())
                    .toList();
        }
    }

    /** Who watches a movie stands still until its end, which the client reports. */
    @Nested
    @Order(3)
    class MovieWatched {
        private static final String FIRST =
                "fe9900" + "%08x".formatted(Integer.reverseBytes(Movie.SC_LINDVIOR.getClientId()));
        private static final String SECOND =
                "fe9900" + "%08x".formatted(Integer.reverseBytes(Movie.SSQ_EMBRYO.getClientId()));

        private void inFrontOfTheScreen(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("viewer", PlayerClass.WARRIOR, 1));
                fight.record();
                scene.accept(fight);
            }));
        }

        private static Player viewer(RecordedFight fight) {
            return fight.creature("viewer");
        }

        private static void play(RecordedFight fight, Movie movie) {
            fight.act(() -> ScriptManager.getInstance()
                    .getScript("Q00192_SevenSignsSeriesOfDoubt")
                    .playMovie(viewer(fight), movie));
        }

        @SuppressWarnings("unchecked")
        private void end(RecordedFight fight, Movie movie) {
            fight.act(() -> ((ContextCommandHandler<Player, EndMovie>)
                            context.getBean(EndMovie.class.getPackageName() + ".EndMovieHandler"))
                    .handle(viewer(fight), new EndMovie(movie.getClientId())));
        }

        private static boolean isHeld(RecordedFight fight) {
            final boolean[] held = new boolean[1];
            fight.act(() -> held[0] = viewer(fight).isMovementDisabled());
            return held[0];
        }

        @Test
        void movie_shouldHoldTheViewer_untilTheEndOfThatMovie() {
            inFrontOfTheScreen(fight -> {
                assertThat(isHeld(fight)).isFalse();

                play(fight, Movie.SC_LINDVIOR);
                assertThat(fight.got("viewer", FIRST)).isTrue();
                assertThat(isHeld(fight)).isTrue();

                end(fight, Movie.SSQ_EMBRYO);
                assertThat(isHeld(fight)).isTrue();

                end(fight, Movie.SC_LINDVIOR);
                assertThat(isHeld(fight)).isFalse();
            });
        }

        @Test
        void movie_shouldNotGiveWay_toASecondOne() {
            inFrontOfTheScreen(fight -> {
                play(fight, Movie.SC_LINDVIOR);
                play(fight, Movie.SSQ_EMBRYO);
                assertThat(fight.got("viewer", SECOND)).isFalse();

                end(fight, Movie.SC_LINDVIOR);
                play(fight, Movie.SSQ_EMBRYO);
                assertThat(fight.got("viewer", SECOND)).isTrue();
            });
        }

        @Test
        void movie_shouldBegin_whenTheViewerHasArrived() {
            inFrontOfTheScreen(fight -> {
                fight.act(() -> viewer(fight).setTeleporting(true, false));
                play(fight, Movie.SC_LINDVIOR);
                assertThat(fight.got("viewer", FIRST)).isFalse();

                fight.act(() -> viewer(fight).onTeleported());
                assertThat(fight.got("viewer", FIRST)).isTrue();
            });
        }
    }

    @Nested
    @Order(3)
    class PerilsOfTheWay {
        /** A fall of a thousand units takes all the HP but one. */
        @ParameterizedTest(name = "from {0}, invulnerable {1}, over known ground {2}")
        @CsvSource({
            "200, false, true, 0",
            "600, false, true, 0.6",
            "2000, false, true, 1",
            "600, true, true, 0",
            "600, false, false, 0"
        })
        void fall_shouldHurtByItsHeight(int height, boolean invul, boolean known, double share) {
            assertThat(lost(fight -> {
                        if (known) {
                            fight.playOn(new Ground(1, 1, 0, List.of()));
                        }
                        fight.act(() -> {
                            final Player hero = fight.creature("hero");
                            hero.setXYZ(1, 1, height);
                            hero.setInvul(invul);
                        });
                        report(fight, 0);
                        fight.play(Duration.ofSeconds(3));
                    }))
                    .isCloseTo(share, within(0.02));
        }

        /** By what the client reports first, once it reports no other step for a second and a half. */
        @Test
        void fall_shouldHurtOnce_whenItIsReportedInSteps() {
            assertThat(lost(fight -> {
                        fight.playOn(new Ground(1, 1, 0, List.of()));
                        fight.act(() -> fight.<Player>creature("hero").setXYZ(1, 1, 1_000));
                        report(fight, 600);
                        fight.play(Duration.ofMillis(500));
                        report(fight, 300);
                        fight.play(Duration.ofMillis(700));
                        report(fight, 0);
                        fight.play(Duration.ofSeconds(3));
                    }))
                    .isCloseTo(0.4, within(0.02));
        }

        @Test
        void water_shouldTakeOnePercentASecond_onceTheMinuteOfBreathIsOver() {
            final List<Double> left = new ArrayList<>();
            lost(fight -> {
                swim(fight, true);
                for (Duration time : List.of(Duration.ofSeconds(59), Duration.ofMillis(4_500))) {
                    fight.play(time);
                    fight.act(() -> left.add(fractionOf(fight.creature("hero"))));
                }
                swim(fight, false);
                fight.play(Duration.ofSeconds(5));
                fight.act(() -> left.add(fractionOf(fight.creature("hero"))));
            });

            assertThat(left.get(0)).isEqualTo(1);
            assertThat(left.get(1)).isCloseTo(0.96, within(0.015));
            assertThat(left.get(2)).as("out of the water").isGreaterThanOrEqualTo(left.get(1));
        }

        @ParameterizedTest(name = "acts {0}: protected {1}")
        @CsvSource({"false, 'true, true, false'", "true, 'true, false, false'"})
        void arrival_shouldProtectForAWhile_orUntilThePlayerActs(boolean acts, String expected) {
            final List<Boolean> actual = new ArrayList<>();
            lost(fight -> {
                final ChangedSetting<TeleportSettings> before =
                        ChangedSetting.of(GameSettings.TELEPORT, "protection.after-teleport=10s");
                try {
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        hero.onTeleported();
                        actual.add(hero.isInvul());
                    });
                    fight.play(Duration.ofSeconds(9));
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        if (acts) {
                            hero.onActionRequest();
                        }
                        actual.add(hero.isInvul());
                    });
                    fight.play(Duration.ofSeconds(2));
                    fight.act(() -> actual.add(fight.creature("hero").isInvul()));
                } finally {
                    before.close();
                }
            });

            assertThat(actual).hasToString("[" + expected + "]");
        }

        /** What share of its HP the hero has lost by the end. */
        private double lost(Consumer<RecordedFight> scene) {
            final double[] left = new double[1];
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.MAGE, 1).setInvul(false));
                scene.accept(fight);
                fight.act(() -> left[0] = fractionOf(fight.creature("hero")));
            }));
            return 1 - left[0];
        }

        private static double fractionOf(Creature creature) {
            return creature.getCurrentHp() / creature.getMaxHp();
        }

        /** Where the client says it is. */
        private static void report(RecordedFight fight, int z) {
            fight.send(
                    "hero",
                    "59 01000000 01000000 " + HexFormat.of().toHexDigits(Integer.reverseBytes(z))
                            + " 00000000 00000000");
        }

        private static void swim(RecordedFight fight, boolean inside) {
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                hero.setInsideZone(ZoneId.WATER, inside);
                hero.revalidateZone(true);
            });
        }
    }

    /** The server keeps the last place a player has come to by a free way, and leads or judges them by it. */
    @Nested
    @Order(3)
    class PlaceOfThePlayer {
        private static final int BEHIND_THE_FENCE = 120;
        private static final int AURON = 30_010;
        private static final String CORRECTED = " hero gets 79";

        private List<String> played(Consumer<RecordedFight> scene) {
            return onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1));
                fight.play(Duration.ofSeconds(1));
                fight.record();
                scene.accept(fight);
            }));
        }

        private void report(RecordedFight fight, int x) {
            fight.act(() -> handler(ReportPosition.class)
                    .handle(
                            fight.creature("hero"),
                            ReportPosition.builder().x(x).y(1).z(0).build()));
        }

        private void click(RecordedFight fight, int x) {
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                handler(MoveTo.class)
                        .handle(
                                hero,
                                MoveTo.builder()
                                        .targetX(x)
                                        .targetY(1)
                                        .originX(hero.getX())
                                        .originY(hero.getY())
                                        .originZ(hero.getZ())
                                        .input(MoveInput.MOUSE)
                                        .build());
            });
        }

        @SuppressWarnings("unchecked")
        private <C extends Command> ContextCommandHandler<Player, C> handler(Class<C> command) {
            return (ContextCommandHandler<Player, C>)
                    context.getBean(command.getPackageName() + "." + command.getSimpleName() + "Handler");
        }

        private static boolean moves(RecordedFight fight) {
            final boolean[] moves = new boolean[1];
            fight.act(() -> moves[0] = fight.<Player>creature("hero").isMoving());
            return moves[0];
        }

        private static int place(RecordedFight fight) {
            final int[] x = new int[1];
            fight.act(() -> x[0] = fight.<Player>creature("hero").getX());
            return x[0];
        }

        /** Between the first place of the hero and the one behind it. */
        private static void fenced(RecordedFight fight, Runnable scene) {
            final Fence[] fence = new Fence[1];
            fight.act(() -> fence[0] = FenceData.getInstance().spawnFence(60, 1, 0, 20, 400, 1, 0, FenceState.CLOSED));
            try {
                scene.run();
            } finally {
                fight.act(() -> {
                    FenceData.getInstance().removeFence(fence[0]);
                    fence[0].decayMe();
                });
            }
        }

        @Test
        void click_shouldLeadBack_whoHasPassedAFenceSinceTheLastPlace() {
            played(fight -> {
                report(fight, 1);
                fenced(fight, () -> {
                    fight.act(() -> fight.<Player>creature("hero").setXYZ(BEHIND_THE_FENCE, 1, 0));

                    click(fight, 400);

                    assertThat(moves(fight)).isFalse();
                    assertThat(place(fight)).isEqualTo(1);

                    click(fight, -400);
                    assertThat(moves(fight)).isTrue();
                });
            });
        }

        @Test
        void click_shouldBeFollowed_whoHasComeBehindAFenceByATeleport() {
            played(fight -> {
                report(fight, 1);
                fenced(fight, () -> {
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        hero.teleToLocation(new Location(BEHIND_THE_FENCE, 1, 0));
                        hero.onTeleported();
                    });
                    final int arrival = place(fight);
                    assertThat(arrival).isGreaterThan(80);

                    click(fight, 400);

                    assertThat(moves(fight)).isTrue();
                    assertThat(place(fight)).isGreaterThanOrEqualTo(arrival);
                });
            });
        }

        @Test
        void whoIsOutOfTheWorld_shouldComeBackToTheLastPlace() {
            played(fight -> {
                report(fight, 1);

                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    hero.setXYZ(BEHIND_THE_FENCE, 1, 0);
                    World.disposeOutOfBoundsObject(hero);
                });

                assertThat(place(fight)).isEqualTo(1);
            });
        }

        @Test
        void report_shouldNotBeJudged_whileTheClientStillFlies() {
            final List<String> flying = played(fight -> {
                fight.act(() ->
                        Flights.show(fight.creature("hero"), new Location(BEHIND_THE_FENCE, 1, 0), FlyType.CHARGE));
                report(fight, 900);
            });
            assertThat(flying).noneMatch(line -> line.contains(CORRECTED));

            final List<String> landed = played(fight -> {
                fight.act(() ->
                        Flights.show(fight.creature("hero"), new Location(BEHIND_THE_FENCE, 1, 0), FlyType.CHARGE));
                report(fight, 900);
                fight.play(Duration.ofMillis(200));
                report(fight, 900);
            });
            assertThat(landed).anyMatch(line -> line.contains(CORRECTED));
        }

        @Test
        void report_shouldNotBeJudged_inASecondFlightRightAfterTheFirst() {
            final List<String> lines = played(fight -> {
                fight.act(() ->
                        Flights.show(fight.creature("hero"), new Location(BEHIND_THE_FENCE, 1, 0), FlyType.CHARGE));
                report(fight, 900);
                fight.play(Duration.ofMillis(50));
                fight.act(() -> Flights.show(fight.creature("hero"), new Location(300, 1, 0), FlyType.CHARGE));
                fight.play(Duration.ofMillis(50));
                report(fight, 900);
            });

            assertThat(lines).noneMatch(line -> line.contains(CORRECTED));
        }

        @Test
        void click_shouldBeRefusedForAWhile_afterAWordWithAnNpc_whenTheServerWantsIt() {
            final int asSet = PlayerConfig.PLAYER_MOVEMENT_BLOCK_TIME;
            try {
                PlayerConfig.PLAYER_MOVEMENT_BLOCK_TIME = 2_000;
                played(fight -> {
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        final Trainer auron = fight.place(
                                "auron", new Trainer(NpcData.getInstance().getTemplate(AURON)), 20);
                        hero.setTarget(auron);
                        ActionClickHandler.getInstance()
                                .getHandler(InstanceType.Npc)
                                .onAction(hero, auron, true);
                    });

                    click(fight, 400);
                    assertThat(moves(fight)).isFalse();

                    fight.play(Duration.ofMillis(2_100));
                    click(fight, 400);
                    assertThat(moves(fight)).isTrue();
                });
            } finally {
                PlayerConfig.PLAYER_MOVEMENT_BLOCK_TIME = asSet;
            }
        }
    }

    /** A mount is hungry with its own hunger, whoever else walks beside its rider. */
    @Nested
    @Order(3)
    class Riding {
        private static final int WYVERN = 12_621;
        private static final int SERVITOR = 14_111;

        @ParameterizedTest(name = "a servitor beside it: {0}")
        @ValueSource(booleans = {false, true})
        void mount_shouldGrowHungry(boolean withServitor) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final int[] full = new int[1];
                fight.act(() -> {
                    final Player rider = fight.player("rider", PlayerClass.WARRIOR, 1);
                    if (withServitor) {
                        final Servitor servitor =
                                new Servitor(NpcData.getInstance().getTemplate(SERVITOR), rider);
                        rider.setPet(servitor);
                        fight.place("servitor", servitor, 10);
                    }
                    assertThat(Mounts.mount(rider, WYVERN, true)).isTrue();
                    full[0] = Mounts.foodOf(rider);
                    assertThat(full[0]).isPositive();
                });
                fight.play(Duration.ofSeconds(11));

                fight.act(() -> {
                    final Player rider = fight.creature("rider");
                    assertThat(Mounts.foodOf(rider)).isLessThan(full[0]);
                    Mounts.dismount(rider);
                });
            }));
        }

        private static final int STRIDER = 12_526;
        private static final int COMBAT_FLAG = 9_819;
        private static final int LURE = 6_519;
        /** Of the numbers of a message the first is its id, all of four bytes with the lowest first. */
        private static final Pattern MESSAGE = Pattern.compile(".* rider gets 62([0-9a-f]{8}).*");

        /** In ten seconds of peace, at level 40. */
        @ParameterizedTest(name = "after a ride on {0}")
        @CsvSource({"0, 20", "12621, 20", "12526, 20"})
        void wyvern_shouldEatItsOwnShare_whateverWasRiddenBefore(int before, int eaten) {
            final int[] food = new int[2];
            ride(fight -> {
                fight.act(() -> {
                    final Player rider = fight.creature("rider");
                    if (before != 0) {
                        assertThat(Mounts.mount(rider, before, true)).isTrue();
                        assertThat(Mounts.dismount(rider)).isTrue();
                    }
                    assertThat(Mounts.mount(rider, WYVERN, true)).isTrue();
                    food[0] = Mounts.foodOf(rider);
                });
                fight.play(Duration.ofMillis(10_100));
                fight.act(() -> food[1] = Mounts.foodOf(rider(fight)));
            });

            assertThat(food[0] - food[1]).isEqualTo(eaten);
        }

        @Test
        void mount_shouldThrowItsRider_whenTheFoodIsOut() {
            assertThat(ride(fight -> {
                        fight.act(() -> {
                            final Player rider = fight.creature("rider");
                            Mounts.mount(rider, STRIDER, true);
                            Mounts.feed(rider, 5 - Mounts.foodOf(rider));
                        });
                        fight.play(Duration.ofMillis(10_100));
                        fight.act(() ->
                                assertThat(isRiding(fight)).as("one more meal").isTrue());
                        fight.play(Duration.ofSeconds(10));
                    }))
                    .containsExactly(1_248);
        }

        @Test
        void rent_shouldEndWithItsTime() {
            ride(fight -> {
                fight.act(() -> {
                    final Player rider = fight.creature("rider");
                    Mounts.rent(rider, STRIDER, 60);
                });
                fight.play(Duration.ofSeconds(59));
                fight.act(() -> assertThat(isRiding(fight)).isTrue());
                fight.play(Duration.ofSeconds(2));
                fight.act(() -> {
                    assertThat(isRiding(fight)).isFalse();
                    assertThat(Mounts.isRented(rider(fight))).isFalse();
                });
            });
        }

        @ParameterizedTest(name = "leaves in time: {0}")
        @ValueSource(booleans = {true, false})
        void wyvern_shouldBeTaken_whereNobodyMayLand(boolean leaves) {
            ride(fight -> {
                fight.act(() -> {
                    final Player rider = fight.creature("rider");
                    Mounts.mount(rider, WYVERN, false);
                    Mounts.landWithin(rider, 5);
                });
                fight.play(Duration.ofSeconds(4));
                fight.act(() -> {
                    if (leaves) {
                        Mounts.flyOn(rider(fight));
                    }
                    assertThat(isRiding(fight)).isTrue();
                });
                fight.play(Duration.ofSeconds(2));
                fight.act(() -> assertThat(isRiding(fight)).isEqualTo(leaves));
            });
        }

        @Test
        void strider_shouldTakeItsHungerAlong_andBringItBack() {
            ride(fight -> {
                final Item[] collar = new Item[1];
                fight.act(() -> {
                    collar[0] = strider(fight);
                    fight.<Pet>creature("strider").setCurrentFed(3_000);
                    assertThat(Mounts.mountOrDismount(rider(fight), fight.creature("strider")))
                            .isTrue();
                });
                fight.play(Duration.ofMillis(10_100));
                fight.act(() -> {
                    final Player rider = fight.creature("rider");
                    assertThat(Mounts.foodOf(rider)).isBetween(2_950, 2_999);
                    final int left = Mounts.foodOf(rider);
                    assertThat(Mounts.mountOrDismount(rider, null)).isTrue();
                    assertThat(isRiding(fight)).isFalse();
                    assertThat(collar[0].getPet().fed()).isEqualTo(left);
                });
            });
        }

        /** A siege or a cursed weapon has taken the rented one before its time. */
        @Test
        void rent_shouldEndWithTheRide_andLeaveTheNextOneAlone() {
            ride(fight -> {
                fight.act(() -> {
                    Mounts.rent(rider(fight), STRIDER, 60);
                    Mounts.dismount(rider(fight));
                    assertThat(Mounts.isRented(rider(fight))).isFalse();
                    Mounts.mount(rider(fight), STRIDER, false);
                });
                fight.play(Duration.ofSeconds(61));
                fight.act(() -> assertThat(isRiding(fight)).isTrue());
            });
        }

        /** Its rider dies and lives again: the mount is as hungry as it was, and one that eats nothing still does not. */
        @ParameterizedTest(name = "eats: {0}")
        @CsvSource({"true, 1500", "false, 0"})
        void mount_shouldKeepItsHunger_throughTheDeathOfItsRider(boolean eats, int food) {
            ride(fight -> {
                fight.act(() -> {
                    Mounts.mount(rider(fight), STRIDER, eats);
                    if (eats) {
                        Mounts.feed(rider(fight), 1_500 - Mounts.foodOf(rider(fight)));
                    }
                    rider(fight).doDie(null);
                });
                fight.play(Duration.ofSeconds(30));
                fight.act(() -> {
                    assertThat(isRiding(fight)).as("still on it").isTrue();
                    rider(fight).doRevive();
                    assertThat(Mounts.foodOf(rider(fight))).isEqualTo(food);
                });
                fight.play(Duration.ofMillis(10_100));
                // Four units a meal at this level.
                fight.act(() -> assertThat(Mounts.foodOf(rider(fight))).isEqualTo(eats ? food - 4 : 0));
            });
        }

        /** What keeps the rider from its strider, in the order it is told. */
        private static Map<Integer, Consumer<RecordedFight>> hindrances() {
            final Map<Integer, Consumer<RecordedFight>> hindrances = new LinkedHashMap<>();
            hindrances.put(1_009, fight -> rider(fight).vitals().setDead(true));
            hindrances.put(
                    1_010, fight -> fight.<Pet>creature("strider").vitals().setDead(true));
            // Its pet is in battle with it, so the message about the rider (1012) is never told.
            hindrances.put(1_011, fight -> rider(fight).getAI().setAutoAttacking(true));
            hindrances.put(1_013, fight -> Seats.take(rider(fight)));
            hindrances.put(
                    1_470,
                    fight -> Angling.cast(
                            rider(fight),
                            fight.give(rider(fight), LURE, 1),
                            rider(fight).getLocation(),
                            false));
            hindrances.put(1_983, fight -> fight.give(rider(fight), COMBAT_FLAG, 1));
            hindrances.put(1_008, fight -> fight.<Pet>creature("strider").setCurrentFed(1));
            hindrances.put(1_846, fight -> fight.<Pet>creature("strider").setXYZ(1_000, 1, 0));
            return hindrances;
        }

        /** With each one also all those that come after it. */
        @Test
        void mountPlayer_shouldTellTheFirstReasonAgainstIt() {
            final List<Integer> reasons = List.copyOf(hindrances().keySet());
            final List<List<Integer>> told = new ArrayList<>();
            for (int first = 0; first <= reasons.size(); first++) {
                final List<Integer> present = reasons.subList(first, reasons.size());
                final boolean[] rides = new boolean[1];
                final int from = first;
                final List<Integer> messages = ride(fight -> {
                    fight.act(() -> strider(fight));
                    fight.act(() ->
                            present.forEach(reason -> hindrances().get(reason).accept(fight)));
                    fight.record();
                    fight.act(() -> rides[0] = Mounts.mountOrDismount(rider(fight), fight.creature("strider")));
                });
                assertThat(rides[0]).as("with " + present).isEqualTo(from == reasons.size());
                // Those before it are of the hindrances themselves.
                told.add(
                        messages.stream().skip(Math.max(0, messages.size() - 1)).toList());
            }

            final List<List<Integer>> expected =
                    new ArrayList<>(reasons.stream().map(List::of).toList());
            expected.add(List.of());
            assertThat(told).isEqualTo(expected);
        }

        /** The numbers of the messages the rider gets. */
        private List<Integer> ride(Consumer<RecordedFight> scene) {
            final List<Integer> messages = new ArrayList<>();
            onLoop(() -> {
                RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                            fight.act(() -> fight.player("rider", PlayerClass.WARRIOR, 1));
                            fight.record();
                            scene.accept(fight);
                        })
                        .stream()
                        .map(MESSAGE::matcher)
                        .filter(Matcher::matches)
                        .map(got -> Integer.reverseBytes(Integer.parseUnsignedInt(got.group(1), 16)))
                        .forEach(messages::add);
                return null;
            });
            return messages;
        }

        /** Beside its master. Returns what it is called with. */
        private static Item strider(RecordedFight fight) {
            final Player rider = rider(fight);
            final Item collar = fight.give(rider, PetDataTable.getInstance().getPetItemsByNpc(STRIDER), 1);
            final Pet strider = new Pet(NpcData.getInstance().getTemplate(STRIDER), rider, collar);
            rider.setPet(strider);
            World.addPet(rider.getObjectId(), strider);
            fight.place("strider", strider, 40);
            Health.fillHpMp(strider);
            strider.setCurrentFed(strider.getMaxFed());
            return collar;
        }

        private static Player rider(RecordedFight fight) {
            return fight.creature("rider");
        }

        private static boolean isRiding(RecordedFight fight) {
            return rider(fight).isMounted();
        }
    }

    /** What a saga has called into the world is gone with the server or with its player, and is called again. */
    @Nested
    @Order(3)
    class SagaOfThePhoenixKnight {
        private static final String NAME = "Q00070_SagaOfThePhoenixKnight";
        private static final int FIRST_ENEMY = 27_286;
        private static final int ARCHON = 27_219;
        private static final int LAST_ENEMY = 27_278;
        private static final int THIRD_TABLET = 31_650;

        @ParameterizedTest(name = "{0} at step {1}")
        @CsvSource({"7-1, 8, 31650, 27286", "10-1, 17, 31657, 27278"})
        void enemy_shouldBeCalledOnce_whileItIsThere(String event, int step, int tablet, int enemy) {
            play(hero -> {
                begin(hero, step);

                click(hero, tablet, event);
                click(hero, tablet, event);

                assertThat(World.getNpc(enemy)).isNotNull();
                World.getNpc(enemy).deleteMe();
                assertThat(World.getNpc(enemy)).as("a second one").isNull();
            });
        }

        @Test
        void enemy_shouldGoWithItsPlayer_andBeCalledAgainByIt() {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 70, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.PALADIN, 1);
                    begin(hero, 8);
                    click(hero, THIRD_TABLET, "7-1");
                    assertThat(World.getNpc(FIRST_ENEMY)).isNotNull();
                });
                fight.act(() -> leave(fight.creature("hero")));
                fight.play(Duration.ofSeconds(2));
                fight.act(() -> {
                    final Npc left = World.getNpc(FIRST_ENEMY);
                    clear();
                    final Player back = fight.player("back", PlayerClass.PALADIN, 1);
                    begin(back, 8);

                    assertThat(left).as("who stays after the player").isNull();
                    click(back, THIRD_TABLET, "7-1");
                    assertThat(World.getNpc(FIRST_ENEMY)).isNotNull();
                });
                fight.act(() -> leave(fight.creature("back")));
                fight.play(Duration.ofSeconds(1));
                fight.act(SagaOfThePhoenixKnight::clear);
            }));
        }

        private void play(Consumer<Player> work) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 70, fight -> {
                try {
                    fight.act(() -> work.accept(fight.player("hero", PlayerClass.PALADIN, 1)));
                } finally {
                    fight.act(() -> leave(fight.creature("hero")));
                    fight.play(Duration.ofSeconds(1));
                    fight.act(SagaOfThePhoenixKnight::clear);
                }
            }));
        }

        private static void begin(Player player, int step) {
            final QuestState state = ScriptManager.getInstance().getScript(NAME).newQuestState(player);
            state.setState(State.STARTED);
            state.setCond(step);
            // As the entry to the world does.
            Lives.begin(player);
        }

        private void click(Player player, int tablet, String event) {
            final Npc npc = Quest.addSpawn(tablet, player);
            context.getBean(Scripts.class).click(NAME, event, player, npc);
            npc.deleteMe();
        }

        private static void leave(Player player) {
            player.leaveWorld();
        }

        /** Else a failed scene would leave them to the others. */
        private static void clear() {
            for (int template : new int[] {FIRST_ENEMY, ARCHON, LAST_ENEMY}) {
                for (Npc npc = World.getNpc(template); npc != null; npc = World.getNpc(template)) {
                    npc.deleteMe();
                }
            }
        }
    }

    /** What a class gives follows the level, and the client is shown all of it at once. */
    @Nested
    @Order(3)
    class SkillsOfTheClass {
        private static final int EXPERTISE = 239;
        private static final int WAR_CRY = 78;
        private static final int POWER_SMASH = 255;
        private static final int PROMINENCE = 1_230;
        private static final int CLAN_BODY = 370;
        private static final int LONG_RANGE_SHOT = 113;
        private static final int DUAL_WEAPON_MASTERY = 144;
        private static final int DIVINE_WARRIOR = 312;
        private static final int AURON = 30_010;

        private static void learn(Player player, int skill, int level) {
            LearnedSkills.learn(player, SkillData.getInstance().getSkill(skill, level));
        }

        private static int learned(RecordedFight fight, int skill) {
            final int[] level = new int[1];
            fight.act(() -> level[0] = Skills.levelFrom(fight.creature("hero"), SkillSource.LEARNED, skill));
            return level[0];
        }

        private static void goToLevel(RecordedFight fight, int level) {
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                hero.getStat().addLevel((byte) (level - hero.getLevel()));
            });
        }

        /** Each skill of the last list as the client reads it: id, level, whether it is grey, whether it can be enchanted. */
        private static Map<Integer, String> shown(List<String> lines) {
            final String list = lines.stream()
                    .filter(line -> line.contains(" hero gets 5f"))
                    .map(line -> line.substring(line.indexOf(" gets 5f") + " gets 5f".length()))
                    .reduce((_, last) -> last)
                    .orElseThrow();
            final ByteBuf body = Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(list));
            final Map<Integer, String> skills = new TreeMap<>();
            for (int left = body.readIntLE(); left > 0; left--) {
                final boolean passive = body.readIntLE() != 0;
                final int level = body.readIntLE();
                final int id = body.readIntLE();
                final boolean grey = body.readByte() != 0;
                final boolean enchantable = body.readByte() != 0;
                skills.put(
                        id,
                        level
                                + (passive ? " passive" : "")
                                + (grey ? " grey" : "")
                                + (enchantable ? " enchantable" : ""));
            }
            return skills;
        }

        private List<String> played(PlayerClass playerClass, Consumer<RecordedFight> scene) {
            return onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", playerClass, 1));
                fight.play(Duration.ofSeconds(1));
                fight.record();
                scene.accept(fight);
                fight.play(Duration.ofSeconds(1));
            }));
        }

        @Test
        void skill_shouldComeWithTheLevel_andGoWithIt() {
            played(PlayerClass.WARRIOR, fight -> {
                fight.act(() -> {
                    learn(fight.creature("hero"), WAR_CRY, 1);
                    learn(fight.creature("hero"), POWER_SMASH, 15);
                });

                goToLevel(fight, 41);
                assertThat(learned(fight, EXPERTISE)).isEqualTo(2);
                goToLevel(fight, 52);
                assertThat(learned(fight, EXPERTISE)).isEqualTo(3);

                goToLevel(fight, 39);
                assertThat(learned(fight, EXPERTISE)).isEqualTo(1);

                goToLevel(fight, 27);
                assertThat(learned(fight, POWER_SMASH)).isEqualTo(15);
                goToLevel(fight, 26);
                assertThat(learned(fight, POWER_SMASH)).isEqualTo(12);

                goToLevel(fight, 11);
                assertThat(learned(fight, WAR_CRY)).isEqualTo(1);
                goToLevel(fight, 10);
                assertThat(learned(fight, WAR_CRY)).isZero();
            });
        }

        @Test
        void automaticSkill_shouldBeOfTheHighestStep_whenSeveralAreDueAtOnce() {
            played(PlayerClass.WARRIOR, fight -> {
                fight.act(() -> LearnedSkills.forget(fight.creature("hero"), EXPERTISE));

                goToLevel(fight, 84);

                assertThat(learned(fight, EXPERTISE)).isEqualTo(7);
            });
        }

        @Test
        void list_shouldBeShownOnce_howeverManySkillsChange() {
            final List<String> lines = played(
                    PlayerClass.WARRIOR,
                    fight -> fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        RankChanges.setNoble(hero, true);
                        RankChanges.setHero(hero, true);
                        RankChanges.setNoble(hero, false);
                        RankChanges.setHero(hero, false);
                    }));

            assertThat(lines).filteredOn(line -> line.contains(" hero gets 5f")).hasSize(1);
        }

        @Test
        @SuppressWarnings("unchecked")
        void list_shouldTellWhatCanBeEnchanted_andWhatTheClanHoldsBack() {
            final List<String> lines = played(
                    PlayerClass.SORCERER,
                    fight -> fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        Deaths.clanOf(hero, 1_001, -1);
                        learn(hero, PROMINENCE, 28);
                        learn(hero, LONG_RANGE_SHOT, 1);
                        Skills.add(
                                hero, SkillSource.CLAN, SkillData.getInstance().getSkill(CLAN_BODY, 1));
                        ((ContextCommandHandler<Player, ShowSkills>)
                                        context.getBean(ShowSkills.class.getPackageName() + ".ShowSkillsHandler"))
                                .handle(hero, new ShowSkills());
                    }));

            assertThat(shown(lines))
                    .containsEntry(PROMINENCE, "28 enchantable")
                    .containsEntry(LONG_RANGE_SHOT, "1 passive")
                    .containsEntry(CLAN_BODY, "1 passive grey");
        }

        @Test
        void list_shouldHoldOnlyWhatWorks_inATransformation() {
            final Set<Integer> ofTheShape = new HashSet<>();
            final List<String> lines = played(
                    PlayerClass.TITAN,
                    fight -> fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        learn(hero, WAR_CRY, 1);
                        learn(hero, LONG_RANGE_SHOT, 1);
                        TransformData.getInstance().transformPlayer(DIVINE_WARRIOR, hero);
                        Skills.from(hero, SkillSource.TRANSFORMATION).values().stream()
                                .filter(skill -> !skill.isPassive())
                                .forEach(skill -> ofTheShape.add(skill.getDisplayId()));
                    }));

            assertThat(ofTheShape).isNotEmpty().doesNotContain(WAR_CRY);
            final Map<Integer, String> shown = shown(lines);
            assertThat(shown).containsEntry(LONG_RANGE_SHOT, "1 passive");
            assertThat(shown.entrySet())
                    .filteredOn(skill -> !skill.getValue().contains("passive"))
                    .extracting(Map.Entry::getKey)
                    .containsExactlyInAnyOrderElementsOf(ofTheShape);
        }

        @Test
        void trainer_shouldTeachTheClassThatWasAskedFor_untilTheClassInPlayChanges() {
            final List<String> lines = played(PlayerClass.GLADIATOR, fight -> {
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    final SkillLearning learning = SkillLearning.getInstance();
                    final Trainer auron = fight.place(
                            "auron", new Trainer(NpcData.getInstance().getTemplate(AURON)), 20);

                    Folk.showSkillList(hero, auron, PlayerClass.WARRIOR);
                    assertThat(learning.trainerOf(hero, SkillTreeKind.CLASS)).isSameAs(auron);
                    assertThat(learning.offered(hero, SkillTreeKind.CLASS, WAR_CRY, 1))
                            .isNotNull();
                    assertThat(learning.offered(hero, SkillTreeKind.CLASS, DUAL_WEAPON_MASTERY, 1))
                            .isNull();

                    Folk.showSkillList(hero, auron, PlayerClass.GLADIATOR);
                    assertThat(learning.offered(hero, SkillTreeKind.CLASS, DUAL_WEAPON_MASTERY, 1))
                            .isNotNull();

                    assertThat(Subclasses.add(hero, PlayerClass.SORCERER.getId()))
                            .isTrue();
                    assertThat(learning.trainerOf(hero, SkillTreeKind.CLASS)).isNull();
                });
            });

            assertThat(lines).filteredOn(line -> line.contains(" hero gets 90")).hasSize(2);
        }
    }

    /** What a player has sold can be taken back until they leave the game. */
    @Nested
    @Order(3)
    class SoldThings {
        private static final int LIST = 423;
        private static final int SWORD = 52;
        private static final int GAME_MASTER = 70;
        private static final long ADENA = 1_000_000;

        private void inTheShop(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player seller = fight.player("seller", PlayerClass.WARRIOR, 1);
                    seller.setAccessLevel(GAME_MASTER);
                    fight.give(seller, Inventory.ADENA_ID, ADENA);
                    Shops.getInstance().openForGameMaster(seller, LIST);
                });
                scene.accept(fight);
            }));
        }

        private int sell(RecordedFight fight, int enchant) {
            final int[] handle = new int[1];
            fight.act(() -> {
                final Player seller = fight.creature("seller");
                final Item sword = fight.give(seller, SWORD, 1);
                sword.setEnchantLevel(enchant);
                handle[0] = sword.getObjectId();
                handle(seller, new SellToShop(LIST, List.of(new SellToShop.Line(handle[0], 1))), "SellToShopHandler");
            });
            fight.play(Duration.ofSeconds(10));
            return handle[0];
        }

        private void takeBack(RecordedFight fight, Integer... positions) {
            fight.act(() ->
                    handle(fight.creature("seller"), new TakeRefund(LIST, List.of(positions)), "TakeRefundHandler"));
            fight.play(Duration.ofSeconds(10));
        }

        @SuppressWarnings("unchecked")
        private <C extends Command> void handle(Player seller, C command, String handler) {
            ((ContextCommandHandler<Player, C>) context.getBean(SellToShop.class.getPackageName() + "." + handler))
                    .handle(seller, command);
        }

        /** The enchant of each sword in the bag, in their order. */
        private static List<Integer> swords(RecordedFight fight) {
            final List<Integer> swords = new ArrayList<>();
            fight.act(() -> fight.<Player>creature("seller").getInventory().getItems().stream()
                    .filter(item -> item.getId() == SWORD)
                    .map(Item::getEnchantLevel)
                    .sorted()
                    .forEach(swords::add));
            return swords;
        }

        private static long adena(RecordedFight fight) {
            final long[] adena = new long[1];
            fight.act(() -> adena[0] = fight.<Player>creature("seller").getAdena());
            return adena[0];
        }

        @Test
        void soldThing_shouldComeBackAsItWas_forThePriceItBrought() {
            inTheShop(fight -> {
                sell(fight, 4);
                assertThat(swords(fight)).isEmpty();
                assertThat(adena(fight)).isGreaterThan(ADENA);

                takeBack(fight, 0);
                assertThat(swords(fight)).containsExactly(4);
                assertThat(adena(fight)).isEqualTo(ADENA);

                SceneLoop.expectWarning("Player:seller");
                takeBack(fight, 0);
                assertThat(swords(fight)).as("not twice").containsExactly(4);
            });
        }

        @Test
        void thirteenthThing_shouldPushOutTheFirst() {
            inTheShop(fight -> {
                final List<Integer> sold = new ArrayList<>();
                for (int enchant = 1; enchant <= 13; enchant++) {
                    sold.add(sell(fight, enchant));
                }
                fight.act(() -> assertThat(LiveItems.find(sold.getFirst())).isNull());

                takeBack(fight, IntStream.range(0, 12).boxed().toArray(Integer[]::new));
                assertThat(swords(fight)).containsExactly(2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13);
            });
        }

        @Test
        void soldThing_shouldBeGone_whenThePlayerHasLeft() {
            inTheShop(fight -> {
                final int sword = sell(fight, 4);
                fight.act(() -> {
                    assertThat(LiveItems.find(sword)).isNotNull();
                    fight.<Player>creature("seller").deleteMe();
                    assertThat(LiveItems.find(sword)).isNull();
                });
            });
        }
    }

    /** A player who sits, who watches from outside, who has fallen with a charm. */
    @Nested
    @Order(3)
    class StanceOfThePlayer {
        private static final int WATCHED = 3_000;

        private List<String> played(Consumer<RecordedFight> scene) {
            return onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1));
                fight.play(Duration.ofSeconds(1));
                fight.record();
                scene.accept(fight);
            }));
        }

        private static boolean sits(RecordedFight fight) {
            final boolean[] sits = new boolean[1];
            fight.act(() -> sits[0] = Seats.isSitting(fight.<Player>creature("hero")));
            return sits[0];
        }

        private static void press(RecordedFight fight) {
            fight.act(() -> Seats.sitOrStand(fight.creature("hero")));
        }

        private static int storedX(RecordedFight fight) {
            final int[] x = new int[1];
            fight.act(() -> x[0] = fight.<Player>creature("hero").characterRow().x());
            return x[0];
        }

        @Test
        void player_shouldSitAtOnce_andStandOnlyWhenTheAnimationIsOver() {
            played(fight -> {
                press(fight);
                assertThat(sits(fight)).isTrue();
                fight.play(Duration.ofSeconds(3));

                press(fight);
                assertThat(sits(fight)).as("on the way up").isTrue();
                fight.play(Duration.ofSeconds(3));
                assertThat(sits(fight)).isFalse();
            });
        }

        @Test
        void player_shouldDoWhatWasAskedForLast_whenTheAnimationIsOver() {
            played(fight -> {
                press(fight);
                press(fight);
                assertThat(sits(fight)).isTrue();

                fight.play(Duration.ofSeconds(6));

                assertThat(sits(fight)).isFalse();
            });
        }

        @Test
        void observer_shouldBeStoredWhereTheyWere_andComeBackThere() {
            played(fight -> {
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    Observations.begin(hero, new Location(WATCHED, 1, 0));
                    hero.onTeleported();
                    assertThat(Observers.isObserver(hero)).isTrue();
                    assertThat(hero.getX()).isGreaterThan(WATCHED - 200);
                });
                assertThat(storedX(fight)).isEqualTo(1);

                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    Observations.end(hero);
                    hero.onTeleported();
                    assertThat(Observers.isObserver(hero)).isFalse();
                    assertThat(hero.getX()).isEqualTo(1);
                });
                assertThat(storedX(fight)).isEqualTo(1);
            });
        }

        @Test
        void charmOfCourage_shouldBeSpentByTheDeath() {
            played(fight -> {
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    Resurrections.takeCharm(hero);
                    assertThat(StatusIconsShown.of(hero).charmOfCourage()).isTrue();

                    hero.doDie(null);

                    assertThat(StatusIconsShown.of(hero).charmOfCourage()).isFalse();
                });
            });
        }

        @Test
        void fallen_shouldHaveNoWayToAVillage_whereTheirMatchBringsThemBack() {
            played(fight -> {
                fight.act(() -> RestartPoints.close(fight.<Player>creature("hero")));
                fight.act(() -> fight.<Player>creature("hero").doDie(null));
                fight.send("hero", "7d 00000000");
                fight.play(Duration.ofSeconds(1));
                fight.act(() ->
                        assertThat(fight.<Player>creature("hero").isDead()).isTrue());

                // The end of the match takes them out, and the way is offered where they arrive.
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    hero.teleToLocation(new Location(WATCHED, 1, 0));
                    RestartPoints.reopen(hero);
                    hero.onTeleported();
                });
                fight.send("hero", "7d 00000000");
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> assertThat(fight.<Player>creature("hero").isTeleporting()
                                || !fight.<Player>creature("hero").isDead())
                        .isTrue());
            });
        }
    }

    /** The Beast Handler's Whip: its skills are the only way to tell a tamed beast something. */
    @Nested
    class WhipOfABeastHandler {
        private static final int WHIP = 15_473;
        private static final int GOLDEN_SPICE = 15_474;
        private static final int ALPINE_KOOKABURRA = 18_869;
        private static final int RELEASE = 8_362;
        private static final int USE_ABILITY = 8_364;
        private static final int RELEASE_ALL = 8_378;
        private static final int FERAL_MIGHT = 6_431;
        private static final int FERAL_SHIELD = 6_666;
        private static final String INCORRECT_TARGET = "6290000000";

        @Test
        void useAbility_shouldBlessTheOwnerWithEverySkillOfTheBeast() {
            stage((fight, hero) -> {
                order(fight, hero, USE_ABILITY, beastOf(fight, hero));
                fight.play(Duration.ofSeconds(8));

                fight.act(() -> assertThat(List.of(FERAL_MIGHT, FERAL_SHIELD)).allMatch(hero::isAffectedBySkill));
            });
        }

        @Test
        void release_shouldLeaveTheOtherBeasts() {
            stage((fight, hero) -> {
                final TamedBeast released = beastOf(fight, hero);
                final TamedBeast kept = beastOf(fight, hero);

                order(fight, hero, RELEASE, released);

                fight.act(() -> assertThat(hero.getTrainedBeasts()).containsExactly(kept));
            });
        }

        @Test
        void releaseAll_shouldLeaveNone() {
            stage((fight, hero) -> {
                beastOf(fight, hero);
                beastOf(fight, hero);

                order(fight, hero, RELEASE_ALL, hero);

                fight.act(() -> assertThat(hero.getTrainedBeasts()).isEmpty());
            });
        }

        @Test
        void order_shouldBeRefused_whenTheBeastIsSomebodyElses() {
            stage((fight, hero) -> {
                final TamedBeast beast = beastOf(fight, hero);
                final Player[] stranger = new Player[1];
                fight.act(() -> stranger[0] = fight.player("stranger", PlayerClass.WARRIOR, 40));
                fight.record();

                order(fight, stranger[0], RELEASE, beast);

                assertThat(fight.got("stranger", INCORRECT_TARGET)).isTrue();
                fight.act(() -> assertThat(hero.getTrainedBeasts()).containsExactly(beast));
            });
        }

        private void stage(BiConsumer<RecordedFight, Player> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                final Player[] hero = new Player[1];
                fight.act(() -> hero[0] = fight.player("hero", PlayerClass.WARRIOR, 1));
                try {
                    scene.accept(fight, hero[0]);
                } finally {
                    fight.act(() -> {
                        final Collection<TamedBeast> beasts = hero[0].getTrainedBeasts();
                        if (beasts != null) {
                            beasts.forEach(TamedBeast::deleteMe);
                        }
                    });
                }
            }));
        }

        private static TamedBeast beastOf(RecordedFight fight, Player owner) {
            final TamedBeast[] beast = new TamedBeast[1];
            fight.act(() -> {
                beast[0] = new TamedBeast(ALPINE_KOOKABURRA, owner, GOLDEN_SPICE, 30, 1, 0, true);
                beast[0].addBeastSkill(SkillData.getInstance().getSkill(FERAL_MIGHT, 1));
                beast[0].addBeastSkill(SkillData.getInstance().getSkill(FERAL_SHIELD, 1));
            });
            return beast[0];
        }

        private static void order(RecordedFight fight, Player player, int order, Creature target) {
            fight.act(() -> {
                fight.equip(player, WHIP);
                assertThat(player.getKnownSkill(order))
                        .as("the whip gives the order")
                        .isNotNull();
                player.setTarget(target);
                player.useMagic(player.getKnownSkill(order), false, false);
            });
            fight.play(Duration.ofSeconds(1));
        }
    }

    /** A game master refuses whispers with one command and takes them again with the same one. */
    @Nested
    @Order(3)
    class WhispersRefused {
        private static final String ICONS_WITH_CHAT_BLOCKED = "f9000000000000000001000000";

        private void withAGameMaster(boolean answersAreTaken, Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final ChangedSetting<SilenceSettings> before = ChangedSetting.of(GameSettings.SILENCE);
                before.to("admits-answers=" + answersAreTaken);
                fight.act(() -> {
                    for (String name : List.of("master", "asker", "stranger")) {
                        CharInfoTable.getInstance().addName(fight.player(name, PlayerClass.WARRIOR, 1));
                    }
                });
                fight.record();
                try {
                    scene.accept(fight);
                } finally {
                    before.close();
                    fight.act(() -> {
                        for (String name : List.of("master", "asker", "stranger")) {
                            CharInfoTable.getInstance()
                                    .removeName(fight.creature(name).getObjectId());
                        }
                    });
                }
            }));
        }

        private static void switchSilence(RecordedFight fight) {
            fight.act(() -> AdminCommandHandler.getInstance()
                    .getHandler("admin_silence")
                    .onCommand("admin_silence", fight.creature("master")));
        }

        private boolean reaches(RecordedFight fight, String speaker, String receiver, String text) {
            fight.act(() -> context.getBean(Whispers.class)
                    .say(
                            fight.creature(speaker),
                            fight.<Player>creature(receiver).getName(),
                            text));
            return fight.read(receiver, text);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void whisper_shouldReachTheMaster_onlyWhileTheyTakeWhispers(boolean answersAreTaken) {
            withAGameMaster(answersAreTaken, fight -> {
                assertThat(reaches(fight, "asker", "master", "before")).isTrue();

                switchSilence(fight);
                assertThat(fight.got("master", ICONS_WITH_CHAT_BLOCKED)).isTrue();
                assertThat(reaches(fight, "asker", "master", "refused")).isFalse();

                switchSilence(fight);
                assertThat(reaches(fight, "asker", "master", "after")).isTrue();
            });
        }

        @Test
        void answer_shouldReachTheMaster_onlyOfWhomTheyHaveWrittenTo_untilTheySwitchAgain() {
            withAGameMaster(true, fight -> {
                switchSilence(fight);
                assertThat(reaches(fight, "master", "asker", "question")).isTrue();
                assertThat(reaches(fight, "asker", "master", "answer")).isTrue();
                assertThat(reaches(fight, "stranger", "master", "uninvited")).isFalse();

                switchSilence(fight);
                switchSilence(fight);
                assertThat(reaches(fight, "asker", "master", "too late")).isFalse();
            });
        }

        @Test
        void answer_shouldNotReachTheMaster_whereTheServerMakesNoExceptions() {
            withAGameMaster(false, fight -> {
                switchSilence(fight);
                assertThat(reaches(fight, "master", "asker", "question")).isTrue();
                assertThat(reaches(fight, "asker", "master", "answer")).isFalse();
            });
        }
    }
}

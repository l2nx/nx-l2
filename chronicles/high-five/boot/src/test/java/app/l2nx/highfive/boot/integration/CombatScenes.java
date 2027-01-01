/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.boot.integration.recording.CastRefusals;
import app.l2nx.highfive.boot.integration.recording.DamageCases;
import app.l2nx.highfive.boot.integration.recording.DoorCases;
import app.l2nx.highfive.boot.integration.recording.FightScenes;
import app.l2nx.highfive.boot.integration.recording.FightSpeeds;
import app.l2nx.highfive.boot.integration.recording.Ground;
import app.l2nx.highfive.boot.integration.recording.RecordedFight;
import app.l2nx.highfive.boot.integration.recording.VoyageScenes;
import app.l2nx.highfive.boot.integration.recording.VoyageSpeeds;
import app.l2nx.highfive.boot.integration.recording.WornScenes;
import app.l2nx.highfive.combat.CombatSettings;
import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.DeathPenalty;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.Unkillable;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.EffectPoint;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.entity.actor.view.PlayerLooks;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.inventory.command.SwitchAutoShots;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.olympiad.AbstractOlympiadGame;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameNonClassed;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.olympiad.Participant;
import app.l2nx.highfive.mechanics.olympiad.Spectators;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.GroundPoint;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillOperateType;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.ModifierTemplate;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.olympiad.OlympiadSettings;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.shortcut.Shortcut;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.skill.Charges;
import app.l2nx.highfive.skill.ClassSkills;
import app.l2nx.highfive.skill.Hits;
import app.l2nx.highfive.skill.SkillLearningSettings;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.subclass.ClassTransfers;
import app.l2nx.highfive.subclass.Subclasses;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.AirshipDock;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.world.combat.Hostility;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

/** Blows, casts, buffs and what they are reckoned from. */
abstract class CombatScenes extends HighFiveServerTest {
    @Nested
    @Order(3)
    class Casts {
        @ParameterizedTest(name = "skill {0}")
        @CsvSource({"1171, 6, 17", "103, 10, 19"})
        void getTargetList_shouldKeepTheLimitOfTheSkill_whenMoreStandAround(int skillId, int least, int most) {
            final int[] found = new int[1];
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, skillId, fight -> {
                fight.act(() -> {
                    fight.player("hero", PlayerClass.MAGE, 1);
                    for (int i = 0; i < 30; i++) {
                        fight.monster("monster" + i, 20 + i).disableCoreAI(true);
                    }
                    // One of the skills needs a corpse, the other goes around the caster.
                    fight.<Creature>creature("monster0").doDie(null);
                });
                fight.act(() -> {
                    final Creature hero = fight.creature("hero");
                    hero.setTarget(fight.creature("monster0"));
                    found[0] = SkillData.getInstance()
                            .getSkill(skillId, 1)
                            .getTargetList(hero)
                            .size();
                });
            }));

            assertThat(found[0]).isBetween(least, most);
        }

        /** The share is of the maximum before the skill. */
        @ParameterizedTest(name = "level {0} at {1} % of the HP gives {2} %")
        @CsvSource({"1, 100, 10", "1, 50, 10", "6, 100, 35", "6, 50, 35", "201, 100, 35"})
        void battleRoar_shouldRestoreAsMuchAsItRaisesTheMaximumBy(int level, int fullness, int share) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, level, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.WARRIOR, 1));
                fight.act(() -> {
                    final Creature hero = fight.creature("hero");
                    final double before = hero.getMaxHp();
                    Health.setHp(hero, before * fullness / 100);

                    SkillData.getInstance().getSkill(BATTLE_ROAR, level).applyEffects(hero, hero);

                    assertThat((double) hero.getMaxHp()).isCloseTo(before * (100 + share) / 100, within(2.0));
                    assertThat(hero.getCurrentHp()).isCloseTo(before * (fullness + share) / 100, within(2.0));
                });
            }));
        }

        @ParameterizedTest(name = "skill {0}")
        @ValueSource(ints = {MANA_BURN, MANA_STORM, FIRE_VORTEX})
        void manaBurn_shouldTakeNothingFromAPeacefulNpc(int skillId) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    fight.player("hero", PlayerClass.MAGE, 1);
                    fight.monster("monster", 20).disableCoreAI(true);
                    final Merchant merchant = new Merchant(NpcData.getInstance().getTemplate(MERCHANT));
                    Health.fillHpMp(merchant);
                    fight.place("merchant", merchant, 40);
                });
                fight.act(() -> {
                    final Creature merchant = fight.creature("merchant");
                    final Creature monster = fight.creature("monster");
                    final double full = merchant.getCurrentMp();
                    assertThat(full).isPositive();

                    burn(skillId, fight.creature("hero"), merchant);
                    burn(skillId, fight.creature("hero"), monster);

                    assertThat(merchant.getCurrentMp()).isEqualTo(full);
                    assertThat(monster.getCurrentMp()).isLessThan(monster.getMaxMp());
                });
            }));
        }

        /** What the skill does to the MP of its target, once. */
        private static void burn(int skillId, Creature hero, Creature target) {
            final Skill skill = SkillData.getInstance().getSkill(skillId, 1);
            for (AbstractEffect effect : skill.getEffects(EffectScope.GENERAL)) {
                switch (effect.getClass().getSimpleName()) {
                    case "MagicalDamageMp" -> effect.onStart(hero, target, skill);
                    case "ManaDamOverTime" -> effect.onActionTime(hero, target, skill);
                    default -> {}
                }
            }
        }

        private static final int BATTLE_ROAR = 121;
        private static final int MANA_BURN = 1_398;
        private static final int MANA_STORM = 1_399;
        private static final int FIRE_VORTEX = 1_339;
        private static final int MERCHANT = 30_001;
        private static final int DAY_OF_DOOM = 1_422;
        private static final int DAY_OF_DOOM_SYMBOL = 13_028;
        private static final int ANTI_SUMMONING_FIELD = 1_424;
        private static final int ANTI_SUMMONING_SYMBOL = 13_030;
        private static final int AIR_BLINK = 885;
        private static final int STONE_OF_MANA = 2_793;
        private static final int MAGIC_SYMBOL = 8_876;

        private Player player;

        @BeforeEach
        void spawn() {
            // Not of a StatScenario: that one is in the world already, and entering twice logs a player out as a
            // duplicate.
            player = onLoop(() -> StatScenario.player(PlayerClass.ARCHMAGE, 80));
            onLoop(() -> {
                player.spawnMe(1, 1, 0);
                Skills.grant(player, SkillSource.LEARNED, List.of(skill(DAY_OF_DOOM), skill(ANTI_SUMMONING_FIELD)));
                Health.fillHpMp(player);
                return player.getInventory().addItem(ItemProcessType.REWARD, MAGIC_SYMBOL, 2, player, null);
            });
        }

        @AfterEach
        void leave() {
            onLoop(() -> {
                World.getVisibleObjects(player, EffectPoint.class).forEach(EffectPoint::deleteMe);
                player.abortCast();
                player.getStatus().stopHpMpRegeneration();
                player.decayMe();
                World.removeObject(player);
                return null;
            });
        }

        @Test
        void groundSkill_shouldLandWhereItWasStarted_whenAnotherPointIsSentMeanwhile() {
            onLoop(() -> {
                castAt(DAY_OF_DOOM, 1, 301);
                castAt(DAY_OF_DOOM, 301, 1);
                return null;
            });

            assertThat(symbolsOnceTheCastIsOver()).containsExactly(List.of(DAY_OF_DOOM_SYMBOL, 1, 301));
            // One less than a quarter of the circle, by rounding.
            assertThat(onLoop(player::getHeading)).isEqualTo(16_383);
        }

        @Test
        void abortCast_shouldEndTheMainCast_whenASimultaneousOneRunsBesideIt() {
            onLoop(() -> {
                castAt(DAY_OF_DOOM, 1, 301);
                player.doSimultaneousCast(skill(STONE_OF_MANA));
                // In the second phase of the simultaneous cast, on the clock of the loop.
                return WorldPartition.loop()
                        .schedule(
                                () -> {
                                    player.abortCast();
                                    castAt(ANTI_SUMMONING_FIELD, 301, 1);
                                },
                                200,
                                TimeUnit.MILLISECONDS);
            });

            assertThat(symbolsOnceTheCastIsOver()).containsExactly(List.of(ANTI_SUMMONING_SYMBOL, 301, 1));
        }

        @Test
        void airBlink_shouldLeaveThePlayerFree_whenNobodyIsAround() {
            assertThat(onLoop(() -> player.useMagic(skill(AIR_BLINK), false, false)))
                    .isTrue();

            await().atMost(Duration.ofSeconds(10)).until(() -> !onLoop(() -> isBusy(player)));
        }

        private static boolean isBusy(Player player) {
            return player.isAttackingNow()
                    || player.isRangeAttackingNow()
                    || player.isCastingNow()
                    || player.isCastingSimultaneouslyNow();
        }

        private void castAt(int skillId, int x, int y) {
            GroundPoint.cast(player, player.getKnownSkill(skillId), new Location(x, y, 0), false, false);
            assertThat(player.isCastingNow()).as("the cast started").isTrue();
        }

        private List<List<Integer>> symbolsOnceTheCastIsOver() {
            await().atMost(Duration.ofSeconds(30)).until(() -> !onLoop(player::isCastingNow));
            return onLoop(() -> World.getVisibleObjects(player, EffectPoint.class).stream()
                    .map(symbol -> List.of(symbol.getId(), symbol.getX(), symbol.getY()))
                    .toList());
        }

        private static Skill skill(int id) {
            return SkillData.getInstance().getSkill(id, 1);
        }
    }

    @Nested
    @Order(3)
    class ChainHeal {
        private static final int CHAIN_HEAL = 1_553;

        /** The nearest are hurt the least, so the order by distance would leave out the wrong ones. */
        @Test
        void chainHeal_shouldReachTheTenMostInjuredBesideItsTarget() {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.CARDINAL, 85, 1);
                    final Player target = fight.player("target", PlayerClass.CARDINAL, 85, 20);
                    for (int i = 1; i <= 20; i++) {
                        final Player friend = fight.player("friend" + i, PlayerClass.CARDINAL, 85, 20 + (i * 10));
                        Health.setHp(friend, friend.getMaxHp() * (1 - (i * 0.02)));
                    }

                    final List<WorldObject> reached =
                            SkillData.getInstance().getSkill(CHAIN_HEAL, 1).getTargetList(hero, false, target);

                    assertThat(reached).first().isSameAs(target);
                    assertThat(reached.subList(1, reached.size()))
                            .containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(11, 20)
                                    .mapToObj(i -> fight.<Player>creature("friend" + i))
                                    .toList());
                });
            }));
        }
    }

    /** Force and souls as the client counts them. */
    @Nested
    @Order(3)
    class ChargesAndSouls {
        private static final int SONIC_FOCUS = 8;
        private static final int BREAK_DURESS = 461;
        private static final int SOUL_MASTERY = 467;
        private static final int LIFE_TO_SOUL = 502;
        private static final int CREATE_DARK_SEED = 513;
        private static final int ABYSSAL_BLAZE = 1_433;
        private static final Map<Integer, String> MESSAGES =
                Map.of(323, "force is", 324, "force is full", 2162, "souls are", 2163, "souls are full");
        private static final Pattern GOT = Pattern.compile("(\\d+) hero gets (f9|62)([0-9a-f]+)");

        @Test
        void client_shouldBeToldOfEachChange() {
            assertThat(shown(fight -> {
                        for (int i = 0; i < 4; i++) {
                            hit(fight, SONIC_FOCUS, 3);
                        }
                        cast(fight, BREAK_DURESS);
                        for (int i = 0; i < 3; i++) {
                            hit(fight, LIFE_TO_SOUL, 3);
                        }
                        cast(fight, CREATE_DARK_SEED);
                    }))
                    .extracting(Shown::what)
                    .containsExactly(
                            "force is",
                            "1 and 0",
                            "force is",
                            "2 and 0",
                            "force is full",
                            "3 and 0",
                            "force is full",
                            "1 and 0",
                            "souls are",
                            "1 and 3",
                            "souls are",
                            "1 and 5",
                            "souls are full",
                            "1 and 4");
        }

        /** Ten minutes after the last change of its own. */
        @Test
        void forceAndSouls_shouldEndEachInItsTime() {
            assertThat(shown(fight -> {
                        hit(fight, SONIC_FOCUS, 3);
                        hit(fight, LIFE_TO_SOUL, 1);
                        fight.play(Duration.ofMinutes(4));
                        hit(fight, LIFE_TO_SOUL, 1);
                        fight.play(Duration.ofMinutes(5));
                        hit(fight, SONIC_FOCUS, 3);
                        fight.play(Duration.ofMinutes(11));
                    }))
                    .filteredOn(shown -> shown.what.contains("and"))
                    .containsExactly(
                            new Shown(0, "1 and 0"),
                            new Shown(0, "1 and 1"),
                            new Shown(4, "1 and 2"),
                            new Shown(9, "2 and 2"),
                            new Shown(14, "2 and 0"),
                            new Shown(19, "0 and 0"));
        }

        /** The skill takes five at most; each it takes adds 4.8 % to its damage. */
        @ParameterizedTest(name = "{0} and {1} souls")
        @CsvSource({"1, 2, 1.144", "2, 3, 1.24", "5, 2, 1.24"})
        void souls_shouldAddToTheDamage_asManyAsTheSkillTakes(int first, int second, double expected) {
            // Force does nothing to it, and is gathered with as many rolls of the dice.
            final double without = damageAfter(SONIC_FOCUS, 1, 1);

            // Whole points of about forty.
            assertThat(damageAfter(LIFE_TO_SOUL, first, second)).isCloseTo(without * expected, within(1.0));
        }

        /** Of a blaze, after the skill was used at these two levels. */
        private double damageAfter(int skillId, int first, int second) {
            final double[] damage = new double[1];
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.TROOPER, 1);
                    Skills.grant(hero, SkillSource.LEARNED, List.of(skill(SOUL_MASTERY, 3), skill(ABYSSAL_BLAZE, 10)));
                    final Monster monster = fight.monster("monster", 100);
                    monster.disableCoreAI(true);
                    hero.setTarget(monster);
                });
                hit(fight, skillId, first);
                hit(fight, skillId, second);
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    assertThat(hero.useMagic(hero.getKnownSkill(ABYSSAL_BLAZE), true, false))
                            .isTrue();
                });
                fight.playUntil(() -> {
                    final Creature monster = fight.creature("monster");
                    damage[0] = monster.getMaxHp() - monster.getCurrentHp();
                    return damage[0] > 0;
                });
                fight.act(() -> assertThat(fight.creature("monster").isDead())
                        .as("the blow is shown whole")
                        .isFalse());
            }));
            return damage[0];
        }

        private record Shown(long minute, String what) {}

        private List<Shown> shown(Consumer<RecordedFight> scene) {
            final List<Shown> shown = new ArrayList<>();
            onLoop(() -> {
                final List<String> lines = RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                    fight.act(() -> Skills.grant(
                            fight.player("hero", PlayerClass.TROOPER, 1),
                            SkillSource.LEARNED,
                            List.of(skill(SOUL_MASTERY, 1), skill(BREAK_DURESS, 1), skill(CREATE_DARK_SEED, 1))));
                    fight.play(Duration.ofSeconds(1));
                    fight.record();
                    scene.accept(fight);
                });
                for (String line : lines) {
                    final Matcher got = GOT.matcher(line);
                    if (!got.matches()) {
                        continue;
                    }
                    final String body = got.group(3);
                    final String what = got.group(2).equals("f9")
                            ? number(body, 0) + " and " + number(body, 8)
                            : MESSAGES.get(number(body, 0));
                    if (what != null) {
                        shown.add(new Shown(Long.parseLong(got.group(1)) / 60_000, what));
                    }
                }
                return null;
            });
            return shown;
        }

        /** @param at which number of the packet, all of four bytes with the lowest first */
        private static int number(String hex, int at) {
            return Integer.reverseBytes(Integer.parseUnsignedInt(hex.substring(at * 8, at * 8 + 8), 16));
        }

        private static void hit(RecordedFight fight, int skillId, int level) {
            fight.act(() -> {
                final Creature hero = fight.creature("hero");
                skill(skillId, level).applyEffects(hero, hero);
            });
        }

        private static void cast(RecordedFight fight, int skillId) {
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                assertThat(hero.useMagic(hero.getKnownSkill(skillId), false, false))
                        .isTrue();
            });
            fight.playUntil(() -> !fight.<Player>creature("hero").isCastingNow());
        }

        private static Skill skill(int id, int level) {
            return SkillData.getInstance().getSkill(id, level);
        }
    }

    /** A skill at more than {@code CrowdHit.AT_ONCE}: some are hit at once, the turn of the others comes later. */
    @Nested
    @Order(3)
    class CrowdHits {
        private static final int CROWD = 30;
        private static final int ANTHARAS_STUN = 4_106;
        private static final int MIGHT = 1_068;
        // It does nothing but damage: what hurts later would hide a blow that never came.
        private static final int BREATH_ATTACK = 4_110;

        @Test
        void hit_shouldHurtTheLastInTheQueue_whenTheBossDiesInTheSamePass() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                fight.act(() -> {
                    hit(boss, ANTHARAS_STUN, crowd);
                    assertThat(unhurt(crowd)).isNotEmpty();
                    boss.doDie(null);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(unhurt(crowd)).isEmpty());
            });
        }

        @Test
        void hit_shouldHurtTheLastInTheQueue_whenThePlayerDiedAndWentToTheVillage() {
            stage(fight -> {
                final List<Creature> crowd = new ArrayList<>();
                fight.act(() -> {
                    fight.player("hero", PlayerClass.MAGE, 1);
                    for (int i = 0; i < CROWD; i++) {
                        final Npc monster = fight.monster("monster" + i, 20 + i);
                        monster.disableCoreAI(true);
                        crowd.add(monster);
                    }
                });
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    hit(hero, BREATH_ATTACK, crowd);
                    assertThat(unhurt(crowd)).isNotEmpty();
                    hero.doDie(null);
                    hero.teleToLocation(83_400, 147_943, -3_404);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(unhurt(crowd)).isEmpty());
            });
        }

        @Test
        void hit_shouldSpareTheRest_whenTheBossIsGone() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                final List<Creature> spared = new ArrayList<>();
                fight.act(() -> {
                    hit(boss, ANTHARAS_STUN, crowd);
                    spared.addAll(unhurt(crowd));
                    boss.deleteMe();
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(unhurt(crowd)).isNotEmpty().containsExactlyElementsOf(spared));
            });
        }

        @Test
        void hit_shouldHurtAPlayerAtOnce_whenItLeavesBeforeItsTurn() {
            atACrowdOfPlayers((fight, boss, crowd) -> fight.act(() -> {
                hit(boss, ANTHARAS_STUN, crowd);
                final Creature last = crowd.getLast();
                assertThat(unhurt(crowd)).contains(last);

                MassWork.finish(last.controller());

                assertThat(unhurt(crowd)).isNotEmpty().doesNotContain(last);
            }));
        }

        @Test
        void hit_shouldSpareAPlayer_whenItWasTeleportedBeforeItsTurn() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                fight.act(() -> {
                    hit(boss, ANTHARAS_STUN, crowd);
                    crowd.getLast().setXYZ(5_000, 1, 0);
                    crowd.get(CROWD - 2).setXYZ(500, 1, 0);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(unhurt(crowd)).containsExactly(crowd.getLast()));
            });
        }

        @Test
        void hit_shouldLeaveTheNextShotCharged_whenItIsLoadedBeforeTheLastTurn() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                fight.act(() -> {
                    boss.setChargedShot(ShotType.SOULSHOTS, true);
                    hit(boss, ANTHARAS_STUN, crowd);
                    boss.setChargedShot(ShotType.SOULSHOTS, true);
                    boss.setChargedShot(ShotType.SPIRITSHOTS, false);
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> {
                    assertThat(unhurt(crowd)).isEmpty();
                    assertThat(boss.isChargedShot(ShotType.SOULSHOTS)).isTrue();
                    assertThat(boss.isChargedShot(ShotType.SPIRITSHOTS)).isFalse();
                });
            });
        }

        @Test
        void hit_shouldLeaveTheKillToTheOther_whenItComesBeforeTheTurn() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                final List<Creature> killers = new ArrayList<>();
                fight.act(() -> {
                    final Player other = fight.player("other", PlayerClass.WARRIOR, 10);
                    final Creature last = crowd.getLast();
                    Unkillable.end(last);
                    last.addListener(new ConsumerEventListener(
                            last,
                            EventType.ON_CREATURE_DEATH,
                            (OnCreatureDeath death) -> killers.add(death.attacker()),
                            this));
                    hit(boss, ANTHARAS_STUN, crowd);
                    assertThat(unhurt(crowd)).contains(last);

                    last.reduceCurrentHp(1_000_000, other, null);

                    assertThat(killers).containsExactly(other);
                });
            });
        }

        @Test
        void hit_shouldKnowWhereEachStood_whenTheFirstTurnMovesTheNext() {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                // The arrival of the crowd has taken the share of its moment: the first is hit at once only later.
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    final Creature first = crowd.getFirst();
                    Unkillable.end(first);
                    Health.setHp(first, 1);
                    first.addListener(new ConsumerEventListener(
                            first,
                            EventType.ON_CREATURE_DEATH,
                            (OnCreatureDeath _) -> crowd.get(1).setXYZ(5_000, 1, 0),
                            this));
                    hit(boss, BREATH_ATTACK, crowd);
                    assertThat(first.isDead()).isTrue();
                });
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(unhurt(crowd)).containsExactly(crowd.get(1)));
            });
        }

        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void hit_shouldDoNothingToTheCasterItself_whenItDiedBeforeTheEnd(boolean dies) {
            atACrowdOfPlayers((fight, boss, crowd) -> {
                final List<Creature> given = new ArrayList<>();
                final Skill skill = new Skill(
                        new StatSet(Map.of("skill_id", 1_000_000, "level", 1, "operateType", SkillOperateType.A1)));
                skill.addEffect(EffectScope.SELF, new AbstractEffect(new StatSet(Map.of("name", "self")), null) {
                    @Override
                    public boolean isInstant() {
                        return true;
                    }

                    @Override
                    public void onStart(Creature effector, Creature effected, Skill skill) {
                        given.add(effected);
                    }
                });
                fight.act(() -> {
                    Hits.hit(boss, skill, new ArrayList<>(crowd));
                    assertThat(given).isEmpty();
                    if (dies) {
                        boss.doDie(null);
                    }
                });
                fight.play(Duration.ofSeconds(3));

                assertThat(given).isEqualTo(dies ? List.of() : List.of(boss));
            });
        }

        @Test
        void hit_shouldGiveTheBuffToAll_whenMoreThanThatManyAreHelped() {
            atACrowdOfPlayers((fight, _, crowd) -> {
                fight.act(() -> hit(crowd.getFirst(), MIGHT, crowd));
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> assertThat(crowd).allMatch(player -> player.isAffectedBySkill(MIGHT)));
            });
        }

        private void atACrowdOfPlayers(AtACrowd scene) {
            stage(fight -> {
                final List<Creature> crowd = new ArrayList<>();
                fight.act(() -> {
                    fight.monster("boss", 1).disableCoreAI(true);
                    for (int i = 0; i < CROWD; i++) {
                        final Creature player = fight.player("player" + i, PlayerClass.WARRIOR, 20 + i);
                        Unkillable.begin(player);
                        crowd.add(player);
                    }
                });
                scene.play(fight, fight.creature("boss"), crowd);
            });
        }

        // Each piece takes half of what an interval has for all.
        private void stage(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final long[] nanos = new long[1];
                final MassWork before = MassWork.swap(new MassWork(() -> nanos[0] += 3_000_000));
                try {
                    scene.accept(fight);
                    // The rest of the queue, before it is another one again.
                    fight.play(Duration.ofSeconds(3));
                } finally {
                    MassWork.swap(before);
                }
            }));
        }

        private static void hit(Creature caster, int skillId, List<Creature> crowd) {
            Hits.hit(caster, SkillData.getInstance().getSkill(skillId, 1), new ArrayList<>(crowd));
        }

        private static List<Creature> unhurt(List<Creature> crowd) {
            return crowd.stream()
                    .filter(creature -> creature.getCurrentHp() >= creature.getMaxHp())
                    .toList();
        }

        @FunctionalInterface
        private interface AtACrowd {
            void play(RecordedFight fight, Creature boss, List<Creature> crowd);
        }
    }

    @Nested
    @Order(3)
    class CubicsOfAPlayer {
        private static final int STORM = 10;
        private static final int VAMPIRIC = 22;
        private static final int PHANTOM = 33;
        private static final int LIFE = 67;
        private static final int CUBIC_MASTERY = 143;

        private final List<List<Integer>> shown = new ArrayList<>();

        @Test
        void summon_shouldSendTheOldestAway_whenThereAreTooMany() {
            play(fight -> {
                summon(fight, STORM);
                summon(fight, VAMPIRIC);
                fight.act(() -> Skills.add(fight.creature("hero"), SkillSource.LEARNED, skill(CUBIC_MASTERY)));
                summon(fight, PHANTOM);
                // From now on it is the younger one.
                summon(fight, VAMPIRIC);
                summon(fight, LIFE);
            });

            assertThat(shown).containsExactly(List.of(1), List.of(2), List.of(2, 5), List.of(2, 5), List.of(2, 3));
        }

        @Test
        void eachCubic_shouldLeaveAfterItsQuarterOfAnHour() {
            play(fight -> {
                fight.act(() -> Skills.add(fight.creature("hero"), SkillSource.LEARNED, skill(CUBIC_MASTERY)));
                summon(fight, STORM);
                fight.play(Duration.ofMinutes(5));
                summon(fight, VAMPIRIC);
                fight.play(Duration.ofMinutes(9));
                look(fight);
                fight.play(Duration.ofMinutes(2));
                look(fight);
                fight.play(Duration.ofMinutes(5));
                look(fight);
            });

            assertThat(shown).containsExactly(List.of(1), List.of(1, 2), List.of(1, 2), List.of(2), List.of());
        }

        @Test
        void death_shouldSendThemAway() {
            play(fight -> {
                summon(fight, STORM);
                fight.act(() -> fight.<Creature>creature("hero").doDie(null));
                look(fight);
            });

            assertThat(shown).containsExactly(List.of(1), List.of());
        }

        @Test
        void cubic_shouldStrikeTheTarget_onceItsMasterFights() {
            final double[] lowest = {Double.MAX_VALUE, Double.MAX_VALUE};
            play(fight -> {
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    final Monster monster = fight.monster("monster", 40);
                    monster.disableCoreAI(true);
                    monster.addDamageHate(hero, 0, 1);
                    hero.setTarget(monster);
                });
                summon(fight, STORM);
                watch(fight, lowest, 0);
                fight.act(() -> AttackStanceTaskManager.getInstance().addAttackStanceTask(fight.creature("hero")));
                watch(fight, lowest, 1);
                fight.act(() -> AttackStanceTaskManager.getInstance().removeAttackStanceTask(fight.creature("hero")));
            });

            assertThat(lowest[0]).as("before the fight").isEqualTo(1);
            assertThat(lowest[1]).as("in the fight").isLessThan(1);
        }

        /** Five minutes; the share of its HP the monster has left at the worst of times. */
        private static void watch(RecordedFight fight, double[] lowest, int at) {
            for (int second = 0; second < 300; second++) {
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    final Creature monster = fight.creature("monster");
                    lowest[at] = Math.min(lowest[at], monster.getCurrentHp() / monster.getMaxHp());
                });
            }
        }

        private void play(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.MAGE, 1));
                scene.accept(fight);
            }));
        }

        private void summon(RecordedFight fight, int skillId) {
            fight.act(() -> {
                final Creature hero = fight.creature("hero");
                skill(skillId).applyEffects(hero, hero);
            });
            look(fight);
        }

        private void look(RecordedFight fight) {
            fight.act(() -> shown.add(Arrays.stream(new PlayerLooks(fight.creature("hero")).cubicIds())
                    .boxed()
                    .toList()));
        }

        private static Skill skill(int id) {
            return SkillData.getInstance().getSkill(id, 1);
        }
    }

    /** Only by {@code measureFights}: it takes a minute and checks nothing but that every blow and skill lands. */
    @Nested
    @Order(3)
    @Tag("fight-speed")
    class FightSpeed {
        @Test
        void measure() {
            onLoop(() -> RecordedFight.stageForMeasuring(context, StatScenario::player, 1, FightSpeeds::mix));
            // The first time warms up what all of them run, or whoever comes first pays for it.
            for (String time : List.of("WARM-UP ", "SPEED ")) {
                FightSpeeds.all().forEach((name, scene) -> {
                    final String speed = onLoop(() -> speedOf(scene));
                    System.out.println(time + name + "|" + speed);
                });
            }
        }

        @ParameterizedTest(name = "{0} passengers")
        @ValueSource(ints = {0, 50, 500})
        void voyage(int passengers) {
            // The first voyage warms up.
            for (String time : List.of("WARM-UP ", "SPEED ")) {
                final String[] speed = new String[1];
                onLoop(() -> RecordedFight.stage(
                        context, StatScenario::player, 1, fight -> speed[0] = VoyageSpeeds.measure(fight, passengers)));
                System.out.println(time + "ship with " + passengers + " passengers|" + speed[0]);
            }
        }

        private String speedOf(Function<RecordedFight, FightSpeeds.Measured> scene) {
            final String[] speed = new String[1];
            RecordedFight.stageForMeasuring(
                    context,
                    StatScenario::player,
                    1,
                    fight -> speed[0] = FightSpeeds.measure(fight, scene.apply(fight)));
            return speed[0];
        }
    }

    /** What the clients of protocol 267 get in a fight. The files are what the packets did before combat had events. */
    @Nested
    @Order(3)
    class Fights {
        static Stream<String> scenes() {
            return FightScenes.all().keySet().stream();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("scenes")
        void fight_shouldSendWhatIsRecorded(String scene) throws IOException {
            final List<String> actual = onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    scene.hashCode(),
                    FightScenes.all().get(scene)));

            final String file = scene.replace(' ', '-') + ".txt";
            write(ofTheRun("fights"), file, actual);
            assertThat(byClient(actual)).isEqualTo(byClient(recorded("/fights/" + file)));
        }

        static Stream<String> voyages() {
            return VoyageScenes.all().keySet().stream();
        }

        /** Every ship on its whole way: where it is, and what the clients get of it. */
        @ParameterizedTest(name = "{0}")
        @MethodSource("voyages")
        void voyage_shouldSendWhatIsRecorded(String scene) throws IOException {
            final List<String> actual = onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    scene.hashCode(),
                    VoyageScenes.all().get(scene)));

            final String file = scene.replace(' ', '-') + ".txt";
            write(ofTheRun("voyages"), file, actual);
            assertThat(byClient(actual)).isEqualTo(byClient(recorded("/voyages/" + file)));
        }

        /** Otherwise an airship comes in and is not in the dock, or leaves and is in it again. */
        @Test
        void docksOfClans_shouldLieWhereTheWayInEndsAndTheWayOutDoesNot() {
            onLoop(() -> {
                final Map<?, ?> docks =
                        (Map<?, ?>) ReflectionTestUtils.getField(context.getBean(AirShipManager.class), "docks");
                assertThat(docks).hasSize(4);
                for (Object open : docks.values()) {
                    final AirshipDock dock = ReflectionTestUtils.invokeMethod(open, "getDock");
                    final ScriptZone zone = ZoneManager.getInstance().getZoneById(dock.zoneId(), ScriptZone.class);
                    assertThat(zone.isInsideZone(dock.arrival().getLast()))
                            .as("the way into %s", dock)
                            .isTrue();
                    assertThat(zone.isInsideZone(dock.departure().getLast()))
                            .as("the way out of %s", dock)
                            .isFalse();
                }
                return docks;
            });
        }

        @ParameterizedTest
        @EnumSource(VehicleKind.class)
        void teleport_shouldTakeThePassengerAlongOnlyWithTheShip(VehicleKind kind) {
            onLoop(() -> RecordedFight.stage(
                    context, StatScenario::player, 7, fight -> VoyageScenes.teleports(fight, kind)));
        }

        /** Random cases with one seed: what is left of everybody is what it was before the damage had one method. */
        @Test
        void damage_shouldLeaveWhatIsRecorded_inRandomCases() throws IOException {
            final List<String> actual = new ArrayList<>();
            onLoop(() -> RecordedFight.stage(
                    context, StatScenario::player, 1, fight -> DamageCases.play(fight, 1, 3_000, actual)));

            final Path written = Path.of(System.getProperty("java.io.tmpdir"), "fights", "damage-cases.txt");
            Files.createDirectories(written.getParent());
            Files.write(written, actual);
            try (InputStream recorded = getClass().getResourceAsStream("/damage-cases.txt")) {
                assertThat(recorded).as("a record of the cases").isNotNull();
                assertThat(actual)
                        .containsExactlyElementsOf(new String(recorded.readAllBytes(), StandardCharsets.UTF_8)
                                .lines()
                                .toList());
            }
        }

        /** What a gate and a wall make of a blow, a skill and every effect there is. */
        @Test
        void door_shouldTakeWhatIsRecorded() throws IOException {
            final List<String> actual = new ArrayList<>();
            DoorCases.all()
                    .forEach((name, scene) -> onLoop(() -> RecordedFight.stage(
                            context,
                            StatScenario::player,
                            name.hashCode(),
                            fight -> actual.add(name + ": " + scene.apply(fight)))));

            write(ofTheRun("fights"), "door-cases.txt", actual);
            assertThat(actual).isEqualTo(recorded("/door-cases.txt"));
        }

        /** Of two reasons not to use a skill the player hears the same one as ever. */
        @Test
        void useMagic_shouldRefuseAsIsRecorded() throws IOException {
            final List<String> actual = CastRefusals.all(
                    scene -> onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, scene)));

            write(ofTheRun("fights"), "cast-refusals.txt", actual);
            assertThat(actual).isEqualTo(recorded("/cast-refusals.txt"));
        }

        // No client can tell whether another one got its packet before or after.
        private static Map<String, List<String>> byClient(List<String> lines) {
            return lines.stream().collect(Collectors.groupingBy(line -> line.split(" ", 3)[1]));
        }
    }

    /** Who wears what is above their grade fights worse for it. */
    @Nested
    @Order(3)
    class GradePenalty {
        private static final int FALCHION = 68;
        private static final int SWORD_OF_NIGHTMARE_C = 134;
        private static final int KRIS_B = 229;
        private static final int ZUBEIS_BREASTPLATE_B = 357;
        private static final int TALLUM_BLADE_A = 80;
        private static final int GRADE_C = 2;

        private static String afterPuttingOn(RecordedFight fight, int item) {
            final String[] penalties = new String[1];
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                fight.equip(hero, item);
                hero.updateAndBroadcastStatus();
            });
            fight.play(Duration.ofMillis(200));
            fight.act(() -> {
                final Player hero = fight.creature("hero");
                penalties[0] = "weapon "
                        + Skills.levelFrom(hero, SkillSource.GRADE_PENALTY, CommonSkill.WEAPON_GRADE_PENALTY.getId())
                        + ", armour "
                        + Skills.levelFrom(hero, SkillSource.GRADE_PENALTY, CommonSkill.ARMOR_GRADE_PENALTY.getId());
            });
            return penalties[0];
        }

        @Test
        void penalty_shouldBeTheDistanceToTheGrade_apartForWeaponAndArmour() {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> Skills.add(
                        fight.player("hero", PlayerClass.WARRIOR, 1),
                        SkillSource.LEARNED,
                        SkillData.getInstance().getSkill(CommonSkill.EXPERTISE.getId(), GRADE_C)));

                assertThat(afterPuttingOn(fight, FALCHION)).isEqualTo("weapon 0, armour 0");
                assertThat(afterPuttingOn(fight, SWORD_OF_NIGHTMARE_C)).isEqualTo("weapon 0, armour 0");
                assertThat(afterPuttingOn(fight, KRIS_B)).isEqualTo("weapon 1, armour 0");
                assertThat(afterPuttingOn(fight, ZUBEIS_BREASTPLATE_B)).isEqualTo("weapon 1, armour 1");
                assertThat(afterPuttingOn(fight, TALLUM_BLADE_A)).isEqualTo("weapon 2, armour 1");
                assertThat(afterPuttingOn(fight, FALCHION)).isEqualTo("weapon 0, armour 1");
            }));
        }
    }

    @Nested
    @Order(3)
    class HitsNobody {
        private static final int BLINK = 1_448;
        private static final int BLINK_RADIUS = 400;
        private static final int VENGEANCE = 368;

        /** A bystander may not be hit: the blow finds nobody then, too. */
        @ParameterizedTest(name = "a bystander: {0}")
        @ValueSource(booleans = {false, true})
        void blink_shouldThrowItsCasterBack_whenThereIsNobodyToHit(boolean bystander) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final int[] from = new int[2];
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.MAGE, 1_000);
                    if (bystander) {
                        fight.player("bystander", PlayerClass.WARRIOR, 1_050);
                    }
                    from[0] = hero.getX();
                    from[1] = hero.getY();
                    assertThat(app.l2nx.highfive.skill.Casts.start(
                                    hero, SkillData.getInstance().getSkill(BLINK, 1), false))
                            .isTrue();
                });
                fight.play(Duration.ofSeconds(2));

                fight.act(() -> assertThat(fight.creature("hero").calculateDistance2D(from[0], from[1], 0))
                        .isCloseTo(BLINK_RADIUS, within(2.0)));
            }));
        }

        @Test
        void vengeance_shouldProtectItsCaster_whenNobodyIsAround() {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 1_000);
                    Hits.hit(hero, SkillData.getInstance().getSkill(VENGEANCE, 1), new ArrayList<>());

                    assertThat(hero.isAffectedBySkill(VENGEANCE)).isTrue();
                });
            }));
        }
    }

    /** Healers learn a skill of each other for it. It is given with the class; the login only makes up for what is missing. */
    @Nested
    @Order(3)
    class HolyPomanders {
        @ParameterizedTest(name = "{1}")
        @CsvSource({
            "BISHOP, CARDINAL, 15307, 1",
            "ELDER, EVA_SAINT, 15308, 1",
            "SHILLIEN_ELDER, SHILLIEN_SAINT, 15309, 4"
        })
        void pomander_shouldBeGivenOnce_whenTheHealerLogsInAfterItsTransfer(
                PlayerClass before, PlayerClass after, int pomander, long count) {
            final List<Long> actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", before.getId(), 76, 0)) {
                    final Player healer = scenario.owner;
                    final List<Long> held = new ArrayList<>();
                    ClassTransfers.transfer(healer, after.getId());
                    held.add(heldBy(healer, pomander));
                    logIn(healer);
                    held.add(heldBy(healer, pomander));

                    healer.getInventory()
                            .getAllItemsByItemId(pomander)
                            .forEach(item ->
                                    ItemTransfers.take(ItemProcessType.DESTROY, healer, item, item.getCount(), null));
                    held.add(heldBy(healer, pomander));
                    logIn(healer);
                    held.add(heldBy(healer, pomander));
                    return held;
                }
            });

            assertThat(actual)
                    .as("after the transfer, after a login, thrown away, after another login")
                    .containsExactly(count, count, 0L, count);
        }

        private static long heldBy(Player player, int item) {
            return player.getInventory().getInventoryItemCount(item, -1);
        }

        private void logIn(Player player) {
            // A character without a client is not checked.
            final GameClient client = mock(GameClient.class);
            when(client.port()).thenReturn(ClientPort.DETACHED);
            player.setClient(client);
            context.getBean(app.l2nx.highfive.subclass.HolyPomanders.class).entered(player);
        }
    }

    /** The energy that is left is just enough for one more cast, which takes four seconds. */
    @Nested
    @Order(3)
    class LastChargeOfATalisman {
        private static final int BRACELET = 9_592;
        private static final int WILD_MAGIC = 9_915;
        private static final int WILD_MAGIC_SKILL = 3_277;
        private static final int ENERGY = 6;
        private static final int CP_POTION = 9_952;
        private static final int CP_POTION_SKILL = 3_332;
        private static final int SOUL_ORE = 1_785;
        private static final Duration UNTIL_ITS_SKILL_IS_READY = Duration.ofSeconds(31);

        @Test
        void lastCharge_shouldWork_andTheTalismanGoAfterTheCast() {
            wearing(WILD_MAGIC, ENERGY, fight -> {
                fight.act(() -> {
                    assertThat(cast(fight, WILD_MAGIC_SKILL)).isTrue();
                    assertThat(talisman(fight).getMana()).isZero();
                    assertThat(talisman(fight).isEquipped()).isTrue();
                    assertThat(hero(fight).getInventory().hasEnergyFor(skill(WILD_MAGIC_SKILL)))
                            .as("a second cast is paid")
                            .isFalse();
                });
                fight.play(Duration.ofSeconds(6));

                fight.act(() -> {
                    assertThat(hero(fight).isAffectedBySkill(WILD_MAGIC_SKILL)).isTrue();
                    assertThat(talisman(fight)).isNull();
                });
            });
        }

        @Test
        void talismanWithoutEnergy_shouldGoAtOnce_whenItIsTakenOffInTheCast() {
            wearing(WILD_MAGIC, ENERGY, fight -> {
                fight.act(() -> {
                    assertThat(cast(fight, WILD_MAGIC_SKILL)).isTrue();
                    hero(fight).getInventory().unEquipItemInSlot(talisman(fight).getLocationSlot());
                    assertThat(talisman(fight)).isNull();
                });
                fight.play(Duration.ofSeconds(6));

                fight.act(() -> assertThat(hero(fight).isAffectedBySkill(WILD_MAGIC_SKILL))
                        .isFalse());
            });
        }

        @Test
        void talismanWithoutEnergy_shouldGo_whenTheCastIsBrokenOff() {
            wearing(
                    WILD_MAGIC,
                    ENERGY,
                    fight -> fight.act(() -> {
                        assertThat(cast(fight, WILD_MAGIC_SKILL)).isTrue();
                        hero(fight).abortCast();
                        assertThat(talisman(fight)).isNull();
                    }));
        }

        /** It is stored as it is worn, without energy: so does a server that dies in the cast. */
        @Test
        void talismanWithoutEnergy_shouldBeGone_afterALoginThatFollowsTheCast() {
            wearing(WILD_MAGIC, ENERGY, fight -> {
                fight.act(() -> assertThat(cast(fight, WILD_MAGIC_SKILL)).isTrue());
                fight.act(() -> fight.reenter("hero", StatScenario::saved));

                fight.act(() -> assertThat(talisman(fight)).isNull());
            });
        }

        @Test
        void cast_shouldTakeNoItem_whenTheTalismanHasTooLittleEnergy() {
            wearing(
                    CP_POTION,
                    4,
                    fight -> fight.act(() -> {
                        fight.give(hero(fight), SOUL_ORE, 100);

                        assertThat(cast(fight, CP_POTION_SKILL)).isFalse();

                        assertThat(hero(fight).getInventory().getInventoryItemCount(SOUL_ORE, -1))
                                .isEqualTo(100);
                    }));
        }

        private void wearing(int template, int energy, Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.MAGE, 1_000);
                    fight.equip(hero, BRACELET);
                    fight.equip(hero, template);
                    final Item talisman = hero.getInventory().getItemByItemId(template);
                    talisman.decreaseMana(false, talisman.getMana() - energy);
                });
                fight.play(UNTIL_ITS_SKILL_IS_READY);
                scene.accept(fight);
            }));
        }

        private static Player hero(RecordedFight fight) {
            return (Player) fight.creature("hero");
        }

        private static Item talisman(RecordedFight fight) {
            return hero(fight).getInventory().getItemByItemId(WILD_MAGIC);
        }

        private static boolean cast(RecordedFight fight, int skillId) {
            return app.l2nx.highfive.skill.Casts.start(hero(fight), skill(skillId), false);
        }

        private static Skill skill(int id) {
            return SkillData.getInstance().getSkill(id, 1);
        }
    }

    @Nested
    @Order(3)
    class SelfSacrifice {
        private static final int SUBLIME_SELF_SACRIFICE = 1_505;

        /** By its description: "all other party members (excluding oneself)", whatever the caster has selected. */
        @ParameterizedTest
        @ValueSource(strings = {"nobody", "monster", "stranger"})
        void selfSacrifice_shouldReachThePartyWithoutItsCaster_andNobodyElse(String selected) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, fight -> {
                fight.act(() -> {
                    // The skill takes 4,000 HP.
                    final Player hero = fight.player("hero", PlayerClass.DREADNOUGHT, 85, 1_000);
                    final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
                    hero.setParty(party);
                    fight.player("mate", PlayerClass.CARDINAL, 85, 1_050).joinParty(party);
                    fight.player("stranger", PlayerClass.CARDINAL, 85, 1_100);
                    fight.monster("monster", 1_150).disableCoreAI(true);
                    Health.fill(hero);
                    hero.setTarget(selected.equals("nobody") ? null : fight.creature(selected));
                    assertThat(hero.useMagic(SkillData.getInstance().getSkill(SUBLIME_SELF_SACRIFICE, 1), false, false))
                            .isTrue();
                });
                fight.play(Duration.ofSeconds(8));

                fight.require("the party is invincible", () -> isUnder(fight, "mate"));
                fight.require("the caster is not", () -> !isUnder(fight, "hero"));
                fight.require("nor a stranger beside them", () -> !isUnder(fight, "stranger"));
            }));
        }

        private static boolean isUnder(RecordedFight fight, String name) {
            return fight.<Player>creature(name).isAffectedBySkill(SUBLIME_SELF_SACRIFICE);
        }
    }

    /** What a player is in the olympiad, from the port to the arena until they are back. */
    @Nested
    @Order(3)
    class MatchOfTheOlympiad {
        private static final int STADIUM = 0;
        private static final String OUTSIDE = "fe7c0000";
        private static final String FIGHTS = "fe7c0002";
        private static final String WATCHES = "fe7c0003";
        private static final String POINTS = "olympiad_points";
        private static final String WON = "competitions_won";
        private static final String LOST = "competitions_lost";

        private static StatSet noble(Player player) {
            final StatSet stats = new StatSet();
            stats.set("class_id", player.getPlayerClass().getId());
            stats.set(POINTS, 30);
            for (String count : List.of(
                    "competitions_done",
                    WON,
                    LOST,
                    "competitions_drawn",
                    "competitions_done_week",
                    "competitions_done_week_classed",
                    "competitions_done_week_non_classed",
                    "competitions_done_week_team")) {
                stats.set(count, 0);
            }
            ReflectionTestUtils.invokeMethod(Olympiad.getInstance(), "addNobleStats", player.getObjectId(), stats);
            return stats;
        }

        /** Two nobles are drawn for a match; the wait in the town is cut to a second. */
        @SuppressWarnings("unchecked")
        private List<String> match(BiConsumer<RecordedFight, List<StatSet>> scene) {
            try (ChangedSetting<OlympiadSettings> _ =
                    ChangedSetting.of(GameSettings.OLYMPIAD, "match.teleport-after=1s")) {
                return onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                    final List<StatSet> nobles = new ArrayList<>();
                    fight.record();
                    fight.act(() -> {
                        final Player hero = fight.player("hero", PlayerClass.DUELIST, 1);
                        final Player rival = fight.player("rival", PlayerClass.DUELIST, 40);
                        nobles.add(noble(hero));
                        nobles.add(noble(rival));
                    });
                    toTheArena(fight);
                    scene.accept(fight, nobles);
                    fight.play(Duration.ofSeconds(45));
                    fight.require("the stadium is free", () -> !task().isRunning());
                    // They are no characters of the database, so nothing of them can be stored.
                    fight.act(() -> {
                        final Map<Integer, StatSet> known = (Map<Integer, StatSet>)
                                ReflectionTestUtils.getField(Olympiad.getInstance(), "nobleStats");
                        known.values().removeAll(nobles);
                    });
                }));
            }
        }

        private static void toTheArena(RecordedFight fight) {
            fight.act(() -> {
                final Participant[] opponents = {
                    new Participant(fight.creature("hero"), 1), new Participant(fight.creature("rival"), 2)
                };
                task().attachGame(gameOf(opponents));
            });
            arrive(fight);
        }

        /** Both are sent somewhere, and their clients say that they are there. */
        private static void arrive(RecordedFight fight) {
            fight.playUntil(() -> fight.<Player>creature("rival").isTeleporting());
            fight.act(() -> {
                fight.<Player>creature("hero").onTeleported();
                fight.<Player>creature("rival").onTeleported();
            });
        }

        private static void strikeTheRivalDown(RecordedFight fight) {
            fight.act(() -> {
                final Player rival = fight.creature("rival");
                Health.setCp(rival, 0);
                Damage.strike(rival, rival.getMaxHp() + 1, fight.<Player>creature("hero"), null);
            });
            fight.play(Duration.ofSeconds(3));
        }

        private static int buffsLeft(RecordedFight fight) {
            final int[] left = new int[1];
            fight.act(() -> left[0] = OlympiadMatches.buffsLeft(fight.creature("hero")));
            return left[0];
        }

        private static OlympiadGameTask task() {
            return OlympiadGameManager.getInstance().getOlympiadTask(STADIUM);
        }

        private static AbstractOlympiadGame gameOf(Participant[] opponents) {
            try {
                final Constructor<OlympiadGameNonClassed> game =
                        OlympiadGameNonClassed.class.getDeclaredConstructor(int.class, Participant[].class);
                game.setAccessible(true);
                return game.newInstance(STADIUM, opponents);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private static boolean mayStrike(RecordedFight fight) {
            final boolean[] may = new boolean[1];
            fight.act(() -> may[0] = Hostility.attacksOnClick(fight.creature("hero"), fight.<Player>creature("rival")));
            return may[0];
        }

        private static List<String> modes(List<String> lines, String name) {
            return lines.stream()
                    .filter(line -> line.contains(" " + name + " gets fe7c00"))
                    .map(line -> line.substring(line.indexOf("fe7c00")))
                    .toList();
        }

        @Test
        void rivals_shouldFightFromTheStartOn_andBeBackAfterwards() {
            final List<StatSet> results = new ArrayList<>();
            final List<String> lines = match((fight, nobles) -> {
                results.addAll(nobles);
                assertThat(mayStrike(fight)).as("before the start").isFalse();

                fight.play(Duration.ofSeconds(80));
                assertThat(mayStrike(fight)).as("after the start").isTrue();

                strikeTheRivalDown(fight);
            });

            assertThat(modes(lines, "hero")).containsExactly(FIGHTS, OUTSIDE);
            assertThat(modes(lines, "rival")).containsExactly(FIGHTS, OUTSIDE);
            assertThat(results.getFirst().getInt(WON)).isEqualTo(1);
            assertThat(results.getLast().getInt(LOST)).isEqualTo(1);
            assertThat(results.getFirst().getInt(POINTS)).isGreaterThan(30);
            assertThat(results.getLast().getInt(POINTS)).isLessThan(30);
        }

        @Test
        void nextMatch_shouldGiveAllBuffsAgain() {
            match((fight, _) -> {
                final int all = GameSettings.OLYMPIAD.get().match().buffs();
                assertThat(buffsLeft(fight)).isEqualTo(all);
                fight.act(() -> OlympiadMatches.useBuff(fight.creature("hero")));
                assertThat(buffsLeft(fight)).isEqualTo(all - 1);
                fight.play(Duration.ofSeconds(80));
                strikeTheRivalDown(fight);
                arrive(fight);
                fight.play(Duration.ofSeconds(2));
                assertThat(buffsLeft(fight)).isZero();

                toTheArena(fight);

                assertThat(buffsLeft(fight)).isEqualTo(all);
                fight.play(Duration.ofSeconds(80));
                strikeTheRivalDown(fight);
            });
        }

        @Test
        void match_shouldBeLost_byWhoLeavesTheGame() {
            final List<StatSet> results = new ArrayList<>();
            match((fight, nobles) -> {
                results.addAll(nobles);
                fight.play(Duration.ofSeconds(80));

                fight.act(() -> OlympiadManager.getInstance().removeDisconnectedCompetitor(fight.creature("rival")));
                fight.play(Duration.ofSeconds(3));
            });

            assertThat(results.getFirst().getInt(WON)).isEqualTo(1);
            assertThat(results.getLast().getInt(LOST)).isEqualTo(1);
        }

        @Test
        void spectator_shouldWatch_untilTheyLeave() {
            final List<String> lines = onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> fight.player("hero", PlayerClass.DUELIST, 1));
                fight.record();
                fight.act(() -> {
                    final Player hero = fight.creature("hero");
                    Spectators.enter(hero, new Location(300, 1, 0), STADIUM, 0);
                    hero.onTeleported();
                    Spectators.leave(hero);
                    hero.onTeleported();
                    // Whoever watches nothing leaves nothing.
                    Spectators.leave(hero);
                });
            }));

            assertThat(modes(lines, "hero")).containsExactly(WATCHES, OUTSIDE);
        }
    }

    /** The dinosaur casts it at itself, and nobody tells its script that the cast is through. */
    @Nested
    @Order(3)
    class RageOfATyrannosaurus {
        private static final int TYRANNOSAURUS = 22_215;
        private static final int BERSERK = 5_087;
        private static final int UNTIL_IT_RAGES_SECONDS = 20;

        @Test
        void tyrannosaurus_shouldGoBerserk_andStillMoreSoCloseToItsDeath() {
            withATyrannosaurus(0, (fight, tyrannosaurus) -> {
                for (int second = 0; second < 10; second++) {
                    strikeDownTo(fight, tyrannosaurus, 61);
                    fight.play(Duration.ofSeconds(1));
                    fight.require("it keeps calm above 60 percent", () -> rageOf(tyrannosaurus) == 0);
                }
                requireRage(fight, tyrannosaurus, 59, 1);
                requireRage(fight, tyrannosaurus, 29, 2);
            });
        }

        @Test
        void tyrannosaurus_shouldGoBerserk_whenTheBlowMeetsItOnItsWay() {
            withATyrannosaurus(700, (fight, tyrannosaurus) -> {
                strikeDownTo(fight, tyrannosaurus, 61);
                fight.playUntil(() -> {
                    if (tyrannosaurus.isMoving()) {
                        tyrannosaurus.reduceCurrentHp(tyrannosaurus.getMaxHp() / 50.0, hero(fight), null);
                        return true;
                    }
                    return false;
                });
                fight.play(Duration.ofSeconds(5));
                fight.require("one blow is enough", () -> rageOf(tyrannosaurus) == 1);
            });
        }

        private void withATyrannosaurus(int distance, BiConsumer<RecordedFight, Npc> scene) {
            onLoop(() -> RecordedFight.stageAlive(context, StatScenario::player, 7, fight -> {
                final Npc[] tyrannosaurus = new Npc[1];
                fight.act(() -> {
                    final Location onTheIsle = World.getNpc(TYRANNOSAURUS).getLocation();
                    tyrannosaurus[0] = Quest.addSpawn(TYRANNOSAURUS, onTheIsle);
                    final Player hero = fight.player("hero", PlayerClass.WARLORD, 80, 0);
                    hero.setInvul(true);
                    hero.teleToLocation(
                            new Location(onTheIsle.getX() + distance, onTheIsle.getY(), onTheIsle.getZ()), 0, 0);
                    hero.onTeleported();
                });
                try {
                    scene.accept(fight, tyrannosaurus[0]);
                } finally {
                    fight.act(tyrannosaurus[0]::deleteMe);
                }
            }));
        }

        /** It recovers fast, so a blow each second keeps it there. */
        private static void requireRage(RecordedFight fight, Npc npc, int percent, int level) {
            final boolean[] rages = new boolean[1];
            for (int second = 0; (second < UNTIL_IT_RAGES_SECONDS) && !rages[0]; second++) {
                strikeDownTo(fight, npc, percent);
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> rages[0] = rageOf(npc) == level);
            }
            fight.require("berserk of level " + level + " at " + percent + " percent", () -> rages[0]);
        }

        private static void strikeDownTo(RecordedFight fight, Npc npc, int percent) {
            fight.act(() -> npc.reduceCurrentHp(
                    Math.max(1, npc.getCurrentHp() - (npc.getMaxHp() * percent / 100.0)), hero(fight), null));
        }

        private static int rageOf(Npc npc) {
            final BuffInfo berserk = npc.getEffectList().getBuffInfoBySkillId(BERSERK);
            return berserk == null ? 0 : berserk.getSkill().getLevel();
        }
    }

    /** Arrows come into the hand by themselves, and shots are used up swing by swing while the player keeps them on. */
    @Nested
    @Order(3)
    class ShotsAndArrows {
        private static final int FALCHION = 68;
        private static final int BASTARD_SWORD_D = 69;
        private static final int BOW = 13;
        private static final int ARROW = 17;
        private static final int SOULSHOT = 1_835;
        private static final String SHOTS_ON = "fe0c002b07000001000000";
        private static final String SHOTS_OFF = "fe0c002b07000000000000";

        private void against(int weapon, Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.WARRIOR, 1);
                    hero.setInvul(true);
                    fight.equip(hero, weapon);
                    fight.monster("dummy", 40).setInvul(true);
                });
                fight.record();
                scene.accept(fight);
            }));
        }

        private static void attack(RecordedFight fight) {
            fight.send("hero", "1f <dummy> 00000000 00000000 00000000 00");
            fight.play(Duration.ofSeconds(1));
            fight.send("hero", "1f <dummy> 00000000 00000000 00000000 00");
        }

        private static long held(Player hero, int item) {
            return hero.getInventory().getInventoryItemCount(item, -1);
        }

        private static Player hero(RecordedFight fight) {
            return fight.creature("hero");
        }

        @SuppressWarnings("unchecked")
        private void switchShots(RecordedFight fight, boolean on) {
            fight.act(() -> ((ContextCommandHandler<Player, SwitchAutoShots>)
                            context.getBean(SwitchAutoShots.class.getPackageName() + ".SwitchAutoShotsHandler"))
                    .handle(hero(fight), new SwitchAutoShots(SOULSHOT, on)));
        }

        @Test
        void arrows_shouldComeIntoTheHand_andLeaveItEmptyAfterTheLast() {
            against(BOW, fight -> {
                fight.act(() -> fight.give(hero(fight), ARROW, 3));
                fight.require(
                        "the hand is empty",
                        () -> hero(fight).getInventory().getPaperdollItem(Inventory.PAPERDOLL_LHAND) == null);

                attack(fight);
                fight.playUntil(() -> held(hero(fight), ARROW) == 2);
                fight.require(
                        "the arrows are in the hand",
                        () -> hero(fight)
                                        .getInventory()
                                        .getPaperdollItem(Inventory.PAPERDOLL_LHAND)
                                        .getId()
                                == ARROW);

                fight.playUntil(() -> held(hero(fight), ARROW) == 0);
                fight.require(
                        "the hand is empty again",
                        () -> hero(fight).getInventory().getPaperdollItem(Inventory.PAPERDOLL_LHAND) == null);
            });
        }

        @Test
        void shots_shouldBeUsedUp_andSwitchThemselvesOff_whenTooFewAreLeft() {
            against(FALCHION, fight -> {
                fight.act(() -> fight.give(hero(fight), SOULSHOT, 5));
                switchShots(fight, true);
                assertThat(fight.got("hero", SHOTS_ON)).isTrue();
                fight.require("two are in the weapon", () -> held(hero(fight), SOULSHOT) == 3);

                attack(fight);
                fight.playUntil(() -> held(hero(fight), SOULSHOT) == 1);
                fight.playUntil(() -> fight.got("hero", SHOTS_OFF));
                fight.require("one is left", () -> held(hero(fight), SOULSHOT) == 1);
            });
        }

        @Test
        void shots_shouldRest_whileTheWeaponIsOfAnotherGrade() {
            against(BASTARD_SWORD_D, fight -> {
                fight.act(() -> fight.give(hero(fight), SOULSHOT, 5));
                switchShots(fight, true);
                attack(fight);
                fight.play(Duration.ofSeconds(5));
                assertThat(fight.got("hero", SHOTS_OFF)).isFalse();
                fight.require("none is used", () -> held(hero(fight), SOULSHOT) == 5);

                fight.act(() -> fight.equip(hero(fight), FALCHION));
                attack(fight);
                fight.playUntil(() -> held(hero(fight), SOULSHOT) == 3);
            });
        }

        @Test
        void shots_shouldNotBeUsed_onceThePlayerSwitchesThemOff() {
            against(FALCHION, fight -> {
                fight.act(() -> fight.give(hero(fight), SOULSHOT, 50));
                switchShots(fight, true);
                switchShots(fight, false);
                assertThat(fight.got("hero", SHOTS_OFF)).isTrue();

                attack(fight);
                fight.play(Duration.ofSeconds(5));
                fight.require("only those of the first charge are gone", () -> held(hero(fight), SOULSHOT) == 48);
            });
        }
    }

    /**
     * Whom a skill of each target type picks. A line that turns red means other targets. After a wanted change take the
     * file from the temporary directory.
     */
    @Nested
    @Order(3)
    class SkillTargets {
        @Test
        void targets_shouldStayAsRecorded_forEveryTargetType() throws IOException {
            final List<String> actual = onLoop(() -> {
                try (TargetScene scene = new TargetScene()) {
                    return scene.record();
                }
            });

            Files.write(Path.of(System.getProperty("java.io.tmpdir"), "targets-golden.txt"), actual);
            assertThat(actual)
                    .isEqualTo(Files.readAllLines(Path.of(getClass()
                            .getResource("/targets-golden.txt")
                            .getPath()
                            .replaceFirst("^/(?=\\w:)", ""))));
        }
    }

    /** Skills by who gives them, with the real skills of classes and transformations. */
    @Nested
    @Order(3)
    class SourcesOfSkills {
        private static final int SOULSHOT = 1_835;
        // The packets as the client of High Five gets them: ShortCutInit, and ExAutoSoulShot of the shot above, on.
        private static final String SHORTCUT_LIST = "hero gets 45";
        private static final String SHOTS_ON = "hero gets fe0c002b07000001000000";
        private static final int AGGRESSION = 28;
        private static final int CLAN_BODY = 370;
        private static final int DIVINE_WARRIOR = 312;
        private static final int DIVINE_KNIGHT = 313;

        @Test
        void changeOfClass_shouldTakeTheSkillsOfTheClass_andNothingElse() {
            play(PlayerClass.PHOENIX_KNIGHT, player -> {
                LearnedSkills.learn(player, skill(AGGRESSION, 12));
                Skills.grant(player, SkillSource.CLAN, List.of(skill(CLAN_BODY, 1)));
                Skills.grant(player, SkillSource.GAME_MASTER, List.of(skill(7_029, 1)));
                DeathPenalty.load(player, 2);
                DeathPenalty.applySkill(player);
                RankChanges.setNoble(player, true);
                RankChanges.setHero(player, true);
                final Set<Integer> before = Set.copyOf(Skills.all(player).keySet());

                assertThat(Subclasses.add(player, PlayerClass.SORCERER.getId())).isTrue();

                assertThat(Skills.known(player, AGGRESSION)).isNull();
                assertThat(Skills.all(player).keySet())
                        .filteredOn(id -> Skills.levelFrom(player, SkillSource.LEARNED, id) > 0)
                        .containsExactlyInAnyOrderElementsOf(
                                LearnedSkills.levels(player, 1).keySet());
                assertThat(List.of(SkillSource.CLAN, SkillSource.GAME_MASTER, SkillSource.DEATH_PENALTY))
                        .allMatch(source -> !Skills.from(player, source).isEmpty());
                assertThat(Skills.from(player, SkillSource.NOBLE)).isNotEmpty();
                // A hero is one in the main class only.
                assertThat(Skills.from(player, SkillSource.HERO)).isEmpty();

                assertThat(Subclasses.change(player, 0)).isTrue();

                assertThat(Skills.known(player, AGGRESSION).getLevel()).isEqualTo(12);
                assertThat(Skills.all(player).keySet()).containsAll(before);
            });
        }

        /** The client switches its automatic shots off with every new list of shortcuts, the server goes on using them. */
        @Test
        void newShortcuts_shouldBeFollowedByTheAutomaticShots_afterAChangeOfClassAndAfterLearning() {
            final ChangedSetting<SkillLearningSettings> learnsByItself = ChangedSetting.of(GameSettings.SKILL_LEARNING);
            final List<String> lines = onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                fight.act(() -> {
                    final Player hero = fight.player("hero", PlayerClass.PHOENIX_KNIGHT, 1);
                    AutoShots.turnOn(hero, SOULSHOT);
                });
                fight.record();
                try {
                    learnsByItself.to("by-itself=true");
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        assertThat(ClassSkills.learnAll(hero, false, true, true))
                                .isPositive();
                    });
                    learnsByItself.to("by-itself=false");
                    fight.act(() -> {
                        final Player hero = fight.creature("hero");
                        assertThat(Subclasses.add(hero, PlayerClass.SORCERER.getId()))
                                .isTrue();
                    });
                } finally {
                    learnsByItself.close();
                }
            }));

            final List<String> shown = lines.stream()
                    .filter(line -> line.contains(SHORTCUT_LIST) || line.contains(SHOTS_ON))
                    .map(line -> line.contains(SHOTS_ON) ? "shots" : "list")
                    .toList();
            assertThat(shown).containsExactly("list", "shots", "list", "shots");
        }

        @Test
        void transformation_shouldTakeItsSkillsBack_andLeaveTheirShortcuts() {
            play(PlayerClass.TITAN, player -> {
                final Set<Integer> before = Set.copyOf(Skills.all(player).keySet());
                TransformData.getInstance().transformPlayer(DIVINE_WARRIOR, player);
                final int ofTheTransformation = Skills.from(player, SkillSource.TRANSFORMATION).values().stream()
                        .filter(skill -> skill.isActive() && !before.contains(skill.getId()))
                        .findFirst()
                        .orElseThrow()
                        .getId();
                Shortcuts.put(
                        player,
                        Shortcut.builder()
                                .type(ShortcutType.SKILL)
                                .id(ofTheTransformation)
                                .level(1)
                                .build());

                Transformations.end(player);

                assertThat(Skills.all(player).keySet()).isEqualTo(before);
                assertThat(Shortcuts.of(player)).hasSize(1);

                TransformData.getInstance().transformPlayer(DIVINE_WARRIOR, player);

                assertThat(Skills.known(player, ofTheTransformation)).isNotNull();
                Transformations.end(player);
            });
        }

        // Else a stance would hide what the trainer has to teach, or let a skill be enchanted that was never learned.
        @Test
        void transformation_shouldChangeNothing_ofWhatMayBeLearned() {
            play(PlayerClass.PHOENIX_KNIGHT, player -> {
                LearnedSkills.learn(player, skill(AGGRESSION, 12));
                final Set<SkillLearn> before = learnable(player);

                TransformData.getInstance().transformPlayer(DIVINE_KNIGHT, player);

                assertThat(Skills.known(player, AGGRESSION).getLevel()).isGreaterThan(12);
                assertThat(learnable(player)).isEqualTo(before);
                Transformations.end(player);
            });
        }

        private static Set<SkillLearn> learnable(Player player) {
            return Set.copyOf(
                    SkillTreeData.getInstance().getAvailableSkills(player, player.getPlayerClass(), true, true));
        }

        private void play(PlayerClass playerClass, Consumer<Player> work) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 1, fight -> {
                final Player[] player = new Player[1];
                fight.act(() -> player[0] = fight.player("hero", playerClass, 1));
                fight.act(() -> work.accept(player[0]));
            }));
        }

        private static Skill skill(int id, int level) {
            return SkillData.getInstance().getSkill(id, level);
        }
    }

    /**
     * The numbers come from the calculation this one replaced, so a line that turns red means a changed stat. After a wanted
     * change take the file the test leaves in the temporary directory.
     */
    @Nested
    @Order(3)
    class StatCalculation {
        static final int WARRIOR = 0;
        private static final int BAGUETTE_SHIELD = 14_791;
        private static final int SIGIL = 21_811;
        private static final int ENCHANTED_ARMOUR = 2_381;
        private static final int ENCHANT_OPTIONS_SHIRT = 21_580;
        private static final int RING = 881;
        private static final int TRANSFORM = 1;

        @Test
        void attackRange_shouldBeTheWeapons_whenTheShieldWithARangeComesLast() {
            final List<Integer> actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    scenario.apply("equip:2");
                    final int sword = scenario.owner.getPhysicalAttackRange();
                    scenario.apply("equip:" + BAGUETTE_SHIELD);
                    return List.of(sword, scenario.owner.getPhysicalAttackRange());
                }
            });

            assertThat(actual.get(1)).isEqualTo(actual.get(0));
        }

        @Test
        void onTeleported_shouldStartTheRegeneration_whenTheMaximumRoseOnTheLoadingScreen() {
            final StatScenario scenario = onLoop(() -> new StatScenario("player", WARRIOR, 60, 0));
            final Player player = scenario.owner;
            try {
                final double before = onLoop(() -> {
                    Health.fill(player);
                    player.setTeleporting(true);
                    scenario.apply("skill:121:1");
                    return player.getCurrentHp();
                });
                onLoop(() -> {
                    player.onTeleported();
                    return null;
                });

                await().atMost(Duration.ofSeconds(30))
                        .untilAsserted(
                                () -> assertThat(onLoop(player::getCurrentHp)).isGreaterThan(before));
            } finally {
                onLoop(() -> {
                    player.getStatus().stopHpMpRegeneration();
                    player.decayMe();
                    scenario.close();
                    return null;
                });
            }
        }

        @Test
        void shieldDefence_shouldBeZero_whenTheSigilHasNone() {
            final int actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    scenario.apply("equip:" + SIGIL);
                    return scenario.owner.getShldDef();
                }
            });

            assertThat(actual).isZero();
        }

        // #354: the slot's defence was taken for its number.
        @ParameterizedTest(name = "item {0} in slot {1}")
        @CsvSource({
            "358, 6, POWER_DEFENCE",
            "2380, 11, POWER_DEFENCE",
            "505, 1, POWER_DEFENCE",
            "556, 12, POWER_DEFENCE",
            "845, 9, MAGIC_DEFENCE",
            "876, 14, MAGIC_DEFENCE",
            "907, 4, MAGIC_DEFENCE"
        })
        void defence_shouldReplaceTheBareSlotOfTheTransformation_whenAnItemIsWorn(int itemId, int slot, Stat stat) {
            final double[] actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    final Player player = scenario.owner;
                    scenario.apply("transform:" + TRANSFORM);
                    final double bare = player.calcStat(stat, 1_000);
                    final double perPoint = player.calcStat(stat, 1_001) - bare;
                    scenario.apply("equip:" + itemId);
                    final Item worn = player.getInventory().getPaperdollItem(slot);
                    final double given = worn.getTemplate().getModifiers().stream()
                            .filter(modifier -> modifier.getStat() == stat)
                            .mapToDouble(ModifierTemplate::getValue)
                            .sum();
                    return new double[] {
                        (player.calcStat(stat, 1_000) - bare) / perPoint,
                        given - Shapes.of(player).getBaseDefBySlot(player, slot)
                    };
                }
            });

            assertThat(actual[0]).isCloseTo(actual[1], within(1e-6));
        }

        @Test
        void hp_shouldStayFull_whenWhatIsWornIsReckonedAnew() {
            final StatScenario scenario = onLoop(() -> new StatScenario("player", WARRIOR, 60, 0));
            final Player player = scenario.owner;
            final double full = onLoop(() -> {
                scenario.apply("equip:" + ENCHANTED_ARMOUR);
                scenario.apply("enchant:" + Inventory.PAPERDOLL_CHEST + ":10");
                Health.setHp(player, player.getMaxHp());
                return player.getCurrentHp();
            });
            onLoop(() -> {
                player.getInventory().settle();
                return null;
            });

            final double actual = onLoop(() -> {
                scenario.close();
                return player.getCurrentHp();
            });

            assertThat(actual).isEqualTo(full);
        }

        // Its order number had the percent buffs multiply it.
        @Test
        void maxHp_shouldAddAFlatBuffAfterThePercentOnes() {
            final double[] actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    scenario.apply("skill:121:1");
                    final double percent = scenario.owner.calcStat(Stat.MAX_HP, 1_000);
                    scenario.apply("skill:5743:1");
                    return new double[] {percent, scenario.owner.calcStat(Stat.MAX_HP, 1_000)};
                }
            });

            assertThat(actual[1]).isCloseTo(actual[0] + 100, within(1e-6));
        }

        @Test
        void settle_shouldCountTheOptionsOfAnEnchantOnce_howeverOftenItRuns() {
            final double[] actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    scenario.apply("equip:" + ENCHANT_OPTIONS_SHIRT);
                    final String none = scenario.values();
                    scenario.apply("enchant:" + Inventory.PAPERDOLL_UNDER + ":5");
                    final String once = scenario.values();
                    scenario.owner.getInventory().settle();
                    return new double[] {
                        once.equals(none) ? 1 : 0, scenario.values().equals(once) ? 1 : 0
                    };
                }
            });

            assertThat(actual).containsExactly(0, 1);
        }

        @Test
        void maxHp_shouldCountTheSameAugmentationOfTwoItemsTwice() {
            final List<Double> actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    final Player player = scenario.owner;
                    final int option = IntStream.range(1, 20_000)
                            .filter(id -> OptionData.getInstance().getOptions(id) != null)
                            .filter(id -> OptionData.getInstance().getOptions(id).modifiers(player).stream()
                                    .anyMatch(modifier -> modifier.stat() == Stat.MAX_HP))
                            .findFirst()
                            .orElseThrow();
                    final double none = player.calcStat(Stat.MAX_HP, 1_000);
                    final List<Double> more = new ArrayList<>();
                    final Item[] rings = new Item[2];
                    for (int i = 0; i < rings.length; i++) {
                        rings[i] = player.getInventory().addItem(ItemProcessType.REWARD, RING, 1, player, null);
                        rings[i].setAugmentation(new Augmentation(option));
                        player.getInventory().equipItem(rings[i]);
                        more.add(player.calcStat(Stat.MAX_HP, 1_000) - none);
                    }
                    player.getInventory().unEquipItemInSlot(rings[0].getLocationSlot());
                    more.add(player.calcStat(Stat.MAX_HP, 1_000) - none);
                    return more;
                }
            });

            assertThat(actual.get(0)).isPositive();
            assertThat(actual.get(1)).isCloseTo(2 * actual.get(0), within(1e-6));
            assertThat(actual.get(2)).isCloseTo(actual.get(0), within(1e-6));
        }

        // #355: the weapon's random damage was rolled twice, once of them against the option.
        @Test
        void physicalDamage_shouldRollTheWeaponOnce_andNotAtAllWhenTheOptionIsOff() {
            final double[] actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0);
                        ChangedSetting<CombatSettings> settings =
                                ChangedSetting.of(GameSettings.COMBAT, "random-damage.blows=false")) {
                    scenario.apply("equip:2");
                    final double still = spread(scenario);
                    settings.to("random-damage.blows=true");
                    final double random = scenario.owner.calcStat(Stat.RANDOM_DAMAGE, 0) / 100;
                    return new double[] {still, spread(scenario), (1 + random) / (1 - random)};
                }
            });

            assertThat(actual[0]).isEqualTo(1);
            assertThat(actual[1]).isGreaterThan(1).isLessThanOrEqualTo(actual[2] + 1e-9);
        }

        /** The highest damage of many hits over the lowest. */
        private static double spread(StatScenario scenario) {
            final DoubleSummaryStatistics damage = IntStream.range(0, 2_000)
                    .mapToDouble(_ -> Formulas.calcPhysDam(
                            scenario.owner, scenario.target, null, Formulas.SHIELD_DEFENSE_FAILED, false, false))
                    .summaryStatistics();
            return damage.getMax() / damage.getMin();
        }

        // #400
        @Test
        void vitals_shouldFollowTheMaximum_whenADeadPlayerLosesALevel() {
            final StatScenario scenario = onLoop(() -> new StatScenario("player", WARRIOR, 60, 0));
            final Player player = scenario.owner;
            onLoop(() -> {
                Health.setMp(player, player.getMaxMp());
                player.vitals().setDead(true);
                player.getStat().addLevel((byte) -1);
                return null;
            });

            final double[] actual = onLoop(() -> {
                scenario.close();
                return new double[] {player.getCurrentMp(), player.getMaxMp()};
            });

            assertThat(actual[0]).isEqualTo(actual[1]);
        }

        @Test
        void maximum_shouldChangeNothing_whenItIsRead() {
            final double[] actual = onLoop(() -> {
                try (StatScenario scenario = new StatScenario("player", WARRIOR, 60, 0)) {
                    final Player player = scenario.owner;
                    final Object buff = new Object();
                    StatChanges.put(player, buff, List.of(Modifier.always(Stat.MAX_HP, Op.ADD, 500)));
                    Health.setHp(player, player.getMaxHp());
                    final double full = player.getCurrentHp();
                    StatChanges.remove(player, buff);
                    player.getMaxHp();
                    return new double[] {full, player.getCurrentHp()};
                }
            });

            assertThat(actual[1]).isEqualTo(actual[0]);
        }

        @Test
        void stats_shouldStayAsRecorded_onCreaturesOfTheRealDatapack() throws IOException {
            final List<String> recorded = Files.readAllLines(Path.of(
                    getClass().getResource("/stats-golden.txt").getPath().replaceFirst("^/(?=\\w:)", "")));
            final List<String> actual =
                    onLoop(() -> recorded.stream().map(StatScenario::replay).toList());

            Files.write(Path.of(System.getProperty("java.io.tmpdir"), "stats-golden.txt"), actual);
            assertThat(actual).hasSize(500).isEqualTo(recorded);
        }
    }

    /** What a skill puts on the ground works by itself. The hero stands at 1 and so does the symbol; it reaches 200. */
    @Nested
    @Order(3)
    class SymbolsOnTheGround {
        private static final int DEFENSE = 454;
        private static final int MAXIMUM_DEFENSE = 5_123;
        private static final int ENERGY = 458;
        private static final int NOISE = 455;
        private static final int SONG_OF_EARTH = 264;
        private static final int DAY_OF_DOOM = 1_422;
        private static final int CURSE = 5_145;
        private static final int ANTI_SUMMONING_FIELD = 1_424;
        private static final int KAT = 14_111;
        private static final int OUTSIDE = 301;
        private static final int HALL = 9_999;

        @ParameterizedTest(name = "{0}")
        @CsvSource({"454, 5123", "456, 5125", "457, 5126", "458, 5127", "459, 5128", "460, 5129"})
        void symbol_shouldStrengthenTheOwnSideAlone(int skillId, int effect) {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    final Party party = partyOf(hero);
                    warrior(fight, "mate", 50).joinParty(party);
                    warrior(fight, "mate outside", OUTSIDE).joinParty(party);
                    clanOf(hero, warrior(fight, "clan mate", 60));
                    warrior(fight, "stranger", 70);
                    kat(fight, "servitor", hero, 80);
                    place(hero, skillId);
                });
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> assertThat(under(
                                fight, effect, "hero", "mate", "mate outside", "clan mate", "stranger", "servitor"))
                        .containsExactly("hero", "mate", "clan mate", "servitor"));
            });
        }

        @Test
        void symbol_shouldLoseWhoeverLeavesIt_andTakeWhoeverComes() {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    final Party party = partyOf(hero);
                    warrior(fight, "leaves", 50).joinParty(party);
                    warrior(fight, "comes", OUTSIDE).joinParty(party);
                    place(hero, DEFENSE);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    assertThat(under(fight, MAXIMUM_DEFENSE, "leaves", "comes")).containsExactly("leaves");
                    fight.<Player>creature("leaves").setXYZ(OUTSIDE, 1, 0);
                    fight.<Player>creature("comes").setXYZ(50, 1, 0);
                });
                fight.play(Duration.ofSeconds(8));

                fight.act(() -> assertThat(under(fight, MAXIMUM_DEFENSE, "leaves", "comes"))
                        .containsExactly("comes"));
            });
        }

        @Test
        void symbol_shouldGiveOneForceEachTime() {
            stage(fight -> {
                fight.act(() -> place(warrior(fight, "hero", 1), ENERGY));
                fight.play(Duration.ofSeconds(11));

                fight.act(() -> assertThat(Charges.of(fight.creature("hero"))).isEqualTo(3));
            });
        }

        @Test
        void curse_shouldReachWhomTheOwnerMayFight() {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    final Player mate = warrior(fight, "mate", 50);
                    mate.joinParty(partyOf(hero));
                    PvpFlag.set(mate, 1);
                    warrior(fight, "peaceful", 60);
                    PvpFlag.set(warrior(fight, "enemy", 70), 1);
                    PvpFlag.set(warrior(fight, "enemy outside", OUTSIDE), 1);
                    fight.monster("monster", 100).disableCoreAI(true);
                    place(hero, DAY_OF_DOOM);
                });
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> {
                    assertThat(under(fight, CURSE, "hero", "mate", "peaceful", "enemy", "enemy outside", "monster"))
                            .containsExactly("enemy", "monster");
                    assertThat(PvpFlag.of(fight.<Player>creature("hero"))).isPositive();
                });
            });
        }

        @Test
        void curse_shouldEnd_onceItsVictimIsOut() {
            stage(fight -> {
                fight.act(() -> {
                    place(warrior(fight, "hero", 1), DAY_OF_DOOM);
                    PvpFlag.set(warrior(fight, "enemy", 70), 1);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    assertThat(under(fight, CURSE, "enemy")).containsExactly("enemy");
                    fight.<Player>creature("enemy").setXYZ(OUTSIDE, 1, 0);
                });
                fight.play(Duration.ofSeconds(8));

                fight.act(() -> assertThat(under(fight, CURSE, "enemy")).isEmpty());
            });
        }

        @Test
        void curse_shouldGoOnWithoutAFlag_onceItsOwnerIsDead() {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    place(hero, DAY_OF_DOOM);
                    hero.doDie(null);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> PvpFlag.set(warrior(fight, "enemy", 70), 1));
                fight.play(Duration.ofSeconds(3));

                fight.act(() -> {
                    assertThat(under(fight, CURSE, "enemy")).containsExactly("enemy");
                    assertThat(PvpFlag.of(fight.<Player>creature("hero"))).isZero();
                });
            });
        }

        @Test
        void curse_shouldSpareTheOwnSideOfASiege() {
            stage(fight -> {
                final Siegable siege = mock(Siegable.class);
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    final Player ally = warrior(fight, "ally", 50);
                    final Player defender = warrior(fight, "defender", 60);
                    final Clan attackers = clanOf(hero);
                    final Clan allies = clanOf(ally);
                    final Clan defenders = clanOf(defender);
                    when(siege.checkIsAttacker(attackers)).thenReturn(true);
                    when(siege.checkIsAttacker(allies)).thenReturn(true);
                    when(siege.checkIsDefender(defenders)).thenReturn(true);
                    SiegeSides.begun(HALL, siege);
                    for (Player player : List.of(hero, ally, defender)) {
                        player.setInsideZone(ZoneId.PVP, true);
                        player.setInsideZone(ZoneId.SIEGE, true);
                        SiegeSides.entered(player, HALL);
                    }
                    place(hero, DAY_OF_DOOM);
                });
                try {
                    fight.play(Duration.ofSeconds(1));
                    fight.act(() ->
                            assertThat(under(fight, CURSE, "ally", "defender")).containsExactly("defender"));
                } finally {
                    fight.act(() -> {
                        SiegeSides.ended(HALL);
                        SiegeSides.tell(
                                List.of(fight.creature("hero"), fight.creature("ally"), fight.creature("defender")));
                    });
                }
            });
        }

        @Test
        void noise_shouldEndTheSongsOfEnemies() {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    final Player mate = warrior(fight, "mate", 50);
                    mate.joinParty(partyOf(hero));
                    final Player enemy = warrior(fight, "enemy", 70);
                    PvpFlag.set(enemy, 1);
                    for (Player player : List.of(mate, enemy)) {
                        SkillData.getInstance().getSkill(SONG_OF_EARTH, 1).applyEffects(player, player);
                    }
                    assertThat(under(fight, SONG_OF_EARTH, "mate", "enemy")).hasSize(2);
                    place(hero, NOISE);
                });
                fight.play(Duration.ofSeconds(1));

                fight.act(() ->
                        assertThat(under(fight, SONG_OF_EARTH, "mate", "enemy")).containsExactly("mate"));
            });
        }

        /** Four of five each time, and eight times. */
        @Test
        void antiSummoningField_shouldSendAwayEveryServitor_butNotInPeace() {
            stage(fight -> {
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    kat(fight, "own", hero, 50);
                    kat(fight, "of a stranger", warrior(fight, "stranger", 60), 70);
                    kat(fight, "in peace", warrior(fight, "peaceful", 80), 90).setInsideZone(ZoneId.PEACE, true);
                    place(hero, ANTI_SUMMONING_FIELD);
                });
                fight.play(Duration.ofSeconds(14));

                fight.act(() -> {
                    assertThat(fight.<Player>creature("hero").hasSummon()).isFalse();
                    assertThat(fight.<Player>creature("stranger").hasSummon()).isFalse();
                    assertThat(fight.<Player>creature("peaceful").hasSummon()).isTrue();
                    assertThat(PvpFlag.of(fight.<Player>creature("hero"))).isPositive();
                });
            });
        }

        /** It works from where it stands, and those it harms hold its owner responsible. */
        @Test
        void curse_shouldStopAtAWallAndAtPeace_andTurnMonstersToItsOwner() {
            stage(fight -> {
                fight.playOn(new Ground(1, 1, 0, List.of()));
                final GeoEngine geo = mock(GeoEngine.class);
                // The wall runs from north to south at -80.
                when(geo.canSee(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                        .thenAnswer(
                                line -> (line.<Integer>getArgument(0) < -80) == (line.<Integer>getArgument(3) < -80));
                fight.act(() -> {
                    Geo.bind(geo, Geo.geodata());
                    final Player hero = warrior(fight, "hero", 1);
                    PvpFlag.set(warrior(fight, "enemy", 70), 1);
                    PvpFlag.set(warrior(fight, "enemy behind the wall", -150), 1);
                    final Player safe = warrior(fight, "enemy in peace", 90);
                    PvpFlag.set(safe, 1);
                    safe.setInsideZone(ZoneId.PEACE, true);
                    fight.monster("monster", 100).disableCoreAI(true);
                    place(hero, DAY_OF_DOOM);
                });
                fight.play(Duration.ofSeconds(1));

                fight.act(() -> {
                    assertThat(under(fight, CURSE, "enemy", "enemy behind the wall", "enemy in peace", "monster"))
                            .containsExactly("enemy", "monster");
                    assertThat(fight.<Monster>creature("monster").getMostHated())
                            .isSameAs(fight.creature("hero"));
                });
            });
        }

        @Test
        void symbol_shouldVanishAtOnce_whenItsOwnerLeavesTheGame() {
            stage(fight -> {
                final EffectPoint[] symbol = new EffectPoint[1];
                fight.act(() -> {
                    final Player hero = warrior(fight, "hero", 1);
                    warrior(fight, "mate", 50).joinParty(partyOf(hero));
                    symbol[0] = place(hero, DEFENSE);
                });
                fight.play(Duration.ofSeconds(1));
                fight.act(() -> {
                    assertThat(symbol[0].isSpawned()).isTrue();
                    Lives.end(fight.creature("hero"));
                    assertThat(symbol[0].isSpawned()).isFalse();
                });
                fight.play(Duration.ofSeconds(8));

                fight.act(
                        () -> assertThat(under(fight, MAXIMUM_DEFENSE, "mate")).isEmpty());
            });
        }

        private void stage(Consumer<RecordedFight> scene) {
            onLoop(() -> RecordedFight.stage(context, StatScenario::player, 7, scene));
        }

        private static Player warrior(RecordedFight fight, String name, int x) {
            return fight.player(name, PlayerClass.WARRIOR, 80, x);
        }

        private static Servitor kat(RecordedFight fight, String name, Player owner, int x) {
            final Servitor kat = new Servitor(NpcData.getInstance().getTemplate(KAT), owner);
            kat.setLifeTime((int) Duration.ofHours(1).toMillis());
            Health.fillHpMp(kat);
            owner.setPet(kat);
            return fight.place(name, kat, x);
        }

        private static Party partyOf(Player leader) {
            final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
            leader.setParty(party);
            return party;
        }

        private static Clan clanOf(Player leader, Player... members) {
            final Clan clan = new Clan(leader.getObjectId(), EntityIds.next(), leader.getName());
            clan.addClanMember(leader, 0);
            clan.setLeader(clan.getClanMember(leader.getObjectId()));
            for (Player member : members) {
                clan.addClanMember(member, 0);
            }
            RelationUpdates.changed(clan.getOnlineMembers(0));
            return clan;
        }

        /** Without the five seconds of the cast. */
        private static EffectPoint place(Player owner, int skillId) {
            SkillData.getInstance().getSkill(skillId, 1).applyEffects(owner, owner);
            return World.getVisibleObjects(owner, EffectPoint.class).stream()
                    .filter(symbol -> symbol.controller() == owner)
                    .findFirst()
                    .orElseThrow();
        }

        private static List<String> under(RecordedFight fight, int skillId, String... names) {
            return Stream.of(names)
                    .filter(name -> fight.<Creature>creature(name).isAffectedBySkill(skillId))
                    .toList();
        }
    }

    @Nested
    @Order(3)
    class Traps {
        // Its attack speed stretches the cast to 1.9 s, longer than the hit time the trap waited for.
        private static final int SLOW_TRAP = 18_737;
        private static final int MONSTER = 16_019;

        @Test
        void trap_shouldHit_whenItsCastLastsLongerThanTheHitTimeOfTheSkill() {
            final Monster target = onLoop(() -> {
                final Monster monster = new Monster(NpcData.getInstance().getTemplate(MONSTER));
                Unkillable.begin(monster);
                Health.setHp(monster, monster.getMaxHp());
                monster.spawnMe(1, 1, 0);
                return monster;
            });
            final double before = onLoop(target::getCurrentHp);
            final Trap trap = onLoop(() -> {
                final Trap armed = new Trap(NpcData.getInstance().getTemplate(SLOW_TRAP), 0, -1);
                Health.fillHpMp(armed);
                armed.spawnMe(1, 1, 0);
                armed.triggerTrap(target);
                return armed;
            });
            try {
                await().atMost(Duration.ofSeconds(30)).until(() -> !onLoop(trap::isSpawned));

                assertThat(onLoop(target::getCurrentHp)).isLessThan(before);
            } finally {
                onLoop(() -> {
                    trap.unSummon();
                    return target.deleteMe();
                });
            }
        }
    }

    /** What wearing an item does: the skills, the stats, the delays and the packets of every change. */
    @Nested
    @Order(3)
    class Worn {
        private static final int DISMISS_AGATHION = 3_267;
        private static final int TRANSFORM_DISPEL = 3_499;
        private static final int BUFFALO = 103;
        private static final int CRITICAL_UP = 8_239;
        private static final int CANCELS_CRITICAL_UP = 8_249;
        private static final List<Integer> WORN_FROM_HEAD_TO_FOOT =
                List.of(1, 641, 365, 388, 512, 5_765, 5_777, 881, 9_592, 9_914);

        static Stream<String> scenes() {
            return WornScenes.all(StatScenario::saved).keySet().stream();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("scenes")
        void wearing_shouldDoWhatIsRecorded(String scene) throws IOException {
            final WornScenes.Scene wearing = WornScenes.all(StatScenario::saved).get(scene);

            final List<String> actual = record(scene, fight -> wearing.play(fight, StatScenario::numbers));

            final String file = scene.replace(' ', '-') + ".txt";
            write(ofTheRun("worn"), file, actual);
            assertThat(actual).isEqualTo(recorded("/worn/" + file));
        }

        /**
         * {@code PlayerInventory.changed} counts on it: one that put an item on or took one off in the middle of a change
         * would let the skill of the new item start without its delay.
         */
        @Test
        void skillsOfTakingOff_shouldLeaveWhatIsWorn() {
            final ItemData data = ItemData.getInstance();
            final Map<Integer, Skill> ofTakingOff = Stream.of(
                            data.getAllArmorsId(), data.getAllWeaponsId(), data.getAllEtcItemsId())
                    .flatMap(Collection::stream)
                    .map(data::getTemplate)
                    .map(ItemTemplate::getUnequipSkill)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toMap(Skill::getId, Function.identity(), (one, _) -> one));
            assertThat(ofTakingOff)
                    .as("skills of taking off: a new one may not put an item on or take one off")
                    .containsOnlyKeys(DISMISS_AGATHION, 619, 839, TRANSFORM_DISPEL, 3_422, CANCELS_CRITICAL_UP);

            onLoop(() -> RecordedFight.stage(
                    context,
                    StatScenario::player,
                    1,
                    fight -> ofTakingOff
                            .values()
                            .forEach(skill -> fight.act(() -> {
                                final Player player =
                                        fight.player("taking off " + skill.getId(), PlayerClass.WARRIOR, 1);
                                for (int item : WORN_FROM_HEAD_TO_FOOT) {
                                    fight.equip(player, item);
                                }
                                // Two of the effects they end.
                                TransformData.getInstance().transformPlayer(BUFFALO, player);
                                SkillData.getInstance().getSkill(CRITICAL_UP, 1).applyEffects(player, player);
                                final List<Item> worn = player.getInventory().getPaperdollItems();
                                assertThat(worn).hasSameSizeAs(WORN_FROM_HEAD_TO_FOOT);

                                skill.activateSkill(player, List.of(player));

                                assertThat(player.getInventory().getPaperdollItems())
                                        .as("what is worn after skill %s", skill)
                                        .isEqualTo(worn);
                            }))));
        }

        /**
         * A tool, not a check: {@code ./gradlew :chronicles:high-five:boot:recordWorn} writes what every item and every
         * armor set does to {@code build/worn-records}, to compare two versions.
         */
        @Test
        @Tag("worn-record")
        void recordEveryItemAndSet() throws IOException {
            final Path records = Path.of(System.getProperty("worn.records"));
            write(records, "items.txt", record("items", fight -> WornScenes.items(fight, StatScenario::numbers)));

            final List<String> sets = new ArrayList<>();
            for (WornScenes.Scene set : WornScenes.sets()) {
                sets.addAll(record("sets", fight -> set.play(fight, StatScenario::numbers)));
            }
            write(records, "sets.txt", sets);
        }

        private List<String> record(String scene, Function<RecordedFight, List<String>> wearing) {
            final List<String> lines = new ArrayList<>();
            onLoop(() -> RecordedFight.stage(
                    context, StatScenario::player, scene.hashCode(), fight -> lines.addAll(wearing.apply(fight))));
            return lines;
        }
    }
}

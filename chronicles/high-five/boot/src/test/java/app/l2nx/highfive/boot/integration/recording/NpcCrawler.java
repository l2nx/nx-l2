/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.highfive.boot.integration.recording.RecordedFight.Characters;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.DeathPenalty;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.EffectPoint;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.command.FollowLink;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAggroRangeEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableFactionCall;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerclass.Subclass;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.skill.Certificate;
import app.l2nx.highfive.skill.Certificates;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBufUtil;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

/** Talks to every NPC of a script as different players, follows each link of its pages and writes down what the client gets. */
public final class NpcCrawler {
    private static final int ADENA = 57;
    private static final int RICHES = 30_000_000;
    private static final int BLOOD_OATH = 9_910;
    private static final int BLOOD_ALLIANCE = 9_911;
    private static final int EPAULETTE = 9_912;
    private static final int GIRAN = 3;
    private static final int DEEPEST = 4;
    private static final int MOST_PATHS = 40;
    private static final Pattern LINK = Pattern.compile("action=\"bypass\\s+(?:-h\\s+)?([^\"]*)\"");
    private static final Pattern PAGE =
            Pattern.compile("^(\\d+ hero gets 19)(?:[0-9a-f]{8}|<\\w+>)((?:[0-9a-f]{4})*?)0000[0-9a-f]{8}$");

    private static final int[] BLACKSMITHS = {35098, 35140, 35182, 35224, 35272, 35314, 35361, 35507, 35553};
    private static final int[] MAGICIANS = IntStream.rangeClosed(35648, 35656).toArray();
    private static final int[] MERCENARIES = {35102, 35144, 35186, 35228, 35276, 35318, 35365, 35511, 35557};
    private static final int[] SIEGES = {35104, 35146, 35188, 35232, 35278, 35320, 35367, 35513, 35559, 35639, 35420};
    private static final int[] WAREHOUSES = {35099, 35141, 35183, 35225, 35273, 35315, 35362, 35508, 35554};
    private static final int[] DELUSION = {32484, 32658, 32659, 32660, 32661, 32662, 32663};
    private static final int[] ARCHERS = {
        35661, 35692, 35730, 35761, 35799, 35830, 35861, 35899, 35930, 35968, 36006, 36037, 36075, 36113, 36144, 36175,
        36213, 36251, 36289, 36320, 36358
    };
    private static final int[] FORTS = {
        35659, 35690, 35728, 35759, 35797, 35828, 35859, 35897, 35928, 35966, 36004, 36035, 36073, 36111, 36142, 36173,
        36211, 36249, 36287, 36318, 36356
    };
    private static final int[] HEALERS = {
        30022, 30030, 30032, 30036, 30067, 30068, 30116, 30117, 30118, 30119, 30144, 30145, 30188, 30194, 30293, 30330,
        30375, 30377, 30464, 30473, 30476, 30680, 30701, 30720, 30721, 30858, 30859, 30860, 30861, 30864, 30906, 30908,
        30912, 31280, 31281, 31287, 31329, 31330, 31335, 31969, 31970, 31976, 32155, 32162
    };
    private static final int[] PRIESTS = {
        31078, 31079, 31080, 31081, 31082, 31083, 31084, 31085, 31086, 31087, 31088, 31089, 31090, 31091, 31168, 31169,
        31692, 31693, 31694, 31695, 31997, 31998
    };

    private final ApplicationContext context;
    private final Characters characters;
    private final String script;
    private final List<String> out = new ArrayList<>();
    private final Set<Integer> pages = new HashSet<>();

    /** Of the scene that is played now. */
    private final List<Runnable> undo = new ArrayList<>();

    private RecordedFight fight;
    private Player hero;
    private Npc npc;
    private int npcHandle;
    private Location place;
    private String lastPage;

    private NpcCrawler(ApplicationContext context, Characters characters, String script) {
        this.context = context;
        this.characters = characters;
        this.script = script;
    }

    public static List<String> crawl(ApplicationContext context, Characters characters, String script) {
        final NpcCrawler crawler = new NpcCrawler(context, characters, script);
        crawler.run();
        return crawler.out;
    }

    private void run() {
        switch (script) {
            case "Abercrombie" -> {
                talk(31_555, "nobody", () -> {});
                talk(31_555, "recruit", () -> give(7_246, 1));
                talk(31_555, "soldier", () -> give(7_247, 1));
                talk(31_555, "both", () -> {
                    give(7_246, 1);
                    give(7_247, 1);
                });
            }
            case "ArenaManager" -> {
                for (int id : new int[] {31_226, 31_225}) {
                    talk(id, "poor", () -> {});
                    talk(id, "almost", () -> give(ADENA, 999));
                    talk(id, "rich", () -> {
                        give(ADENA, 5_000);
                        Health.setHp(hero, 1);
                        Health.setCp(hero, 1);
                    });
                }
            }
            case "Asamah" -> {
                talk(32_115, "nobody", () -> {});
                talk(32_115, "started", () -> quest("Q00111_ElrokianHuntersProof", State.STARTED));
                talk(32_115, "done", () -> quest("Q00111_ElrokianHuntersProof", State.COMPLETED));
            }
            case "AvantGarde" -> avantGarde();
            case "BlackJudge" -> {
                for (int level : new int[] {1, 20, 40, 52, 61, 76, 80, 84}) {
                    as(30_981, "poor" + level, PlayerClass.DREADNOUGHT, level, () -> DeathPenalty.load(hero, 3));
                    as(30_981, "clean" + level, PlayerClass.DREADNOUGHT, level, () -> give(ADENA, RICHES));
                    as(30_981, "cursed" + level, PlayerClass.DREADNOUGHT, level, () -> {
                        give(ADENA, RICHES);
                        DeathPenalty.load(hero, 3);
                    });
                }
            }
            case "BlackMarketeerOfMammon" -> blackMarketeer();
            case "CastleBlacksmith" -> ofACastle(BLACKSMITHS);
            case "CastleCourtMagician" -> courtMagician();
            case "CastleMercenaryManager" -> {
                ofACastle(MERCENARIES);
                for (int cabal = SevenSigns.CABAL_NULL; cabal <= SevenSigns.CABAL_DAWN; cabal++) {
                    final int owner = cabal;
                    talk(35_186, "lordStrife" + cabal, () -> {
                        lord();
                        seals(SevenSigns.PERIOD_SEAL_VALIDATION, SevenSigns.SEAL_STRIFE, owner);
                    });
                }
                talk(35_186, "lordCompetition", () -> {
                    lord();
                    seals(SevenSigns.PERIOD_COMPETITION, SevenSigns.SEAL_STRIFE, SevenSigns.CABAL_DAWN);
                });
                talk(35_186, "lordBesieged", () -> {
                    lord();
                    siege();
                });
            }
            case "CastleSiegeManager" -> {
                ofACastle(SIEGES);
                for (int id : new int[] {35_188, 35_639, 35_420}) {
                    talk(id, "lordBesieged", () -> {
                        lord();
                        siege();
                    });
                    talk(id, "strangerBesieged", () -> {
                        clan(true, 5);
                        siege();
                    });
                }
            }
            case "CastleWarehouse" -> {
                ofACastle(WAREHOUSES);
                talk(35_183, "lordOfThree", () -> {
                    lord();
                    ReflectionTestUtils.setField(hero.getClan(), "bloodAllianceCount", 3);
                });
            }
            case "ClanTrader" -> {
                for (int id : new int[] {32_024, 32_025}) {
                    talk(id, "nobody", () -> give(BLOOD_ALLIANCE, 5));
                    talk(id, "member", () -> clan(false, 5));
                    talk(id, "leaderOf4", () -> clan(true, 4));
                    talk(id, "leader", () -> clan(true, 5));
                    talk(id, "almost", () -> {
                        clan(true, 5);
                        give(BLOOD_OATH, 9);
                        give(EPAULETTE, 99);
                    });
                    talk(id, "leaderWithAll", () -> {
                        clan(true, 5);
                        give(BLOOD_ALLIANCE, 3);
                        give(BLOOD_OATH, 25);
                        give(EPAULETTE, 250);
                    });
                }
            }
            case "DelusionTeleport" -> delusion();
            case "FameManager" -> fame();
            case "FortressArcherCaptain" -> {
                for (int id : ARCHERS) {
                    talk(id, "nobody", () -> {});
                    talk(id, "stranger", () -> clan(true, 5));
                    talk(id, "owner", () -> {
                        clan(false, 5);
                        ownFort();
                    });
                }
            }
            case "FortressSiegeManager" -> fortSiege();
            case "HealerTrainer" -> healers();
            case "HuntingGroundsTeleport" -> {
                for (int id : PRIESTS) {
                    talk(id, "nobody", () -> {});
                    talk(id, "loser", () -> cabal("dusk", SevenSigns.SEAL_GNOSIS, SevenSigns.CABAL_DAWN));
                    talk(id, "winner", () -> cabal("dawn", SevenSigns.SEAL_GNOSIS, SevenSigns.CABAL_DAWN));
                    talk(id, "winnerOfAnother", () -> cabal("dawn", SevenSigns.SEAL_AVARICE, SevenSigns.CABAL_DAWN));
                    talk(id, "early", () -> {
                        cabal("dusk", SevenSigns.SEAL_GNOSIS, SevenSigns.CABAL_DUSK);
                        ReflectionTestUtils.setField(
                                SevenSigns.getInstance(), "currentPeriod", SevenSigns.PERIOD_COMPETITION);
                    });
                }
            }
            case "Kier" -> {
                final String truth = "Q00115_TheOtherSideOfTruth";
                final String merchant = "Q10283_RequestOfIceMerchant";
                talk(32_022, "nobody", () -> {});
                talk(32_022, "truth", () -> quest(truth, State.STARTED));
                talk(32_022, "truthDone", () -> quest(truth, State.COMPLETED));
                talk(32_022, "merchant1", () -> quest(merchant, State.STARTED).setMemoState(1));
                talk(32_022, "merchant2", () -> quest(merchant, State.STARTED).setMemoState(2));
                talk(32_022, "merchantDone", () -> quest(merchant, State.COMPLETED));
                talk(32_022, "bothDone", () -> {
                    quest(truth, State.COMPLETED);
                    quest(merchant, State.COMPLETED);
                });
            }
            default -> second();
        }
    }

    // ---- the second batch

    private static final int[] GATEKEEPERS = {
        30320, 30256, 30059, 30080, 30899, 30177, 30848, 30233, 31320, 31275, 31964
    };
    private static final int[] UNIT_CAPTAINS = {
        35662, 35694, 35731, 35763, 35800, 35831, 35863, 35900, 35932, 35970, 36007, 36039, 36077, 36114, 36145, 36177,
        36215, 36253, 36290, 36322, 36360
    };
    private static final int[] VILLAGE_MASTERS = {
        30026, 30031, 30037, 30066, 30070, 30109, 30115, 30120, 30154, 30174, 30175, 30176, 30187, 30191, 30195, 30288,
        30289, 30290, 30297, 30358, 30373, 30462, 30474, 30498, 30499, 30500, 30503, 30504, 30505, 30508, 30511, 30512,
        30513, 30520, 30525, 30565, 30594, 30595, 30676, 30677, 30681, 30685, 30687, 30689, 30694, 30699, 30704, 30845,
        30847, 30849, 30854, 30857, 30862, 30865, 30894, 30897, 30900, 30905, 30910, 30913, 31269, 31272, 31276, 31279,
        31285, 31288, 31314, 31317, 31321, 31324, 31326, 31328, 31331, 31334, 31336, 31755, 31958, 31961, 31965, 31968,
        31974, 31977, 31996, 32092, 32093, 32094, 32095, 32096, 32097, 32098, 32145, 32146, 32147, 32150, 32153, 32154,
        32157, 32158, 32160, 32171, 32193, 32199, 32202, 32213, 32214, 32221, 32222, 32229, 32230, 32233, 32234
    };
    /** What a player reaches through pages of other handlers. */
    private static final Map<String, String> ENTRANCES = Map.of(
            "SubclassCertification",
            "<html><body><a action=\"bypass -h Script SubclassCertification\">In</a></body></html>",
            "MonumentOfHeroes",
            "<html><body><a action=\"bypass -h Script MonumentOfHeroes HeroCirclet\">Circlet</a>"
                    + "<a action=\"bypass -h Script MonumentOfHeroes HeroWeapon\">Weapon</a></body></html>");

    private static final int[] WYVERNS_OF_FORTS =
            IntStream.rangeClosed(36457, 36477).toArray();
    private long seed = 7;

    private void second() {
        switch (script) {
            case "SoulTrader" -> {
                talk(32_546, "nobody", () -> {});
                talk(32_546, "marked", () -> give(13_692, 1));
            }
            case "StrongholdsTeleports" -> {
                for (int id : new int[] {32_163, 32_181, 32_184, 32_186}) {
                    as(id, "19", PlayerClass.FIGHTER, 19, () -> {});
                    as(id, "20", PlayerClass.FIGHTER, 20, () -> {});
                }
            }
            case "Survivor" -> {
                as(32_632, "young", PlayerClass.DREADNOUGHT, 74, () -> give(ADENA, RICHES));
                as(32_632, "almost", PlayerClass.DREADNOUGHT, 75, () -> give(ADENA, 149_999));
                as(32_632, "exact", PlayerClass.DREADNOUGHT, 75, () -> give(ADENA, 150_000));
                as(32_632, "rich", PlayerClass.DREADNOUGHT, 85, () -> give(ADENA, RICHES));
            }
            case "SymbolMaker" -> {
                for (int id : new int[] {31046, 31047, 31048, 31049, 31050, 31051, 31052, 31053, 31264, 31308, 31953}) {
                    talk(id, "somebody", () -> give(ADENA, RICHES));
                }
            }
            case "MonumentOfHeroes" -> monuments();
            case "TeleportToFantasy", "TeleportToRaceTrack" -> gatekeepers();
            case "TeleportToUndergroundColiseum" -> {
                for (int id : new int[] {32_491, 32_378, 32_377, 32_513, 32_514, 32_515, 32_516}) {
                    talk(id, "somebody", () -> {});
                }
            }
            case "TeleportWithCharm" -> {
                for (int id : new int[] {30_540, 30_576}) {
                    talk(id, "nobody", () -> {});
                    talk(id, "orcCharm", () -> give(1_658, 2));
                    talk(id, "dwarfToken", () -> give(1_659, 2));
                }
            }
            case "SubclassCertification" -> certification();
            case "SupportUnitCaptain" -> unitCaptains();
            case "WeaverOlf" -> weaver();
            case "WyvernManager" -> wyverns();
            case "GolemTrader" -> watch(13_128, "stays", 185, 5, () -> {});
            case "WastedCorpse" -> watch(18_119, "lies", 20, 1, () -> {});
            case "RandomSpawn" -> {
                for (int id : new int[] {22_341, 22_361, 25_539, 25_604}) {
                    for (seed = 1; seed <= 12; seed++) {
                        watch(id, "seed" + seed, 2, 1, () -> {});
                    }
                }
                seed = 7;
            }
            case "TownPets" -> {
                for (int id :
                        new int[] {31202, 31203, 31204, 31205, 31206, 31207, 31208, 31209, 31266, 31593, 31758, 31955
                        }) {
                    watch(id, "walks", 61, 5, () -> {});
                }
            }
            case "NpcBuffers" -> totems();
            case "CabaleBuffer" -> cabals();
            case "NpcMarks" -> marks();
            default -> third();
        }
    }

    private void third() {
        switch (script) {
            case "FortuneTelling" -> {
                talk(32_616, "poor", () -> give(ADENA, 999));
                talk(32_616, "exact", () -> give(ADENA, 1_000));
                scene(32_616, null, "fortunes", PlayerClass.DREADNOUGHT, 85, () -> give(ADENA, RICHES), () -> {
                    for (int i = 0; i < 20; i++) {
                        walk(List.of());
                    }
                });
            }
            case "GeneralDilios" ->
                scene(
                        32_549,
                        null,
                        "drill",
                        PlayerClass.DREADNOUGHT,
                        85,
                        () -> {
                            final app.l2nx.highfive.entity.Location by = npc.getLocation();
                            for (int i = 0; i < 2; i++) {
                                guard(32_619, new Location(by.getX() + 120 + (i * 70), by.getY() + 60, by.getZ()));
                            }
                        },
                        () -> look(8 * 60 + 10, 5));
            case "Klemis" -> {
                as(32_734, "79", PlayerClass.DREADNOUGHT, 79, () -> {});
                as(32_734, "80", PlayerClass.DREADNOUGHT, 80, () -> {});
            }
            case "Lekon" -> {
                talk(32_557, "nobody", () -> give(13_277, 20));
                talk(32_557, "small", () -> {
                    clan(true, 4);
                    give(13_277, 20);
                });
                talk(32_557, "member", () -> {
                    clan(false, 5);
                    give(13_277, 20);
                });
                talk(32_557, "poor", () -> {
                    clan(true, 5);
                    give(13_277, 9);
                });
                talk(32_557, "exact", () -> {
                    clan(true, 5);
                    give(13_277, 10);
                });
                talk(32_557, "rich", () -> {
                    clan(true, 5);
                    give(13_277, 25);
                });
                talk(32_557, "licensed", () -> {
                    clan(true, 5);
                    licence();
                    give(13_277, 25);
                });
            }
            case "Nottingale" -> {
                talk(32_627, "nobody", () -> {});
                talk(32_627, "flown", () -> quest("Q10273_GoodDayToFly", State.COMPLETED));
                talk(32_627, "flying", () -> quest("Q10273_GoodDayToFly", State.STARTED));
                talk(32_627, "leader", () -> clan(true, 5));
                talk(32_627, "licensed", () -> {
                    clan(true, 5);
                    licence();
                });
                talk(32_627, "licensedMember", () -> {
                    clan(false, 5);
                    licence();
                });
                talk(32_627, "memberFlown", () -> {
                    clan(false, 5);
                    quest("Q10273_GoodDayToFly", State.COMPLETED);
                });
            }
            case "Seyo" -> {
                talk(32_737, "poor", () -> {});
                talk(32_737, "one", () -> give(15_486, 1));
                talk(32_737, "four", () -> give(15_486, 4));
                talk(32_737, "nineteen", () -> give(15_486, 19));
                for (String bet : List.of("give1", "give5", "give20")) {
                    scene(32_737, null, bet, PlayerClass.DREADNOUGHT, 85, () -> give(15_486, 5_000), () -> {
                        for (int i = 0; i < 60; i++) {
                            walk(List.of("Script Seyo " + bet, "Script Seyo " + bet));
                            fight.play(Duration.ofSeconds(5));
                        }
                    });
                }
            }
            case "Budenka" -> {
                talk(32_294, "nobody", () -> {});
                talk(32_294, "standard", () -> give(9_851, 1));
                talk(32_294, "premium", () -> give(9_852, 1));
                talk(32_294, "both", () -> {
                    give(9_851, 1);
                    give(9_852, 1);
                });
            }
            case "Deltuva" -> {
                talk(32_313, "nobody", () -> {});
                talk(32_313, "started", () -> quest("Q00132_MatrasCuriosity", State.STARTED));
                talk(32_313, "done", () -> quest("Q00132_MatrasCuriosity", State.COMPLETED));
            }
            case "Falk" -> {
                talk(32_297, "nobody", () -> {});
                talk(32_297, "almost", () -> give(9_674, 19));
                talk(32_297, "exact", () -> give(9_674, 20));
                talk(32_297, "rich", () -> give(9_674, 50));
                for (int certificate : new int[] {9_850, 9_851, 9_852}) {
                    talk(32_297, "has" + certificate, () -> {
                        give(certificate, 1);
                        give(9_674, 50);
                    });
                }
            }
            case "Kanaf" -> {
                for (seed = 1; seed <= 6; seed++) {
                    talk(32_346, "seed" + seed, () -> {});
                }
                seed = 7;
            }
            case "Solomon" -> onEachLevel(32_355, "", () -> {});
            case "Bernarde" -> {
                onEachLevel(32_300, "poor", () -> {});
                onEachLevel(
                        32_300,
                        "native",
                        () -> app.l2nx.highfive.shape.Shapes.set(
                                hero,
                                app.l2nx.highfive.data.xml.TransformData.getInstance()
                                        .getTransform(101)));
                onEachLevel(32_300, "rich", () -> {
                    give(9_674, 12);
                    give(9_684, 3);
                });
                onEachLevel(32_300, "almost", () -> give(9_674, 4));
                onEachLevel(32_300, "nativerich", () -> {
                    app.l2nx.highfive.shape.Shapes.set(
                            hero,
                            app.l2nx.highfive.data.xml.TransformData.getInstance()
                                    .getTransform(101));
                    give(9_674, 12);
                    give(9_684, 3);
                });
            }
            case "Buron" -> {
                onEachLevel(32_345, "poor", () -> give(9_674, 9));
                onEachLevel(32_345, "rich", () -> give(9_674, 25));
            }
            case "Hude" -> {
                for (int[] had :
                        new int[][] {{}, {9_850}, {9_851}, {9_852}, {9_850, 9_851}, {9_851, 9_852}, {9_850, 9_852}}) {
                    for (boolean rich : new boolean[] {false, true}) {
                        onEachLevel(
                                32_298,
                                java.util.Arrays.toString(had).replace(" ", "") + (rich ? "rich" : "poor"),
                                () -> {
                                    for (int certificate : had) {
                                        give(certificate, 1);
                                    }
                                    give(9_676, rich ? 65 : 29);
                                    give(10_012, rich ? 125 : 60);
                                    give(9_681, rich ? 120 : 55);
                                    give(9_682, rich ? 30 : 14);
                                });
                    }
                }
            }
            case "Jude" -> {
                onEachLevel(32_356, "poor", () -> give(9_684, 39));
                onEachLevel(32_356, "rich", () -> give(9_684, 85));
            }
            case "Kief" -> {
                onEachLevel(32_354, "poor", () -> give(10_012, 19));
                onEachLevel(32_354, "rich", () -> {
                    give(9_674, 3);
                    give(9_680, 3);
                    give(9_681, 3);
                    give(9_682, 3);
                    give(10_012, 45);
                });
            }
            case "Natives" -> {
                for (int id : new int[] {32_362, 32_363}) {
                    onEachLevel(id, "", () -> {});
                }
                onEachLevel(32_357, "poor", () -> give(9_674, 4));
                onEachLevel(32_357, "rich", () -> give(9_674, 12));
                for (int marks : new int[] {0, 1, 9, 10, 25}) {
                    talk(32_364, "marks" + marks, () -> {
                        island(9);
                        if (marks > 0) {
                            give(9_676, marks);
                        }
                        watchDoors();
                    });
                }
                scene(
                        32_364,
                        null,
                        "doors",
                        PlayerClass.DREADNOUGHT,
                        85,
                        () -> {
                            island(9);
                            give(9_676, 25);
                            watchDoors();
                        },
                        () -> {
                            walk(List.of("npc_N_Chat 1", "npc_N_Chat 2", "npc_N_Chat 3", "Script Natives open_door"));
                            look(20 * 60, 60);
                            walk(List.of("npc_N_Chat 1", "npc_N_Chat 2", "npc_N_Chat 3", "Script Natives open_door"));
                            look(31 * 60, 60);
                        });
                for (int level : new int[] {5, 6}) {
                    scene(
                            32_362,
                            null,
                            "hungry" + level,
                            PlayerClass.DREADNOUGHT,
                            85,
                            () -> island(level),
                            () -> look(605, 5));
                }
            }
            case "AbyssGaze" -> {
                for (int stage = 1; stage <= 5; stage++) {
                    final int now = stage;
                    talk(32_539, "stage" + stage, () -> stage(now, System.currentTimeMillis()));
                }
                talk(32_539, "dayOver", () -> stage(3, 0));
            }
            case "EkimusMouth" -> {
                for (int stage = 1; stage <= 5; stage++) {
                    final int now = stage;
                    talk(32_537, "stage" + stage, () -> stage(now, System.currentTimeMillis()));
                }
            }
            default -> fourth();
        }
    }

    // ---- the fourth batch

    private static final int[] KETRA = {31370, 31371, 31372, 31373, 31374, 31375, 31376};
    private static final int[] VARKA = {31377, 31378, 31379, 31380, 31381, 31382, 31383};
    private static final int[] SOULS = {32864, 32865, 32866, 32867, 32868, 32869, 32870, 32891};

    private void fourth() {
        switch (script) {
            case "Tunatun" -> {
                final String love = "Q00020_BringUpWithLove";
                as(31_537, "81", PlayerClass.DREADNOUGHT, 81, () -> {});
                as(31_537, "82", PlayerClass.DREADNOUGHT, 82, () -> {});
                as(31_537, "81started", PlayerClass.DREADNOUGHT, 81, () -> quest(love, State.STARTED));
                as(31_537, "81created", PlayerClass.DREADNOUGHT, 81, () -> quest(love, State.CREATED));
                as(31_537, "81done", PlayerClass.DREADNOUGHT, 81, () -> quest(love, State.COMPLETED));
                talk(31_537, "has", () -> give(15_473, 1));
            }
            case "CrumaTower" -> {
                as(30_483, "56", PlayerClass.DREADNOUGHT, 56, () -> {});
                seeds(6, () -> as(30_483, "55seed" + seed, PlayerClass.DREADNOUGHT, 55, () -> {}));
            }
            case "RagnaOrcCommander" -> seeds(8, () -> watch(22_694, "seed" + seed, 2, 1, () -> {}));
            case "RagnaOrcHero" -> seeds(12, () -> watch(22_693, "seed" + seed, 2, 1, () -> {}));
            case "RagnaOrcSeer" -> seeds(8, () -> watch(22_697, "seed" + seed, 2, 1, () -> {}));
            case "GraveRobbers" -> {
                for (int id : new int[] {22_678, 22_679}) {
                    seeds(8, () -> watch(id, "seed" + seed, 2, 1, () -> {}));
                }
            }
            case "SeparatedSoul" -> {
                for (int id : SOULS) {
                    as(id, "79", PlayerClass.DREADNOUGHT, 79, () -> {
                        give(17_266, 1);
                        give(17_267, 1);
                    });
                    as(id, "80", PlayerClass.DREADNOUGHT, 80, () -> {});
                }
                talk(SOULS[0], "will", () -> give(17_266, 1));
                talk(SOULS[0], "crystal", () -> give(17_267, 1));
                talk(SOULS[0], "both", () -> {
                    give(17_266, 3);
                    give(17_267, 2);
                });
            }
            case "FreyasSteward" -> {
                as(32_029, "81", PlayerClass.DREADNOUGHT, 81, () -> {});
                as(32_029, "82", PlayerClass.DREADNOUGHT, 82, () -> {});
            }
            case "Jinia" -> {
                final String reunion = "Q10286_ReunionWithSirra";
                talk(32_781, "nobody", () -> {});
                talk(32_781, "core", () -> give(15_469, 1));
                talk(32_781, "blackCore", () -> give(15_470, 1));
                talk(32_781, "done", () -> quest(reunion, State.COMPLETED));
                for (int cond : new int[] {1, 4, 5, 6, 7}) {
                    talk(
                            32_781,
                            "cond" + cond,
                            () -> quest(reunion, State.STARTED).setCond(cond));
                }
                as(
                        32_781,
                        "81cond5",
                        PlayerClass.DREADNOUGHT,
                        81,
                        () -> quest(reunion, State.STARTED).setCond(5));
                as(
                        32_781,
                        "81cond7",
                        PlayerClass.DREADNOUGHT,
                        81,
                        () -> quest(reunion, State.STARTED).setCond(7));
            }
            case "Rafforty" -> {
                talk(32_020, "nobody", () -> {});
                talk(32_020, "necklace", () -> give(16_025, 1));
                talk(32_020, "bottle", () -> give(16_027, 1));
                talk(32_020, "both", () -> {
                    give(16_025, 2);
                    give(16_027, 2);
                });
            }
            case "Alexandria" -> {
                final int[][] price = {
                    {57, 7_500_000}, {5_094, 50}, {6_471, 25}, {9_814, 4}, {9_815, 3}, {9_816, 5}, {9_817, 5}
                };
                talk(30_098, "poor", () -> {});
                for (int[] lacks : price) {
                    talk(30_098, "lacks" + lacks[0], () -> {
                        for (int[] part : price) {
                            give(part[0], part == lacks ? part[1] - 1 : part[1]);
                        }
                    });
                }
                talk(30_098, "exact", () -> {
                    for (int[] part : price) {
                        give(part[0], part[1]);
                    }
                });
                for (String wish : List.of("littleAngel", "littleDevil")) {
                    scene(
                            30_098,
                            null,
                            wish,
                            PlayerClass.DREADNOUGHT,
                            85,
                            () -> {
                                for (int[] part : price) {
                                    give(part[0], part[1] * 60L);
                                }
                            },
                            () -> {
                                for (int i = 0; i < 60; i++) {
                                    walk(List.of("Script Alexandria 30098-02.html", "Script Alexandria " + wish));
                                }
                            });
                }
            }
            case "Rignos" -> {
                as(32_349, "77", PlayerClass.DREADNOUGHT, 77, () -> {});
                as(32_349, "78", PlayerClass.DREADNOUGHT, 78, () -> give(10_013, 3));
                as(32_349, "77stamps", PlayerClass.DREADNOUGHT, 77, () -> give(10_013, 4));
                talk(32_349, "stamps", () -> give(10_013, 5));
                scene(32_349, null, "race", PlayerClass.DREADNOUGHT, 85, () -> give(10_013, 2), () -> {
                    walk(List.of("Script Rignos startRace"));
                    fight.act(() -> give(10_013, 2));
                    walk(List.of("Script Rignos startRace"));
                    fight.play(Duration.ofSeconds(1_780));
                    walk(List.of());
                    fight.play(Duration.ofSeconds(20));
                    walk(List.of());
                });
            }
            case "KetraOrcSupport" -> allies(KETRA, 31_372, 7_211, 7_186);
            case "VarkaSilenosSupport" -> allies(VARKA, 31_379, 7_221, 7_187);
            case "MithrilMinesTeleporter" -> {
                int number = 0;
                for (Location at : List.of(
                        new Location(173_147, -173_762, 3_480),
                        new Location(179_560, -182_956, -256),
                        new Location(181_941, -174_614, -3_568),
                        new Location(173_147, -173_400, 3_480))) {
                    scene(
                            32_652,
                            spawnAt(32_652, at),
                            "place" + ++number,
                            PlayerClass.DREADNOUGHT,
                            85,
                            () -> {},
                            this::crawlLinks);
                }
            }
            case "AltarGatekeeper" ->
                scene(
                        32_051,
                        spawnAt(32_051, new Location(-17_248, -54_832, -10_424)),
                        "four",
                        PlayerClass.DREADNOUGHT,
                        85,
                        () -> {},
                        () -> {
                            fight.act(() -> npc.deleteMe());
                            fight.play(Duration.ofSeconds(31));
                            fight.act(() -> {
                                guard(32_051, new Location(-17_248, -54_832, -10_424));
                                guard(32_051, new Location(-15_547, -54_835, -10_424));
                                guard(32_051, new Location(-18_116, -54_831, -10_579));
                                guard(32_051, new Location(-14_645, -54_836, -10_577));
                            });
                            fight.play(Duration.ofSeconds(5));
                        });
            case "PaganTeleporters" -> {
                for (int id : new int[] {32_034, 32_035, 32_036, 32_037, 32_039, 32_040}) {
                    for (int mark : new int[] {0, 8_064, 8_065, 8_067}) {
                        scene(
                                id,
                                null,
                                "mark" + mark,
                                PlayerClass.DREADNOUGHT,
                                85,
                                () -> {
                                    if (mark != 0) {
                                        give(mark, 1);
                                    }
                                    watchDoors();
                                },
                                () -> {
                                    walk(List.of());
                                    crawlLinks();
                                    look(14, 1);
                                });
                    }
                }
            }
            case "ElrokiTeleporters" -> {
                for (int id : new int[] {32_111, 32_112}) {
                    talk(id, "calm", () -> {});
                    talk(
                            id,
                            "fights",
                            () -> app.l2nx.highfive.taskmanagers.AttackStanceTaskManager.getInstance()
                                    .addAttackStanceTask(hero));
                }
            }
            case "StakatoNestTeleporter" -> {
                final String trust = "Q00240_ImTheOnlyOneYouCanTrust";
                talk(32_640, "nobody", () -> {});
                talk(32_640, "started", () -> quest(trust, State.STARTED));
                talk(32_640, "done", () -> quest(trust, State.COMPLETED));
                for (int far : new int[] {200, 3_000}) {
                    talk(32_640, "party" + far, () -> {
                        quest(trust, State.COMPLETED);
                        fight.player("other", PlayerClass.DREADNOUGHT, 85, far);
                        final Player other = fight.creature("other");
                        other.teleToLocation(new Location(place.getX() + 40 + far, place.getY(), place.getZ()), 0, 0);
                        other.onTeleported();
                        inOneParty("other");
                    });
                }
            }
            case "ToIVortex" -> {
                for (int id : new int[] {30_949, 30_950, 30_951, 30_952, 30_953, 30_954}) {
                    talk(id, "almost", () -> give(ADENA, 9_999));
                    talk(id, "exact", () -> give(ADENA, 10_000));
                    talk(id, "stones", () -> {
                        give(4_401, 9);
                        give(4_402, 9);
                        give(4_403, 9);
                    });
                    talk(id, "green", () -> give(4_401, 1));
                }
            }
            default -> fifth();
        }
    }

    // ---- the fifth batch: monsters

    private static final Set<Integer> BROUGHT = Set.of(18_950, 18_951, 22_845, 22_846, 18_484, 32_301, 25_718, 25_719, 25_720, 25_721, 25_722, 25_723, 25_724, 
            22_802, 22_803, 22_268, 22_269, 18_482, 22_270, 22_271, 18_919, 18_862, 22_629, 22_619, 22_631, 22_622, 25_667, 25_543,
            22_087, 22_093, 25_541, 25_734, 22_823, 25_730, 25_731, 32_376, 31_112, 4_326, 20_859, 21_068, 21_063,
            20_860, 21_071, 18_693, 18_694, 18_695, 22_397, 22_398, 22_399, 18_927, 18_933, 36_393, 36_394, 36_436);

    private void fifth() {
        switch (script) {
            case "Ballista" -> {
                for (int clanLevel : new int[] {0, 4, 5}) {
                    seeds(
                            6,
                            () -> scene(
                                    35_685,
                                    null,
                                    "clan" + clanLevel + "seed" + seed,
                                    PlayerClass.DREADNOUGHT,
                                    85,
                                    () -> {
                                        hero.setInvul(false);
                                        if (clanLevel > 0) {
                                            clan(true, clanLevel);
                                        }
                                        final Object siege = npc.getFort().getSiege();
                                        ReflectionTestUtils.setField(siege, "inProgress", true);
                                        undo.add(() -> ReflectionTestUtils.setField(siege, "inProgress", false));
                                    },
                                    () -> {
                                        fight.act(() -> npc.reduceCurrentHp(npc.getMaxHp() * 3.0, hero, null));
                                        look(2, 1);
                                        shows(2_342, 1, true);
                                        look(3, 1);
                                        shows(1, 1, true);
                                        look(2, 1);
                                    }));
                }
                scene(35_685, null, "peace", PlayerClass.DREADNOUGHT, 85, () -> clan(true, 5), () -> {
                    for (int i = 0; i < 6; i++) {
                        shows(2_342, 1, i > 0);
                        look(2, 1);
                    }
                });
            }
            case "BlackdaggerWing" -> {
                duel(25_721, "fight", 75, 100, 49, 40, 20);
                led(25_721);
                scene(25_721, null, "casts", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    struck(49);
                    for (int i = 0; i < 9; i++) {
                        fight.act(() -> notify(new OnNpcSkillFinished(
                                npc, hero, SkillData.getInstance().getSkill(6_833, 1))));
                        look(4, 2);
                        stranger(i);
                    }
                });
            }
            case "BleedingFly" -> {
                duel(25_720, "fight", 700, 100, 60, 49, 30, 24, 10);
                duel(25_720, "atOnce", 200, 10);
                led(25_720);
            }
            case "CrimsonHatuOtis" -> duel(18_558, "fight", 130, 100, 50, 31, 29, 10);
            case "DustRider" -> {
                duel(25_719, "fight", 20, 100, 50, 31, 29, 10);
                led(25_719);
            }
            case "EmeraldHorn" -> {
                led(25_718);
                seeds(
                        6,
                        () -> scene(25_718, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                            struck(90);
                            for (int i = 0; i < 24; i++) {
                                fight.act(() -> notify(new OnNpcSkillFinished(
                                        npc, hero, SkillData.getInstance().getSkill(6_824, 1))));
                                look(8, 4);
                                // Every second time it is left in peace until its answer comes.
                                for (int blow = 0; blow < 2 && i % 2 == 0; blow++) {
                                    fight.act(() -> npc.reduceCurrentHp(3_000, hero, null));
                                    look(2, 2);
                                }
                                look(12, 4);
                            }
                        }));
            }
            case "Epidos" -> {
                for (int id : new int[] {25_609, 25_612}) {
                    seeds(4, () -> duel(id, "seed" + seed, 45, 100, 97, 85, 60, 10));
                    watch(id, "idle", 1_210, 30, () -> {});
                    seeds(4, () -> duel(id, "slowSeed" + seed, 15, 92, 84, 76, 68, 60, 52));
                }
                scene(
                        25_610,
                        spawnAt(25_610, new Location(-45_474, 247_450, -13_994)),
                        "cube",
                        PlayerClass.DREADNOUGHT,
                        85,
                        () -> {},
                        () -> {
                            fight.act(() -> npc.doDie(hero));
                            look(5, 1);
                        });
            }
            case "GatekeeperSpirit" -> {
                talk(31_111, "nobody", () -> {});
                for (int winner : new int[] {SevenSigns.CABAL_DUSK, SevenSigns.CABAL_DAWN}) {
                    for (String side : List.of("dusk", "dawn")) {
                        for (int avarice : new int[] {SevenSigns.CABAL_DUSK, SevenSigns.CABAL_DAWN}) {
                            talk(31_111, side + "won" + winner + "avarice" + avarice, () -> {
                                cabal(side, SevenSigns.SEAL_AVARICE, winner);
                                seals(SevenSigns.PERIOD_SEAL_VALIDATION, SevenSigns.SEAL_AVARICE, avarice);
                                score(winner);
                            });
                        }
                    }
                }
                talk(31_112, "somebody", () -> {});
                for (int id : new int[] {25_283, 25_286}) {
                    scene(id, null, "dies", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        fight.act(() -> npc.doDie(hero));
                        fight.play(Duration.ofSeconds(9));
                        fight.act(() -> fight.note("state exits " + exits()));
                        fight.play(Duration.ofSeconds(3));
                        fight.act(() -> fight.note("state exits " + exits()));
                        fight.play(Duration.ofSeconds(905));
                        fight.act(() -> fight.note("state exits " + exits()));
                    });
                }
            }
            case "Gordon" ->
                scene(29_095, null, "meets", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> fight.note(
                            "state walks home " + ReflectionTestUtils.getField(npc, "canReturnToSpawnPoint")));
                    stranger(0);
                    fight.act(() -> app.l2nx.highfive.cursedweapon.CursedHolders.take(hero, 8_190));
                    undo.add(() -> app.l2nx.highfive.cursedweapon.CursedHolders.lose(hero));
                    fight.act(() -> notify(new OnCreatureSee(npc, hero)));
                    look(6, 2);
                });
            case "MuscleBomber" -> {
                duel(25_724, "fight", 420, 100, 81, 79, 51, 49, 20);
                led(25_724);
            }
            case "NevitsHerald" -> {
                talk(4_326, "somebody", () -> {});
                for (int id : new int[] {29_068, 29_028}) {
                    scene(id, null, "dies", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        fight.act(() -> notify(new OnAttackableKill(hero, npc.asAttackable(), false)));
                        fight.play(Duration.ofSeconds(5));
                        fight.act(() ->
                                fight.note("state heralds " + World.npcCounts().get(4_326)));
                        fight.act(() -> notify(new OnAttackableKill(hero, npc.asAttackable(), false)));
                        fight.play(Duration.ofSeconds(130));
                        fight.act(() ->
                                fight.note("state heralds " + World.npcCounts().get(4_326)));
                        fight.play(Duration.ofHours(4));
                        fight.act(() ->
                                fight.note("state heralds " + World.npcCounts().get(4_326)));
                    });
                }
            }
            case "PolymorphingAngel" -> {
                for (int id : new int[] {20_830, 21_067, 21_062, 20_831, 21_070}) {
                    scene(id, null, "dies", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        fight.act(() -> npc.doDie(hero));
                        look(4, 1);
                    });
                }
            }
            case "Remnants" -> {
                for (int id : new int[] {18_463, 18_464, 18_465}) {
                    for (int percent : new int[] {3, 1}) {
                        scene(id, null, "at" + percent, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                            struck(percent);
                            fight.act(() ->
                                    npc.reduceCurrentHp(npc.getMaxHp() * (percent == 1 ? 3.0 : 0.001), hero, null));
                            look(2, 1);
                            shows(1, 1, true);
                            look(1, 1);
                            shows(2_358, 1, true);
                            look(3, 1);
                        });
                    }
                }
            }
            case "Sandstorms" ->
                scene(32_350, null, "nears", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> notify(new OnAttackableAggroRangeEnter(npc, hero, false)));
                    look(6, 1);
                });
            case "Selina" -> {
                talk(31_556, "nobody", () -> give(7_251, 50));
                talk(31_556, "recruit", () -> {
                    give(7_246, 1);
                    give(7_251, 50);
                });
                for (int coins : new int[] {1, 2, 3, 6, 50}) {
                    talk(31_556, "soldier" + coins, () -> {
                        give(7_247, 1);
                        give(7_251, coins);
                    });
                }
            }
            case "ShadowSummoner" -> {
                duel(25_722, "fight", 700, 100, 50, 26, 24, 10);
                for (int guest : new int[] {25_730, 25_731}) {
                    scene(25_722, null, "meets" + guest, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        struck(90);
                        look(2, 1);
                        fight.act(() -> {
                            guard(guest, new Location(place.getX() + 60, place.getY(), place.getZ()));
                            notify(new OnCreatureSee(npc, World.getNpc(guest)));
                        });
                        look(6, 2);
                    });
                }
                led(25_722);
            }
            case "SinWardens" -> {
                for (int id : new int[] {22_423, 22_431}) {
                    scene(id, null, "slaves", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        look(1, 1);
                        for (int i = 0; i < 6; i++) {
                            fight.act(() -> npc.asMonster().getMinionList().getSpawnedMinions().stream()
                                    .filter(minion -> !minion.isDead())
                                    .findFirst()
                                    .ifPresent(minion -> minion.doDie(hero)));
                            look(2, 1);
                        }
                    });
                }
            }
            case "TimakOrcTroopLeader" ->
                seeds(
                        6,
                        () -> scene(20_767, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                            for (int i = 0; i < 25; i++) {
                                struck(90);
                                look(1, 1);
                            }
                        }));
            case "WarriorFishingBlock" -> {
                for (int id : new int[] {18_319, 18_326}) {
                    seeds(
                            3,
                            () -> scene(
                                    id,
                                    null,
                                    "caughtSeed" + seed,
                                    PlayerClass.DREADNOUGHT,
                                    85,
                                    () -> npc.setTarget(hero),
                                    () -> {
                                        look(3, 1);
                                        for (int i = 0; i < 6; i++) {
                                            struck(90);
                                            look(1, 1);
                                        }
                                        look(50, 5);
                                    }));
                    scene(id, null, "killed", PlayerClass.DREADNOUGHT, 85, () -> npc.setTarget(hero), () -> {
                        look(3, 1);
                        fight.act(() -> npc.doDie(hero));
                        look(4, 1);
                    });
                    watch(id, "alone", 5, 1, () -> {});
                }
            }
            default -> sixth();
        }
    }

    /** Struck at each of these parts of its health, a while between them, then left to itself and slain. */
    private void sixth() {
        switch (script) {
            case "SummonPc" -> {
                for (int id : new int[] {20_213, 20_221}) {
                    for (int away : new int[] {50, 200, 400}) {
                        seeds(
                                5,
                                () -> scene(
                                        id,
                                        null,
                                        "away" + away + "seed" + seed,
                                        PlayerClass.DREADNOUGHT,
                                        85,
                                        () -> {},
                                        () -> {
                                            for (int i = 0; i < 5; i++) {
                                                stands(away);
                                                struck(90);
                                                look(4, 2);
                                            }
                                        }));
                    }
                }
            }
            case "LegendOrcBuff" ->
                scene(18_837, null, "meets", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    look(1, 1);
                    fight.act(() -> notify(new OnCreatureSee(npc, hero)));
                    look(4, 2);
                    fight.act(() -> notify(new OnCreatureSee(npc, npc)));
                    look(2, 2);
                });
            case "FrightenedRagnaOrc" -> {
                seeds(
                        8,
                        () -> scene(18_807, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                            struck(90);
                            look(24, 4);
                            struck(15);
                            look(14, 2);
                        }));
                seeds(
                        4,
                        () -> scene(18_807, null, "diesSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                            struck(90);
                            look(4, 2);
                            struck(15);
                            look(4, 2);
                            fight.act(() -> npc.doDie(hero));
                            look(14, 2);
                        }));
            }
            case "Rooney" ->
                seeds(
                        2,
                        () -> scene(32_049, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                            look(2, 1);
                            for (int i = 0; i < 2; i++) {
                                fight.act(() -> notify(new OnCreatureSee(npc, hero)));
                                look(330, 30);
                            }
                        }));
            case "FrozenLabyrinth" -> {
                for (int id : new int[] {22_088, 22_094}) {
                    for (int skill : new int[] {0, 1, 1_177}) {
                        scene(id, null, "skill" + skill, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                            fight.act(() -> npc.reduceCurrentHp(
                                    1,
                                    hero,
                                    skill == 0 ? null : SkillData.getInstance().getSkill(skill, 1)));
                            look(6, 1);
                        });
                    }
                }
            }
            case "GiantsCave" -> {
                for (int id : new int[] {22_668, 22_669}) {
                    seeds(
                            4,
                            () -> scene(id, null, "struckSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                                fight.act(
                                        () -> guard(id, new Location(place.getX() + 100, place.getY(), place.getZ())));
                                struck(90);
                                look(8, 2);
                                struck(90);
                                look(120, 20);
                                struck(90);
                                look(8, 2);
                            }));
                    seeds(
                            4,
                            () -> scene(id, null, "nearSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                                fight.act(
                                        () -> guard(id, new Location(place.getX() + 100, place.getY(), place.getZ())));
                                fight.act(() -> notify(new OnAttackableAggroRangeEnter(npc, hero, false)));
                                look(8, 2);
                                fight.act(() -> notify(new OnAttackableAggroRangeEnter(npc, hero, false)));
                                look(4, 2);
                                fight.act(() -> npc.doDie(hero));
                                look(4, 2);
                            }));
                }
            }
            case "StarStones" -> {
                for (int id : new int[] {18_684, 18_687, 18_690}) {
                    for (int level = 1; level <= 3; level++) {
                        final int now = level;
                        seeds(
                                4,
                                () -> scene(
                                        id,
                                        null,
                                        "level" + now + "seed" + seed,
                                        PlayerClass.DREADNOUGHT,
                                        85,
                                        () -> {},
                                        () -> {
                                            shows(1, 1, true);
                                            look(1, 1);
                                            shows(932, now, true);
                                            look(2, 1);
                                        }));
                    }
                }
            }
            case "Amaskari" -> {
                seeds(
                        4,
                        () -> scene(22_449, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                            look(1, 1);
                            for (int i = 0; i < 40; i++) {
                                struck(60);
                            }
                            look(2, 1);
                            for (int i = 0; i < 6; i++) {
                                killsAMinion();
                                look(6, 2);
                            }
                            look(12, 2);
                            fight.act(() -> npc.doDie(hero));
                            look(4, 1);
                        }));
                scene(22_449, null, "alone", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    look(1, 1);
                    fight.act(() -> npc.doDie(hero));
                    look(4, 1);
                });
                seeds(3, () -> watch(22_450, "idleSeed" + seed, 600, 30, () -> {}));
            }
            case "Chimeras" -> {
                for (int id : new int[] {22_349, 22_350, 22_353}) {
                    for (int level : new int[] {6, 7}) {
                        for (int percent : new int[] {50, 5}) {
                            seeds(
                                    3,
                                    () -> scene(
                                            id,
                                            null,
                                            "level" + level + "at" + percent + "seed" + seed,
                                            PlayerClass.DREADNOUGHT,
                                            85,
                                            () -> {},
                                            () -> {
                                                fight.act(() -> island(level));
                                                struck(percent);
                                                shows(2_359, 1, false);
                                                look(1, 1);
                                                shows(2_359, 1, true);
                                                look(4, 1);
                                            }));
                        }
                    }
                }
                for (int level : new int[] {6, 7}) {
                    seeds(
                            3,
                            () -> scene(
                                    22_349,
                                    null,
                                    "celtus" + level + "seed" + seed,
                                    PlayerClass.DREADNOUGHT,
                                    85,
                                    () -> {},
                                    () -> {
                                        fight.act(() -> island(level));
                                        fight.act(() -> guard(22_353, new Location(3_000, 236_000, -3_300)));
                                        for (int i = 0; i < 3; i++) {
                                            fight.play(Duration.ofSeconds(1));
                                            whereAre(22_353);
                                        }
                                    }));
                }
            }
            case "DemonPrince" -> {
                duel(25_540, "fight", 60, 100, 51, 49, 30, 11, 9, 5);
                duel(25_540, "atOnce", 60, 5, 4);
                seeds(
                        3,
                        () -> scene(25_540, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                            for (int i = 0; i < 120; i++) {
                                struck(90);
                            }
                            look(24, 3);
                        }));
            }
            case "Keltas" -> {
                scene(22_341, null, "stays", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    look(4, 1);
                    howMany(22_342, 22_343);
                    for (int id : new int[] {22_342, 22_343}) {
                        fight.act(() -> World.getVisibleObjects().stream()
                                .filter(object -> object instanceof Npc brought && brought.getId() == id)
                                .map(Npc.class::cast)
                                .min(Comparator.comparingInt(Npc::getX))
                                .ifPresent(brought -> brought.doDie(hero)));
                    }
                    for (int i = 0; i < 12; i++) {
                        fight.play(Duration.ofSeconds(10));
                        howMany(22_342, 22_343);
                    }
                    look(1_660, 60);
                    howMany(22_342, 22_343);
                    look(40, 5);
                    howMany(22_342, 22_343);
                });
                scene(22_341, null, "dies", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    look(4, 1);
                    howMany(22_342, 22_343);
                    fight.act(() -> npc.doDie(hero));
                    look(6, 1);
                    howMany(22_342, 22_343);
                });
            }
            case "NaiaLock" ->
                scene(18_491, null, "dies", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    look(3, 1);
                    fight.act(() -> npc.doDie(hero));
                    look(5, 1);
                });
            default -> seventh();
        }
    }

    private void seventh() {
        switch (script) {
            case "OutpostCaptain" -> {
                for (int level : new int[] {6, 7, 8, 9}) {
                    scene(22_357, null, "level" + level, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        fight.act(() -> island(level));
                        fight.act(() -> guard(18_466, beside(200)));
                        look(2, 1);
                        howMany(18_466);
                        theDoor();
                        fight.act(() -> brought(18_466).forEach(captain -> captain.doDie(hero)));
                        look(5, 1);
                        theDoor();
                    });
                }
            }
            case "Ranku" -> {
                scene(25_542, null, "fight", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    look(1, 1);
                    struck(90);
                    look(6, 1);
                    killsAMinion();
                    look(6, 1);
                    struck(80);
                    look(130, 5);
                });
                scene(25_542, null, "dies", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    struck(90);
                    look(3, 1);
                    fight.act(() -> npc.doDie(hero));
                    look(8, 1);
                });
            }
            case "Slaves" -> {
                for (int id : new int[] {22_320, 22_321}) {
                    for (int level : new int[] {1, 2, 3, 4, 5}) {
                        scene(id, null, "level" + level, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                            fight.act(() -> npc.deleteMe());
                            fight.act(() -> island(level));
                            fight.act(() -> guard(id, beside(100)));
                            look(3, 1);
                            fight.act(() -> brought(id).forEach(master -> master.doDie(hero)));
                            look(12, 1);
                        });
                    }
                }
            }
            case "Typhoon" ->
                scene(25_539, null, "nears", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    look(12, 1);
                    fight.act(() -> notify(new OnAttackableAggroRangeEnter(npc, hero, false)));
                    look(12, 1);
                });
            case "HotSprings" -> {
                for (int id : new int[] {21_314, 21_316, 21_317, 21_319, 21_321, 21_322}) {
                    seeds(3, () -> scene(id, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        for (int i = 0; i < 25; i++) {
                            struck(90);
                            look(1, 1);
                            shows(1, 1, i % 2 == 0);
                            look(2, 2);
                        }
                    }));
                }
            }
            case "EvasGiftBox" -> {
                for (boolean kissed : new boolean[] {false, true}) {
                    seeds(6, () -> scene(32_342, null, "kissed" + kissed + "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        if (kissed) {
                            fight.act(() -> SkillData.getInstance().getSkill(1_073, 1).applyEffects(hero, hero));
                        }
                        dies(3);
                    }));
                }
            }
            case "IsleOfPrayer" -> {
                for (int id = 22_257; id <= 22_271; id++) {
                    final int now = id;
                    seeds(8, () -> scene(now, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> dies(4)));
                }
            }
            case "PaganKeys" -> {
                for (boolean auto : new boolean[] {false, true}) {
                    for (int id : new int[] {22_140, 22_142, 22_168}) {
                        seeds(24, () -> scene(id, null, "auto" + auto + "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {
                            final var before = app.l2nx.highfive.config.GameSettings.LOOT.get();
                            final var was = before.auto();
                            final var changed = app.l2nx.boot.settings.ChangedSetting.of(
                                    app.l2nx.highfive.config.GameSettings.LOOT,
                                    new app.l2nx.highfive.loot.LootSettings(
                                            new app.l2nx.highfive.loot.LootSettings.Auto(
                                                    auto, was.raids(), was.herbs(), was.items(), was.stopsWhenFull()),
                                            before.raidRights()));
                            undo.add(changed::close);
                        }, () -> dies(4)));
                    }
                }
            }
            case "PavelArchaic" -> {
                for (int id : new int[] {18_917, 22_801, 22_804}) {
                    seeds(5, () -> scene(id, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> dies(6)));
                }
            }
            case "PlainsOfDion" -> {
                for (int id : new int[] {21_104, 21_105, 21_107}) {
                    seeds(5, () -> scene(id, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        fight.act(() -> guard(id, beside(80)));
                        look(1, 1);
                        struck(90);
                        look(3, 1);
                        struck(80);
                        look(3, 1);
                    }));
                }
            }
            case "DarkWaterDragon" -> {
                for (boolean healed : new boolean[] {false, true}) {
                    scene(22_267, null, "healed" + healed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        struck(90);
                        look(3, 1);
                        struck(60);
                        look(2, 1);
                        struck(40);
                        look(3, 1);
                        struck(30);
                        look(2, 1);
                        fight.act(() -> npc.doDie(hero));
                        for (int i = 0; i < 44; i++) {
                            fight.play(Duration.ofSeconds(3));
                            fight.act(() -> brought(18_482).forEach(kindred -> {
                                fight.note("state kindred hp " + (int) kindred.getCurrentHp());
                                if (healed) {
                                    Health.setHp(kindred, kindred.getMaxHp());
                                }
                            }));
                            howMany(18_482, 22_270, 22_271);
                        }
                    });
                }
            }
            case "PlainsOfLizardman" -> {
                for (int id : new int[] {18_865, 18_866, 18_868}) {
                    scene(id, null, "struck", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        struck(90);
                        look(9, 1);
                    });
                }
                scene(18_864, null, "struck", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> guard(22_768, beside(400)));
                    fight.act(() -> guard(22_773, beside(600)));
                    fight.act(() -> guard(22_771, beside(150)));
                    struck(90);
                    look(2, 1);
                    struck(80);
                    look(8, 1);
                });
                scene(22_774, null, "struck", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    struck(90);
                    look(2, 1);
                    struck(50);
                    look(4, 1);
                    struck(40);
                    look(4, 1);
                });
                seeds(60, () -> scene(22_768, null, "diesSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> dies(10)));
            }
            case "StakatoNest" -> {
                seeds(4, () -> scene(22_625, null, "aimsAtTheHeroSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> app.l2nx.highfive.combat.Health.setHp(hero, 1000), () -> {
                    look(1, 1);
                    for (int i = 0; i < 60; i++) {
                        fight.act(() -> npc.setTarget(hero));
                        struck(20);
                        look(1, 1);
                        final boolean[] eaten = new boolean[1];
                        fight.act(() -> eaten[0] = npc.asMonster().getMinionList().getSpawnedMinionCount() == 0);
                        if (eaten[0]) {
                            look(3, 1);
                            return;
                        }
                    }
                }));
                seeds(6, () -> scene(22_625, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    look(1, 1);
                    for (int i = 0; i < 25; i++) {
                        struck(20);
                        look(1, 1);
                    }
                }));
                for (int id : new int[] {22_630, 22_621}) {
                    scene(id, null, "dies", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        look(1, 1);
                        dies(6);
                    });
                    scene(id, null, "losesItsMinions", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        look(1, 1);
                        killsAMinion();
                        look(4, 1);
                        killsAMinion();
                        look(12, 1);
                        howMany(22_631, 22_622);
                    });
                    scene(id, null, "diesAfterItsMinion", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        look(1, 1);
                        killsAMinion();
                        look(4, 1);
                        dies(10);
                    });
                }
                seeds(6, () -> scene(25_667, null, "diesSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> dies(6)));
                scene(18_793, null, "cocoon", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    shows(1, 1, true);
                    look(1, 1);
                    shows(2_905, 1, false);
                    look(1, 1);
                    shows(2_905, 1, true);
                    look(4, 1);
                });
            }
            default -> eighth();
        }
    }

    private void ninth() {
        switch (script) {
            case "CastleAmbassador" -> {
                for (int id : new int[] {36_393, 36_394}) {
                    ambassador(id, false, "noLord", () -> look(3, 1));
                    ambassador(id, true, "nobody", this::crawlLinks);
                    ambassador(id, true, "member", () -> {
                        fight.act(() -> {
                            clan(false, 5);
                            ownFort();
                        });
                        crawlLinks();
                    });
                    ambassador(id, true, "leaderElsewhere", () -> {
                        fight.act(() -> clan(true, 5));
                        crawlLinks();
                    });
                    for (int state = 0; state <= 2; state++) {
                        final int contract = state;
                        for (String answer : new String[] {"signed", "rejected"}) {
                            ambassador(id, true, "leaderState" + state + answer, () -> {
                                fight.act(() -> {
                                    clan(true, 5);
                                    ownFort();
                                    npc.getFort().setFortState(contract, 0);
                                    guard(id, beside(500));
                                    guard(id, beside(1_500));
                                });
                                fight.act(() -> npc.openTalk(hero, 0));
                                contract();
                                fight.act(() -> follow("Script CastleAmbassador " + answer));
                                contract();
                                look(2, 1);
                                fight.act(() -> follow("Script CastleAmbassador " + answer));
                                look(3, 1);
                                contract();
                                others();
                            });
                        }
                    }
                    ambassador(id, true, "leftAlone", () -> {
                        fight.act(() -> {
                            ownFort(npc);
                            npc.getFort().setFortState(0, 0);
                            guard(id, beside(500));
                        });
                        look(3_590, 359);
                        contract();
                        look(20, 5);
                        contract();
                        others();
                    });
                }
            }
            case "SilentValley" -> {
                for (int id : new int[] {18_694, 18_695}) {
                    scene(id, null, "guards", PlayerClass.DREADNOUGHT, 85, () -> hero.setInvul(false), () -> {
                        look(4, 1);
                        struck(90);
                        look(20, 2);
                        howMany(18_693, 18_694, 18_695);
                    });
                }
                scene(20_965, spawnAt(20_965, NOWHERE), "bySummon", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> notify(OnAttackableAttack.builder()
                            .attacker(hero)
                            .target(npc.asAttackable())
                            .damage(1)
                            .summon(true)
                            .build()));
                    look(4, 1);
                });
                scene(20_966, spawnAt(20_966, NOWHERE), "betrayed", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> SkillData.getInstance().getSkill(6_033, 1).applyEffects(hero, hero));
                    look(6, 1);
                    fight.act(() -> notify(new OnCreatureSee(npc, hero)));
                    look(6, 1);
                });
                seeds(6, () -> scene(18_693, null, "chestSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> guard(18_694, beside(400)));
                    fight.act(() -> guard(18_695, beside(1_900)));
                    fight.act(() -> guard(18_694, beside(2_300)));
                    look(1, 1);
                    for (int i = 0; i < 40; i++) {
                        fight.act(() -> {
                            if (!npc.isDead()) {
                                notify(OnAttackableAttack.builder()
                                        .attacker(hero)
                                        .target(npc.asAttackable())
                                        .damage(1)
                                        .build());
                            }
                        });
                        look(1, 1);
                    }
                    others();
                    look(66, 6);
                    others();
                    howMany(18_693, 18_694, 18_695);
                }));
                scene(18_693, null, "chestBySummon", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> notify(OnAttackableAttack.builder()
                            .attacker(hero)
                            .target(npc.asAttackable())
                            .damage(1)
                            .summon(true)
                            .build()));
                    look(3, 1);
                });
                scene(18_693, null, "chestLeftAlone", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> guard(18_694, beside(1_900)));
                    fight.act(() -> guard(18_695, beside(2_300)));
                    look(290, 29);
                    others();
                    look(12, 3);
                    others();
                });
                // Two of a thousand.
                fifthOfThousand(20_967);
            }
            case "AnomicFoundry" -> seeds(4, () -> {
                scene(22_396, spawnAt(22_396, FOUNDRY), "struckSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> {
                        onlyThoseThatStand(22_397, 22_398, 22_399);
                        guard(22_397, beside(300));
                        inTheTable(22_397);
                        guard(22_398, beside(700));
                        guard(22_399, beside(1_500));
                        guard(22_399, beside(3_500));
                    });
                    look(1, 1);
                    for (int i = 0; i < 16; i++) {
                        struck(90);
                        look(1, 1);
                        others();
                    }
                    look(66, 6);
                    dies(4);
                });
                scene(22_396, spawnAt(22_396, FOUNDRY), "nearsSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> {
                        onlyThoseThatStand(22_397, 22_398, 22_399);
                        guard(22_397, beside(300));
                        inTheTable(22_397);
                        guard(22_398, beside(450));
                        guard(22_399, beside(700));
                    });
                    for (int i = 0; i < 8; i++) {
                        fight.act(() -> notify(new OnAttackableAggroRangeEnter(npc, hero, false)));
                        look(1, 1);
                        others();
                    }
                });
            });
            case "SeedOfAnnihilation" -> {
                for (int id : new int[] {22_750, 22_751, 22_752, 22_753, 22_757, 22_758, 22_759, 22_763, 22_764, 22_765}) {
                    seeds(3, () -> scene(id, spawnAt(id, NOWHERE), "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        fight.act(() -> fight.note("state minions "
                                + npc.asMonster().getMinionList().getSpawnedMinions().stream()
                                        .map(minion -> minion.getId())
                                        .toList()));
                        look(2, 1);
                    }));
                }
                talk(32_739, "human", () -> {});
                talk(32_739, "transformed", () -> SkillData.getInstance().getSkill(6_408, 1).applyEffects(hero, hero));
                final Map<Integer, Location> gates = Map.of(
                        60_002, new Location(-182_488, 186_655, -10_550),
                        60_003, new Location(-212_755, 184_380, -11_000),
                        60_004, new Location(-178_458, 188_167, -10_750),
                        60_005, new Location(-179_430, 183_844, -15_170));
                new TreeMap<>(gates).forEach((zone, gate) -> scene(32_739, null, "zone" + zone, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> {
                        hero.teleToLocation(gate, 0, 0);
                        hero.onTeleported();
                        hero.revalidateZone(true);
                    });
                    look(2, 1);
                    fight.act(() -> fight.note("state hero at " + hero.getX() + "," + hero.getY() + "," + hero.getZ()));
                }));
            }
            case "HellboundEngine" -> {
                for (int level : new int[] {1, 2, 3, 4, 7, 10}) {
                    for (int id : new int[] {22_320, 22_321, 22_322, 22_323, 22_324, 22_327, 22_342, 22_343, 22_355, 22_361, 22_448, 22_450, 18_465}) {
                        scene(id, null, "level" + level, PlayerClass.DREADNOUGHT, 85, () -> island(level), () -> dies(1));
                    }
                }
            }
            case "SelMahumSquad" -> {
                for (int id : new int[] {22_786, 22_787, 22_788}) {
                    seeds(2, () -> scene(id, null, "fireSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> alone(), () -> {
                        fight.act(() -> guard(18_927, beside(400)));
                        for (int i = 0; i < 90; i++) {
                            look(4, 4);
                            others();
                        }
                    }));
                    seeds(3, () -> scene(id, null, "disturbedSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> alone(), () -> {
                        fight.act(() -> guard(18_927, beside(400)));
                        look(45, 5);
                        struck(90);
                        look(6, 1);
                        others();
                        fight.act(() -> notify(new OnAttackableFactionCall(npc, npc, hero, false)));
                        look(3, 1);
                        others();
                    }));
                }
                seeds(3, () -> scene(18_908, null, "dinnerSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> alone(), () -> {
                    fight.act(() -> {
                        guard(18_927, beside(200));
                        guard(22_786, beside(500));
                        guard(22_787, beside(1_500));
                    });
                    look(3, 1);
                    fight.act(() -> notify(new app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveNodeArrived(npc)));
                    for (int i = 0; i < 30; i++) {
                        look(1, 1);
                        others();
                    }
                    fight.act(() -> brought(18_933).forEach(stove -> stove.getTemplate()
                            .getListeners(app.l2nx.highfive.mechanics.events.EventType.ON_NPC_SKILL_SEE)
                            .forEach(listener -> listener.executeEvent(
                                    new app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee(
                                            stove, hero, SkillData.getInstance().getSkill(9_075, 1), List.of(stove), false),
                                    null))));
                    for (int i = 0; i < 20; i++) {
                        look(5, 5);
                        others();
                    }
                    howMany(18_933);
                }));
                scene(18_908, null, "struck", PlayerClass.DREADNOUGHT, 85, () -> alone(), () -> {
                    struck(90);
                    chef(70, 2);
                    struck(80);
                    chef(130, 5);
                    dies(3);
                });
                scene(18_908, null, "slainAtOnce", PlayerClass.DREADNOUGHT, 85, () -> alone(), () -> {
                    struck(90);
                    chef(4, 1);
                    dies(3);
                });
                scene(18_908, null, "slainLate", PlayerClass.DREADNOUGHT, 85, () -> alone(), () -> {
                    struck(90);
                    chef(64, 4);
                    fight.act(() -> npc.setInvul(false));
                    dies(3);
                });
            }
            default -> throw new IllegalArgumentException(script);
        }
    }

    /** The old script stumbles over a spawn whose NPC has never come. */
    private void onlyThoseThatStand(int... ids) {
        final SpawnTable table = SpawnTable.getInstance();
        for (int id : ids) {
            for (Spawn spawn : List.copyOf(table.getSpawns(id))) {
                if (spawn.getLastSpawn() == null) {
                    table.removeSpawn(spawn);
                    undo.add(() -> table.addSpawn(spawn));
                }
            }
        }
    }

    /** As the evils are by the old script itself. */
    private void inTheTable(int id) {
        brought(id).forEach(one -> {
            SpawnTable.getInstance().addSpawn(one.getSpawn());
            undo.add(() -> SpawnTable.getInstance().removeSpawn(one.getSpawn()));
        });
    }

    /** Whoever of the world stands around goes for good: their dice would come between. */
    private void alone() {
        for (Npc other : World.getVisibleObjectsInRange(npc, Npc.class, 6_000)) {
            if (other.getSpawn() != null) {
                other.getSpawn().stopRespawn();
            }
            other.deleteMe();
        }
    }

    /** Nobody of the world stands around, whose dice would come between. */
    private static final Location NOWHERE = new Location(0, 1, 0);

    private static final Location FOUNDRY = new Location(27_500, 246_900, -3_650);

    private void chef(int seconds, int step) {
        for (int played = 0; played < seconds; played += step) {
            look(step, step);
            fight.act(() -> fight.note("state chef " + (npc.isInvul() ? "invulnerable" : "vulnerable")));
        }
    }

    private void fifthOfThousand(int id) {
        final long before = seed;
        for (int i = 0; i < 6; i++) {
            seed = 100 + i;
            scene(id, spawnAt(id, NOWHERE), "diesSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                fight.act(() -> {
                    for (int blow = 0; blow < 300; blow++) {
                        notify(OnAttackableKill.builder()
                                .attacker(hero)
                                .target(npc.asAttackable())
                                .build());
                    }
                });
                howMany(18_694, 18_695);
                look(12, 4);
                howMany(18_693);
            });
        }
        seed = before;
    }

    /** What has come of those that stand around. */
    private void others() {
        fight.act(() -> {
            for (int i = 1; i < 24; i++) {
                final app.l2nx.highfive.entity.actor.Creature one = fight.creature("guard" + i);
                if (one instanceof Npc guard) {
                    fight.note("state guard" + i + (guard.isDead() ? " dead" : "") + (guard.isSpawned() ? "" : " gone") + " at "
                            + guard.getX() + "," + guard.getY() + (guard.isRunning() ? " runs" : "") + " look "
                            + guard.getDisplayEffect() + " holds " + guard.getRightHandItem()
                            + (guard.isRandomWalkingEnabled() ? " wanders" : "")
                            + (guard.isAttackable()
                                    ? " hates " + guard.asAttackable().getAggroList().values().stream()
                                            .map(hate -> hate.getHate())
                                            .sorted()
                                            .toList()
                                    : ""));
                }
            }
            fight.note("state itself look " + npc.getDisplayEffect() + " holds " + npc.getRightHandItem()
                    + (npc.isRandomWalkingEnabled() ? " wanders" : ""));
        });
    }

    private void contract() {
        fight.act(() -> fight.note(
                "state contract " + npc.getFort().getFortState() + " " + npc.getFort().getContractedCastleId()));
    }

    private void ownFort(Npc of) {
        final Object fort = of.getFort();
        final int state = of.getFort().getFortState();
        final int castle = of.getFort().getContractedCastleId();
        undo.add(() -> ((app.l2nx.highfive.mechanics.siege.Fort) fort).setFortState(state, castle));
    }

    /** At its place in the fortress, whose castle has a lord or none. */
    private void ambassador(int id, boolean withALord, String who, Runnable playing) {
        final Location place = id == 36_393 ? new Location(-52_680, 156_525, -2_051) : new Location(-22_368, 219_776, -3_080);
        scene(id, spawnAt(id, place), who, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
            fight.act(() -> {
                final app.l2nx.highfive.mechanics.siege.Castle castle =
                        app.l2nx.highfive.managers.CastleManager.getInstance().getCastleById(1);
                final Object before = ReflectionTestUtils.getField(castle, "ownerId");
                ReflectionTestUtils.setField(castle, "ownerId", withALord ? 4_711 : 0);
                undo.add(() -> ReflectionTestUtils.setField(castle, "ownerId", before));
                if (npc.isSpawned()) {
                    npc.deleteMe();
                }
                try {
                    npc = spawnAt(id, place).doSpawn(false);
                } catch (RuntimeException e) {
                    throw new IllegalStateException(e);
                }
                npc.getSpawn().stopRespawn();
                npcHandle = npc.getObjectId();
                fight.name("npc", npc);
                ownFort(npc);
            });
            playing.run();
        });
    }

    private void eighth() {
        switch (script) {
            case "HellboundCore" -> {
                for (int level : new int[] {6, 7}) {
                    scene(32_331, null, "level" + level, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        fight.act(() -> npc.deleteMe());
                        fight.act(() -> island(level));
                        fight.act(() -> guard(18_484, beside(300)));
                        fight.act(() -> guard(32_331, beside(0)));
                        look(33, 3);
                    });
                }
            }
            case "BaseTower" -> {
                as(32_301, "warrior", PlayerClass.DREADNOUGHT, 85, () -> {});
                as(32_301, "darkKnight", PlayerClass.HELL_KNIGHT, 85, () -> {});
                scene(22_362, null, "dies", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    towerDoors();
                    look(1, 1);
                    dies(4);
                    howMany(32_301);
                    towerDoors();
                    look(56, 8);
                    towerDoors();
                    look(8, 4);
                    towerDoors();
                });
                scene(22_363, null, "nears", PlayerClass.DREADNOUGHT, 85, () -> hero.setInvul(false), () -> {
                    for (int i = 0; i < 2; i++) {
                        fight.act(() -> notify(new OnAttackableAggroRangeEnter(npc, hero, false)));
                        look(6, 1);
                    }
                    dies(5);
                });
            }
            case "EtisVanEtina" -> {
                scene(18_949, null, "fight", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    look(6, 1);
                    struck(60);
                    look(6, 1);
                    struck(40);
                    look(20, 1);
                    howMany(18_950, 18_951);
                    fight.act(() -> brought(18_950).forEach(phantom -> phantom.doDie(hero)));
                    look(12, 1);
                    howMany(18_950, 18_951);
                    look(12, 1);
                    howMany(18_950, 18_951);
                    dies(6);
                    howMany(18_950, 18_951);
                });
                for (int id : new int[] {18_950, 18_951}) {
                    scene(id, null, "alone", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> look(20, 1));
                }
            }
            case "LairOfAntharas" -> {
                for (int id : new int[] {22_844, 22_845, 22_852}) {
                    seeds(6, () -> scene(id, null, "diesSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        dies(4);
                        howMany(22_845, 22_846);
                    }));
                }
                for (int id : new int[] {22_852, 22_853}) {
                    scene(id, null, "strays", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        look(2, 1);
                        fight.act(() -> npc.setHeading(12_345));
                        look(12, 1);
                        fight.act(() -> npc.setXYZ(place.getX() + 200, place.getY(), place.getZ()));
                        look(30, 2);
                        fight.act(() -> fight.note("state heading " + npc.getHeading()));
                    });
                }
                seeds(8, () -> scene(22_857, null, "nearsSeed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    for (int i = 0; i < 6; i++) {
                        fight.act(() -> notify(new OnAttackableAggroRangeEnter(npc, hero, false)));
                        look(1, 1);
                    }
                }));
            }
            case "PrisonGuards" -> {
                for (int id : new int[] {18_367, 18_368}) {
                    for (boolean racing : new boolean[] {false, true}) {
                        seeds(4, () -> scene(id, null, "racing" + racing + "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {
                            if (racing) {
                                SkillData.getInstance().getSkill(5_239, 5).applyEffects(hero, hero);
                            }
                        }, () -> {
                            look(1, 1);
                            for (int i = 0; i < 20; i++) {
                                struck(90);
                                look(1, 1);
                            }
                            fight.act(() -> fight.note(state()));
                            shows(1, 1, true);
                            look(4, 1);
                        }));
                    }
                }
                scene(18_368, null, "strays", PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                    fight.act(() -> npc.setXYZ(place.getX() + 300, place.getY(), place.getZ()));
                    look(40, 5);
                });
            }
            case "DragonVortex" -> {
                talk(32_871, "withoutABone", () -> {});
                seeds(6, () -> talk(32_871, "withBonesSeed" + seed, () -> give(17_248, 5)));
            }
            case "TurekOrcs" -> {
                for (int id : new int[] {20_494, 20_495, 20_497, 20_498, 20_499, 20_500}) {
                    seeds(3, () -> scene(id, null, "seed" + seed, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                        // Where it flees to is told by the name of its spawn.
                        fight.act(() -> {
                            npc.getSpawn().setName(SpawnTable.getInstance().getAnySpawn(id).getName());
                            fight.note("state flees " + npc.hasAIValue("fleeX"));
                            if (npc.hasAIValue("fleeX")) {
                                npc.teleToLocation(new Location(npc.getAIValue("fleeX") + 500, npc.getAIValue("fleeY"), npc.getAIValue("fleeZ")), 0, 0);
                                hero.teleToLocation(new Location(npc.getX() + 40, npc.getY(), npc.getZ()), 0, 0);
                                hero.onTeleported();
                                guard(20_499, new Location(
                                        npc.getAIValue("fleeX") + 60, npc.getAIValue("fleeY"), npc.getAIValue("fleeZ")));
                            }
                        });
                        look(1, 1);
                        for (int i = 0; i < 25; i++) {
                            struck(40);
                            look(1, 1);
                        }
                        look(40, 2);
                    }));
                }
            }
            case "TowerOfInfinitum" -> {
                for (int level : new int[] {10, 11}) {
                    talk(32_302, "aloneLevel" + level, () -> island(level));
                    talk(32_302, "partyLevel" + level, () -> {
                        island(level);
                        companion(false);
                    });
                    talk(32_302, "partyWithPassLevel" + level, () -> {
                        island(level);
                        companion(true);
                    });
                }
                for (int id = 32_745; id <= 32_752; id++) {
                    talk(id, "alone", () -> {});
                    talk(id, "party", () -> companion(false));
                }
            }
            case "Quarry" -> {
                for (int level : new int[] {4, 5}) {
                    talk(32_299, "level" + level, () -> island(level));
                }
                scene(32_299, null, "led", PlayerClass.DREADNOUGHT, 85, () -> island(5), () -> {
                    fight.act(() -> npc.openTalk(hero, 0));
                    fight.act(() -> follow("Script Quarry FollowMe"));
                    look(6, 1);
                    fight.act(() -> {
                        hero.teleToLocation(new Location(-5_700, 249_440, -3_100), 0, 0);
                        hero.onTeleported();
                        npc.setXYZ(-5_730, 249_440, -3_100);
                        npc.getAI().setIntentionFollow(hero);
                        npc.setTarget(hero);
                        npc.revalidateZone(true);
                    });
                    look(8, 1);
                    howMany(32_299);
                });
                scene(32_299, null, "hungry", PlayerClass.DREADNOUGHT, 85, () -> island(5), () -> {
                    fight.act(() -> npc.openTalk(hero, 0));
                    fight.act(() -> follow("Script Quarry FollowMe"));
                    look(3, 1);
                    fight.act(() -> {
                        npc.setXYZ(-4_000, 249_440, -3_100);
                        npc.revalidateZone(true);
                    });
                    look(870, 30);
                    look(40, 5);
                });
                scene(32_299, null, "forgotten", PlayerClass.DREADNOUGHT, 85, () -> island(5), () -> {
                    fight.act(() -> npc.openTalk(hero, 0));
                    fight.act(() -> follow("Script Quarry FollowMe"));
                    look(870, 30);
                    look(40, 5);
                });
            }
            default -> ninth();
        }
    }

    private void towerDoors() {
        fight.act(() -> {
            for (int door : new int[] {20_260_003, 20_260_004}) {
                fight.note("state door " + door + " "
                        + (app.l2nx.highfive.data.xml.DoorData.getInstance()
                                        .getDoor(door)
                                        .isOpen()
                                ? "open"
                                : "shut"));
            }
        });
    }

    /** A party of two that the hero leads. */
    private void companion(boolean withThePass) {
        final Player other = fight.player("other", PlayerClass.MAGE, 85, 0);
        other.setInvul(true);
        other.teleToLocation(new Location(place.getX() + 60, place.getY(), place.getZ()), 0, 0);
        other.onTeleported();
        inOneParty("other");
        if (withThePass) {
            for (Player one : List.of(hero, other)) {
                SkillData.getInstance().getSkill(2_357, 1).applyEffects(one, one);
            }
        }
    }

    private void dies(int seconds) {
        fight.act(() -> npc.doDie(hero));
        look(seconds, 1);
    }

    private Location beside(int away) {
        return new Location(place.getX() + away, place.getY(), place.getZ());
    }

    private List<Npc> brought(int id) {
        return World.getVisibleObjects().stream()
                .filter(object -> object instanceof Npc other && other.getId() == id && !other.isDead())
                .map(Npc.class::cast)
                .toList();
    }

    private void theDoor() {
        fight.act(() -> fight.note("state door "
                + (app.l2nx.highfive.data.xml.DoorData.getInstance().getDoor(20_250_001).isOpen() ? "open" : "shut")));
    }

    private void stands(int away) {
        fight.act(() -> {
            hero.teleToLocation(new Location(npc.getX() + away, npc.getY(), npc.getZ()), 0, 0);
            hero.onTeleported();
        });
    }

    private void killsAMinion() {
        fight.act(() -> npc.asMonster().getMinionList().getSpawnedMinions().stream()
                .filter(minion -> !minion.isDead())
                .findFirst()
                .ifPresent(minion -> minion.doDie(hero)));
    }

    private void howMany(int... ids) {
        fight.act(() -> {
            for (int id : ids) {
                fight.note("state there are " + World.npcCounts().get(id) + " of " + id);
            }
        });
    }

    private void whereAre(int id) {
        fight.act(() -> fight.note("state " + id + " at "
                + World.getVisibleObjects().stream()
                        .filter(object -> object instanceof Npc brought && brought.getId() == id)
                        .map(object -> object.getX() + "," + object.getY())
                        .sorted()
                        .toList()));
    }

    private void duel(int id, String who, int seconds, int... percents) {
        scene(id, null, who, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
            for (int percent : percents) {
                struck(percent);
                look(12, 3);
            }
            look(seconds, 10);
            fight.act(() -> npc.doDie(hero));
            look(12, 3);
        });
    }

    /** Struck where it was led to. */
    private void led(int id) {
        for (int away : new int[] {2_400, 2_600}) {
            scene(id, null, "led" + away, PlayerClass.DREADNOUGHT, 85, () -> {}, () -> {
                fight.act(() -> npc.setXYZ(place.getX() + away, place.getY(), place.getZ()));
                struck(95);
                look(4, 2);
            });
        }
    }

    private void struck(int percent) {
        fight.act(() -> {
            Health.setHp(npc, npc.getMaxHp() * percent / 100.0);
            npc.reduceCurrentHp(1, hero, null);
        });
    }

    private void shows(int skill, int level, boolean aimed) {
        fight.act(() -> {
            hero.setTarget(aimed ? npc : null);
            notify(new OnNpcSkillSee(
                    npc,
                    hero,
                    SkillData.getInstance().getSkill(skill, level),
                    aimed ? List.of(npc) : List.of(),
                    false));
        });
    }

    private void stranger(int number) {
        fight.act(() -> {
            final Player other = fight.player("stranger" + number, PlayerClass.MAGE, 85, 0);
            other.setInvul(true);
            other.teleToLocation(new Location(place.getX() + 90, place.getY(), place.getZ()), 0, 0);
            other.onTeleported();
            notify(new OnCreatureSee(npc, other));
        });
        look(4, 2);
    }

    private void notify(app.l2nx.highfive.mechanics.events.holders.IBaseEvent event) {
        app.l2nx.highfive.mechanics.events.EventDispatcher.getInstance().notifyEvent(event, npc);
    }

    private void score(int winner) {
        final SevenSigns signs = SevenSigns.getInstance();
        for (String side : List.of("dawnStoneScore", "duskStoneScore")) {
            final Object before = ReflectionTestUtils.getField(signs, side);
            ReflectionTestUtils.setField(
                    signs, side, side.startsWith("dawn") == (winner == SevenSigns.CABAL_DAWN) ? 100.0 : 1.0);
            undo.add(() -> ReflectionTestUtils.setField(signs, side, before));
        }
    }

    private static String exits() {
        return World.getVisibleObjects().stream()
                .filter(object -> (object instanceof Npc exit) && (exit.getId() == 31_112))
                .map(object -> object.getX() + "," + object.getY())
                .sorted()
                .toList()
                .toString();
    }

    /** How it fares, whom it is after, and who has come to it. */
    private String monster() {
        final Map<Integer, Integer> near = new TreeMap<>();
        World.forEachVisibleObjectInRange(npc, Npc.class, 1_500, other -> {
            if (BROUGHT.contains(other.getId())
                    || (other.asMonster() != null && other.asMonster().getLeader() == npc)) {
                near.merge(other.getId(), 1, Integer::sum);
            }
        });
        return " hp " + (npc.getMaxHp() == 0 ? 0 : (int) (npc.getCurrentHp() * 100 / npc.getMaxHp())) + "% aims at "
                + (npc.getTarget() == null ? "nobody" : npc.getTarget().getName()) + " buffs "
                + npc.getEffectList().getBuffs().stream()
                        .map(buff ->
                                buff.getSkill().getId() + "-" + buff.getSkill().getLevel())
                        .sorted()
                        .toList()
                + " near " + near
                + (npc.isAttackable()
                        ? " hates " + npc.asAttackable().getAggroList().size()
                        : "");
    }

    private void seeds(int most, Runnable scene) {
        for (seed = 1; seed <= most; seed++) {
            scene.run();
        }
        seed = 7;
    }

    private void allies(int[] ids, int buffer, int firstMark, int payment) {
        for (int id : ids) {
            talk(id, "stranger", () -> give(payment, 100));
            for (int mark = 0; mark < 5; mark++) {
                final int now = mark;
                talk(id, "mark" + (mark + 1), () -> give(firstMark + now, 1));
            }
            talk(id, "marks2and4", () -> {
                give(firstMark + 1, 1);
                give(firstMark + 3, 1);
            });
        }
        for (int paid : new int[] {1, 2, 3, 5, 6, 100}) {
            talk(buffer, "pays" + paid, () -> {
                give(firstMark + 2, 1);
                give(payment, paid);
            });
        }
    }

    private static Spawn spawnAt(int id, Location at) {
        try {
            final Spawn spawn = new Spawn(id);
            spawn.setXYZ(at.getX(), at.getY(), at.getZ());
            return spawn;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void guard(int id, Location at) {
        try {
            final Spawn spawn = new Spawn(id);
            spawn.setXYZ(at.getX(), at.getY(), at.getZ());
            spawn.setAmount(1);
            final Npc guard = spawn.doSpawn(false);
            spawn.stopRespawn();
            fight.name("guard" + (undo.size() + 1), guard);
            undo.add(guard::deleteMe);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void licence() {
        final int clan = hero.getClanId();
        final app.l2nx.highfive.vehicle.AirShipManager ships = app.l2nx.highfive.vehicle.AirShipManager.getInstance();
        ships.registerLicense(clan);
        undo.add(() -> ships.releaseClan(clan));
    }

    private void onEachLevel(int id, String who, Runnable setUp) {
        // Buron is not there while the island is locked, and has no page for it.
        for (int level = "Buron".equals(script) ? 1 : 0; level <= 11; level++) {
            final int now = level;
            talk(id, "level" + level + who, () -> {
                island(now);
                setUp.run();
            });
        }
    }

    private static final app.l2nx.highfive.script.ServerValue LEVEL =
            app.l2nx.highfive.script.ServerValue.named("HellboundEngine", "level");
    private static final app.l2nx.highfive.script.ServerValue TRUST =
            app.l2nx.highfive.script.ServerValue.named("HellboundEngine", "trust");
    private static final int[] LEAST_TRUST = {
        0, 0, 300000, 600000, 1000000, 1010000, 1400000, 1490000, 2000000, 2000001, 2500000, 4000000
    };

    /** Written down as it is stored: nobody is told of it, and the inhabitants stay. */
    private void island(int level) {
        final long levelBefore = LEVEL.get();
        final long trustBefore = TRUST.get();
        LEVEL.set(level);
        TRUST.set(LEAST_TRUST[level]);
        undo.add(() -> {
            LEVEL.set(levelBefore);
            TRUST.set(trustBefore);
        });
    }

    private void stage(int stage, long began) {
        final app.l2nx.highfive.gracia.SeedState before =
                app.l2nx.highfive.gracia.GraciaSeeds.of(app.l2nx.highfive.gracia.GraciaSeed.INFINITY);
        app.l2nx.highfive.gracia.GraciaSeeds.set(
                app.l2nx.highfive.gracia.GraciaSeed.INFINITY,
                before.toBuilder()
                        .stage(stage)
                        .stageBeganAt(began == 0 ? 0 : app.l2nx.highfive.clock.ClockBridge.wallMillis())
                        .build());
        undo.add(() -> app.l2nx.highfive.gracia.GraciaSeeds.set(app.l2nx.highfive.gracia.GraciaSeed.INFINITY, before));
    }

    private boolean doorsWatched;

    private void watchDoors() {
        doorsWatched = true;
        undo.add(() -> {
            doorsWatched = false;
            for (int door : doors()) {
                app.l2nx.highfive.door.Doors.close(
                        app.l2nx.highfive.data.xml.DoorData.getInstance().getDoor(door));
            }
        });
    }

    private int[] doors() {
        return "PaganTeleporters".equals(script)
                ? new int[] {19_160_001, 19_160_010, 19_160_011}
                : new int[] {19_250_003, 19_250_004};
    }

    private String world() {
        String told = "";
        if (List.of("RagnaOrcCommander", "RagnaOrcHero", "RagnaOrcSeer", "GraveRobbers")
                .contains(script)) {
            told += " minions "
                    + npc.asMonster().getMinionList().getSpawnedMinions().stream()
                            .map(minion -> minion.getId())
                            .sorted()
                            .toList();
        }
        if (List.of(
                        "Ballista",
                        "BlackdaggerWing",
                        "BleedingFly",
                        "CrimsonHatuOtis",
                        "DustRider",
                        "EmeraldHorn",
                        "Epidos",
                        "Gordon",
                        "MuscleBomber",
                        "PolymorphingAngel",
                        "Remnants",
                        "Sandstorms",
                        "ShadowSummoner",
                        "SinWardens",
                        "TimakOrcTroopLeader",
                        "WarriorFishingBlock",
                        "SummonPc",
                        "LegendOrcBuff",
                        "FrightenedRagnaOrc",
                        "FrozenLabyrinth",
                        "GiantsCave",
                        "StarStones",
                        "Amaskari",
                        "Chimeras",
                        "DemonPrince",
                        "Keltas",
                        "NaiaLock",
                        "Ranku",
                        "Slaves",
                        "Typhoon",
                        "HotSprings",
                        "EvasGiftBox",
                        "IsleOfPrayer",
                        "PaganKeys",
                        "PavelArchaic",
                        "PlainsOfDion",
                        "DarkWaterDragon",
                        "PlainsOfLizardman",
                        "StakatoNest",
                        "HellboundCore",
                        "BaseTower",
                        "EtisVanEtina",
                        "LairOfAntharas",
                        "PrisonGuards",
                        "TurekOrcs",
                        "Quarry",
                        "CastleAmbassador",
                        "SilentValley",
                        "AnomicFoundry",
                        "SeedOfAnnihilation",
                        "HellboundEngine",
                        "SelMahumSquad")
                .contains(script)) {
            told += monster();
        }
        if ("Rignos".equals(script)) {
            told += " debuffs "
                    + hero.getEffectList().getEffects().stream()
                            .filter(buff -> buff.getSkill().isDebuff())
                            .map(buff -> buff.getSkill().getId() + "-"
                                    + buff.getSkill().getLevel())
                            .sorted()
                            .toList();
        }
        if ("StakatoNestTeleporter".equals(script) && (hero.getParty() != null)) {
            told += " other at " + fight.creature("other").getX() + ","
                    + fight.creature("other").getY();
        }
        if (doorsWatched) {
            for (int door : doors()) {
                told += app.l2nx.highfive.data.xml.DoorData.getInstance()
                                .getDoor(door)
                                .isOpen()
                        ? " open"
                        : " shut";
            }
        }
        return List.of("Bernarde", "Kief", "Natives", "Amaskari", "Chimeras", "OutpostCaptain", "Slaves", "Quarry", "HellboundEngine")
                        .contains(script)
                ? told + " island " + LEVEL.get() + " trust " + TRUST.get()
                : told;
    }

    private void monuments() {
        for (int id : new int[] {31_690, 31_769, 31_770, 31_771, 31_772}) {
            talk(id, "nobody", () -> {});
            talk(id, "hero", () -> app.l2nx.highfive.entity.actor.RankChanges.setHero(hero, true));
            talk(id, "armed", () -> {
                app.l2nx.highfive.entity.actor.RankChanges.setHero(hero, true);
                give(9_390, 1);
            });
        }
        scene(
                31_690,
                null,
                "eachWeapon",
                PlayerClass.DREADNOUGHT,
                85,
                () -> app.l2nx.highfive.entity.actor.RankChanges.setHero(hero, true),
                () -> {
                    for (int weapon : new int[] {
                        6611, 6612, 6613, 6614, 6615, 6616, 6617, 6618, 6619, 6620, 6621, 9388, 9389, 9390
                    }) {
                        walk(List.of("Script MonumentOfHeroes HeroWeapon", "Script MonumentOfHeroes " + weapon));
                        fight.act(() -> hero.getInventory()
                                .destroyItemByItemId(ItemProcessType.DESTROY, weapon, 1, hero, null));
                    }
                });
    }

    private void gatekeepers() {
        final CharacterValue cameFrom = CharacterValue.named(script, "gatekeeper");
        final boolean track = "TeleportToRaceTrack".equals(script);
        final int back = track ? 30_995 : 32_378;
        for (int from : GATEKEEPERS) {
            talk(from, "leaves", () -> {});
            talk(back, "from" + from, () -> cameFrom.set(hero, from));
        }
        talk(back, "fromNowhere", () -> {});
        talk(back, "from1", () -> cameFrom.set(hero, 1));
        if (track) {
            talk(31_210, "leaves", () -> {});
            talk(back, "from31210", () -> cameFrom.set(hero, 31_210));
        }
    }

    private void certification() {
        for (int id : VILLAGE_MASTERS) {
            as(id, "warrior", PlayerClass.GLADIATOR, 80, this::inASubclass);
        }
        final int[] masters = {30_026, 30_031, 30_109, 30_120, 30_176, 30_289, 30_520, 32_146};
        for (int id : masters) {
            as(id, "main", PlayerClass.GLADIATOR, 80, () -> {});
            for (int level : new int[] {64, 65, 70, 75}) {
                as(id, "warrior" + level, PlayerClass.GLADIATOR, level, this::inASubclass);
            }
            for (PlayerClass played : List.of(
                    PlayerClass.TREASURE_HUNTER,
                    PlayerClass.PALADIN,
                    PlayerClass.WARLOCK,
                    PlayerClass.SORCERER,
                    PlayerClass.BISHOP,
                    PlayerClass.PROPHET,
                    PlayerClass.BOUNTY_HUNTER)) {
                as(id, played.name(), played, 80, this::inASubclass);
            }
        }
    }

    private void inASubclass() {
        final int played = hero.getPlayerClass().getId();
        final byte level = (byte) hero.getLevel();
        PlayerClasses.put(
                hero, new Subclass(played, ExperienceData.getInstance().getExpForLevel(level), 0, level, 1));
        PlayerClasses.setIndex(hero, 1);
        PlayerClasses.setActive(hero, played);
    }

    private void unitCaptains() {
        for (int id : UNIT_CAPTAINS) {
            talk(id, "nobody", () -> give(EPAULETTE, 25));
            talk(id, "stranger", () -> clan(true, 5));
            talk(id, "member", () -> {
                clan(false, 5);
                ownFort();
                give(EPAULETTE, 9);
            });
            talk(id, "lord", () -> {
                clan(true, 5);
                ownFort();
                give(EPAULETTE, 25);
                give(ADENA, RICHES);
            });
        }
        scene(
                35_662,
                null,
                "talismans",
                PlayerClass.DREADNOUGHT,
                85,
                () -> {
                    clan(true, 5);
                    ownFort();
                    give(EPAULETTE, 5_000);
                },
                () -> {
                    for (int i = 0; i < 300; i++) {
                        walk(List.of(
                                "Script SupportUnitCaptain unitcaptain-01.html",
                                "Script SupportUnitCaptain giveTalisman"));
                    }
                });
    }

    private void weaver() {
        final int[] sealed = {
            13_898, 13_899, 13_900, 13_901, 13_918, 13_919, 13_920, 13_921, 14_902, 14_903, 14_904, 14_905
        };
        final Runnable withAll = () -> {
            for (int item : sealed) {
                for (int i = 0; i < 60; i++) {
                    give(item, 1);
                }
            }
        };
        for (int id : new int[] {32_610, 32_612}) {
            talk(id, "empty", () -> give(ADENA, RICHES));
            talk(id, "poor", () -> IntStream.of(sealed).forEach(item -> give(item, 1)));
            for (int price : new int[] {3_200, 3_201, 11_800, 11_801, 26_500, 26_501, 136_600, 136_601}) {
                talk(id, "with" + price, () -> {
                    give(ADENA, price);
                    IntStream.of(sealed).forEach(item -> give(item, 1));
                });
            }
        }
        for (String link : List.of(
                "0_grade_pin",
                "1_grade_pin",
                "2_grade_pin",
                "3_grade_pin",
                "0_grade_pouch",
                "1_grade_pouch",
                "2_grade_pouch",
                "3_grade_pouch",
                "2_grade_clip",
                "3_grade_clip",
                "2_grade_ornament",
                "3_grade_ornament")) {
            seed++;
            scene(
                    32_610,
                    null,
                    link,
                    PlayerClass.DREADNOUGHT,
                    85,
                    () -> {
                        withAll.run();
                        give(ADENA, 2_000_000_000);
                    },
                    () -> {
                        final List<String> way = wayTo("Script WeaverOlf " + link);
                        for (int i = 0; i < 50; i++) {
                            walk(way);
                        }
                    });
        }
    }

    private void inOneParty(String name) {
        final Player other = fight.creature(name);
        final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
        hero.setParty(party);
        other.joinParty(party);
    }

    /** The first way through the pages that ends with the link. */
    private List<String> wayTo(String wanted) {
        final Deque<List<String>> paths = new ArrayDeque<>();
        paths.add(List.of());
        for (int i = 0; i < MOST_PATHS && !paths.isEmpty(); i++) {
            final List<String> path = paths.poll();
            lastPage = null;
            walk(path);
            if (lastPage == null) {
                continue;
            }
            final Matcher links = LINK.matcher(lastPage);
            while (links.find()) {
                final String link = links.group(1).trim();
                final List<String> longer = new ArrayList<>(path);
                longer.add(link);
                if (link.equals(wanted)) {
                    return longer;
                }
                if (link.matches("Script " + script + "( .*)?|npc_N_Chat \\d+") && link.contains(".htm")
                        || link.equals("Script " + script)
                        || link.startsWith("npc_N_Chat")) {
                    paths.add(longer);
                }
            }
        }
        throw new IllegalStateException("no way to " + wanted);
    }

    private void wyverns() {
        final int[] castles = {35101, 35143, 35185, 35227, 35275, 35317, 35364, 35510, 35556};
        final Runnable rides = () -> {
            give(1_460, 60);
            Mounts.mount(hero, 12_526, false);
        };
        for (int id : IntStream.concat(
                        IntStream.of(castles),
                        IntStream.concat(IntStream.of(35_419, 35_638), IntStream.of(WYVERNS_OF_FORTS)))
                .toArray()) {
            final Runnable owns = () -> {
                clan(true, 5);
                if (IntStream.of(castles).anyMatch(castle -> castle == id)) {
                    ownCastle();
                } else if (id == 35_419 || id == 35_638) {
                    final Object hall = npc.getConquerableHall();
                    final Object before = ReflectionTestUtils.getField(hall, "ownerId");
                    ReflectionTestUtils.setField(hall, "ownerId", hero.getClanId());
                    undo.add(() -> ReflectionTestUtils.setField(hall, "ownerId", before));
                } else {
                    ownFort();
                }
            };
            talk(id, "stranger", () -> {
                clan(true, 5);
                rides.run();
            });
            talk(id, "lordOnFoot", owns);
            talk(id, "lordRides", () -> {
                owns.run();
                rides.run();
            });
            talk(id, "lordWithoutCrystals", () -> {
                owns.run();
                Mounts.mount(hero, 12_526, false);
            });
        }
        for (int id : new int[] {35_185, 35_419, 36_457}) {
            as(id, "youngStrider", PlayerClass.DREADNOUGHT, 54, () -> {
                clan(true, 5);
                if (id == 35_185) {
                    ownCastle();
                }
                rides.run();
            });
        }
        talk(35_185, "dusk", () -> {
            lord();
            rides.run();
            seals(SevenSigns.PERIOD_SEAL_VALIDATION, SevenSigns.SEAL_STRIFE, SevenSigns.CABAL_DUSK);
        });
        talk(35_185, "dawn", () -> {
            lord();
            rides.run();
            seals(SevenSigns.PERIOD_SEAL_VALIDATION, SevenSigns.SEAL_STRIFE, SevenSigns.CABAL_DAWN);
        });
        talk(35_185, "besieged", () -> {
            lord();
            rides.run();
            siegeZone();
        });
        talk(36_457, "besiegedFort", () -> {
            clan(true, 5);
            ownFort();
            rides.run();
            final Object zone = npc.getFort().getZone();
            final Object before = ReflectionTestUtils.invokeMethod(zone, "isActive");
            npc.getFort().getZone().setActive(true);
            undo.add(() -> npc.getFort().getZone().setActive((boolean) before));
        });
    }

    private void siegeZone() {
        final boolean before = npc.getCastle().getZone().isActive();
        npc.getCastle().getZone().setActive(true);
        undo.add(() -> npc.getCastle().getZone().setActive(before));
    }

    private void totems() {
        for (int id : new int[] {
            106, 139, 143, 144, 145, 146, 13007, 13018, 13019, 13020, 13021, 13022, 13023, 13024, 13028, 13030
        }) {
            watch(id, "ofTheHero", 65, 5, () -> {
                npc.setSummoner(hero);
                final Player other = fight.player("other", PlayerClass.DREADNOUGHT, 85, 0);
                other.teleToLocation(new Location(place.getX() + 60, place.getY(), place.getZ()), 0, 0);
                other.onTeleported();
                final Npc monster = fight.monster("monster", 0);
                monster.teleToLocation(new Location(place.getX() + 80, place.getY(), place.getZ()), 0, 0);
            });
            watch(id, "ofAParty", 65, 5, () -> {
                npc.setSummoner(hero);
                final Player other = fight.player("other", PlayerClass.DREADNOUGHT, 85, 0);
                other.teleToLocation(new Location(place.getX() + 60, place.getY(), place.getZ()), 0, 0);
                other.onTeleported();
                inOneParty("other");
            });
            watch(id, "ofNobody", 12, 5, () -> {});
        }
    }

    private void cabals() {
        for (int id : new int[] {SevenSigns.ORATOR_NPC_ID, SevenSigns.PREACHER_NPC_ID}) {
            for (String cabal : List.of("dawn", "dusk")) {
                for (PlayerClass played : List.of(PlayerClass.DREADNOUGHT, PlayerClass.CARDINAL)) {
                    for (seed = 1; seed <= 3; seed++) {
                        scene(
                                id,
                                null,
                                cabal + played + seed,
                                played,
                                85,
                                () -> {
                                    hero.setInvul(false);
                                    cabal(cabal, SevenSigns.SEAL_GNOSIS, SevenSigns.CABAL_DAWN);
                                    final Object before =
                                            ReflectionTestUtils.getField(SevenSigns.getInstance(), "dawnFestivalScore");
                                    ReflectionTestUtils.setField(SevenSigns.getInstance(), "dawnFestivalScore", 100);
                                    undo.add(() -> ReflectionTestUtils.setField(
                                            SevenSigns.getInstance(), "dawnFestivalScore", before));
                                },
                                () -> look(240, 6));
                    }
                }
            }
        }
        seed = 7;
    }

    private void marks() {
        for (int id : new int[] {
            18001, 18002, 22199, 22215, 22216, 22217, 22327, 22746, 22747, 22748, 22749, 22750, 22751, 22752, 22753,
            22754, 22755, 22756, 22757, 22758, 22759, 22760, 22761, 22762, 22763, 22764, 22765, 22794, 22795, 22796,
            22797, 22798, 22799, 22800, 22843, 22857, 25725, 25726, 25727, 29009, 29010, 29011, 29012, 29013, 35062,
            35410, 35375, 35629, 18003, 22198, 22214, 22218, 22745, 22766, 25724, 25728, 29001, 29014, 35061, 35409,
            20001, 30001
        }) {
            scene(
                    id,
                    null,
                    "marks",
                    PlayerClass.DREADNOUGHT,
                    85,
                    () -> {},
                    () -> fight.act(() -> fight.note("state lethal "
                            + npc.isLethalable() + " sees "
                            + ((npc instanceof app.l2nx.highfive.entity.actor.Attackable monster)
                                    && monster.canSeeThroughSilentMove()))));
        }
    }

    private void watch(int id, String what, int seconds, int step, Runnable setUp) {
        scene(
                id,
                null,
                what,
                PlayerClass.DREADNOUGHT,
                85,
                () -> {
                    hero.setInvul(false);
                    setUp.run();
                },
                () -> look(seconds, step));
    }

    /** What becomes of the NPC and of whoever is around it. */
    private void look(int seconds, int step) {
        for (int played = 0; played < seconds; played += step) {
            fight.act(() -> {
                fight.note("state npc at " + npc.getX() + "," + npc.getY() + " in " + npc.getInstanceId() + " spawn at "
                        + npc.getSpawn().getX() + ","
                        + npc.getSpawn().getY() + (npc.isDead() ? " dead" : "") + (npc.isSpawned() ? "" : " gone")
                        + (npc.isRunning() ? " runs" : "") + world());
                for (String name : List.of("hero", "other", "monster")) {
                    final app.l2nx.highfive.entity.actor.Creature creature = fight.creature(name);
                    if (creature != null) {
                        fight.note("state " + name + " hp " + (int) creature.getCurrentHp() + " buffs "
                                + java.util.stream.Stream.of(
                                                creature.getEffectList().getBuffs(),
                                                creature.getEffectList().getEffects().stream()
                                                        .filter(buff ->
                                                                buff.getSkill().isDebuff())
                                                        .toList())
                                        .flatMap(List::stream)
                                        .map(buff -> buff.getSkill().getId() + "-"
                                                + buff.getSkill().getLevel())
                                        .sorted()
                                        .toList());
                    }
                }
            });
            fight.play(Duration.ofSeconds(step));
        }
    }

    // ---- the scripts with more to set up

    private void avantGarde() {
        final String transforming = "Q00136_MoreThanMeetsTheEye";
        talk(32_323, "nobody", () -> {});
        talk(32_323, "learner", () -> quest(transforming, State.COMPLETED));
        talk(32_323, "books", () -> {
            quest(transforming, State.COMPLETED);
            give(10_280, 1);
            give(10_612, 1);
        });
        talk(32_323, "subclass", () -> {
            quest(transforming, State.COMPLETED);
            give(ADENA, RICHES);
            PlayerClasses.put(hero, new Subclass(PlayerClass.GLADIATOR.getId(), 1));
        });
        talk(32_323, "subclassPoor", () -> PlayerClasses.put(hero, new Subclass(PlayerClass.GLADIATOR.getId(), 1)));
        talk(32_323, "inSubclass", () -> {
            quest(transforming, State.COMPLETED);
            give(ADENA, RICHES);
            give(10_280, 1);
            PlayerClasses.put(hero, new Subclass(PlayerClass.GLADIATOR.getId(), 1));
            PlayerClasses.setIndex(hero, 1);
        });
        talk(32_323, "certifiedPoor", () -> {
            PlayerClasses.put(hero, new Subclass(PlayerClass.GLADIATOR.getId(), 1));
            Certificates.take(hero, new Certificate(65, 1), give(10_280, 1));
        });
        talk(32_323, "certified", () -> {
            give(ADENA, RICHES);
            PlayerClasses.put(hero, new Subclass(PlayerClass.GLADIATOR.getId(), 1));
            Certificates.take(hero, new Certificate(65, 1), give(10_280, 1));
            LearnedSkills.learn(hero, SkillData.getInstance().getSkill(631, 1));
            Certificates.giveFor(hero, new Certificate(70, 1), 631);
        });
    }

    private void blackMarketeer() {
        final int marketeer = 31_092;
        final Runnable rich = () -> give(ADENA, RICHES);
        final Runnable poor = () -> give(ADENA, 1_999_999);
        for (int minutes : new int[] {0, 359, 360, 599, 600}) {
            final Duration later = Duration.ofMinutes(minutes);
            scene(marketeer, null, "richAfter" + minutes, PlayerClass.DREADNOUGHT, 60, rich, () -> {
                fight.skip(later);
                crawlLinks();
            });
        }
        final Duration evening = Duration.ofHours(7);
        scene(marketeer, null, "young", PlayerClass.DREADNOUGHT, 59, rich, () -> {
            fight.skip(evening);
            crawlLinks();
        });
        scene(marketeer, null, "poor", PlayerClass.DREADNOUGHT, 60, poor, () -> {
            fight.skip(evening);
            crawlLinks();
        });
        scene(marketeer, null, "days", PlayerClass.DREADNOUGHT, 60, rich, () -> {
            fight.skip(evening);
            for (int day = 0; day < 3; day++) {
                crawlLinks();
                fight.skip(Duration.ofDays(1));
            }
        });
    }

    private void courtMagician() {
        ofACastle(MAGICIANS);
        final int giran = 35_650;
        talk(giran, "fullBag", () -> {
            lord();
            while (hero.getInventory().getSize() < hero.getInventoryLimit()) {
                give(1, 1);
            }
        });
        scene(
                giran,
                null,
                "talismans",
                PlayerClass.DREADNOUGHT,
                85,
                () -> {
                    lord();
                    give(EPAULETTE, 5_000);
                },
                () -> {
                    for (int i = 0; i < 300; i++) {
                        walk(List.of(
                                "Script " + script + " courtmagician-03.html", "Script " + script + " giveTalisman"));
                    }
                });
        talk(giran, "called", () -> {
            clan(false, 5);
            ownCastle();
            final Player leader = fight.creature("leader");
            leader.teleToLocation(new Location(83_400, 148_600, -3_400), 0, 0);
            leader.onTeleported();
            SkillData.getInstance().getSkill(3_632, 1).applyEffects(leader, leader);
        });
    }

    private void delusion() {
        final int worker = DELUSION[0];
        int index = 0;
        final List<Spawn> workers = SpawnTable.getInstance().getSpawns(worker).stream()
                .sorted(Comparator.comparingInt(Spawn::getX))
                .toList();
        for (Spawn spawn : workers) {
            scene(worker, spawn, "town" + index++, PlayerClass.DREADNOUGHT, 85, () -> {}, this::crawlLinks);
        }
        final CharacterValue cameFrom = CharacterValue.named("DelusionTeleport", "town");
        for (int id : IntStream.of(DELUSION).skip(1).toArray()) {
            for (int town : new int[] {0, 7, 8, 10, 14, 15, 17}) {
                talk(id, "from" + town, () -> cameFrom.set(hero, town));
            }
        }
    }

    private void fame() {
        for (int id : new int[] {36_479, 36_480}) {
            talk(id, "unknown", () -> clan(true, 5));
            as(id, "young", PlayerClass.DREADNOUGHT, 39, () -> famous(9_000, 5));
            as(id, "firstClass", PlayerClass.WARRIOR, 60, () -> famous(9_000, 5));
            as(id, "secondClass", PlayerClass.WARLORD, 40, () -> famous(9_000, 5));
            talk(id, "little", () -> famous(999, 5));
            talk(id, "some", () -> famous(4_999, 5));
            talk(id, "smallClan", () -> famous(20_000, 4));
            talk(id, "alone", () -> app.l2nx.highfive.fame.Fame.set(hero, 20_000));
            talk(id, "famous", () -> famous(20_000, 5));
        }
    }

    private void famous(int fame, int clanLevel) {
        clan(true, clanLevel);
        app.l2nx.highfive.fame.Fame.set(hero, fame);
        Kills.setMurders(hero, 2);
    }

    private void fortSiege() {
        for (int id : FORTS) {
            talk(id, "nobody", () -> {});
            talk(id, "owner", () -> {
                clan(true, 5);
                ownFort();
            });
        }
        final int fort = 35_659;
        talk(fort, "member", () -> clan(false, 5));
        talk(fort, "small", () -> clan(true, 3));
        talk(fort, "lordOfTheContract", () -> {
            clan(true, 5);
            hero.getClan().setCastleId(npc.getCastle().getResidenceId());
            final int state = npc.getFort().getFortState();
            ReflectionTestUtils.setField(npc.getFort(), "fortState", 2);
            undo.add(() -> ReflectionTestUtils.setField(npc.getFort(), "fortState", state));
        });
        talk(fort, "lordElsewhere", () -> {
            clan(true, 5);
            hero.getClan().setCastleId(9);
        });
        talk(fort, "rebels", () -> {
            clan(true, 5);
            final Calendar owned = (Calendar) ReflectionTestUtils.getField(npc.getFort(), "lastOwnedTime");
            final long before = owned.getTimeInMillis();
            // An hour is left.
            owned.setTimeInMillis(ClockBridge.wallMillis()
                    - Duration.ofHours(FeatureConfig.FS_MAX_OWN_TIME - 1L).toMillis());
            undo.add(() -> owned.setTimeInMillis(before));
        });
        for (int answer = 1; answer <= 4; answer++) {
            final int registers = answer;
            talk(fort, "answer" + answer, () -> {
                clan(true, 5);
                final FortSiege siege = mock(FortSiege.class);
                when(siege.addAttacker(any(), anyBoolean())).thenReturn(registers);
                final Object before = npc.getFort().getSiege();
                ReflectionTestUtils.setField(npc.getFort(), "siege", siege);
                undo.add(() -> ReflectionTestUtils.setField(npc.getFort(), "siege", before));
            });
        }
    }

    private void healers() {
        for (int id : HEALERS) {
            for (PlayerClass healer :
                    List.of(PlayerClass.CARDINAL, PlayerClass.EVA_SAINT, PlayerClass.SHILLIEN_SAINT)) {
                as(id, healer.name(), healer, 85, () -> give(ADENA, RICHES));
            }
        }
        for (Map.Entry<PlayerClass, Integer> healer : new TreeMap<>(Map.of(
                        PlayerClass.CARDINAL,
                        15_307,
                        PlayerClass.EVA_SAINT,
                        15_308,
                        PlayerClass.SHILLIEN_SAINT,
                        15_309))
                .entrySet()) {
            final PlayerClass played = healer.getKey();
            for (int id : new int[] {30_864, 30_022, 30_293, 30_330, 31_280, 31_329, 32_155, 31_969}) {
                as(id, played + "Books", played, 76, () -> {
                    give(ADENA, RICHES);
                    give(healer.getValue(), 1);
                });
                as(id, played + "Young", played, 75, () -> give(ADENA, RICHES));
                as(id, played + "Learned", played, 85, () -> {
                    give(ADENA, RICHES);
                    learnTransferred(played);
                });
                as(id, played + "Poor", played, 85, () -> learnTransferred(played));
                as(id, "treeless" + played, PlayerClass.HIEROPHANT, 85, () -> give(ADENA, RICHES));
                as(id, played + "Second", played.getParent(), 80, () -> give(ADENA, RICHES));
            }
        }
        talk(30_864, "warrior", () -> give(ADENA, RICHES));
    }

    private void learnTransferred(PlayerClass played) {
        SkillTreeData.getInstance().getTransferSkillTree(played).values().stream()
                .sorted(Comparator.comparingInt(skill -> skill.getSkillId()))
                .limit(2)
                .forEach(skill -> LearnedSkills.learn(
                        hero, SkillData.getInstance().getSkill(skill.getSkillId(), skill.getSkillLevel())));
    }

    /** What each of them says to a stranger, to somebody without a clan, to a member without rights and to the lord. */
    private void ofACastle(int... ids) {
        for (int id : ids) {
            as(id, "nobody", PlayerClass.WARRIOR, 20, () -> {});
            talk(id, "stranger", () -> clan(true, 5));
            talk(id, "member", () -> {
                clan(false, 5);
                ownCastle();
                give(EPAULETTE, 25);
            });
            talk(id, "lord", () -> {
                lord();
                give(ADENA, RICHES);
                give(EPAULETTE, 25);
                give(BLOOD_ALLIANCE, 2);
            });
        }
    }

    // ---- who comes

    private Item give(int template, long count) {
        return fight.give(hero, template, count);
    }

    private QuestState quest(String name, byte state) {
        final QuestState quest = ScriptManager.getInstance().getScript(name).newQuestState(hero);
        quest.setState(state);
        return quest;
    }

    private void lord() {
        clan(true, 5);
        ownCastle();
    }

    private void clan(boolean leads, int level) {
        final UUID row = EntityIds.next();
        final Clan clan = new Clan(IdManager.getInstance().handleOf(row), row, "Crawlers");
        final Player leader = leads ? hero : fight.player("leader", PlayerClass.DREADNOUGHT, 85, 50_000);
        clan.addClanMember(leader, 0);
        clan.setLeader(clan.getClanMember(leader.getObjectId()));
        if (!leads) {
            clan.addClanMember(hero, 0);
        }
        clan.setLevel(level);
        final Map<Integer, Clan> clans = field(ClanTable.getInstance(), "clans");
        clans.put(clan.getId(), clan);
        fight.name(clan.getId(), "clan");
        undo.add(() -> clans.remove(clan.getId()));
    }

    private void ownCastle() {
        final Object castle = npc.getCastle();
        final Object before = ReflectionTestUtils.getField(castle, "ownerId");
        ReflectionTestUtils.setField(castle, "ownerId", hero.getClanId());
        hero.getClan().setCastleId(npc.getCastle().getResidenceId());
        undo.add(() -> ReflectionTestUtils.setField(castle, "ownerId", before));
    }

    private void ownFort() {
        final Object fort = npc.getFort();
        final Object before = ReflectionTestUtils.getField(fort, "ownerClan");
        ReflectionTestUtils.setField(fort, "ownerClan", hero.getClan());
        hero.getClan().setFortId(npc.getFort().getResidenceId());
        undo.add(() -> ReflectionTestUtils.setField(fort, "ownerClan", before));
    }

    private void siege() {
        final Object siege = npc.getCastle().getSiege();
        ReflectionTestUtils.setField(siege, "inProgress", true);
        undo.add(() -> ReflectionTestUtils.setField(siege, "inProgress", false));
    }

    private void seals(int period, int seal, int owner) {
        final SevenSigns signs = SevenSigns.getInstance();
        final Object before = ReflectionTestUtils.getField(signs, "currentPeriod");
        final Map<Integer, Integer> owners = field(signs, "signsSealOwners");
        final Integer owned = owners.get(seal);
        ReflectionTestUtils.setField(signs, "currentPeriod", period);
        owners.put(seal, owner);
        undo.add(() -> {
            ReflectionTestUtils.setField(signs, "currentPeriod", before);
            owners.put(seal, owned);
        });
    }

    private void cabal(String cabal, int seal, int winner) {
        seals(SevenSigns.PERIOD_SEAL_VALIDATION, SevenSigns.SEAL_GNOSIS, winner);
        final Map<Integer, StatSet> players = field(SevenSigns.getInstance(), "signsPlayerData");
        final StatSet player = new StatSet();
        player.set("charId", hero.getObjectId());
        player.set("cabal", cabal);
        player.set("seal", seal);
        player.set("ancient_adena_amount", 0);
        final int handle = hero.getObjectId();
        players.put(handle, player);
        undo.add(() -> players.remove(handle));
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Object of, String name) {
        return (T) ReflectionTestUtils.getField(of, name);
    }

    // ---- the scene

    private void talk(int id, String who, Runnable setUp) {
        as(id, who, PlayerClass.DREADNOUGHT, 85, setUp);
    }

    private void as(int id, String who, PlayerClass played, int level, Runnable setUp) {
        scene(id, null, who, played, level, setUp, this::crawlLinks);
    }

    private void scene(int id, Spawn at, String who, PlayerClass played, int level, Runnable setUp, Runnable playing) {
        final String prefix = id + "/" + who + "/";
        undo.clear();
        lastPage = null;
        final Consumer<RecordedFight> scene = staged -> {
            fight = staged;
            try {
                // The island sends away whoever has not done its quest, before the first link is followed.
                final boolean onlyWithQuest = app.l2nx.highfive.config.GeneralConfig.HELLBOUND_WITHOUT_QUEST;
                app.l2nx.highfive.config.GeneralConfig.HELLBOUND_WITHOUT_QUEST = true;
                undo.add(() -> app.l2nx.highfive.config.GeneralConfig.HELLBOUND_WITHOUT_QUEST = onlyWithQuest);
                fight.act(() -> comeTogether(id, at, played, level));
                fight.act(setUp);
                fight.act(() -> hero.broadcastUserInfo());
                fight.play(Duration.ofSeconds(2));
                fight.record();
                fight.act(() -> fight.note("state " + (app.l2nx.highfive.taskmanagers.GameTimeTaskManager.getInstance().isNight() ? "night" : "day")));
                playing.run();
            } finally {
                fight.act(() -> {
                    undo.reversed().forEach(Runnable::run);
                    World.getVisibleObjects().stream()
                            .filter(object -> (object instanceof Npc brought)
                                    && BROUGHT.contains(brought.getId())
                                    && (npc != brought))
                            .map(Npc.class::cast)
                            .filter(brought -> brought.getSpawn() == null
                                    || !brought.getSpawn().isRespawnEnabled())
                            .toList()
                            .forEach(Npc::deleteMe);
                    if (npc != null) {
                        npc.getSpawn().stopRespawn();
                        npc.deleteMe();
                    }
                });
            }
        };
        try {
            ("SelMahumSquad".equals(script)
                            ? RecordedFight.stageAlive(context, characters, seed, scene)
                            : RecordedFight.stage(context, characters, seed, scene))
                    .forEach(line -> out.add(prefix + readable(line)));
        } catch (RuntimeException | Error e) {
            Throwable cause = e;
            while (cause.getCause() != null) {
                cause = cause.getCause();
            }
            final StackTraceElement[] from = cause.getStackTrace();
            out.add(prefix + "0 FAILED " + cause.getClass().getSimpleName() + " "
                    + String.valueOf(cause.getMessage()).lines().findFirst().orElse("") + " at "
                    + (from.length == 0 ? "" : from[0]));
        }
    }

    private void comeTogether(int id, Spawn at, PlayerClass played, int level) {
        npc = null;
        hero = null;
        final Spawn known = at != null ? at : SpawnTable.getInstance().getAnySpawn(id);
        place = known == null ? new Location(0, 1, 0) : new Location(known.getX(), known.getY(), known.getZ());
        try {
            final boolean ofASkill =
                    NpcData.getInstance().getTemplate(id).getType().equals("EffectPoint");
            final Spawn spawn = new Spawn(ofASkill ? 20_001 : id);
            spawn.setXYZ(place.getX(), place.getY(), place.getZ());
            spawn.setAmount(1);
            if (ofASkill) {
                hero = fight.player("hero", played, level, 0);
                npc = new EffectPoint(NpcData.getInstance().getTemplate(id), hero);
                npc.setSummoner(hero);
                npc.setSpawn(spawn);
                npc.spawnMe(place.getX(), place.getY(), place.getZ());
            } else {
                hero = null;
                npc = spawn.doSpawn(false);
            }
            spawn.stopRespawn();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        npcHandle = npc.getObjectId();
        fight.name("npc", npc);
        for (int[] ofForts : new int[][] {ARCHERS, FORTS, UNIT_CAPTAINS, WYVERNS_OF_FORTS}) {
            final int fort = IntStream.range(0, ofForts.length)
                    .filter(index -> ofForts[index] == id)
                    .findFirst()
                    .orElse(-1);
            if (fort >= 0) {
                ReflectionTestUtils.setField(
                        npc, "fortIndex", FortManager.getInstance().getFortIndex(101 + fort));
            }
        }
        if (known == null) {
            out.add(id + "/-/0 stands nowhere");
        }
        if (hero == null) {
            hero = fight.player("hero", played, level, 0);
        }
        hero.setInvul(true);
        Lives.begin(hero);
        comeBack();
    }

    private void comeBack() {
        hero.setInstanceId(0);
        hero.teleToLocation(new Location(place.getX() + 40, place.getY(), place.getZ()), 0, 0);
        hero.onTeleported();
    }

    private void crawlLinks() {
        final Deque<List<String>> paths = new ArrayDeque<>();
        final Map<String, List<String>> seen = new LinkedHashMap<>();
        paths.add(List.of());
        for (int walked = 0; !paths.isEmpty() && walked < MOST_PATHS; walked++) {
            final List<String> path = paths.poll();
            lastPage = null;
            walk(path);
            if ((lastPage == null) || (path.size() == DEEPEST)) {
                continue;
            }
            final Matcher links = LINK.matcher(lastPage);
            while (links.find()) {
                final String link = links.group(1).trim();
                if (link.matches("Script " + script
                                + "( .*)?|npc_N_Chat \\d+|Script RimKamaloka npc_rim_maker001ba?.htm")
                        && !seen.containsKey(link)) {
                    final List<String> longer = new ArrayList<>(path);
                    longer.add(link);
                    seen.put(link, longer);
                    paths.add(longer);
                }
            }
        }
        // Once more, now that something is paid, taken or due only tomorrow.
        seen.forEach((link, path) -> {
            if (!link.contains(".htm") && !link.contains("_Chat ")) {
                walk(path);
            }
        });
    }

    private void walk(List<String> path) {
        fight.act(() -> {
            if ((hero.getInstanceId() != 0) || (hero.calculateDistance3D(npc) > 100)) {
                comeBack();
            }
        });
        fight.act(() -> fight.note("-- " + (path.isEmpty() ? "talk" : String.join(" > ", path))));
        final int from = fight.recorded();
        fight.act(() -> {
            if (ENTRANCES.containsKey(script)) {
                hero.showHtml(new HtmlDialog(npcHandle, ENTRANCES.get(script)));
            } else {
                npc.openTalk(hero, 0);
            }
        });
        fight.play(Duration.ofSeconds(1));
        for (String link : path) {
            fight.act(() -> follow(link));
            fight.play(Duration.ofSeconds(1));
        }
        fight.play(Duration.ofSeconds("ArenaManager".equals(script) ? 14 : 1));
        fight.act(() -> fight.note(state()));
        for (String line : fight.since(from)) {
            final Matcher page = PAGE.matcher(line);
            if (page.matches()) {
                lastPage = textOf(page.group(2));
            }
        }
    }

    private void follow(String link) {
        @SuppressWarnings("unchecked")
        final ContextCommandHandler<Player, FollowLink> handler = (ContextCommandHandler<Player, FollowLink>)
                context.getBean(FollowLink.class.getPackageName() + ".FollowLinkHandler");
        try {
            handler.handle(hero, new FollowLink(link.replace("npc_N_", "npc_" + npcHandle + "_")));
        } catch (RuntimeException e) {
            fight.note("THREW " + e.getClass().getSimpleName());
        }
    }

    private String state() {
        final Map<Integer, Long> items = new TreeMap<>();
        hero.getInventory().getItems().forEach(item -> items.merge(item.getId(), item.getCount(), Long::sum));
        final Clan clan = hero.getClan();
        return "state items " + items + " at " + hero.getX() + "," + hero.getY() + "," + hero.getZ() + " fame "
                + app.l2nx.highfive.fame.Fame.of(hero) + " murders " + Kills.murders(hero) + " penalty "
                + DeathPenalty.levelOf(hero) + " hp "
                + (int) hero.getCurrentHp() + " cp " + (int) hero.getCurrentCp() + " skills "
                + new TreeMap<>(
                        LearnedSkills.levels(hero, PlayerClasses.of(hero).getIndex())) + " certificates "
                + Certificates.of(hero).size() + " buffs "
                + hero.getEffectList().getBuffs().stream()
                        .map(buff -> buff.getSkill().getId())
                        .sorted()
                        .toList()
                + ("DelusionTeleport".equals(script)
                        ? " from "
                                + CharacterValue.named("DelusionTeleport", "town")
                                        .of(hero)
                        : "")
                + (clan == null ? "" : " clan " + clan.getReputationScore() + " blood " + clan.getBloodAllianceCount())
                + world();
    }

    // ---- what is written down

    private String readable(String line) {
        final Matcher page = PAGE.matcher(line);
        if (!page.matches()) {
            return line;
        }
        final String text = textOf(page.group(2));
        final int hash = text.hashCode();
        return page.group(1) + " " + Integer.toHexString(hash) + (pages.add(hash) ? " " + text : "");
    }

    /** The handle of the NPC differs from run to run. */
    private String textOf(String hex) {
        return new String(ByteBufUtil.decodeHexDump(hex), StandardCharsets.UTF_16LE)
                .replaceAll("\\s+", " ")
                .replaceAll("npc_\\d+_", "npc_N_")
                .replace(Integer.toString(npcHandle), "N");
    }
}

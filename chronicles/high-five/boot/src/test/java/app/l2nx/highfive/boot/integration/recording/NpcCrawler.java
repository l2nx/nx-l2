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
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.html.command.FollowLink;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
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
    private static final Pattern PAGE = Pattern.compile("^(\\d+ hero gets 19)(?:[0-9a-f]{8}|<\\w+>)((?:[0-9a-f]{4})*?)0000[0-9a-f]{8}$");

    private static final int[] BLACKSMITHS = {35098, 35140, 35182, 35224, 35272, 35314, 35361, 35507, 35553};
    private static final int[] MAGICIANS = IntStream.rangeClosed(35648, 35656).toArray();
    private static final int[] MERCENARIES = {35102, 35144, 35186, 35228, 35276, 35318, 35365, 35511, 35557};
    private static final int[] SIEGES = {
        35104, 35146, 35188, 35232, 35278, 35320, 35367, 35513, 35559, 35639, 35420
    };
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
            default -> throw new IllegalArgumentException(script);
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
        talk(
                32_323,
                "subclassPoor",
                () -> PlayerClasses.put(hero, new Subclass(PlayerClass.GLADIATOR.getId(), 1)));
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
        scene(giran, null, "talismans", PlayerClass.DREADNOUGHT, 85, () -> {
            lord();
            give(EPAULETTE, 5_000);
        }, () -> {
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
            talk(id, "alone", () -> hero.setFame(20_000));
            talk(id, "famous", () -> famous(20_000, 5));
        }
    }

    private void famous(int fame, int clanLevel) {
        clan(true, clanLevel);
        hero.setFame(fame);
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
                        PlayerClass.CARDINAL, 15_307, PlayerClass.EVA_SAINT, 15_308, PlayerClass.SHILLIEN_SAINT, 15_309))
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

    private void scene(
            int id, Spawn at, String who, PlayerClass played, int level, Runnable setUp, Runnable playing) {
        final String prefix = id + "/" + who + "/";
        undo.clear();
        lastPage = null;
        final Consumer<RecordedFight> scene = staged -> {
            fight = staged;
            try {
                fight.act(() -> comeTogether(id, at, played, level));
                fight.act(setUp);
                fight.act(() -> hero.broadcastUserInfo());
                fight.play(Duration.ofSeconds(2));
                fight.record();
                playing.run();
            } finally {
                fight.act(() -> {
                    undo.reversed().forEach(Runnable::run);
                    if (npc != null) {
                        npc.getSpawn().stopRespawn();
                        npc.deleteMe();
                    }
                });
            }
        };
        try {
            RecordedFight.stage(context, characters, 7, scene).forEach(line -> out.add(prefix + readable(line)));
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
        final Spawn known = at != null ? at : SpawnTable.getInstance().getAnySpawn(id);
        place = known == null ? new Location(0, 1, 0) : new Location(known.getX(), known.getY(), known.getZ());
        try {
            final Spawn spawn = new Spawn(id);
            spawn.setXYZ(place.getX(), place.getY(), place.getZ());
            spawn.setAmount(1);
            npc = spawn.doSpawn(false);
            spawn.stopRespawn();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        npcHandle = npc.getObjectId();
        fight.name("npc", npc);
        for (int[] ofForts : new int[][] {ARCHERS, FORTS}) {
            final int fort = IntStream.range(0, ofForts.length)
                    .filter(index -> ofForts[index] == id)
                    .findFirst()
                    .orElse(-1);
            if (fort >= 0) {
                ReflectionTestUtils.setField(npc, "fortIndex", FortManager.getInstance().getFortIndex(101 + fort));
            }
        }
        if (known == null) {
            out.add(id + "/-/0 stands nowhere");
        }
        hero = fight.player("hero", played, level, 0);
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
                if (link.matches("Script " + script + "( .*)?|npc_N_Chat \\d+|Script RimKamaloka npc_rim_maker001ba?.htm") && !seen.containsKey(link)) {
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
        fight.act(() -> npc.openTalk(hero, 0));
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
                + hero.getFame() + " murders " + Kills.murders(hero) + " penalty " + DeathPenalty.levelOf(hero) + " hp "
                + (int) hero.getCurrentHp() + " cp " + (int) hero.getCurrentCp() + " skills "
                + new TreeMap<>(LearnedSkills.levels(hero, PlayerClasses.of(hero).getIndex())) + " certificates "
                + Certificates.of(hero).size() + " buffs "
                + hero.getEffectList().getBuffs().stream()
                        .map(buff -> buff.getSkill().getId())
                        .sorted()
                        .toList()
                + ("DelusionTeleport".equals(script)
                        ? " from " + CharacterValue.named("DelusionTeleport", "town").of(hero)
                        : "")
                + (clan == null
                        ? ""
                        : " clan " + clan.getReputationScore() + " blood " + clan.getBloodAllianceCount());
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

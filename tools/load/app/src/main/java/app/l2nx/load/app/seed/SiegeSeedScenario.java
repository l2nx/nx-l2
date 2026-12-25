/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.app.seed.model.SiegeArmy;
import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.AcceptInvitation;
import app.l2nx.load.bot.intent.AdminCommand;
import app.l2nx.load.bot.intent.AdminTeleport;
import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.Invite;
import app.l2nx.load.bot.intent.Logout;
import app.l2nx.load.bot.model.LoadBotIdentity;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.model.Union;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.LoadScenario;
import app.l2nx.load.scenario.model.ActionSchedule;
import app.l2nx.load.scenario.model.MeasuredPhase;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * Makes the characters of a siege, their clans and alliances, and puts them down for the castle; the marshal stays a game
 * master, as nobody else does. The load bots of a clan
 * are in the game together: the leader invites, so it has to know them all.
 */
public final class SiegeSeedScenario implements LoadScenario {
    private static final Set<IntentKind> REQUIRES = Collections.unmodifiableSet(EnumSet.of(
            IntentKind.CREATE_CHARACTER,
            IntentKind.ADMIN_COMMAND,
            IntentKind.ADMIN_TELEPORT,
            IntentKind.INVITE,
            IntentKind.ACCEPT_INVITATION));

    /** The access level that may begin a siege. */
    private static final int GAME_MASTER = 100;

    private static final int NO_CLAN = -1;

    /** What the headquarters of an attacking clan cost its leader. */
    private static final int GEMSTONE_C = 2131;

    private static final int HEADQUARTERS_COST = 300;

    /** Of both a siege and an alliance. */
    private static final int LEAST_CLAN_LEVEL = 5;

    /** Of a clan that has fought for castles before: most of the skills need it. */
    private static final int LEVEL_OF_SKILLED_CLAN = 8;

    /** Steps until something the server has not done is asked again: 5 s. */
    private static final int PATIENCE = 25;

    private final SiegeArmy army;
    private final String accountPrefix;
    private final AtomicInteger seeded = new AtomicInteger();

    /** Object ids by index, of those who stand in their place. */
    private final Map<Integer, Integer> present = new ConcurrentHashMap<>();

    private final Set<Integer> enlisted = ConcurrentHashMap.newKeySet();
    private final Set<Integer> completeClans = ConcurrentHashMap.newKeySet();
    private final Set<Integer> alliedClans = ConcurrentHashMap.newKeySet();
    private volatile boolean castleGiven;

    public SiegeSeedScenario(SiegeArmy army, String accountPrefix) {
        this.army = army;
        this.accountPrefix = accountPrefix;
    }

    public int seeded() {
        return seeded.get();
    }

    @Override
    public String id() {
        return "load-seed-siege";
    }

    @Override
    public Set<IntentKind> requires() {
        return REQUIRES;
    }

    @Override
    public MeasuredPhase measuredPhase() {
        return MeasuredPhase.RAMP;
    }

    @Override
    public int characterSlot() {
        return SiegeArmy.SLOT;
    }

    @Override
    public CreateCharacter characterToCreate(LoadBotIdentity identity) {
        final CharacterKit kit = army.kitOf(identity.index());
        return CreateCharacter.builder()
                .name(army.characterName(accountPrefix, identity.index()))
                .race(kit.race())
                .classId(kit.baseClassId())
                .build();
    }

    @Override
    public LoadBehaviour behaviour(LoadBotView bot) {
        return new Recruit(bot.identity().index());
    }

    /** Commands of one load bot are done in their order, and at once, but for the founding of a clan. */
    private final class Recruit implements LoadBehaviour {
        private final int index;
        private final int clan;
        private final String name;
        private final Iterator<AdminCommand> kit;
        private final Set<String> given = new HashSet<>();
        private Intent asked;
        private int waited;
        private boolean teleportSent;
        private boolean allianceAccepted;

        private Recruit(int index) {
            this.index = index;
            clan = index == SiegeArmy.MARSHAL ? NO_CLAN : army.clanOf(index);
            name = army.characterName(accountPrefix, index);
            final List<AdminCommand> commands = new ArrayList<>(SeedLoadScenario.commands(name, army.kitOf(index)));
            if (clan != NO_CLAN && army.leads(index) && !army.defends(clan)) {
                commands.add(new AdminCommand("create_item " + GEMSTONE_C + " " + HEADQUARTERS_COST));
            }
            if (clan != NO_CLAN && army.isBuffed()) {
                commands.addAll(buffs(army.kitOf(index)));
            }
            kit = commands.iterator();
        }

        @Override
        public Optional<ActionSchedule> schedule() {
            return Optional.of(SeedLoadScenario.SCHEDULE);
        }

        @Override
        public Intent next(LoadBotView bot, RandomGenerator random) {
            if (kit.hasNext()) {
                return kit.next();
            }
            final Position place = army.position(index);
            if (!teleportSent) {
                teleportSent = true;
                return new AdminTeleport(place);
            }
            if (!present.containsKey(index)) {
                if (bot.failedIntents(IntentKind.ADMIN_TELEPORT) > 0) {
                    return new Logout();
                }
                if (bot.position().x() != place.x() || bot.position().y() != place.y()) {
                    return null;
                }
                present.put(index, bot.selfObjectId());
            }
            if (index == SiegeArmy.MARSHAL) {
                final Intent rights = once("changelvl " + name + " " + GAME_MASTER);
                return rights == null ? leave() : rights;
            }
            return army.leads(index) ? lead(bot) : follow(bot);
        }

        /** The server takes the highest level of a buff. */
        private static List<AdminCommand> buffs(CharacterKit kit) {
            return Stream.concat(
                            Stream.of(
                                    "setnoble",
                                    "add_skill " + CharacterKit.DIVINE_INSPIRATION + " "
                                            + CharacterKit.DIVINE_INSPIRATION_LEVEL),
                            kit.buffSkillIds().stream().map(skill -> "buff " + skill))
                    .map(AdminCommand::new)
                    .toList();
        }

        private Intent follow(LoadBotView bot) {
            if (bot.inClan()) {
                enlisted.add(index);
                return leave();
            }
            return bot.invitation() == Union.CLAN ? new AcceptInvitation(Union.CLAN) : null;
        }

        private Intent lead(LoadBotView bot) {
            if (!bot.inClan()) {
                return patiently(new AdminCommand("pledge create LoadClan" + clan));
            }
            final Intent level =
                    once("pledge setlevel " + (army.isBuffed() ? LEVEL_OF_SKILLED_CLAN : LEAST_CLAN_LEVEL));
            if (level != null) {
                return level;
            }
            final Intent skills = army.isBuffed() ? once("give_clan_skills") : null;
            if (skills != null) {
                return skills;
            }
            for (int member = index + 1; member < army.endOf(clan); member++) {
                if (!enlisted.contains(member)) {
                    return invite(Union.CLAN, member);
                }
            }
            completeClans.add(clan);
            return army.leadsAlliance(clan) ? gatherAlliance() : joinAlliance(bot);
        }

        private Intent gatherAlliance() {
            final int alliance = army.allianceOf(clan);
            final Intent founding = once("pledge ally LoadAlly" + alliance);
            if (founding != null) {
                return founding;
            }
            alliedClans.add(clan);
            for (int other = clan + 1; other < army.endOfAlliance(alliance); other++) {
                if (!alliedClans.contains(other)) {
                    return completeClans.contains(other) ? invite(Union.ALLIANCE, army.leaderOf(other)) : null;
                }
            }
            return goToWar();
        }

        private Intent joinAlliance(LoadBotView bot) {
            if (bot.invitation() == Union.ALLIANCE) {
                allianceAccepted = true;
                return new AcceptInvitation(Union.ALLIANCE);
            }
            if (!allianceAccepted || bot.waiting(IntentKind.ACCEPT_INVITATION)) {
                return null;
            }
            alliedClans.add(clan);
            return goToWar();
        }

        /** After the alliance: a clan put down for one side cannot join a clan of the other. */
        private Intent goToWar() {
            final Intent target = once("target " + name);
            if (target != null) {
                return target;
            }
            if (army.ownsTheCastle(clan)) {
                final Intent castle = once("setcastle " + army.castle());
                castleGiven = castle == null;
                return castle == null ? leave() : castle;
            }
            if (!castleGiven) {
                return null;
            }
            final Intent side = once((army.defends(clan) ? "add_defender " : "add_attacker ") + army.castle());
            return side == null ? leave() : side;
        }

        private Intent leave() {
            seeded.incrementAndGet();
            return new Logout();
        }

        private Intent invite(Union union, int other) {
            final Integer objectId = present.get(other);
            return objectId == null ? null : patiently(new Invite(union, objectId));
        }

        /** @return {@code null} once it was given */
        private Intent once(String command) {
            return given.add(command) ? new AdminCommand(command) : null;
        }

        /** @return {@code null} while the last time it was asked may still be answered */
        private Intent patiently(Intent intent) {
            if (intent.equals(asked) && waited < PATIENCE) {
                waited++;
                return null;
            }
            asked = intent;
            waited = 0;
            return intent;
        }
    }
}

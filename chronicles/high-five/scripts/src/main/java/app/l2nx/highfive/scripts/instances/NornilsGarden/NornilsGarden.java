/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.instances.NornilsGarden;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.ZoneVisit;
import app.l2nx.highfive.scripts.quests.Q00179_IntoTheLargeCavern.Q00179_IntoTheLargeCavern;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * Nornil's Garden instance zone.
 * @author Gnacik
 * @version 2010-10-15 Based on official server Naia
 */
public final class NornilsGarden implements Script {
    private static final int TEMPLATE_ID = 11;

    private static final int GUARD_OUTSIDE = 32330;
    private static final int MENACING_MACHINE = 32258;
    private static final int GARDEN_GUARD = 18362;
    private static final int SPICULAS_GUARD = 18355;
    private static final int HERB_JAR = 18478;

    private static final String WELCOME = "32330.html";
    private static final String REQUIREMENTS = "32330-01.html";
    private static final String NO_PARTY = "32330-05.html";
    private static final String TOO_STRONG = "32330-06.html";
    private static final String TOO_WEAK = "32330-07.html";
    private static final String NOT_NOW = "32330-08.html";

    private static final Location ENTRANCE = new Location(-111184, 74540, -12430);
    private static final Location OUTSIDE = new Location(-74058, 52040, -3680);
    private static final int NEAR_THE_LEADER = 500;

    private static final EntryRule NOT_ABOVE_THE_TEST = EntryRule.upToLevel(21);
    private static final EntryRule NOT_BELOW_THE_TEST = EntryRule.fromLevel(17);

    private static final List<SkillHolder> BLESSINGS = List.of(
            new SkillHolder(4322, 1), // Wind Walk
            new SkillHolder(4327, 1), // Haste
            new SkillHolder(4329, 1), // Acumen
            new SkillHolder(4324, 1)); // Bless the Body

    private static final int HIDDEN_DOOR = 16200010;

    private static final String FIRST_GUARD = "firstGuard";
    private static final String AMBUSH_OF_THE_FIRST_GUARD = "ambushOfTheFirstGuard";
    private static final String AMBUSH_OF_SPICULAS_GUARD = "ambushOfSpiculasGuard";

    private static final Map<Integer, Integer> GATES = Map.of(20110, 16200001, 20111, 16200004, 20112, 16200013);

    private static final Map<Integer, String> AMBUSHES_AT_THE_GATES =
            Map.of(20111, "ambushAtTheMidwayGate", 20112, "ambushAtTheLastGate");

    private static final Map<Integer, Integer> KEYS = Map.ofEntries(
            Map.entry(18352, 9703), // Kamael Guard
            Map.entry(18353, 9704), // Guardian of Records
            Map.entry(18354, 9705), // Guardian of Observation
            Map.entry(SPICULAS_GUARD, 9706),
            Map.entry(18356, 9707), // Harkilgamed's Gatekeeper
            Map.entry(18357, 9708), // Rodenpicula's Gatekeeper
            Map.entry(18358, 9713), // Guardian of Secrets
            Map.entry(18359, 9709), // Arviterre's Guardian
            Map.entry(18360, 9710), // Katenar's Gatekeeper
            Map.entry(18361, 9711), // Guardian of Prediction
            Map.entry(25528, 9712)); // Tiberias

    private static final Map<Integer, Integer> BRIDGES = Map.of(18356, 16200024, 18357, 16200025, 18359, 16200023);

    /** Both herb arrays go rarest first: a herb's position sets its count and its chance. */
    private static final int[] LIFE_HERBS = {8602, 8601, 8600};

    private static final int[] MANA_HERBS = {8605, 8604, 8603};
    private static final int[] HERB_PERCENTS = {10, 40, 70};

    private static final List<PasswordDoor> PASSWORD_DOORS = List.of(
            PasswordDoor.builder().device(32260).door(16200014).letters(3).build(),
            PasswordDoor.builder().device(32261).door(16200015).letters(3).build(),
            PasswordDoor.builder().device(32262).door(16200016).letters(4).build());

    private final Parties parties;
    private final Quests quests;
    private final Casting casting;
    private final Drops drops;
    private final Death death;
    private final Movements movements;

    private final ReflectionScope<Run> garden;
    private final ScriptState<Password> passwords = ScriptState.of(Password.class, Password::new);
    private final List<Requirement> requirements;

    @Builder(toBuilder = true)
    private record Requirement(EntryRule rule, String page) {}

    @Builder(toBuilder = true)
    private record PasswordDoor(int device, int door, int letters) {}

    private static final class Run {
        private int firstGuard;
        private final Set<String> sprung = new HashSet<>();
    }

    private static final class Password {
        /** How many are typed in their places, from the first one on. */
        private int letters;
    }

    NornilsGarden(
            Reflections reflections,
            Parties parties,
            Quests quests,
            Casting casting,
            Drops drops,
            Death death,
            Movements movements) {
        garden = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        this.parties = parties;
        this.quests = quests;
        this.casting = casting;
        this.drops = drops;
        this.death = death;
        this.movements = movements;
        requirements = List.of(
                new Requirement(NOT_ABOVE_THE_TEST, TOO_STRONG),
                new Requirement(NOT_BELOW_THE_TEST, TOO_WEAK),
                new Requirement(
                        EntryRule.meeting(
                                member -> member.getPlayerClass().level() == 0,
                                MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY),
                        TOO_STRONG),
                new Requirement(EntryRule.near(NEAR_THE_LEADER), NOT_NOW),
                new Requirement(
                        EntryRule.meeting(
                                member -> !isKamael(member) || isOnTheQuest(member),
                                MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED),
                        NOT_NOW));
    }

    private static boolean isKamael(Player player) {
        return player.getRace() == Race.KAMAEL;
    }

    private boolean isOnTheQuest(Player player) {
        return quests.of(player, Q00179_IntoTheLargeCavern.class).isStarted();
    }

    @Override
    public void register(ScriptRegistration on) {
        List.of(NO_PARTY, TOO_STRONG, TOO_WEAK, NOT_NOW).forEach(on::requirePage);
        on.npc(GUARD_OUTSIDE).firstTalk(WELCOME).pages(REQUIREMENTS).link("enter_instance", this::enter);
        on.npc(MENACING_MACHINE).link("exit", this::leadOut);

        GATES.keySet().forEach(zone -> on.zone(zone).enter(this::openTheGate));
        garden.npc(on, GARDEN_GUARD).attack(this::callTheFirstAmbush);
        garden.npc(on, SPICULAS_GUARD).kill(kill -> springOnce(kill.npc(), AMBUSH_OF_SPICULAS_GUARD));
        KEYS.forEach((guard, key) -> garden.npc(on, guard).kill(kill -> drops.drop(kill.npc(), kill.player(), key, 1)));
        BRIDGES.forEach((guard, bridge) -> garden.npc(on, guard).kill(kill -> garden.openDoor(kill.npc(), bridge)));
        garden.npc(on, HERB_JAR).attack(this::breakTheJar);
        PASSWORD_DOORS.forEach(door -> registerPassword(on, door));
    }

    private void registerPassword(ScriptRegistration on, PasswordDoor door) {
        final int device = door.device();
        final String question = page(device, 1);
        final String firstLetter = page(device, 2);
        on.requirePage(question);
        on.requirePage(firstLetter);
        final NpcHooks hooks = garden.npc(on, device)
                .talk(talk -> askForThePassword(talk, question))
                .link(firstLetter, click -> {
                    passwords.of(click.player()).letters = 0;
                    click.open(firstLetter);
                })
                .link("check", click -> check(click, door))
                .pages(page(device, 0));
        for (int letter = 1; letter <= door.letters(); letter++) {
            final int number = letter;
            hooks.link(String.valueOf(number), click -> addLetter(click, number))
                    .pages(page(device, number + 2));
        }
    }

    private static String page(int device, int number) {
        return device + "-0" + number + ".html";
    }

    private void enter(Click click) {
        final Player player = click.player();
        // The entry asks no rule of who comes back.
        final ViewEvent refusal = garden.hasRun(player) ? refusalByLevel(player) : null;
        if (refusal != null) {
            player.tell(refusal);
            return;
        }

        final Location outside = new Location(player);
        final List<Player> party = parties.partyOf(player);
        final EntryOutcome outcome = garden.enterTogether(player, party, ENTRANCE, _ -> mayBegin(click, party));
        switch (outcome) {
            case NEW -> {
                garden.setExit(player, outside);
                garden.hideDoor(player, HIDDEN_DOOR);
                garden.of(player).firstGuard =
                        garden.spawnGroup(player, FIRST_GUARD).getFirst().getObjectId();
                bless(party);
            }
            case RETURNED -> bless(List.of(player));
            case REFUSED -> {}
        }
    }

    private static ViewEvent refusalByLevel(Player player) {
        return Stream.of(NOT_ABOVE_THE_TEST, NOT_BELOW_THE_TEST)
                .map(rule -> rule.refusalOf(player, player))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private boolean mayBegin(Click click, List<Player> party) {
        final Player leader = click.player();
        if (leader.getParty() == null) {
            leader.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            click.open(NO_PARTY);
            return false;
        }
        if (!parties.leadsParty(leader)) {
            leader.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            click.open(NOT_NOW);
            return false;
        }

        for (Player member : party) {
            for (Requirement requirement : requirements) {
                final ViewEvent refusal = requirement.rule().refusalOf(leader, member);
                if (refusal != null) {
                    leader.tell(refusal);
                    click.open(requirement.page());
                    return false;
                }
            }
        }

        final boolean withAKamael = party.stream().anyMatch(NornilsGarden::isKamael);
        if (!withAKamael) {
            click.open(NOT_NOW);
        }
        return withAKamael;
    }

    private void bless(List<Player> players) {
        final List<Creature> blessed = players.stream()
                .flatMap(player -> Stream.<Creature>of(player, player.getSummon()))
                .filter(Objects::nonNull)
                .toList();
        BLESSINGS.forEach(blessing -> casting.strikeEach(blessed, blessing));
    }

    private void openTheGate(ZoneVisit visit) {
        if (!(visit.creature() instanceof Player player)
                || player.isDead()
                || player.isTeleporting()
                || !player.isOnline()
                || !garden.isInside(player)) {
            return;
        }
        garden.openDoor(player, GATES.get(visit.zoneId()));
        final String ambush = AMBUSHES_AT_THE_GATES.get(visit.zoneId());
        if (ambush != null) {
            springOnce(player, ambush);
        }
    }

    private void callTheFirstAmbush(Attack attack) {
        final Npc guard = attack.npc();
        if (guard.getObjectId() == garden.of(guard).firstGuard) {
            springOnce(guard, AMBUSH_OF_THE_FIRST_GUARD);
        }
    }

    private void springOnce(WorldObject inside, String ambush) {
        if (garden.of(inside).sprung.add(ambush)) {
            garden.spawnGroup(inside, ambush);
        }
    }

    private void breakTheJar(Attack attack) {
        final Npc jar = attack.npc();
        if (jar.isDead()) {
            return;
        }
        dropHerbs(jar, attack.player(), LIFE_HERBS);
        dropHerbs(jar, attack.player(), MANA_HERBS);
        death.kill(jar, attack.player());
    }

    private void dropHerbs(Npc jar, Player player, int[] herbs) {
        final int draw = ClockBridge.random().nextInt(100);
        for (int i = 0; i < herbs.length; i++) {
            if (draw < HERB_PERCENTS[i]) {
                drops.drop(jar, player, herbs[i], i + 1L);
            }
        }
    }

    private void askForThePassword(Talk talk, String question) {
        if (isOnTheQuest(talk.player())) {
            talk.open(question);
        } else {
            talk.openNothingHere();
        }
    }

    private void addLetter(Click click, int number) {
        final Password password = passwords.of(click.player());
        password.letters = number == password.letters + 1 ? number : 0;
        click.open(page(click.npc().getId(), number + 2));
    }

    private void check(Click click, PasswordDoor door) {
        final Password password = passwords.of(click.player());
        if (password.letters == door.letters()) {
            password.letters = 0;
            garden.openDoor(click.npc(), door.door());
        } else {
            click.open(page(door.device(), 0));
        }
    }

    /** Who goes stays a member of the run and may come back into it. */
    private void leadOut(Click click) {
        if (click.player().isInInstance()) {
            movements.teleportNear(click.player(), OUTSIDE);
        }
    }
}

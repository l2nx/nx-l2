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
package app.l2nx.highfive.scripts.quests.TerritoryWarScripts;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clan.ClanMembershipChanged;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.scripts.quests.Q00147_PathtoBecominganEliteMercenary.Q00147_PathtoBecominganEliteMercenary;
import app.l2nx.highfive.scripts.quests.Q00148_PathtoBecominganExaltedMercenary.Q00148_PathtoBecominganExaltedMercenary;
import app.l2nx.highfive.scripts.quests.Q00176_StepsForHonor.Q00176_StepsForHonor;
import app.l2nx.highfive.territory.TerritoryWarBegan;
import app.l2nx.highfive.territory.TerritoryWarEnded;
import app.l2nx.highfive.territory.TerritoryWars;
import app.l2nx.highfive.territory.WarPoint;
import app.l2nx.highfive.world.combat.CreatureDied;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The quests a fighter of the territory war has without asking for them: one for its territory, five to protect what the enemy strikes, five to slay
 * enemies by their class. And what the fall of the NPCs of a territory brings, and the ward brought to an outpost.
 *
 * @author Gigiikun
 */
@RequiredArgsConstructor
public final class TerritoryWarQuests implements Script {
    private static final int FIRST_TERRITORY = 81;

    private static final int OUTPOST = 36590;
    private static final int WARD_TRANSPORT = 847;

    private static final int LEAST_LEVEL_OF_AN_ENEMY = 61;
    private static final Duration A_LINE = Duration.ofSeconds(10);

    private static final int EXP_FOR_A_CATAPULT = 135_000;
    private static final int SP_FOR_A_CATAPULT = 13_500;
    private static final long EXP_FOR_A_HUNT = 534_000;
    private static final int SP_FOR_A_HUNT = 51_000;

    // Of the quests of the mercenaries.
    private static final QuestCounter SLAIN = QuestCounter.named("kills");
    private static final QuestCounter CATAPULTS = QuestCounter.named("catapult");

    // The steps of both quests on the path of a mercenary.
    private static final int FIGHT = 1;
    private static final int ENEMIES_SLAIN = 2;
    private static final int CATAPULTS_DESTROYED = 3;
    private static final int BOTH_DONE = 4;

    private static final int ENEMIES_OF_AN_ELITE_MERCENARY = 10;
    private static final int ENEMIES_OF_AN_EXALTED_MERCENARY = 30;
    private static final int CATAPULTS_OF_AN_ELITE_MERCENARY = 1;
    private static final int CATAPULTS_OF_AN_EXALTED_MERCENARY = 2;

    /** By the step of Steps for Honor. */
    private static final Map<Integer, Integer> ENEMIES_FOR_HONOR = Map.of(1, 9, 3, 18, 5, 27, 7, 36);

    private static final List<Territory> TERRITORIES = List.of(
            territory(
                    81, "Q00717_ForTheSakeOfTheTerritoryGludio", NpcStringId.THE_CATAPULT_OF_GLUDIO_HAS_BEEN_DESTROYED),
            territory(82, "Q00718_ForTheSakeOfTheTerritoryDion", NpcStringId.THE_CATAPULT_OF_DION_HAS_BEEN_DESTROYED),
            territory(83, "Q00719_ForTheSakeOfTheTerritoryGiran", NpcStringId.THE_CATAPULT_OF_GIRAN_HAS_BEEN_DESTROYED),
            territory(84, "Q00720_ForTheSakeOfTheTerritoryOren", NpcStringId.THE_CATAPULT_OF_OREN_HAS_BEEN_DESTROYED),
            territory(85, "Q00721_ForTheSakeOfTheTerritoryAden", NpcStringId.THE_CATAPULT_OF_ADEN_HAS_BEEN_DESTROYED),
            territory(
                    86,
                    "Q00722_ForTheSakeOfTheTerritoryInnadril",
                    NpcStringId.THE_CATAPULT_OF_INNADRIL_HAS_BEEN_DESTROYED),
            territory(
                    87,
                    "Q00723_ForTheSakeOfTheTerritoryGoddard",
                    NpcStringId.THE_CATAPULT_OF_GODDARD_HAS_BEEN_DESTROYED),
            territory(88, "Q00724_ForTheSakeOfTheTerritoryRune", NpcStringId.THE_CATAPULT_OF_RUNE_HAS_BEEN_DESTROYED),
            territory(
                    89,
                    "Q00725_ForTheSakeOfTheTerritorySchuttgart",
                    NpcStringId.THE_CATAPULT_OF_SCHUTTGART_HAS_BEEN_DESTROYED));

    private static final List<Protection> PROTECTIONS = List.of(
            protection("Q00729_ProtectTheTerritoryCatapult", 729, Territory::catapult),
            protection("Q00730_ProtectTheSuppliesSafe", 730, Territory::suppliesSafe),
            protection("Q00731_ProtectTheMilitaryAssociationLeader", 731, Territory::militaryLeader),
            protection("Q00732_ProtectTheReligiousAssociationLeader", 732, Territory::religiousLeader),
            protection("Q00733_ProtectTheEconomicAssociationLeader", 733, Territory::economicLeader));

    private static final List<Hunt> HUNTS = List.of(
            Hunt.builder()
                    .quest("Q00734_PierceThroughAShield")
                    .questId(734)
                    .classes(Set.of(
                            PlayerClass.PALADIN,
                            PlayerClass.DARK_AVENGER,
                            PlayerClass.TEMPLE_KNIGHT,
                            PlayerClass.SHILLIEN_KNIGHT))
                    .fewest(10)
                    .most(15)
                    .lineOfAKill(NpcStringId.YOU_HAVE_DEFEATED_S2_OF_S1_KNIGHTS)
                    .lineOfTheLast(NpcStringId.YOU_WEAKENED_THE_ENEMY_S_DEFENSE)
                    .enemies(CharacterValue.named("TerritoryWar", "enemies734"))
                    .slain(CharacterValue.named("TerritoryWar", "slain734"))
                    .rewardedOn(CharacterValue.named("TerritoryWar", "rewardedOn734"))
                    .build(),
            Hunt.builder()
                    .quest("Q00735_MakeSpearsDull")
                    .questId(735)
                    .classes(Set.of(
                            PlayerClass.GLADIATOR,
                            PlayerClass.WARLORD,
                            PlayerClass.TREASURE_HUNTER,
                            PlayerClass.HAWKEYE,
                            PlayerClass.SWORDSINGER,
                            PlayerClass.PLAINS_WALKER,
                            PlayerClass.SILVER_RANGER,
                            PlayerClass.BLADEDANCER,
                            PlayerClass.ABYSS_WALKER,
                            PlayerClass.PHANTOM_RANGER,
                            PlayerClass.DESTROYER,
                            PlayerClass.TYRANT,
                            PlayerClass.BOUNTY_HUNTER,
                            PlayerClass.BERSERKER,
                            PlayerClass.MALE_SOULBREAKER,
                            PlayerClass.FEMALE_SOULBREAKER,
                            PlayerClass.ARBALESTER,
                            PlayerClass.INSPECTOR))
                    .fewest(15)
                    .most(20)
                    .lineOfAKill(NpcStringId.YOU_HAVE_DEFEATED_S2_OF_S1_WARRIORS_AND_ROGUES)
                    .lineOfTheLast(NpcStringId.YOU_WEAKENED_THE_ENEMY_S_ATTACK)
                    .enemies(CharacterValue.named("TerritoryWar", "enemies735"))
                    .slain(CharacterValue.named("TerritoryWar", "slain735"))
                    .rewardedOn(CharacterValue.named("TerritoryWar", "rewardedOn735"))
                    .build(),
            Hunt.builder()
                    .quest("Q00736_WeakenTheMagic")
                    .questId(736)
                    .classes(Set.of(
                            PlayerClass.SORCERER,
                            PlayerClass.NECROMANCER,
                            PlayerClass.WARLOCK,
                            PlayerClass.SPELLSINGER,
                            PlayerClass.ELEMENTAL_SUMMONER,
                            PlayerClass.SPELLHOWLER,
                            PlayerClass.PHANTOM_SUMMONER))
                    .fewest(10)
                    .most(15)
                    .lineOfAKill(NpcStringId.YOU_HAVE_DEFEATED_S2_OF_S1_ENEMIES)
                    .lineOfTheLast(NpcStringId.YOU_WEAKENED_THE_ENEMY_S_MAGIC)
                    .enemies(CharacterValue.named("TerritoryWar", "enemies736"))
                    .slain(CharacterValue.named("TerritoryWar", "slain736"))
                    .rewardedOn(CharacterValue.named("TerritoryWar", "rewardedOn736"))
                    .build(),
            Hunt.builder()
                    .quest("Q00737_DenyBlessings")
                    .questId(737)
                    .classes(Set.of(
                            PlayerClass.BISHOP,
                            PlayerClass.PROPHET,
                            PlayerClass.ELDER,
                            PlayerClass.SHILLIEN_ELDER,
                            PlayerClass.WARCRYER))
                    .fewest(3)
                    .most(8)
                    .lineOfAKill(NpcStringId.YOU_HAVE_DEFEATED_S2_OF_S1_HEALERS_AND_BUFFERS)
                    .lineOfTheLast(NpcStringId.YOU_HAVE_WEAKENED_THE_ENEMY_S_SUPPORT)
                    .enemies(CharacterValue.named("TerritoryWar", "enemies737"))
                    .slain(CharacterValue.named("TerritoryWar", "slain737"))
                    .rewardedOn(CharacterValue.named("TerritoryWar", "rewardedOn737"))
                    .build(),
            Hunt.builder()
                    .quest("Q00738_DestroyKeyTargets")
                    .questId(738)
                    .classes(Set.of(PlayerClass.OVERLORD, PlayerClass.WARSMITH))
                    .fewest(3)
                    .most(8)
                    .lineOfAKill(NpcStringId.YOU_HAVE_DEFEATED_S2_OF_S1_WARSMITHS_AND_OVERLORDS)
                    .lineOfTheLast(NpcStringId.YOU_DESTROYED_THE_ENEMY_S_PROFESSIONALS)
                    .enemies(CharacterValue.named("TerritoryWar", "enemies738"))
                    .slain(CharacterValue.named("TerritoryWar", "slain738"))
                    .rewardedOn(CharacterValue.named("TerritoryWar", "rewardedOn738"))
                    .build());

    private final TerritoryWars wars;
    private final Quests quests;

    private final ScriptState<FirstBlow> firstBlows = ScriptState.of(FirstBlow.class, FirstBlow::new);

    /** Its NPCs are numbered in the order of the territories, those of an association six by six. */
    @Builder(toBuilder = true)
    private record Territory(int id, String quest, NpcStringId lineOfTheCatapult) {
        private static final int QUEST = 717;
        private static final int CATAPULT = 36499;
        private static final int SUPPLIES_SAFE = 36591;
        private static final int MILITARY_LEADER = 36508;
        private static final int OF_THE_ASSOCIATIONS = 6;

        private int number() {
            return id - FIRST_TERRITORY;
        }

        private int questId() {
            return QUEST + number();
        }

        private int catapult() {
            return CATAPULT + number();
        }

        private int suppliesSafe() {
            return SUPPLIES_SAFE + number();
        }

        private int militaryLeader() {
            return MILITARY_LEADER + number() * OF_THE_ASSOCIATIONS;
        }

        private int religiousLeader() {
            return militaryLeader() + 2;
        }

        private int economicLeader() {
            return militaryLeader() + 5;
        }

        private int[] guards() {
            return new int[] {militaryLeader() + 1, militaryLeader() + 3, militaryLeader() + 4};
        }
    }

    /** @param whom the NPC of a territory */
    @Builder(toBuilder = true)
    private record Protection(String quest, int questId, ToIntFunction<Territory> whom) {}

    /**
     * @param classes of the second transfer; each stands for the one that follows it as well
     * @param enemies the number drawn, 0 until then; it and the count outlive that the player gives the quest up
     * @param rewardedOn the day of its last reward, see {@link #today}
     */
    @Builder(toBuilder = true)
    private record Hunt(
            String quest,
            int questId,
            Set<PlayerClass> classes,
            int fewest,
            int most,
            NpcStringId lineOfAKill,
            NpcStringId lineOfTheLast,
            CharacterValue enemies,
            CharacterValue slain,
            CharacterValue rewardedOn) {
        private boolean isFor(PlayerClass fallen) {
            return classes.stream().anyMatch(fallen::equalsOrChildOf);
        }
    }

    private static final class FirstBlow {
        private boolean struck;
    }

    private static Territory territory(int id, String quest, NpcStringId lineOfTheCatapult) {
        return Territory.builder()
                .id(id)
                .quest(quest)
                .lineOfTheCatapult(lineOfTheCatapult)
                .build();
    }

    private static Protection protection(String quest, int questId, ToIntFunction<Territory> whom) {
        return Protection.builder().quest(quest).questId(questId).whom(whom).build();
    }

    @Override
    public void register(ScriptRegistration on) {
        TERRITORIES.forEach(territory -> register(on, territory));
        PROTECTIONS.forEach(protection -> quests.defineForTheLog(protection.quest(), protection.questId()));
        HUNTS.forEach(hunt -> quests.defineAbandonable(hunt.quest(), hunt.questId()));
        on.happened(TerritoryWarBegan.class, _ -> inTurns(on, "begin of the war", wars.fighters(), this::beginQuests));
        // Whoever has one may fight no more at the end, such as with a subclass below the level of a fighter.
        on.happened(
                TerritoryWarEnded.class,
                _ -> inTurns(on, "end of the war", wars.everybodyInTheGame(), this::endQuests));
        on.happened(ClanMembershipChanged.class, changed -> changeSide(changed.player()));
        on.happened(CreatureDied.class, this::countDeath);
        on.players().entered(player -> {
            if (wars.isOn()) {
                beginQuests(player);
            }
        });
        on.npc(OUTPOST).skillSeen(this::bringWardHome);
    }

    private void register(ScriptRegistration on, Territory territory) {
        quests.defineForTheLog(territory.quest(), territory.questId());
        for (Protection protection : PROTECTIONS) {
            on.npc(protection.whom().applyAsInt(territory))
                    .attack(blow -> callFighters(on, blow.npc(), territory, protection));
        }
        on.npc(territory.catapult()).kill(kill -> breakCatapult(kill, territory));
        on.npc(
                        territory.militaryLeader(),
                        territory.religiousLeader(),
                        territory.economicLeader(),
                        territory.suppliesSafe())
                .kill(kill -> {
                    givePoints(kill.player(), territory.id(), WarPoint.NPC_KILL);
                    wars.countFallen(kill.player(), kill.npc(), territory.id());
                });
        on.npc(territory.guards()).kill(kill -> wars.countFallen(kill.player(), kill.npc(), territory.id()));
    }

    /** A war has thousands of fighters. */
    private static void inTurns(ScriptRegistration on, String hook, List<Player> fighters, Consumer<Player> piece) {
        fighters.forEach(fighter -> on.runInTurn(hook, fighter, () -> piece.accept(fighter)));
    }

    /** That of the territory the player fights for, and those to protect what is under attack there. */
    private void beginQuests(Player player) {
        final int territoryId = wars.territoryOf(player);
        TERRITORIES.stream().filter(territory -> territory.id() == territoryId).forEach(territory -> {
            quests.byName(player, territory.quest()).startForNow();
            final List<Npc> standing = wars.standingNpcs(territoryId);
            PROTECTIONS.stream()
                    .filter(protection -> isUnderAttack(protection.whom().applyAsInt(territory), standing))
                    .forEach(protection ->
                            quests.byName(player, protection.quest()).startForNow());
        });
    }

    private boolean isUnderAttack(int npcId, List<Npc> standing) {
        return standing.stream().anyMatch(npc -> (npc.getId() == npcId) && firstBlows.of(npc).struck);
    }

    private void changeSide(Player player) {
        if (wars.isOn()) {
            endQuests(player);
            beginQuests(player);
        }
    }

    /** Also that of a territory the player fights for no more. */
    private void endQuests(Player player) {
        Stream.concat(
                        TERRITORIES.stream().map(Territory::quest),
                        PROTECTIONS.stream().map(Protection::quest))
                .map(quest -> quests.byName(player, quest))
                .filter(QuestProgress::isStarted)
                .forEach(QuestProgress::finishQuietly);
    }

    /** A blow is told a moment later: the war may be over by then, or the NPC gone, which remembers nothing any more. */
    private void callFighters(ScriptRegistration on, Npc npc, Territory territory, Protection protection) {
        if (!wars.isOn() || npc.isDecayed()) {
            return;
        }

        final FirstBlow first = firstBlows.of(npc);
        if (first.struck) {
            return;
        }
        first.struck = true;
        final List<Player> defenders = wars.fighters().stream()
                .filter(fighter -> wars.territoryOf(fighter) == territory.id())
                .toList();
        inTurns(on, "call to protect", defenders, player -> {
            if (wars.territoryOf(player) == territory.id()) {
                quests.byName(player, protection.quest()).startForNow();
            }
        });
    }

    /** Its fall is told a moment later. It fell in the war, outside of which nobody hurts it, but the gates may be shut again by now. */
    private void breakCatapult(Kill kill, Territory territory) {
        if (wars.isOn()) {
            wars.breakCatapult(territory.id());
        }
        final List<Player> victors = wars.victors(kill.player(), territory.id());
        victors.forEach(victor -> wars.givePoint(victor, WarPoint.CATAPULT_KILL));
        wars.announce(ScreenLineShown.of(territory.lineOfTheCatapult(), A_LINE), EXP_FOR_A_CATAPULT, SP_FOR_A_CATAPULT);
        if (victors.contains(kill.player())) {
            countCatapultForAMercenary(kill.player());
        }
        wars.countFallen(kill.player(), kill.npc(), territory.id());
    }

    private void givePoints(Player killer, int beaten, WarPoint point) {
        wars.victors(killer, beaten).forEach(victor -> wars.givePoint(victor, point));
    }

    private void countDeath(CreatureDied death) {
        final Creature killer = death.killer();
        if (!(death.creature() instanceof Player fallen)
                || (killer == null)
                || (killer == fallen)
                || (fallen.getLevel() < LEAST_LEVEL_OF_AN_ENEMY)
                || !wars.isOn()
                || !wars.isVictory(killer, fallen)) {
            return;
        }

        final Player player = killer.controller();
        final int beaten = wars.territoryOf(fallen);
        givePoints(player, beaten, WarPoint.PLAYER_KILL);
        // From the servitor that has struck, where the point is for who is near the player.
        final List<Player> victors = wars.victors(killer, beaten);
        if (victors.contains(player)) {
            countEnemyForAMercenary(player);
        }
        HUNTS.stream()
                .filter(hunt -> hunt.isFor(fallen.getPlayerClass()))
                .forEach(hunt -> victors.forEach(victor -> countInTheHunt(victor, hunt)));
    }

    private void countInTheHunt(Player player, Hunt hunt) {
        if (hunt.rewardedOn().of(player) == today()) {
            return;
        }

        final QuestProgress progress = quests.byName(player, hunt.quest());
        progress.startUnasked();
        if (hunt.enemies().of(player) == 0) {
            hunt.enemies().set(player, ClockBridge.random().nextInt(hunt.fewest(), hunt.most() + 1));
        }

        final long enemies = hunt.enemies().of(player);
        final long slain = hunt.slain().of(player) + 1;
        if (slain < enemies) {
            hunt.slain().set(player, slain);
            player.tell(ScreenLineShown.of(hunt.lineOfAKill(), A_LINE, String.valueOf(enemies), String.valueOf(slain)));
            return;
        }

        hunt.enemies().set(player, 0);
        hunt.slain().set(player, 0);
        hunt.rewardedOn().set(player, today());
        wars.givePoint(player, WarPoint.QUEST);
        quests.rewardExperience(player, EXP_FOR_A_HUNT, SP_FOR_A_HUNT);
        progress.drop();
        player.tell(ScreenLineShown.of(hunt.lineOfTheLast(), A_LINE));
    }

    /** The day of the server, which ends at midnight. */
    private static long today() {
        final LocalDate today = LocalDate.now(ClockBridge.wallClock());
        return today.getYear() * 1_000L + today.getDayOfYear();
    }

    private void countEnemyForAMercenary(Player player) {
        final QuestProgress path = pathOfAMercenary(player);
        final int enemies = isEliteMercenary(player) ? ENEMIES_OF_AN_EXALTED_MERCENARY : ENEMIES_OF_AN_ELITE_MERCENARY;
        if (path.isAtStep(FIGHT, CATAPULTS_DESTROYED) && isEnoughWithOneMore(path, SLAIN, enemies)) {
            path.advanceQuietlyTo(path.isAtStep(FIGHT) ? ENEMIES_SLAIN : BOTH_DONE);
        }

        final QuestProgress honor = quests.of(player, Q00176_StepsForHonor.class);
        ENEMIES_FOR_HONOR.forEach((step, needed) -> {
            if (honor.isAtStep(step) && isEnoughWithOneMore(honor, SLAIN, needed)) {
                honor.advanceQuietlyTo(step + 1);
                honor.set(SLAIN, 0);
            }
        });
    }

    private void countCatapultForAMercenary(Player player) {
        final QuestProgress path = pathOfAMercenary(player);
        final int catapults =
                isEliteMercenary(player) ? CATAPULTS_OF_AN_EXALTED_MERCENARY : CATAPULTS_OF_AN_ELITE_MERCENARY;
        if (path.isAtStep(FIGHT, ENEMIES_SLAIN) && isEnoughWithOneMore(path, CATAPULTS, catapults)) {
            path.advanceQuietlyTo(path.isAtStep(FIGHT) ? CATAPULTS_DESTROYED : BOTH_DONE);
        }
    }

    private QuestProgress pathOfAMercenary(Player player) {
        return quests.of(
                player,
                isEliteMercenary(player)
                        ? Q00148_PathtoBecominganExaltedMercenary.class
                        : Q00147_PathtoBecominganEliteMercenary.class);
    }

    private boolean isEliteMercenary(Player player) {
        return quests.of(player, Q00147_PathtoBecominganEliteMercenary.class).isCompleted();
    }

    private static boolean isEnoughWithOneMore(QuestProgress progress, QuestCounter counter, int needed) {
        final int count = progress.get(counter) + 1;
        progress.set(counter, count);
        return count >= needed;
    }

    private void bringWardHome(SkillSeen cast) {
        if ((cast.skill().getId() == WARD_TRANSPORT) && cast.targets().contains(cast.npc())) {
            wars.bringWardHome(cast.caster(), cast.npc());
        }
    }
}

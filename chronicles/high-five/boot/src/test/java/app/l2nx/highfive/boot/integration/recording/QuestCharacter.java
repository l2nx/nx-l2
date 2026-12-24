/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.script.model.ScriptValues;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.subclass.ClassTransfers;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import lombok.Getter;

/**
 * A character that plays the cases of its class: never stored and not in the visible world, so no monster
 * reacts to it. World loop only.
 */
final class QuestCharacter {
    static final String NAME = "Recorder";
    private static final String NAME_OF_MEMBER = "Member";

    private static final int CLAN_HANDLE = 1;
    private static final UUID CLAN_ID = UUID.nameUUIDFromBytes("Recorders".getBytes(StandardCharsets.UTF_8));
    /** High enough for the raids a clan is sent to. */
    static final int CLAN_LEVEL = 6;

    private static final int X = 83_400;
    private static final int Y = 147_943;
    private static final int Z = -3_404;

    @Getter
    private final Player player;

    @Getter
    private final RecordingClient client = new RecordingClient();

    private final PlayerClass playerClass;
    private final Collection<String> questNames;
    private Set<String> completed = Set.of();
    private Set<Rank> ranks = Set.of();
    private Circumstances around = Circumstances.USUAL;

    /** @param questNames every script that may keep a quest state */
    QuestCharacter(PlayerClass playerClass, Collection<String> questNames, Instant now) {
        this(NAME, playerClass.name(), playerClass, questNames, now);
    }

    private QuestCharacter(
            String name, String idOf, PlayerClass playerClass, Collection<String> questNames, Instant now) {
        this.playerClass = playerClass;
        this.questNames = List.copyOf(questNames);
        player = Player.load(stored(name, idOf, playerClass, now));
        client.setAccountName(name);
        client.setPlayer(player);
        player.setClient(client);
    }

    /** The second one of a party. */
    static QuestCharacter member(PlayerClass playerClass, Collection<String> questNames, Instant now) {
        return new QuestCharacter(NAME_OF_MEMBER, NAME_OF_MEMBER + " " + playerClass, playerClass, questNames, now);
    }

    void reset(Quest quest, QuestPoint point) {
        if (player.isDead()) {
            player.doRevive();
        }
        player.stopAllEffects();
        Casts.forgetTheLastSkill(player);
        if (player.getActiveWeaponInstance() != null) {
            player.getInventory().unEquipItemInSlot(Inventory.PAPERDOLL_RHAND);
        }
        player.setTeleporting(false);
        player.setTarget(null);
        player.setInstanceId(0);
        player.setXYZInvisible(X, Y, Z);
        if (player.getPlayerClass() != playerClass) {
            ClassTransfers.transfer(player, playerClass.getId());
        }
        ranks = point.ranks();
        around = point.around();
        if (Ranks.isNoble(player) != ranks.contains(Rank.NOBLE)) {
            RankChanges.setNoble(player, ranks.contains(Rank.NOBLE));
        }
        if (ranks.contains(Rank.CLAN_LEADER) || around.needClan()) {
            player.setClan(newClan());
        } else if (player.getClan() != null) {
            player.setClan(null);
        }
        Kills.setMurders(player, 0);
        if (player.getLevel() != point.level()) {
            player.getStat().setLevel((byte) point.level());
        }
        player.getStat().setExp(ExperienceData.getInstance().getExpForLevel(point.level()));
        player.getStat().setSp(0);
        Health.fillHpMp(player);
        ScriptValues.KEY.attach(player, ScriptValues.NONE);
        questNames.forEach(name -> QuestLog.remove(player, name));
        completed = point.completed();
        completed.forEach(name -> ScriptManager.getInstance()
                .getScript(name)
                .newQuestState(player)
                .setState(State.COMPLETED));
        resetItems(point.items());
        if (point.state() != null) {
            final QuestState state = quest.newQuestState(player);
            point.variables().forEach(state::setInternal);
            state.setState(point.state());
        }
        client.takePages();
    }

    /** Led by the player, without a point of reputation, and in no table of clans. */
    private Clan newClan() {
        final Clan clan = new Clan(CLAN_HANDLE, CLAN_ID, "Recorders");
        clan.setLevel(around.clanLevel() == null ? CLAN_LEVEL : around.clanLevel());
        clan.setLeader(new ClanMember(clan, player));
        return clan;
    }

    SortedMap<Integer, Long> items() {
        final SortedMap<Integer, Long> counts = new TreeMap<>();
        for (Item item : player.getInventory().getItems()) {
            counts.merge(item.getId(), item.getCount(), Long::sum);
        }
        return counts;
    }

    /** What a quest made of the player for good, apart from the quest itself. */
    List<String> changes() {
        final List<String> changes = new ArrayList<>();
        if (player.getPlayerClass() != playerClass) {
            changes.add("becomes " + player.getPlayerClass());
        }
        if (Ranks.isNoble(player) && !ranks.contains(Rank.NOBLE)) {
            changes.add("becomes noble");
        }
        if ((player.getClan() != null) && (player.getClan().getReputationScore() != 0)) {
            changes.add("clan reputation " + player.getClan().getReputationScore());
        }
        if (Kills.murders(player) != 0) {
            changes.add("has " + Kills.murders(player) + " PK kills");
        }
        return changes;
    }

    QuestPoint point(Quest quest) {
        final Map<String, String> variables = new TreeMap<>();
        final QuestState state = player.getQuestState(quest.getName());
        if (state != null) {
            state.getVariables().forEach((name, value) -> variables.put(name, value.isEmpty() ? null : value));
        }
        return QuestPoint.builder()
                .playerClass(playerClass)
                .level(player.getLevel())
                .ranks(ranks)
                .around(around)
                // An old script makes an empty state with the first talk, a new one with the start.
                .state((state == null) || (state.isCreated() && variables.isEmpty()) ? null : state.getState())
                .completed(completed)
                .variables(variables)
                .items(items())
                .build();
    }

    // Creating items costs more than the rest of a case, and most cases change none.
    private void resetItems(SortedMap<Integer, Long> wanted) {
        if (items().equals(wanted)) {
            return;
        }

        player.getInventory().destroyAllItems(ItemProcessType.NONE, player, null);
        wanted.forEach(
                (itemId, count) -> player.getInventory().addItem(ItemProcessType.NONE, itemId, count, player, null));
    }

    private static StoredCharacter stored(String name, String idOf, PlayerClass playerClass, Instant now) {
        final UUID characterId = UUID.nameUUIDFromBytes(idOf.getBytes(StandardCharsets.UTF_8));
        final CharacterEntity character = CharacterEntity.builder()
                .id(characterId)
                .accountId(UUID.nameUUIDFromBytes(new byte[] {2}))
                .name(name)
                .race(playerClass.getRace())
                .sex(Sex.MALE)
                .classId(playerClass.getId())
                .baseClassId(playerClass.getId())
                .level(QuestStart.HIGHEST_LEVEL)
                .exp(ExperienceData.getInstance().getExpForLevel(QuestStart.HIGHEST_LEVEL))
                .maxHp(1)
                .currentHp(1)
                .maxCp(1)
                .maxMp(1)
                .x(X)
                .y(Y)
                .z(Z)
                .createdAt(now)
                .build();
        return StoredCharacter.builder()
                .characterId(characterId)
                .character(character)
                .subclasses(List.of())
                .otherCharacters(Map.of())
                .inventory(List.of())
                .warehouse(List.of())
                .freight(List.of())
                .skills(Map.of())
                .skillSaves(Map.of())
                .shortcuts(Map.of())
                .ofSlices(SavedRows.NONE)
                .premiumItems(List.of())
                .petItems(List.of())
                .itemReuses(List.of())
                .friends(List.of())
                .blocked(List.of())
                .contacts(Map.of())
                .account(StoredAccount.NONE)
                .rebirthSkillIds(List.of())
                .summons(List.of())
                .summonSkillSaves(List.of())
                .offlineTradeItems(List.of())
                .offlinePlaySettings(List.of())
                .worldEntry(StoredCharacter.WorldEntry.builder()
                        .transmogItemIds(List.of())
                        .build())
                .build();
    }
}

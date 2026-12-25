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
package app.l2nx.highfive.mechanics.olympiad;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.CharacterRowHolder;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.olympiad.HeroDiaryRepository;
import app.l2nx.highfive.repository.olympiad.HeroRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadFightRepository;
import app.l2nx.highfive.repository.olympiad.model.HeroDiaryEntry;
import app.l2nx.highfive.repository.olympiad.model.HeroRow;
import app.l2nx.highfive.repository.olympiad.model.OlympiadFight;
import app.l2nx.highfive.util.StatSet;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOffExecution;

/**
 * Hero entity.
 * @author godson
 */
@Slf4j
@Component
@SingleWriter
public class Hero implements CharacterRowHolder {
    private static Hero instance;

    private static final UUID AGGREGATE_ID = AggregateIds.named(HeroesAggregate.TYPE);

    private static final DateTimeFormatter DIARY_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH");
    private static final DateTimeFormatter FIGHT_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final List<Integer> HERO_ITEM_IDS =
            List.of(6842, 6611, 6612, 6613, 6614, 6615, 6616, 6617, 6618, 6619, 6620, 6621, 9388, 9389, 9390);

    private final Map<Integer, StatSet> heroes = new LinkedHashMap<>();
    private final Map<Integer, StatSet> completeHeroes = new LinkedHashMap<>();
    private final Map<Integer, StatSet> heroCounts = new LinkedHashMap<>();
    private final Map<Integer, List<StatSet>> fightHistory = new LinkedHashMap<>();
    private final Map<Integer, List<StatSet>> heroDiary = new LinkedHashMap<>();
    private final Map<Integer, String> heroMessages = new LinkedHashMap<>();

    public static final String COUNT = "count";
    public static final String PLAYED = "played";
    public static final String CLAIMED = "claimed";
    public static final String CLAN_NAME = "clan_name";
    public static final String CLAN_CREST = "clan_crest";
    public static final String ALLY_NAME = "ally_name";
    public static final String ALLY_CREST = "ally_crest";

    public static final int ACTION_RAID_KILLED = 1;
    public static final int ACTION_HERO_GAINED = 2;
    public static final int ACTION_CASTLE_TAKEN = 3;

    private final HeroRepository heroRepository;
    private final HeroDiaryRepository diaryRepository;
    private final OlympiadFightRepository fightRepository;
    private final ItemRepository itemRepository;
    private final BackgroundQueries queries;
    private final WorldMail worldMail;
    private final JdbcAggregateOperations template;

    public Hero(
            HeroRepository heroRepository,
            HeroDiaryRepository diaryRepository,
            OlympiadFightRepository fightRepository,
            ItemRepository itemRepository,
            BackgroundQueries queries,
            WorldMail worldMail,
            JdbcAggregateOperations template) {
        this.heroRepository = heroRepository;
        this.diaryRepository = diaryRepository;
        this.fightRepository = fightRepository;
        this.itemRepository = itemRepository;
        this.queries = queries;
        this.worldMail = worldMail;
        this.template = template;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        if (GameSettings.OLYMPIAD.get().enabled()) {
            init();
        }
    }

    /**
     * Reads the heroes once; the rows read are the first saved-rows of the aggregate. A played hero is one of the
     * current period, whose diary and fights the hero list shows.
     */
    @StartupPass
    private void init() {
        heroes.clear();
        completeHeroes.clear();
        heroCounts.clear();
        fightHistory.clear();
        heroDiary.clear();
        heroMessages.clear();

        final List<HeroRow> stored = heroRepository.findAll();
        for (HeroRow row : stored) {
            final int charId = IdManager.getInstance().handleOf(row.characterId());
            final StatSet hero = toStatSet(charId, row);
            processHeros(charId, hero);
            completeHeroes.put(charId, hero);
            if (row.message() != null) {
                heroMessages.put(charId, row.message());
            }
            if (row.played()) {
                keepFights(
                        charId,
                        fightRepository.findByCharacterStartedBefore(charId, Instant.ofEpochMilli(monthStart())));
                keepDiary(charId, diaryRepository.findByCharacter(charId));
                heroes.put(charId, hero);
            }
        }
        WorldPartition.writeBehind()
                .register(new HeroesAggregate(
                        AGGREGATE_ID,
                        List.of(AggregatePart.keyed(
                                "heroes",
                                stored,
                                this::heroRows,
                                HeroRow::characterId,
                                new TemplatePartWriter<>(template),
                                heroRepository::findAll))));

        log.info("Hero System: Loaded {} Heroes.", heroes.size());
        log.info("Hero System: Loaded {} all time Heroes.", completeHeroes.size());
    }

    private static StatSet toStatSet(int charId, HeroRow row) {
        final StatSet hero = new StatSet();
        hero.set(Olympiad.CHAR_NAME, CharInfoTable.getInstance().getNameById(charId));
        hero.set(Olympiad.CLASS_ID, row.classId());
        hero.set(COUNT, row.heroCount());
        hero.set(PLAYED, row.played() ? 1 : 0);
        hero.set(CLAIMED, row.claimed());
        return hero;
    }

    /** A hero of the current period is played; one of an earlier period only counts. */
    public List<HeroRow> heroRows() {
        WorldPartition.assertOwner();
        final Map<Integer, StatSet> all = new LinkedHashMap<>(completeHeroes);
        all.putAll(heroes);
        final List<HeroRow> rows = new ArrayList<>(all.size());
        for (Entry<Integer, StatSet> entry : all.entrySet()) {
            final StatSet hero = entry.getValue();
            IdManager.getInstance()
                    .findId(entry.getKey())
                    .ifPresent(characterId -> rows.add(HeroRow.builder()
                            .characterId(characterId)
                            .classId(hero.getInt(Olympiad.CLASS_ID))
                            .heroCount(hero.getInt(COUNT, 0))
                            .played(heroes.containsKey(entry.getKey()))
                            .claimed(hero.getBoolean(CLAIMED, false))
                            .message(heroMessages.get(entry.getKey()))
                            .build()));
        }
        return rows;
    }

    @Override
    public void forgetCharacter(int handle, UUID characterId) {
        WorldPartition.assertOwner();
        heroes.remove(handle);
        completeHeroes.remove(handle);
        heroCounts.remove(handle);
        fightHistory.remove(handle);
        heroDiary.remove(handle);
        heroMessages.remove(handle);
    }

    void processHeros(int charId, StatSet hero) {
        final Clan clan = ClanTable.getInstance().findClanOfMember(charId).orElse(null);
        final boolean inAlly = (clan != null) && (clan.getAllyId() > 0);
        hero.set(CLAN_CREST, clan == null ? 0 : clan.getCrestId());
        hero.set(ALLY_CREST, inAlly ? clan.getAllyCrestId() : 0);
        // Without a clan or ally the name stays absent.
        hero.remove(CLAN_NAME);
        hero.remove(ALLY_NAME);
        if (clan != null) {
            hero.set(CLAN_NAME, clan.getName());
        }

        if (inAlly) {
            hero.set(ALLY_NAME, clan.getAllyName());
        }
    }

    private String calcFightTime(long fightTimeValue) {
        final String format = String.format("%%0%dd", 2);
        final long fightTime = fightTimeValue / 1000;
        return String.format(format, (fightTime % 3600) / 60) + ":" + String.format(format, fightTime % 60);
    }

    private void keepDiary(int charId, List<HeroDiaryEntry> entries) {
        final List<StatSet> diary = new ArrayList<>();
        int diaryentries = 0;
        for (HeroDiaryEntry entry : entries) {
            final StatSet diaryEntry = new StatSet();
            final long time = epochMillisOrZero(entry.recordedAt());
            final int action = entry.action();
            final int param = entry.param();
            final String date = DIARY_DATE_FORMAT.format(
                    Instant.ofEpochMilli(time).atZone(ClockBridge.wallClock().getZone()));
            diaryEntry.set("date", date);
            if (action == ACTION_RAID_KILLED) {
                final NpcTemplate template = NpcData.getInstance().getTemplate(param);
                if (template != null) {
                    diaryEntry.set("action", template.getName() + " was defeated");
                }
            } else if (action == ACTION_HERO_GAINED) {
                diaryEntry.set("action", "Gained Hero status");
            } else if (action == ACTION_CASTLE_TAKEN) {
                final Castle castle = CastleManager.getInstance().getCastleById(param);
                if (castle != null) {
                    diaryEntry.set("action", castle.getName() + " Castle was successfuly taken");
                }
            }

            diary.add(diaryEntry);
            diaryentries++;
        }

        heroDiary.put(charId, diary);

        log.info(
                "Hero System: Loaded {} diary entries for Hero: {}",
                diaryentries,
                CharInfoTable.getInstance().getNameById(charId));
    }

    /** The fights the hero list shows are those of the period before this month. */
    private static long monthStart() {
        final Calendar data = ClockBridge.calendar();
        data.set(Calendar.DAY_OF_MONTH, 1);
        data.set(Calendar.HOUR_OF_DAY, 0);
        data.set(Calendar.MINUTE, 0);
        data.set(Calendar.MILLISECOND, 0);
        return data.getTimeInMillis();
    }

    private void keepFights(int charId, List<OlympiadFight> rows) {
        final List<StatSet> fights = new ArrayList<>();
        final StatSet heroCountData = new StatSet();
        int numberOfFights = 0;
        int victories = 0;
        int losses = 0;
        int draws = 0;

        for (OlympiadFight row : rows) {
            final int charOneId = row.firstObjectId();
            final int charOneClass = row.firstClassId();
            final int charTwoId = row.secondObjectId();
            final int charTwoClass = row.secondClassId();
            final int winner = row.winner();
            final long start = epochMillisOrZero(row.startedAt());
            final long time = row.durationMs();
            final int classed = row.classed() ? 1 : 0;
            if (charId == charOneId) {
                final String name = CharInfoTable.getInstance().getNameById(charTwoId);
                final String cls =
                        ClassListData.getInstance().getClass(charTwoClass).className();
                if ((name != null) && (cls != null)) {
                    final StatSet fight = new StatSet();
                    fight.set("oponent", name);
                    fight.set("oponentclass", cls);
                    fight.set("time", calcFightTime(time));
                    final String date = FIGHT_DATE_FORMAT.format(Instant.ofEpochMilli(start)
                            .atZone(ClockBridge.wallClock().getZone()));
                    fight.set("start", date);
                    fight.set("classed", classed);
                    if (winner == 1) {
                        fight.set("result", "<font color=\"00ff00\">victory</font>");
                        victories++;
                    } else if (winner == 2) {
                        fight.set("result", "<font color=\"ff0000\">loss</font>");
                        losses++;
                    } else if (winner == 0) {
                        fight.set("result", "<font color=\"ffff00\">draw</font>");
                        draws++;
                    }

                    fights.add(fight);
                    numberOfFights++;
                }
            } else if (charId == charTwoId) {
                final String name = CharInfoTable.getInstance().getNameById(charOneId);
                final String cls =
                        ClassListData.getInstance().getClass(charOneClass).className();
                if ((name != null) && (cls != null)) {
                    final StatSet fight = new StatSet();
                    fight.set("oponent", name);
                    fight.set("oponentclass", cls);
                    fight.set("time", calcFightTime(time));
                    final String date = FIGHT_DATE_FORMAT.format(Instant.ofEpochMilli(start)
                            .atZone(ClockBridge.wallClock().getZone()));
                    fight.set("start", date);
                    fight.set("classed", classed);
                    if (winner == 1) {
                        fight.set("result", "<font color=\"ff0000\">loss</font>");
                        losses++;
                    } else if (winner == 2) {
                        fight.set("result", "<font color=\"00ff00\">victory</font>");
                        victories++;
                    } else if (winner == 0) {
                        fight.set("result", "<font color=\"ffff00\">draw</font>");
                        draws++;
                    }

                    fights.add(fight);
                    numberOfFights++;
                }
            }
        }

        heroCountData.set("victory", victories);
        heroCountData.set("draw", draws);
        heroCountData.set("loss", losses);
        heroCounts.put(charId, heroCountData);
        fightHistory.put(charId, fights);

        log.info(
                "Hero System: Loaded {} fights for Hero: {}",
                numberOfFights,
                CharInfoTable.getInstance().getNameById(charId));
    }

    public Map<Integer, StatSet> getHeroes() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableMap(new LinkedHashMap<>(heroes));
    }

    public int getHeroByClass(int classid) {
        WorldPartition.assertOwner();
        for (Entry<Integer, StatSet> e : heroes.entrySet()) {
            if (e.getValue().getInt(Olympiad.CLASS_ID) == classid) {
                return e.getKey();
            }
        }

        return 0;
    }

    public void resetData() {
        WorldPartition.assertOwner();
        heroDiary.clear();
        fightHistory.clear();
        heroCounts.clear();
        heroMessages.clear();
    }

    public void showHeroDiary(Player player, int heroclass, int charid, int page) {
        WorldPartition.assertOwner();
        final int perpage = 10;
        final List<StatSet> mainList = heroDiary.get(charid);
        // A client may name any page.
        final int first = (page - 1) * perpage;
        if ((mainList != null) && (first >= 0)) {
            final HtmlDialog diaryReply = new HtmlDialog();
            final String htmContent = HtmCache.getInstance().getHtm(player, "data/html/olympiad/herodiary.htm");
            final String heroMessage = heroMessages.get(charid);
            if (htmContent != null) {
                diaryReply.setHtml(htmContent);
                diaryReply.replace("%heroname%", CharInfoTable.getInstance().getNameById(charid));
                diaryReply.replace("%message%", heroMessage == null ? "" : heroMessage);
                diaryReply.refuseActions();

                if (!mainList.isEmpty()) {
                    final List<StatSet> list = new ArrayList<>(mainList);
                    Collections.reverse(list);

                    boolean color = true;
                    final StringBuilder fList = new StringBuilder(500);
                    int counter = 0;
                    int breakat = 0;
                    for (int i = first; i < list.size(); i++) {
                        breakat = i;
                        final StatSet diaryEntry = list.get(i);
                        fList.append("<tr><td>");
                        if (color) {
                            fList.append("<table width=270 bgcolor=\"131210\">");
                        } else {
                            fList.append("<table width=270>");
                        }
                        fList.append("<tr><td width=270><font color=\"LEVEL\">" + diaryEntry.getString("date")
                                + ":xx</font></td></tr>");
                        fList.append("<tr><td width=270>" + diaryEntry.getString("action", "") + "</td></tr>");
                        fList.append("<tr><td>&nbsp;</td></tr></table>");
                        fList.append("</td></tr>");
                        color = !color;
                        counter++;
                        if (counter >= perpage) {
                            break;
                        }
                    }

                    if (breakat < (list.size() - 1)) {
                        diaryReply.replace(
                                "%buttprev%",
                                "<button value=\"Prev\" action=\"bypass _diary?class=" + heroclass + "&page="
                                        + (page + 1)
                                        + "\" width=60 height=25 back=\"L2UI_ct1.button_df\""
                                        + " fore=\"L2UI_ct1.button_df\">");
                    } else {
                        diaryReply.replace("%buttprev%", "");
                    }

                    if (page > 1) {
                        diaryReply.replace(
                                "%buttnext%",
                                "<button value=\"Next\" action=\"bypass _diary?class=" + heroclass + "&page="
                                        + (page - 1)
                                        + "\" width=60 height=25 back=\"L2UI_ct1.button_df\""
                                        + " fore=\"L2UI_ct1.button_df\">");
                    } else {
                        diaryReply.replace("%buttnext%", "");
                    }

                    diaryReply.replace("%list%", fList.toString());
                } else {
                    diaryReply.replace("%list%", "");
                    diaryReply.replace("%buttprev%", "");
                    diaryReply.replace("%buttnext%", "");
                }

                player.showHtml(diaryReply);
            }
        }
    }

    public void showHeroFights(Player player, int heroclass, int charid, int page) {
        WorldPartition.assertOwner();
        final int perpage = 20;
        int win = 0;
        int loss = 0;
        int draw = 0;

        final List<StatSet> heroFights = fightHistory.get(charid);
        // A client may name any page.
        final int first = (page - 1) * perpage;
        if ((heroFights != null) && (first >= 0)) {
            final HtmlDialog fightReply = new HtmlDialog();
            final String htmContent = HtmCache.getInstance().getHtm(player, "data/html/olympiad/herohistory.htm");
            if (htmContent != null) {
                fightReply.setHtml(htmContent);
                fightReply.replace("%heroname%", CharInfoTable.getInstance().getNameById(charid));
                if (!heroFights.isEmpty()) {
                    final StatSet heroCount = heroCounts.get(charid);
                    if (heroCount != null) {
                        win = heroCount.getInt("victory");
                        loss = heroCount.getInt("loss");
                        draw = heroCount.getInt("draw");
                    }

                    boolean color = true;
                    final StringBuilder fList = new StringBuilder(500);
                    int counter = 0;
                    int breakat = 0;
                    for (int i = first; i < heroFights.size(); i++) {
                        breakat = i;
                        final StatSet fight = heroFights.get(i);
                        fList.append("<tr><td>");
                        if (color) {
                            fList.append("<table width=270 bgcolor=\"131210\">");
                        } else {
                            fList.append("<table width=270>");
                        }
                        fList.append("<tr><td width=220><font color=\"LEVEL\">" + fight.getString("start")
                                + "</font>&nbsp;&nbsp;" + fight.getString("result") + "</td><td width=50 align=right>"
                                + (fight.getInt("classed") > 0
                                        ? "<font color=\"FFFF99\">cls</font>"
                                        : "<font color=\"999999\">non-cls<font>")
                                + "</td></tr>");
                        fList.append("<tr><td width=220>vs " + fight.getString("oponent") + " ("
                                + fight.getString("oponentclass") + ")</td><td width=50 align=right>("
                                + fight.getString("time") + ")</td></tr>");
                        fList.append("<tr><td colspan=2>&nbsp;</td></tr></table>");
                        fList.append("</td></tr>");
                        color = !color;
                        counter++;
                        if (counter >= perpage) {
                            break;
                        }
                    }

                    if (breakat < (heroFights.size() - 1)) {
                        fightReply.replace(
                                "%buttprev%",
                                "<button value=\"Prev\" action=\"bypass _match?class=" + heroclass + "&page="
                                        + (page + 1)
                                        + "\" width=60 height=25 back=\"L2UI_ct1.button_df\""
                                        + " fore=\"L2UI_ct1.button_df\">");
                    } else {
                        fightReply.replace("%buttprev%", "");
                    }

                    if (page > 1) {
                        fightReply.replace(
                                "%buttnext%",
                                "<button value=\"Next\" action=\"bypass _match?class=" + heroclass + "&page="
                                        + (page - 1)
                                        + "\" width=60 height=25 back=\"L2UI_ct1.button_df\""
                                        + " fore=\"L2UI_ct1.button_df\">");
                    } else {
                        fightReply.replace("%buttnext%", "");
                    }

                    fightReply.replace("%list%", fList.toString());
                } else {
                    fightReply.replace("%list%", "");
                    fightReply.replace("%buttprev%", "");
                    fightReply.replace("%buttnext%", "");
                }

                fightReply.replace("%win%", String.valueOf(win));
                fightReply.replace("%draw%", String.valueOf(draw));
                fightReply.replace("%loos%", String.valueOf(loss));
                player.showHtml(fightReply);
            }
        }
    }

    public void computeNewHeroes(List<StatSet> newHeroes) {
        WorldPartition.assertOwner();
        WorldPartition.writeBehind().join(AGGREGATE_ID);

        final Set<UUID> online = new HashSet<>();
        try (ScratchBuffers.Snapshot<Integer> formerHeroes = ScratchBuffers.snapshot(heroes.keySet())) {
            for (Integer objectId : formerHeroes) {
                final Player player = World.getPlayer(objectId);
                if (player == null) {
                    continue;
                }

                online.add(player.getCharacterId());
                PlayerLifecycles.guarded("end as a hero", player, () -> {
                    RankChanges.setHero(player, false);
                    destroyHeroItems(player);
                });
            }
        }

        deleteItemsInDb(online);
        heroes.clear();

        if (newHeroes.isEmpty()) {
            return;
        }

        for (StatSet hero : newHeroes) {
            final int charId = hero.getInt(Olympiad.CHAR_ID);
            final StatSet oldHero = completeHeroes.get(charId);
            if (oldHero != null) {
                final int count = oldHero.getInt(COUNT);
                oldHero.set(COUNT, count + 1);
                oldHero.set(PLAYED, 1);
                oldHero.set(CLAIMED, false);
                heroes.put(charId, oldHero);
            } else {
                final StatSet newHero = new StatSet();
                newHero.set(Olympiad.CHAR_NAME, hero.getString(Olympiad.CHAR_NAME));
                newHero.set(Olympiad.CLASS_ID, hero.getInt(Olympiad.CLASS_ID));
                newHero.set(COUNT, 1);
                newHero.set(PLAYED, 1);
                newHero.set(CLAIMED, false);
                heroes.put(charId, newHero);
            }
        }

        updateHeroes();
    }

    /** A new hero of the period joins the heroes of all time. */
    private void updateHeroes() {
        for (Entry<Integer, StatSet> entry : heroes.entrySet()) {
            final int heroId = entry.getKey();
            if (!completeHeroes.containsKey(heroId)) {
                final StatSet hero = entry.getValue();
                processHeros(heroId, hero);
                completeHeroes.put(heroId, hero);
            }
        }
    }

    public void setRBkilled(int charId, int npcId) {
        WorldPartition.assertOwner();
        setDiaryData(charId, ACTION_RAID_KILLED, npcId);

        final NpcTemplate template = NpcData.getInstance().getTemplate(npcId);
        final List<StatSet> list = heroDiary.get(charId);
        if ((list == null) || (template == null)) {
            return;
        }

        final StatSet diaryEntry = new StatSet();
        final String date = DIARY_DATE_FORMAT.format(Instant.ofEpochMilli(ClockBridge.wallMillis())
                .atZone(ClockBridge.wallClock().getZone()));
        diaryEntry.set("date", date);
        diaryEntry.set("action", template.getName() + " was defeated");

        list.add(diaryEntry);
    }

    public void setCastleTaken(int charId, int castleId) {
        WorldPartition.assertOwner();
        setDiaryData(charId, ACTION_CASTLE_TAKEN, castleId);

        final Castle castle = CastleManager.getInstance().getCastleById(castleId);
        final List<StatSet> list = heroDiary.get(charId);
        if ((list == null) || (castle == null)) {
            return;
        }

        final StatSet diaryEntry = new StatSet();
        final String date = DIARY_DATE_FORMAT.format(Instant.ofEpochMilli(ClockBridge.wallMillis())
                .atZone(ClockBridge.wallClock().getZone()));
        diaryEntry.set("date", date);
        diaryEntry.set("action", castle.getName() + " Castle was successfuly taken");

        list.add(diaryEntry);
    }

    /** Diary entries are only added: the write runs off the loop and is tried again until it commits, keyed by its id. */
    public void setDiaryData(int charId, int action, int param) {
        WorldPartition.assertOwner();
        final UUID entryId = EntityIds.next();
        final Instant recordedAt = ClockBridge.wallClock().instant();
        queries.runUntilCommitted(
                "Hero diary entry " + entryId,
                () -> {
                    diaryRepository.insert(entryId, charId, recordedAt, action, param);
                    return charId;
                },
                WorldPartition::offer,
                _ -> {});
    }

    public void setHeroMessage(Player player, String message) {
        WorldPartition.assertOwner();
        if (StringUtils.isBlank(message)) {
            heroMessages.remove(player.getObjectId());
        } else {
            heroMessages.put(player.getObjectId(), message);
        }
    }

    /**
     * The items of absent owners go in one statement off the loop; a busy owner's rows stay, since its load may hold
     * them already, and are removed once it settles, in memory when it entered the world.
     */
    private void deleteItemsInDb(Set<UUID> online) {
        deleteStoredItems(online, ScheduledRetry.pauses());
        worldMail.purgeItemTemplates(HERO_ITEM_IDS);
    }

    // A failed delete is tried again on a loop timer, with the owners busy then: one that loaded meanwhile holds rows.
    // The saves of the former heroes online delete theirs: a row gone before would fail the save of the whole end.
    private void deleteStoredItems(Set<UUID> online, BackOffExecution pauses) {
        OfflineRows.writeForEverybody(answered -> deleteStoredItems(online, pauses, answered));
    }

    private void deleteStoredItems(Set<UUID> online, BackOffExecution pauses, Runnable answered) {
        final Set<UUID> spared = new HashSet<>(WorldPartition.loadedCharacters().busy());
        spared.addAll(online);
        // Who came in since the period ended has the items in memory.
        WorldPartition.writeBehind().aggregates().stream()
                .filter(CharacterAggregate.class::isInstance)
                .map(Aggregate::id)
                .forEach(spared::add);
        // By a later try a hero of the new period may have taken its items and left.
        heroes.keySet().stream()
                .filter(this::isHero)
                .flatMap(hero -> IdManager.getInstance().findId(hero).stream())
                .forEach(spared::add);
        queries.run(
                () -> {
                    itemRepository.deleteExceptStaff(HERO_ITEM_IDS, spared);
                    return itemRepository.findOwnersOfTemplates(HERO_ITEM_IDS, spared);
                },
                WorldPartition::offer,
                holders -> {
                    answered.run();
                    holders.forEach(this::removeHeroItems);
                },
                failure -> {
                    answered.run();
                    final long pause = pauses.nextBackOff();
                    log.warn("Hero items of absent owners not deleted, tried again in {} ms", pause, failure);
                    WorldPartition.loop()
                            .schedule(() -> deleteStoredItems(online, pauses), pause, TimeUnit.MILLISECONDS);
                });
    }

    private void removeHeroItems(UUID holder) {
        final OptionalInt handle = IdManager.getInstance().findHandle(holder);
        if (handle.isEmpty() || isHero(handle.getAsInt())) {
            return;
        }
        PlayerPersistenceManager.getInstance()
                .applyToCharacter(
                        handle.getAsInt(),
                        player -> {
                            // It may have become one while it loaded.
                            if ((player.getAccessLevel().getLevel() <= 0) && !isHero(player.getObjectId())) {
                                destroyHeroItems(player);
                            }
                        },
                        characterId -> itemRepository.deleteOfOwnerExceptStaff(HERO_ITEM_IDS, characterId));
    }

    private static void destroyHeroItems(Player player) {
        for (int i = 0; i < Inventory.PAPERDOLL_TOTALSLOTS; i++) {
            final Item equippedItem = player.getInventory().getPaperdollItem(i);
            if ((equippedItem != null) && equippedItem.isHeroItem()) {
                player.getInventory().unEquipItemInSlot(i);
            }
        }

        for (Item item : player.getInventory().getItems()) {
            if ((item != null) && item.isHeroItem()) {
                Items.charge(ItemProcessType.DESTROY, player, item, item.getCount(), null);
            }
        }

        player.broadcastUserInfo();
    }

    public boolean isHero(int objectId) {
        WorldPartition.assertOwner();
        return heroes.containsKey(objectId) && heroes.get(objectId).getBoolean(CLAIMED);
    }

    public boolean isUnclaimedHero(int objectId) {
        WorldPartition.assertOwner();
        return heroes.containsKey(objectId) && !heroes.get(objectId).getBoolean(CLAIMED);
    }

    public void claimHero(Player player) {
        WorldPartition.assertOwner();
        // The hero and the reputation it brings its clan commit together.
        WorldPartition.writeBehind().move(() -> claim(player));
        readRecords(player.getObjectId());
    }

    private void claim(Player player) {
        StatSet hero = heroes.get(player.getObjectId());
        if (hero == null) {
            hero = new StatSet();
            heroes.put(player.getObjectId(), hero);
        }

        hero.set(CLAIMED, true);

        final Clan clan = player.getClan();
        if ((clan != null) && (clan.getLevel() >= 5)) {
            clan.addReputationScore(FeatureConfig.HERO_POINTS);
            final MessageShownBuilder sm = MessageShown.builder(
                    MessageKey
                            .CLAN_MEMBER_C1_WAS_NAMED_A_HERO_S2_POINTS_HAVE_BEEN_ADDED_TO_YOUR_CLAN_S_REPUTATION_SCORE);
            sm.text(CharInfoTable.getInstance().getNameById(player.getObjectId()));
            sm.number(FeatureConfig.HERO_POINTS);
            clan.broadcastToOnlineMembers(sm.build());
        }

        RankChanges.setHero(player, true);
        Replication.emit(player, GestureShown.of(player, 20016));
        player.broadcastUserInfo();

        updateHeroes();
        heroMessages.remove(player.getObjectId());
        WorldPartition.writeBehind().join(AGGREGATE_ID);
    }

    /** The entry of the gained hero status is written before the diary is read, so the diary shows it. */
    private void readRecords(int charId) {
        final UUID entryId = EntityIds.next();
        final Instant gainedAt = ClockBridge.wallClock().instant();
        queries.runUntilCommitted(
                "Hero diary entry " + entryId,
                () -> {
                    diaryRepository.insert(entryId, charId, gainedAt, ACTION_HERO_GAINED, 0);
                    return diaryRepository.findByCharacter(charId);
                },
                WorldPartition::offer,
                entries -> keepDiary(charId, entries));
        final Instant monthStart = Instant.ofEpochMilli(monthStart());
        queries.run(
                () -> fightRepository.findByCharacterStartedBefore(charId, monthStart),
                WorldPartition::offer,
                fights -> keepFights(charId, fights));
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static Hero getInstance() {
        WorldPartition.assertOwner();
        final Hero current = instance;
        if (current == null) {
            throw new IllegalStateException("Hero is used before the Spring context created it.");
        }
        return current;
    }
}

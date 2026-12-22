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
package app.l2nx.highfive.data;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.highfive.character.CharacterRowHolder;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.UpsertPartWriter;
import app.l2nx.highfive.repository.social.BotReportRepository;
import app.l2nx.highfive.repository.social.model.BotReport;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

/**
 * @author BiggBoss
 */
@Slf4j
@Component
@SingleWriter
public class BotReportTable implements CharacterRowHolder {
    private static BotReportTable instance;

    private static final UUID AGGREGATE_ID = AggregateIds.named(BotReportsAggregate.TYPE);

    public static final int ATTACK_ACTION_BLOCK_ID = -1;
    public static final int TRADE_ACTION_BLOCK_ID = -2;
    public static final int PARTY_ACTION_BLOCK_ID = -3;
    public static final int ACTION_BLOCK_ID = -4;
    public static final int CHAT_BLOCK_ID = -5;

    private Map<Integer, Long> ipRegistry;
    private Map<Integer, ReporterCharData> charRegistry;
    private Map<Integer, ReportedCharData> reports;
    private Map<Integer, PunishHolder> punishments;

    private final BotReportRepository botReportRepository;

    private AggregatePart<ReportKey, BotReport> reportPart;

    public BotReportTable(BotReportRepository botReportRepository) {
        this.botReportRepository = botReportRepository;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        if (GeneralConfig.BOTREPORT_ENABLE) {
            ipRegistry = new HashMap<>();
            charRegistry = new HashMap<>();
            reports = new HashMap<>();
            this.punishments = new HashMap<>();

            try {
                final File punishments = new File("./config/BotReportPunishments.xml");
                if (!punishments.exists()) {
                    throw new FileNotFoundException(punishments.getName());
                }

                final SAXParser parser = SAXParserFactory.newInstance().newSAXParser();
                parser.parse(punishments, new PunishmentsLoader());
            } catch (Exception e) {
                log.warn("Could not load punishments from /config/BotReportPunishments.xml", e);
            }

            final List<BotReport> stored = loadReportedCharData();
            reportPart = AggregatePart.keyed(
                    "bot_reports",
                    stored,
                    this::reportRows,
                    BotReportTable::key,
                    UpsertPartWriter.<BotReport>builder()
                            .upsert(botReportRepository::save)
                            .delete(botReportRepository::delete)
                            .build(),
                    botReportRepository::findAll);
            WorldPartition.writeBehind().register(new BotReportsAggregate(AGGREGATE_ID, List.of(reportPart)));
            scheduleResetPointTask();
        }
    }

    /**
     * Loads all reports of each reported bot into this cache class.<br>
     * Warning: Heavy method, used only on server start up
     *
     * @return the rows read
     */
    @StartupPass
    private List<BotReport> loadReportedCharData() {
        long lastResetTime = 0;
        try {
            final int hour = Integer.parseInt(GeneralConfig.BOTREPORT_RESETPOINT_HOUR[0]);
            final int minute = Integer.parseInt(GeneralConfig.BOTREPORT_RESETPOINT_HOUR[1]);
            final long currentTime = ClockBridge.wallMillis();
            final Calendar calendar = ClockBridge.calendar();
            calendar.set(Calendar.HOUR_OF_DAY, hour);
            calendar.set(Calendar.MINUTE, minute);
            if (currentTime < calendar.getTimeInMillis()) {
                calendar.set(Calendar.DAY_OF_YEAR, calendar.get(Calendar.DAY_OF_YEAR) - 1);
            }

            lastResetTime = calendar.getTimeInMillis();
        } catch (Exception e) {
            // Ignore.
        }

        final List<BotReport> stored = botReportRepository.findAll();
        for (BotReport report : stored) {
            final int botId = report.botId();
            final int reporter = report.reporterId();
            final long date = epochMillisOrZero(report.reportedAt());
            final ReportedCharData existing = reports.get(botId);
            if (existing != null) {
                existing.addReporter(reporter, date);
            } else {
                final ReportedCharData rcd = new ReportedCharData(true);
                rcd.addReporter(reporter, date);
                reports.put(botId, rcd);
            }

            if (date > lastResetTime) {
                ReporterCharData rcd = charRegistry.get(reporter);
                if (rcd != null) {
                    rcd.setPoints(rcd.getPointsLeft() - 1);
                } else {
                    rcd = new ReporterCharData();
                    rcd.setPoints(6);
                    charRegistry.put(reporter, rcd);
                }
            }
        }

        log.info("Loaded {} bot reports", reports.size());
        return stored;
    }

    public List<BotReport> reportRows() {
        WorldPartition.assertOwner();
        final List<BotReport> rows = new ArrayList<>();
        for (Entry<Integer, ReportedCharData> bot : reports.entrySet()) {
            if (!bot.getValue().stored) {
                continue;
            }
            for (Entry<Integer, Long> reporter : bot.getValue().reporters.entrySet()) {
                rows.add(BotReport.builder()
                        .botId(bot.getKey())
                        .reporterId(reporter.getKey())
                        .reportedAt(instantOrNull(reporter.getValue()))
                        .build());
            }
        }
        return rows;
    }

    /** The deletion cascaded to the reports on and by the character: memory drops them and the aggregate too. */
    @Override
    public void forgetCharacter(int handle, UUID characterId) {
        WorldPartition.assertOwner();
        if (reports == null) {
            return;
        }
        final List<ReportKey> removed = new ArrayList<>();
        final ReportedCharData asBot = reports.remove(handle);
        if (asBot != null) {
            asBot.reporters.keySet().forEach(reporter -> removed.add(key(handle, reporter)));
        }
        for (Entry<Integer, ReportedCharData> bot : reports.entrySet()) {
            if (bot.getValue().reporters.remove(handle) != null) {
                removed.add(key(bot.getKey(), handle));
            }
        }
        charRegistry.remove(handle);
        reportPart.committedElsewhere(Map.of(), removed);
    }

    private static ReportKey key(BotReport report) {
        return key(report.botId(), report.reporterId());
    }

    private static ReportKey key(int botId, int reporterId) {
        return ReportKey.builder().botId(botId).reporterId(reporterId).build();
    }

    @Builder(toBuilder = true)
    private record ReportKey(int botId, int reporterId) {}

    /**
     * Attempts to perform a bot report. R/W to ip and char id registry is synchronized. Triggers bot punish management
     * @param reporter (Player who issued the report)
     * @return True, if the report was registered, False otherwise
     */
    public boolean reportBot(Player reporter) {
        WorldPartition.assertOwner();
        final WorldObject target = reporter.getTarget();
        if (target == null) {
            return false;
        }

        final Creature bot = target.asCreature();
        if ((!bot.isPlayer() && !bot.isFakePlayer())
                || (bot.isFakePlayer()
                        && !bot.asNpc().getTemplate().getFakePlayerInfo().isTalkable())
                || (target.getObjectId() == reporter.getObjectId())) {
            return false;
        }

        if (bot.isInsideZone(ZoneId.PEACE) || bot.isInsideZone(ZoneId.PVP)) {
            reporter.sendPacket(SystemMessageId.YOU_CANNOT_REPORT_A_CHARACTER_WHO_IS_IN_A_PEACE_ZONE_OR_A_BATTLEFIELD);
            return false;
        }

        if ((bot instanceof Player player) && player.isInOlympiadMode()) {
            reporter.sendPacket(
                    SystemMessageId
                            .THIS_CHARACTER_CANNOT_MAKE_A_REPORT_YOU_CANNOT_MAKE_A_REPORT_WHILE_LOCATED_INSIDE_A_PEACE_ZONE_OR_A_BATTLEFIELD_WHILE_YOU_ARE_AN_OPPOSING_CLAN_MEMBER_DURING_A_CLAN_WAR_OR_WHILE_PARTICIPATING_IN_THE_OLYMPIAD);
            return false;
        }

        if ((bot.getClan() != null)
                && (reporter.getClan() != null)
                && bot.getClan().isAtWarWith(reporter.getClan())) {
            reporter.sendPacket(SystemMessageId.YOU_CANNOT_REPORT_WHEN_A_CLAN_WAR_HAS_BEEN_DECLARED);
            return false;
        }

        if ((bot instanceof Player botPlayer)
                && (botPlayer.getExp() == botPlayer.getStat().getStartingExp())) {
            reporter.sendPacket(
                    SystemMessageId.YOU_CANNOT_REPORT_A_CHARACTER_WHO_HAS_NOT_ACQUIRED_ANY_EXP_AFTER_CONNECTING);
            return false;
        }

        ReportedCharData rcd = reports.get(bot.getObjectId());
        ReporterCharData rcdRep = charRegistry.get(reporter.getObjectId());
        final int reporterId = reporter.getObjectId();

        if (reports.containsKey(reporterId)) {
            reporter.sendPacket(
                    SystemMessageId.YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_AND_CANNOT_REPORT_OTHER_USERS);
            return false;
        }

        final int ip = hashIp(reporter);
        if (!timeHasPassed(ipRegistry, ip)) {
            reporter.sendPacket(
                    SystemMessageId
                            .THIS_CHARACTER_CANNOT_MAKE_A_REPORT_THE_TARGET_HAS_ALREADY_BEEN_REPORTED_BY_EITHER_YOUR_CLAN_OR_ALLIANCE_OR_HAS_ALREADY_BEEN_REPORTED_FROM_YOUR_CURRENT_IP);
            return false;
        }

        if (rcd != null) {
            if (rcd.alredyReportedBy(reporterId)) {
                reporter.sendPacket(SystemMessageId.C1_PURCHASED_S3_S2_S);
                return false;
            }

            if (!GeneralConfig.BOTREPORT_ALLOW_REPORTS_FROM_SAME_CLAN_MEMBERS
                    && rcd.reportedBySameClan(reporter.getClan())) {
                reporter.sendPacket(
                        SystemMessageId
                                .THIS_CHARACTER_CANNOT_MAKE_A_REPORT_THE_TARGET_HAS_ALREADY_BEEN_REPORTED_BY_EITHER_YOUR_CLAN_OR_ALLIANCE_OR_HAS_ALREADY_BEEN_REPORTED_FROM_YOUR_CURRENT_IP);
                return false;
            }
        }

        if (rcdRep != null) {
            if (rcdRep.getPointsLeft() == 0) {
                reporter.sendPacket(
                        SystemMessageId.YOU_HAVE_USED_ALL_AVAILABLE_POINTS_POINTS_ARE_RESET_EVERYDAY_AT_NOON);
                return false;
            }

            final long reuse = (ClockBridge.wallMillis() - rcdRep.getLastReporTime());
            if (reuse < GeneralConfig.BOTREPORT_REPORT_DELAY) {
                final SystemMessage sm =
                        new SystemMessage(SystemMessageId.FIVE_YEARS_HAVE_PASSED_SINCE_THIS_CHARACTER_S_CREATION);
                sm.addInt((int) (reuse / 60000));
                sm.addInt(rcdRep.getPointsLeft());
                reporter.sendPacket(sm);
                return false;
            }
        }

        final long curTime = ClockBridge.wallMillis();
        if (rcd == null) {
            rcd = new ReportedCharData(bot.isPlayer());
            reports.put(bot.getObjectId(), rcd);
        }

        rcd.addReporter(reporterId, curTime);
        if (rcdRep == null) {
            rcdRep = new ReporterCharData();
        }

        rcdRep.registerReport(curTime);

        ipRegistry.put(ip, curTime);
        charRegistry.put(reporterId, rcdRep);

        SystemMessage sm = new SystemMessage(SystemMessageId.C1_WAS_REPORTED_AS_A_BOT);
        sm.addString(bot.getName());
        reporter.sendPacket(sm);

        sm = new SystemMessage(
                SystemMessageId.YOU_HAVE_USED_A_REPORT_POINT_ON_C1_YOU_HAVE_S2_POINTS_REMAINING_ON_THIS_ACCOUNT);
        sm.addString(bot.getName());
        sm.addInt(rcdRep.getPointsLeft());
        reporter.sendPacket(sm);

        if (bot instanceof Player player) {
            handleReport(player, rcd);
        }

        return true;
    }

    /**
     * Find the punishs to apply to the given bot and triggers the punish method.
     * @param bot (Player to be punished)
     * @param rcd (RepotedCharData linked to this bot)
     */
    private void handleReport(Player bot, ReportedCharData rcd) {
        // Report count punishment
        punishBot(bot, punishments.get(rcd.getReportCount()));

        // Range punishments
        for (Entry<Integer, PunishHolder> entry : punishments.entrySet()) {
            final int key = entry.getKey();
            if ((key < 0) && (Math.abs(key) <= rcd.getReportCount())) {
                punishBot(bot, entry.getValue());
            }
        }
    }

    /**
     * Applies the given punish to the bot if the action is secure
     * @param bot (Player to punish)
     * @param ph (PunishHolder containing the debuff and a possible system message to send)
     */
    private void punishBot(Player bot, PunishHolder ph) {
        if (ph != null) {
            ph.punish.applyEffects(bot, bot);
            if (ph.systemMessageId > -1) {
                final SystemMessageId id = SystemMessageId.getSystemMessageId(ph.systemMessageId);
                if (id != null) {
                    bot.sendPacket(id);
                }
            }
        }
    }

    /**
     * Adds a debuff punishment into the punishments record. If skill does not exist, will log it and return
     * @param neededReports (report count to trigger this debuff)
     * @param skillId
     * @param skillLevel
     * @param sysMsg (id of a system message to send when applying the punish)
     */
    void addPunishment(int neededReports, int skillId, int skillLevel, int sysMsg) {
        final Skill sk = SkillData.getInstance().getSkill(skillId, skillLevel);
        if (sk != null) {
            punishments.put(neededReports, new PunishHolder(sk, sysMsg));
        } else {
            log.warn(
                    "Could not add punishment for {} report(s): Skill {}-{} does not exist!",
                    neededReports,
                    skillId,
                    skillLevel);
        }
    }

    void resetPointsAndSchedule() {
        for (ReporterCharData rcd : charRegistry.values()) {
            rcd.setPoints(7);
        }

        scheduleResetPointTask();
    }

    private void scheduleResetPointTask() {
        try {
            final int hour = Integer.parseInt(GeneralConfig.BOTREPORT_RESETPOINT_HOUR[0]);
            final int minute = Integer.parseInt(GeneralConfig.BOTREPORT_RESETPOINT_HOUR[1]);
            final long currentTime = ClockBridge.wallMillis();
            final Calendar calendar = ClockBridge.calendar();
            calendar.set(Calendar.HOUR_OF_DAY, hour);
            calendar.set(Calendar.MINUTE, minute);
            if (calendar.getTimeInMillis() < currentTime) {
                calendar.add(Calendar.DAY_OF_YEAR, 1);
            }

            WorldPartition.loop()
                    .schedule(new ResetPointTask(), calendar.getTimeInMillis() - currentTime, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            WorldPartition.loop().schedule(new ResetPointTask(), 24 * 3600 * 1000, TimeUnit.MILLISECONDS);
            log.warn("Could not properly schedule bot report points reset task. Scheduled in 24 hours.", e);
        }
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static BotReportTable getInstance() {
        WorldPartition.assertOwner();
        final BotReportTable current = instance;
        if (current == null) {
            throw new IllegalStateException("BotReportTable is used before the Spring context created it.");
        }
        return current;
    }

    /**
     * Returns a integer representative number from a connection
     * @param player (The Player owner of the connection)
     * @return int (hashed ip)
     */
    private static int hashIp(Player player) {
        final String con = player.getClient().getIp();
        final String[] rawByte = con.split("\\.");
        final int[] rawIp = new int[4];
        for (int i = 0; i < 4; i++) {
            rawIp[i] = Integer.parseInt(rawByte[i]);
        }

        return rawIp[0] | (rawIp[1] << 8) | (rawIp[2] << 16) | (rawIp[3] << 24);
    }

    /**
     * Checks and return if the abstrat barrier specified by an integer (map key) has accomplished the waiting time
     * @param map (a Map to study (Int = barrier, Long = fully qualified unix time)
     * @param objectId (an existent map key)
     * @return true if the time has passed.
     */
    private static boolean timeHasPassed(Map<Integer, Long> map, int objectId) {
        final Long time = map.get(objectId);
        return (time == null) || ((ClockBridge.wallMillis() - time.longValue()) > GeneralConfig.BOTREPORT_REPORT_DELAY);
    }

    /**
     * Represents the info about a reporter
     */
    private class ReporterCharData {
        @Getter(AccessLevel.PACKAGE)
        private long lastReporTime;

        @Getter(AccessLevel.PACKAGE)
        private byte pointsLeft;

        ReporterCharData() {
            pointsLeft = 7;
            lastReporTime = 0;
        }

        void registerReport(long time) {
            pointsLeft -= 1;
            lastReporTime = time;
        }

        void setPoints(int points) {
            pointsLeft = (byte) points;
        }
    }

    /**
     * Represents the info about a reported character
     */
    private class ReportedCharData {
        Map<Integer, Long> reporters;

        // A fake player is no character: its reports live in memory only.
        final boolean stored;

        ReportedCharData(boolean stored) {
            reporters = new HashMap<>();
            this.stored = stored;
        }

        int getReportCount() {
            return reporters.size();
        }

        boolean alredyReportedBy(int objectId) {
            return reporters.containsKey(objectId);
        }

        void addReporter(int objectId, long reportTime) {
            reporters.put(objectId, reportTime);
        }

        boolean reportedBySameClan(Clan clan) {
            if (clan == null) {
                return false;
            }

            for (int reporterId : reporters.keySet()) {
                if (clan.isMember(reporterId)) {
                    return true;
                }
            }

            return false;
        }
    }

    /**
     * SAX loader to parse /config/BotReportPunishments.xml file
     */
    private class PunishmentsLoader extends DefaultHandler {
        PunishmentsLoader() {}

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attr) {
            if (qName.equals("punishment")) {
                int reportCount = -1;
                int skillId = -1;
                int skillLevel = 1;
                int sysMessage = -1;
                try {
                    reportCount = Integer.parseInt(attr.getValue("neededReportCount"));
                    skillId = Integer.parseInt(attr.getValue("skillId"));
                    final String level = attr.getValue("skillLevel");
                    final String systemMessageId = attr.getValue("sysMessageId");
                    if (level != null) {
                        skillLevel = Integer.parseInt(level);
                    }

                    if (systemMessageId != null) {
                        sysMessage = Integer.parseInt(systemMessageId);
                    }
                } catch (Exception e) {
                    log.warn("Problem with BotReportTable: {}", e.getMessage());
                }

                addPunishment(reportCount, skillId, skillLevel, sysMessage);
            }
        }
    }

    private class PunishHolder {
        final Skill punish;
        final int systemMessageId;

        public PunishHolder(Skill sk, int sysMsg) {
            punish = sk;
            systemMessageId = sysMsg;
        }
    }

    private class ResetPointTask implements Runnable {
        public ResetPointTask() {}

        @Override
        public void run() {
            resetPointsAndSchedule();
        }
    }
}

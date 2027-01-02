package com.healthmate.ai.util;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Помощни функции за дати, часове и графици. */
public final class ScheduleUtil {

    private static final Locale BG = new Locale("bg", "BG");
    private static final String[] DAY_SHORT = {"", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Нд"};

    private ScheduleUtil() {
    }

    /** "08:00,20:00" -> [[8,0],[20,0]] */
    public static List<int[]> parseTimes(String csv) {
        List<int[]> out = new ArrayList<>();
        if (csv == null) return out;
        for (String part : csv.split(",")) {
            String t = part.trim();
            String[] hm = t.split(":");
            if (hm.length == 2) {
                try {
                    int h = Integer.parseInt(hm[0].trim());
                    int m = Integer.parseInt(hm[1].trim());
                    if (h >= 0 && h < 24 && m >= 0 && m < 60) out.add(new int[]{h, m});
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return out;
    }

    public static String timesToCsv(List<int[]> times) {
        StringBuilder sb = new StringBuilder();
        for (int[] t : times) {
            if (sb.length() > 0) sb.append(',');
            sb.append(String.format(Locale.US, "%02d:%02d", t[0], t[1]));
        }
        return sb.toString();
    }

    /** "1,2,3,4,5,6,7" -> boolean[8], индекси 1..7 (1 = понеделник). */
    public static boolean[] parseDays(String csv) {
        boolean[] d = new boolean[8];
        if (csv == null) return d;
        for (String part : csv.split(",")) {
            try {
                int v = Integer.parseInt(part.trim());
                if (v >= 1 && v <= 7) d[v] = true;
            } catch (NumberFormatException ignored) {
            }
        }
        return d;
    }

    public static String daysToCsv(boolean[] days) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 7; i++) {
            if (days[i]) {
                if (sb.length() > 0) sb.append(',');
                sb.append(i);
            }
        }
        return sb.toString();
    }

    public static String daysLabel(String csv) {
        boolean[] d = parseDays(csv);
        int n = 0;
        for (int i = 1; i <= 7; i++) if (d[i]) n++;
        if (n == 7) return "Всеки ден";
        if (n == 0) return "Няма избрани дни";
        boolean work = d[1] && d[2] && d[3] && d[4] && d[5] && !d[6] && !d[7];
        boolean weekend = !d[1] && !d[2] && !d[3] && !d[4] && !d[5] && d[6] && d[7];
        if (work) return "Работни дни";
        if (weekend) return "Събота и неделя";
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 7; i++) {
            if (d[i]) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(DAY_SHORT[i]);
            }
        }
        return sb.toString();
    }

    private static int isoDay(Calendar c) {
        // Calendar.MONDAY=2 ... Calendar.SUNDAY=1 -> 1..7 (понеделник=1)
        return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1;
    }

    /** Следващо сработване на конкретен час в избраните дни, строго след from. -1 ако няма. */
    public static long nextFor(int hour, int minute, boolean[] days, long from) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(from);
        for (int offset = 0; offset <= 8; offset++) {
            Calendar cand = (Calendar) c.clone();
            cand.add(Calendar.DAY_OF_YEAR, offset);
            if (!days[isoDay(cand)]) continue;
            cand.set(Calendar.HOUR_OF_DAY, hour);
            cand.set(Calendar.MINUTE, minute);
            cand.set(Calendar.SECOND, 0);
            cand.set(Calendar.MILLISECOND, 0);
            if (cand.getTimeInMillis() > from) return cand.getTimeInMillis();
        }
        return -1;
    }

    /** Най-близкият следващ прием измежду няколко часа. -1 ако няма. */
    public static long nextOccurrence(String timesCsv, String daysCsv, long from) {
        boolean[] days = parseDays(daysCsv);
        long best = -1;
        for (int[] t : parseTimes(timesCsv)) {
            long n = nextFor(t[0], t[1], days, from);
            if (n > 0 && (best < 0 || n < best)) best = n;
        }
        return best;
    }

    /** Последното сработване на конкретен час в избраните дни, което е <= upto. -1 ако няма. */
    public static long prevFor(int hour, int minute, boolean[] days, long upto) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(upto);
        for (int offset = 0; offset <= 8; offset++) {
            Calendar cand = (Calendar) c.clone();
            cand.add(Calendar.DAY_OF_YEAR, -offset);
            if (!days[isoDay(cand)]) continue;
            cand.set(Calendar.HOUR_OF_DAY, hour);
            cand.set(Calendar.MINUTE, minute);
            cand.set(Calendar.SECOND, 0);
            cand.set(Calendar.MILLISECOND, 0);
            if (cand.getTimeInMillis() <= upto) return cand.getTimeInMillis();
        }
        return -1;
    }

    /** Най-скорошният минал прием измежду няколко часа (<= upto). -1 ако няма. */
    public static long prevOccurrence(String timesCsv, String daysCsv, long upto) {
        boolean[] days = parseDays(daysCsv);
        long best = -1;
        for (int[] t : parseTimes(timesCsv)) {
            long p = prevFor(t[0], t[1], days, upto);
            if (p > 0 && p > best) best = p;
        }
        return best;
    }

    public static String timeStr(int hour, int minute) {
        return String.format(Locale.US, "%02d:%02d", hour, minute);
    }

    public static String formatTime(long millis) {
        return new SimpleDateFormat("HH:mm", BG).format(new Date(millis));
    }

    public static String formatDate(long millis) {
        return new SimpleDateFormat("EEE, d MMM yyyy", BG).format(new Date(millis));
    }

    public static String formatDateTime(long millis) {
        return new SimpleDateFormat("d MMM yyyy, HH:mm", BG).format(new Date(millis));
    }

    public static String formatDateTimeShort(long millis) {
        return new SimpleDateFormat("d MMM, HH:mm", BG).format(new Date(millis));
    }

    /** "днес в 14:30", "утре в 08:00" или "12 март, 09:00" */
    public static String humanFuture(long millis) {
        if (millis <= 0) return "";
        Calendar now = Calendar.getInstance();
        Calendar t = Calendar.getInstance();
        t.setTimeInMillis(millis);
        long dayDiff = dayIndex(t) - dayIndex(now);
        if (dayDiff == 0) return "днес в " + formatTime(millis);
        if (dayDiff == 1) return "утре в " + formatTime(millis);
        return new SimpleDateFormat("d MMMM, HH:mm", BG).format(new Date(millis));
    }

    public static String humanPast(long millis) {
        if (millis <= 0) return "";
        Calendar now = Calendar.getInstance();
        Calendar t = Calendar.getInstance();
        t.setTimeInMillis(millis);
        long dayDiff = dayIndex(now) - dayIndex(t);
        if (dayDiff == 0) return "днес в " + formatTime(millis);
        if (dayDiff == 1) return "вчера в " + formatTime(millis);
        return new SimpleDateFormat("d MMMM, HH:mm", BG).format(new Date(millis));
    }

    private static long dayIndex(Calendar c) {
        return c.getTimeInMillis() / 86_400_000L;
    }

    public static String todayLabel() {
        String s = new SimpleDateFormat("EEEE, d MMMM", BG).format(new Date());
        return s.substring(0, 1).toUpperCase(BG) + s.substring(1);
    }
}

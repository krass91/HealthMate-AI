package com.healthmate.ai.ai;

import android.content.Context;

import com.healthmate.ai.data.Appointment;
import com.healthmate.ai.data.Db;
import com.healthmate.ai.data.Intake;
import com.healthmate.ai.data.Medicine;
import com.healthmate.ai.remind.ReminderScheduler;
import com.healthmate.ai.util.ScheduleUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Команден асистент на HealthMate AI.
 *
 * Изпълнява само организационни команди в приложението: записва лекарства и прегледи,
 * показва графици, отбелязва приеми и изтрива записи. НЕ дава медицински съвети,
 * диагнози, обяснения на заболявания или препоръки за лечение.
 */
public final class CommandEngine {

    private static final Locale BG = new Locale("bg", "BG");
    private static final int[] ALL_DAYS = {1, 2, 3, 4, 5, 6, 7};

    private static final String HELP =
            "Здравейте! Аз съм командният асистент на HealthMate AI. Изпълнявам команди в приложението и не давам медицински съвети.\n\n"
                    + "Мога да:\n"
                    + "• запиша лекарство – „Напомни ми за Магнезий 400 мг всеки ден в 09:00“\n"
                    + "• запиша преглед – „Запиши преглед при д-р Петрова утре в 10:30“\n"
                    + "• покажа графика – „Покажи лекарствата ми“, „Покажи прегледите“, „Какво имам днес“\n"
                    + "• отбележа прием – „Отбележи Магнезий като взето“\n"
                    + "• изтрия запис – „Изтрий лекарството Магнезий“\n\n"
                    + "За медицински въпроси се обръщайте към лекар, а при спешност звънете на 112.";

    private static final String FALLBACK =
            "Аз съм команден асистент и не давам медицински съвети, диагнози или препоръки за лечение.\n\n"
                    + "Мога да изпълня команда в приложението, например:\n"
                    + "• „Напомни ми за Магнезий 400 мг всеки ден в 09:00“\n"
                    + "• „Запиши преглед при д-р Петрова утре в 10:30“\n"
                    + "• „Покажи лекарствата ми“\n"
                    + "• „Покажи прегледите“\n"
                    + "• „Изтрий лекарството Магнезий“\n\n"
                    + "За медицински въпроси се обърнете към лекар, а при спешност звънете на 112.";

    private static final Set<String> MED_STOPS = new HashSet<>(Arrays.asList(
            "напомни", "напомняй", "напомняне", "напомняния", "напомнянията", "ми", "за", "да",
            "приемам", "вземам", "пия", "лекарство", "лекарството", "лекарства", "лекарствата",
            "хапче", "хапчета", "таблетка", "таблетки", "капсула", "капсули", "добави", "запиши",
            "запази", "сложи", "постави", "ново", "нова", "моля", "през", "всеки", "всяка",
            "от", "на", "в", "във", "и", "с", "със", "по", "до", "доза", "дозировка", "име",
            "имам", "трябва", "нека", "дай", "направи", "настрой", "си", "го", "я", "слагай",
            "всекидневно", "ежедневно", "през", "ден", "дни", "сутрин", "вечер", "сутринта", "вечерта"));

    private static final Set<String> DELETE_STOPS = new HashSet<>(Arrays.asList(
            "изтрий", "изтрии", "премахни", "махни", "изчисти", "изтриване", "лекарството",
            "лекарство", "лекарствата", "лекарства", "напомнянето", "напомнянията", "напомняне",
            "прегледа", "преглед", "прегледите", "при", "ми", "за", "от", "на", "в", "с", "със",
            "всички", "всичко", "записите", "запис", "днес", "утре", "не", "и", "или"));

    private static final Set<String> MARK_STOPS = new HashSet<>(Arrays.asList(
            "отбележи", "отбелязвам", "отбелязано", "като", "взето", "взета", "взех", "взехме",
            "приех", "приета", "прието", "пропуснах", "пропуснато", "пропусната", "пропускам",
            "лекарството", "лекарство", "лекарствата", "дозата", "на", "за", "ми", "от", "в",
            "днес", "сега", "това", "го", "я", "и", "съм", "не"));

    private CommandEngine() {
    }

    // ---------------------------------------------------------------- вход

    public static String handle(Context ctx, String input) {
        String orig = input == null ? "" : input.trim();
        String low = normalize(orig);
        if (low.isEmpty()) return HELP;

        if (isHelp(low)) return HELP;
        if (isDelete(low)) return handleDelete(ctx, orig);
        if (isList(low)) return handleList(ctx, low);
        if (isMark(low)) return handleMark(ctx, orig);
        if (isAppointment(low)) return handleAppointment(ctx, orig);
        if (isMedicine(low)) return handleMedicine(ctx, orig);
        return FALLBACK;
    }

    private static String normalize(String s) {
        return s.toLowerCase(BG).replace('ѝ', 'и').replaceAll("\\s+", " ").trim();
    }

    private static boolean isHelp(String low) {
        if (low.contains("какво можеш") || low.contains("какво може да") || low.contains("помощ")
                || low.contains("инструкц") || low.contains("как се използва") || low.contains("как да запиша")
                || low.contains("как да добавя")) {
            return true;
        }
        return low.matches("^(здравей|здравейте|здрасти|хей|добър ден|добро утро|добър вечер|help|start|начало)(\\s+[а-яa-z]+)?[!.]?$");
    }

    private static boolean isDelete(String low) {
        return low.contains("изтрий") || low.contains("изтрии") || low.contains("премахни")
                || low.contains("махни") || low.contains("изчисти") || low.contains("изтриване");
    }

    private static boolean isList(String low) {
        if (low.contains("дневник") || low.contains("история")) return true;
        boolean listVerb = low.contains("покажи") || low.contains("покажи ми") || low.contains("какви")
                || low.contains("какво имам") || low.contains("списък") || low.contains("изведи")
                || low.contains("график") || low.contains("програма") || low.contains("напомнянията");
        return listVerb;
    }

    private static boolean isMark(String low) {
        return low.contains("отбележи") || low.contains("отбелязвам") || low.contains("взето")
                || low.contains("взех") || low.contains("приех") || low.contains("пропуснах")
                || low.contains("пропуснато") || low.contains("пропускам");
    }

    private static boolean isAppointment(String low) {
        return low.contains("преглед") || low.contains("при д-р") || low.contains("при доктор")
                || low.contains("при лекар") || low.contains("час при") || low.contains("посещение при");
    }

    private static boolean isMedicine(String low) {
        for (String k : new String[]{"напомни", "напомняне", "напомняй", "лекарств", "хапче", "хапчета",
                "таблетк", "капсул", "сироп", "капки", "инжекц", "приемам", "вземам"}) {
            if (low.contains(k)) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- помощни

    /** Маркира изрязани части от текста (час, дата, доза, дни), за да остане само името. */
    private static class Cut {
        final String orig;
        final String low;
        final boolean[] cut;

        Cut(String orig) {
            this.orig = orig;
            this.low = normalize(orig);
            this.cut = new boolean[low.length()];
        }

        boolean free(int s, int e) {
            for (int i = Math.max(0, s); i < Math.min(e, cut.length); i++) {
                if (cut[i]) return false;
            }
            return true;
        }

        void mark(int s, int e) {
            for (int i = Math.max(0, s); i < Math.min(e, cut.length); i++) cut[i] = true;
        }

        String residual() {
            StringBuilder sb = new StringBuilder();
            int n = Math.min(orig.length(), cut.length);
            for (int i = 0; i < n; i++) {
                if (!cut[i]) sb.append(orig.charAt(i));
            }
            return sb.toString();
        }
    }

    private static String stripPunct(String token) {
        return token.replaceAll("^[.,:;!?()\\[\\]{}„“”«»\"'\\-–—]+", "")
                .replaceAll("[.,:;!?()\\[\\]{}„“”«»\"'\\-–—]+$", "")
                .trim();
    }

    private static String cleanName(String residual, Set<String> stops) {
        StringBuilder sb = new StringBuilder();
        for (String tok : residual.split("\\s+")) {
            String core = stripPunct(tok);
            if (core.isEmpty()) continue;
            if (stops.contains(core.toLowerCase(BG))) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(core);
        }
        String res = sb.toString().trim();
        if (res.length() > 1) {
            res = Character.toUpperCase(res.charAt(0)) + res.substring(1);
        }
        return res;
    }

    private static void addTime(List<int[]> times, int h, int m) {
        h = ((h % 24) + 24) % 24;
        for (int[] t : times) if (t[0] == h && t[1] == m) return;
        times.add(new int[]{h, m});
    }

    private static String timesCsv(List<int[]> times) {
        List<int[]> sorted = new ArrayList<>(times);
        sorted.sort((a, b) -> a[0] != b[0] ? a[0] - b[0] : a[1] - b[1]);
        return ScheduleUtil.timesToCsv(sorted);
    }

    private static String timesText(List<int[]> times) {
        StringBuilder sb = new StringBuilder();
        for (int[] t : times) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(ScheduleUtil.timeStr(t[0], t[1]));
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------- извличане на час / дни / доза

    private static List<int[]> extractTimes(Cut c, String low) {
        List<int[]> times = new ArrayList<>();

        // "на всеки 8 часа"
        Matcher iv = Pattern.compile("(?:на\\s+)?всеки\\s+(\\d{1,2})\\s*(?:час(?:а|ове)?|ч)(?!\\p{L})").matcher(low);
        if (iv.find() && c.free(iv.start(), iv.end())) {
            int step = safeInt(iv.group(1), 0);
            if (step >= 2 && step <= 12) {
                for (int i = 0; i < 12; i++) {
                    int h = (8 + i * step) % 24;
                    addTime(times, h, 0);
                    if ((i + 1) * step >= 24) break;
                }
                c.mark(iv.start(), iv.end());
            }
        }

        // времеви изрази с думи
        Object[][] words = {
                {"(?:вечер(?:та)?\\s+)?(?:преди|за)\\s+(?:сън|лягане)(?![\\p{L}])", 21, 0},
                {"(?:рано\\s+)?сутрин(?:та)?(?![\\p{L}])|на\\s+сутринта(?![\\p{L}])", 8, 0},
                {"преди\\s+обяд(?![\\p{L}])|предиобяд(?![\\p{L}])", 10, 0},
                {"след\\s+обяд(?![\\p{L}])|следобед(?![\\p{L}])", 14, 0},
                {"(?:по|на)\\s+обяд(?![\\p{L}])|(?<![\\p{L}])обяд(?![\\p{L}])", 13, 0},
                {"надвечер(?![\\p{L}])", 18, 0},
                {"вечер(?:та)?(?![\\p{L}])", 20, 0},
        };
        for (Object[] w : words) {
            Matcher m = Pattern.compile((String) w[0]).matcher(low);
            while (m.find()) {
                if (c.free(m.start(), m.end())) {
                    addTime(times, (Integer) w[1], (Integer) w[2]);
                    c.mark(m.start(), m.end());
                }
            }
        }

        // "08:00", "8.30"
        Matcher tm = Pattern.compile("(?<!\\d)(\\d{1,2})[:.](\\d{2})(?!\\d)").matcher(low);
        while (tm.find()) {
            if (!c.free(tm.start(), tm.end())) continue;
            int h = safeInt(tm.group(1), -1);
            int m = safeInt(tm.group(2), -1);
            if (h >= 0 && h <= 24 && m >= 0 && m < 60) {
                addTime(times, h, m);
                c.mark(tm.start(), tm.end());
            }
        }

        // "в 8 часа", "8 ч."
        Matcher hm = Pattern.compile("(?<!\\d)(\\d{1,2})\\s*(?:ч(?:ас(?:а|ът|ове)?)?|h)(?![\\p{L}\\d])").matcher(low);
        while (hm.find()) {
            if (!c.free(hm.start(1), hm.end(1))) continue;
            int h = safeInt(hm.group(1), -1);
            if (h >= 0 && h <= 24) {
                addTime(times, h, 0);
                c.mark(hm.start(), hm.end());
            }
        }
        return times;
    }

    private static String extractDays(Cut c, String low) {
        boolean[] d = new boolean[8];
        boolean found = false;

        Matcher m = Pattern.compile("(?:през\\s+)?(?:всеки\\s+ден|всекидневно|ежедневно|дневно)").matcher(low);
        while (m.find()) {
            if (c.free(m.start(), m.end())) {
                for (int i = 1; i <= 7; i++) d[i] = true;
                found = true;
                c.mark(m.start(), m.end());
            }
        }
        m = Pattern.compile("(?:през\\s+)?(?:работни(?:те)?\\s+дни|делници|делник|делнични\\s+дни)").matcher(low);
        while (m.find()) {
            if (c.free(m.start(), m.end())) {
                for (int i = 1; i <= 5; i++) d[i] = true;
                found = true;
                c.mark(m.start(), m.end());
            }
        }
        m = Pattern.compile("(?:през\\s+)?(?:почивни(?:те)?\\s+дни|уикенд(?:а|ът)?|събота\\s+и\\s+неделя)").matcher(low);
        while (m.find()) {
            if (c.free(m.start(), m.end())) {
                d[6] = true;
                d[7] = true;
                found = true;
                c.mark(m.start(), m.end());
            }
        }
        Pattern dayNames = Pattern.compile(
                "(?<![\\p{L}])(понеделник|понеделници|пн|вторник|вторници|вт|сряда|сряди|ср|четвъртък|четвъртъци|четвъртак|чт|петък|петъци|пт|събота|съботи|сб|неделя|недели|нд)(?![\\p{L}])");
        Matcher dm = dayNames.matcher(low);
        while (dm.find()) {
            if (!c.free(dm.start(), dm.end())) continue;
            int day = dayFromWord(dm.group(1));
            if (day > 0) {
                d[day] = true;
                found = true;
                c.mark(dm.start(), dm.end());
            }
        }
        if (!found) return "1,2,3,4,5,6,7";
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 7; i++) {
            if (d[i]) {
                if (sb.length() > 0) sb.append(',');
                sb.append(i);
            }
        }
        return sb.toString();
    }

    private static int dayFromWord(String w) {
        switch (w) {
            case "понеделник":
            case "понеделници":
            case "пн":
                return 1;
            case "вторник":
            case "вторници":
            case "вт":
                return 2;
            case "сряда":
            case "сряди":
            case "ср":
                return 3;
            case "четвъртък":
            case "четвъртъци":
            case "четвъртак":
            case "чт":
                return 4;
            case "петък":
            case "петъци":
            case "пт":
                return 5;
            case "събота":
            case "съботи":
            case "сб":
                return 6;
            case "неделя":
            case "недели":
            case "нд":
                return 7;
            default:
                return 0;
        }
    }

    private static String extractDose(Cut c, String low) {
        Pattern dp = Pattern.compile(
                "(?<![\\p{L}\\d])(?:\\d+(?:[.,]\\d+)?\\s*(?:мг|mg|мкг|mcg|мл|ml|iu|иу|ед\\.?|единиц(?:а|и)?|%|g|г)"
                        + "|\\d+\\s*(?:таблетк(?:а|и)?|капсул(?:а|и)?|капк(?:а|и)?|капки|лъжичк(?:а|и)?|спрей|инжекц(?:ия|ии)?|дози?))(?![\\p{L}])");
        Matcher m = dp.matcher(low);
        List<int[]> spans = new ArrayList<>();
        while (m.find()) {
            if (c.free(m.start(), m.end())) spans.add(new int[]{m.start(), m.end()});
        }
        if (spans.isEmpty()) return "";
        // слепва всички фрагменти като "1 таблетка" + "500 мг" и ги изключва от името
        StringBuilder sb = new StringBuilder();
        for (int[] sp : spans) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(c.orig, sp[0], sp[1]);
            c.mark(sp[0], sp[1]);
        }
        return sb.toString().replaceAll("\\s+", " ").trim();
    }

    private static int safeInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    // ---------------------------------------------------------------- лекарство

    private static String handleMedicine(Context ctx, String orig) {
        Cut c = new Cut(orig);
        String low = c.low;

        List<int[]> times = extractTimes(c, low);
        String daysCsv = extractDays(c, low);
        String dose = extractDose(c, low);
        String name = cleanName(c.residual(), MED_STOPS);

        if (name.length() < 2) {
            return "Не разбрах името на лекарството. Напишете например: „Напомни ми за Магнезий 400 мг всеки ден в 09:00“.";
        }
        if (times.isEmpty()) {
            return "Не открих час за прием на „" + name + "“. Добавете час, например: „Напомни ми за " + name
                    + (dose.isEmpty() ? "" : " " + dose) + " всеки ден в 09:00“.";
        }

        String timesCsv = timesCsv(times);
        Db db = Db.get(ctx);
        Medicine existing = null;
        for (Medicine m : db.getMedicines(false)) {
            if (m.name.equalsIgnoreCase(name)) {
                existing = m;
                break;
            }
        }

        Medicine m = existing != null ? existing : new Medicine();
        m.name = name;
        if (!dose.isEmpty() || existing == null) m.dose = dose;
        m.times = timesCsv;
        m.days = daysCsv;
        m.active = true;
        long id = db.saveMedicine(m);
        m.id = id;
        ReminderScheduler.scheduleMedicine(ctx, m);

        long next = ScheduleUtil.nextOccurrence(m.times, m.days, System.currentTimeMillis());
        StringBuilder sb = new StringBuilder();
        sb.append(existing != null ? "Обнових лекарството:\n" : "Готово. Записах лекарство:\n");
        sb.append("• Име: ").append(m.name).append('\n');
        sb.append("• Доза: ").append(m.dose.isEmpty() ? "не е указана" : m.dose).append('\n');
        sb.append("• Часове: ").append(timesText(times)).append('\n');
        sb.append("• Дни: ").append(ScheduleUtil.daysLabel(daysCsv)).append('\n');
        if (next > 0) sb.append("• Следващо напомняне: ").append(ScheduleUtil.humanFuture(next));
        return sb.toString();
    }

    // ---------------------------------------------------------------- преглед

    private static String handleAppointment(Context ctx, String orig) {
        Cut c = new Cut(orig);
        String low = c.low;
        Calendar now = Calendar.getInstance();

        Calendar date = extractDate(c, low, now);
        boolean explicitDate = date != null;
        if (date == null) {
            date = (Calendar) now.clone();
            date.add(Calendar.DAY_OF_YEAR, 1);
            date.set(Calendar.HOUR_OF_DAY, 0);
            date.set(Calendar.MINUTE, 0);
            date.set(Calendar.SECOND, 0);
            date.set(Calendar.MILLISECOND, 0);
        }

        List<int[]> times = extractTimes(c, low);
        int hour = times.isEmpty() ? 9 : times.get(0)[0];
        int minute = times.isEmpty() ? 0 : times.get(0)[1];
        date.set(Calendar.HOUR_OF_DAY, hour);
        date.set(Calendar.MINUTE, minute);
        date.set(Calendar.SECOND, 0);
        date.set(Calendar.MILLISECOND, 0);

        if (date.getTimeInMillis() <= now.getTimeInMillis()) {
            if (explicitDate) {
                return "Посочените дата и час са в миналото. Напишете бъдеща дата, например: „Запиши преглед при д-р Петрова утре в 10:30“.";
            }
            date.add(Calendar.DAY_OF_YEAR, 1);
        }

        String doctor = extractDoctor(c);
        if (doctor.isEmpty()) {
            return "Не разбрах при кого е прегледът. Напишете например: „Запиши преглед при д-р Петрова утре в 10:30“.";
        }
        String place = extractPlace(c);
        String notes = extractNotes(orig);

        Appointment a = new Appointment();
        a.doctor = doctor;
        a.place = place;
        a.notes = notes;
        a.datetime = date.getTimeInMillis();
        long id = Db.get(ctx).saveAppointment(a);
        a.id = id;
        ReminderScheduler.scheduleAppointment(ctx, a);

        StringBuilder sb = new StringBuilder("Готово. Записах преглед:\n");
        sb.append("• Лекар: ").append(a.doctor).append('\n');
        sb.append("• Дата и час: ").append(ScheduleUtil.formatDate(a.datetime))
                .append(", ").append(ScheduleUtil.formatTime(a.datetime)).append('\n');
        if (!a.place.isEmpty()) sb.append("• Място: ").append(a.place).append('\n');
        if (!a.notes.isEmpty()) sb.append("• Бележка: ").append(a.notes).append('\n');
        sb.append("• Напомняне: 1 ден и 1 час преди прегледа");
        return sb.toString();
    }

    private static Calendar extractDate(Cut c, String low, Calendar now) {
        Calendar d = (Calendar) now.clone();
        d.set(Calendar.HOUR_OF_DAY, 0);
        d.set(Calendar.MINUTE, 0);
        d.set(Calendar.SECOND, 0);
        d.set(Calendar.MILLISECOND, 0);

        // днес / утре / вдругиден
        Object[][] rel = {
                {"(?:^|\\s)днес(?![\\p{L}])", 0},
                {"(?:^|\\s)утре(?![\\p{L}])", 1},
                {"(?:^|\\s)(?:вдругиден|в\\s+други\\s+ден|завдругиден)(?![\\p{L}])", 2},
        };
        for (Object[] r : rel) {
            Matcher m = Pattern.compile((String) r[0]).matcher(low);
            if (m.find()) {
                int s = m.group().trim().isEmpty() ? m.start() : m.start();
                int start = m.start();
                while (start < m.end() && !Character.isLetter(low.charAt(start))) start++;
                if (!c.free(start, m.end())) continue;
                d.add(Calendar.DAY_OF_YEAR, (Integer) r[1]);
                c.mark(start, m.end());
                return d;
            }
        }

        // след N дни / седмици
        Matcher m = Pattern.compile("след\\s+(\\d{1,2})\\s*(ден|дни|дена|седмиц(?:а|и|я)?)").matcher(low);
        if (m.find() && c.free(m.start(), m.end())) {
            int n = safeInt(m.group(1), 1);
            if (m.group(2).startsWith("седмиц")) d.add(Calendar.DAY_OF_YEAR, 7 * n);
            else d.add(Calendar.DAY_OF_YEAR, n);
            c.mark(m.start(), m.end());
            return d;
        }

        // дата "15.03" / "15/03/2027"
        Matcher dm = Pattern.compile("(?:^|\\s)(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{2,4}))?(?![\\d])").matcher(low);
        if (dm.find()) {
            int start = dm.start(1);
            if (c.free(start, dm.end())) {
                int day = safeInt(dm.group(1), -1);
                int month = safeInt(dm.group(2), -1);
                if (day >= 1 && day <= 31 && month >= 1 && month <= 12) {
                    int year = dm.group(3) != null ? safeInt(dm.group(3), now.get(Calendar.YEAR)) : now.get(Calendar.YEAR);
                    if (year < 100) year += 2000;
                    d.set(year, month - 1, day);
                    if (dm.group(3) == null && d.before(now)) d.add(Calendar.YEAR, 1);
                    // некоректни дати (31.02) се нормализират от Calendar – проверяваме
                    if (d.get(Calendar.DAY_OF_MONTH) != day || d.get(Calendar.MONTH) != month - 1) return null;
                    c.mark(start, dm.end());
                    return d;
                }
            }
        }

        // "15 март"
        String[] months = {"януари", "февруари", "март", "април", "май", "юни", "юли", "август",
                "септември", "октомври", "ноември", "декември"};
        Matcher mm = Pattern.compile("(\\d{1,2})\\s+(" + String.join("|", months) + ")(?:\\s+(\\d{4}))?").matcher(low);
        if (mm.find() && c.free(mm.start(), mm.end())) {
            int day = safeInt(mm.group(1), -1);
            int month = Arrays.asList(months).indexOf(mm.group(2));
            int year = mm.group(3) != null ? safeInt(mm.group(3), now.get(Calendar.YEAR)) : now.get(Calendar.YEAR);
            if (day >= 1 && day <= 31 && month >= 0) {
                d.set(year, month, day);
                if (mm.group(3) == null && d.before(now)) d.add(Calendar.YEAR, 1);
                if (d.get(Calendar.DAY_OF_MONTH) != day) return null;
                c.mark(mm.start(), mm.end());
                return d;
            }
        }

        // "в понеделник"
        Pattern dayNames = Pattern.compile(
                "(?<![\\p{L}])(понеделник|пн|вторник|вт|сряда|ср|четвъртък|четвъртак|чт|петък|пт|събота|сб|неделя|нд)(?![\\p{L}])");
        Matcher wd = dayNames.matcher(low);
        if (wd.find() && c.free(wd.start(), wd.end())) {
            int target = dayFromWord(wd.group(1));
            if (wd.group(1).equals("вторник")) target = 2;
            if (wd.group(1).equals("четвъртък") || wd.group(1).equals("четвъртак")) target = 4;
            if (wd.group(1).equals("петък")) target = 5;
            if (wd.group(1).equals("събота")) target = 6;
            if (wd.group(1).equals("неделя")) target = 7;
            if (target > 0) {
                int todayIso = isoDay(now);
                int delta = (target - todayIso + 7) % 7;
                if (delta == 0) delta = 7;
                d.add(Calendar.DAY_OF_YEAR, delta);
                c.mark(wd.start(), wd.end());
                return d;
            }
        }
        return null;
    }

    private static int isoDay(Calendar c) {
        return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1;
    }

    private static String extractDoctor(Cut c) {
        String low = c.low;
        Pattern p = Pattern.compile(
                "(?:^|\\s)при\\s+((?:д-р\\.?|доктор|проф\\.?|доц\\.?)?\\s*[\\p{L}][\\p{L}\\-.]*(?:\\s+[\\p{L}][\\p{L}\\-.]*){0,3}?)(?=\\s+(?:в|във|на|утре|днес|вдругиден|след|за|от|към|около|и)\\s|\\s*\\d|[,.!?;]|$)");
        Matcher m = p.matcher(low);
        if (m.find()) {
            String d = c.orig.substring(m.start(1), m.end(1)).trim().replaceAll("\\s+", " ");
            if (d.length() >= 2) return d;
        }
        // резерва: всичко след "при " до спираща дума
        int i = low.indexOf(" при ");
        if (i >= 0) {
            int end = low.length();
            for (String stop : new String[]{" утре", " днес", " вдругиден", " след ", " на ", " в ", " от ", " за "}) {
                int j = low.indexOf(stop, i + 5);
                if (j > 0 && j < end) end = j;
            }
            String rest = c.orig.substring(i + 5, end).replaceAll("[,.!?;].*$", "").trim();
            if (rest.length() >= 2) return rest;
        }
        return "";
    }

    private static String extractPlace(Cut c) {
        Pattern p = Pattern.compile(
                "(?:^|\\s)(?:в|във)\\s+((?:дкц|мбал|мбу|мц|болница|поликлиника|кабинет|медицински\\s+център|амбулатория|ул\\.|бул\\.|жк|кв\\.|адрес)[^,.;]*?)(?=\\s+(?:на|утре|днес|вдругиден|след|от)\\b|\\s+\\d{1,2}[:.]\\d{2}|\\s+\\d{1,2}[./]\\d|[,.!?;]|$)");
        Matcher m = p.matcher(c.low);
        if (m.find()) {
            return c.orig.substring(m.start(1), m.end(1)).trim().replaceAll("\\s+", " ");
        }
        return "";
    }

    private static String extractNotes(String orig) {
        Matcher m = Pattern.compile("(?:бележка|бележки|записка)\\s*[:\\-]?\\s*(.+)$",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(orig.trim());
        if (m.find()) return m.group(1).trim();
        return "";
    }

    // ---------------------------------------------------------------- списъци

    private static String handleList(Context ctx, String low) {
        Db db = Db.get(ctx);
        if (low.contains("дневник") || low.contains("история") || (low.contains("приеми") && low.contains("покажи"))) {
            return listIntakes(db);
        }
        if (low.contains("преглед") || low.contains("посещени")) {
            return listAppointments(db);
        }
        if (low.contains("днес") || low.contains("днешн") || low.contains("какво имам")) {
            return listToday(ctx, db);
        }
        if (low.contains("лекарств") || low.contains("хапче") || low.contains("таблетк")
                || low.contains("напомняния") || low.contains("график") || low.contains("програма")) {
            return listMedicines(db);
        }
        return listToday(ctx, db);
    }

    private static String listMedicines(Db db) {
        List<Medicine> list = db.getMedicines(false);
        if (list.isEmpty()) {
            return "Нямате записани лекарства. Кажете например: „Напомни ми за Магнезий 400 мг всеки ден в 09:00“.";
        }
        StringBuilder sb = new StringBuilder("Вашите лекарства:\n");
        long now = System.currentTimeMillis();
        for (Medicine m : list) {
            sb.append("• ").append(m.name);
            if (!m.dose.isEmpty()) sb.append(" — ").append(m.dose);
            sb.append(" · ").append(m.times.replace(",", ", ").replace(":", ":"));
            sb.append(" · ").append(ScheduleUtil.daysLabel(m.days));
            if (!m.active) {
                sb.append(" · (на пауза)");
            } else {
                long next = ScheduleUtil.nextOccurrence(m.times, m.days, now);
                if (next > 0) sb.append(" · следващ: ").append(ScheduleUtil.humanFuture(next));
            }
            sb.append('\n');
        }
        return sb.toString().trim();
    }

    private static String listAppointments(Db db) {
        List<Appointment> all = db.getAppointments();
        if (all.isEmpty()) {
            return "Нямате записани прегледи. Кажете например: „Запиши преглед при д-р Петрова утре в 10:30“.";
        }
        long now = System.currentTimeMillis();
        StringBuilder up = new StringBuilder();
        StringBuilder past = new StringBuilder();
        for (Appointment a : all) {
            String line = "• " + ScheduleUtil.formatDate(a.datetime) + ", " + ScheduleUtil.formatTime(a.datetime)
                    + " — " + (a.doctor.isEmpty() ? "преглед" : a.doctor)
                    + (a.place.isEmpty() ? "" : " (" + a.place + ")");
            if (a.datetime > now) up.append(line).append('\n');
            else past.insert(0, line + "\n");
        }
        StringBuilder sb = new StringBuilder();
        if (up.length() > 0) sb.append("Предстоящи прегледи:\n").append(up);
        if (past.length() > 0) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("Минали прегледи:\n").append(past);
        }
        return sb.toString().trim();
    }

    private static String listToday(Context ctx, Db db) {
        Calendar now = Calendar.getInstance();
        int today = isoDay(now);
        int y = now.get(Calendar.YEAR), mo = now.get(Calendar.MONTH), da = now.get(Calendar.DAY_OF_MONTH);

        List<String> items = new ArrayList<>();
        for (Medicine m : db.getMedicines(true)) {
            boolean[] days = ScheduleUtil.parseDays(m.days);
            if (!days[today]) continue;
            for (int[] t : ScheduleUtil.parseTimes(m.times)) {
                items.add(String.format(Locale.US, "%02d:%02d", t[0], t[1]) + " — " + m.name
                        + (m.dose.isEmpty() ? "" : " (" + m.dose + ")"));
            }
        }
        for (Appointment a : db.getAppointments()) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(a.datetime);
            if (c.get(Calendar.YEAR) == y && c.get(Calendar.MONTH) == mo && c.get(Calendar.DAY_OF_MONTH) == da) {
                items.add(ScheduleUtil.formatTime(a.datetime) + " — Преглед: " + a.doctor
                        + (a.place.isEmpty() ? "" : " (" + a.place + ")"));
            }
        }
        if (items.isEmpty()) {
            return "Днес нямате планирани приеми на лекарства или прегледи.";
        }
        items.sort(String::compareTo);
        StringBuilder sb = new StringBuilder("Днес (").append(ScheduleUtil.todayLabel()).append("):\n");
        for (String s : items) sb.append("• ").append(s).append('\n');
        return sb.toString().trim();
    }

    private static String listIntakes(Db db) {
        List<Intake> list = db.getIntakes(10);
        if (list.isEmpty()) {
            return "Дневникът е празен. Отбелязвайте прием с „Отбележи Магнезий като взето“ или от нотификацията.";
        }
        StringBuilder sb = new StringBuilder("Последни отбелязани приеми:\n");
        for (Intake i : list) {
            sb.append("• ").append(ScheduleUtil.humanPast(i.ts)).append(" — ").append(i.medName)
                    .append(": ").append("taken".equals(i.status) ? "Взето" : "Пропуснато").append('\n');
        }
        return sb.toString().trim();
    }

    // ---------------------------------------------------------------- отбелязване на прием

    private static String handleMark(Context ctx, String orig) {
        Cut c = new Cut(orig);
        String low = c.low;
        boolean skipped = low.contains("пропусн");
        // премахваме и думите за време, ако са попаднали
        extractTimes(c, low);
        String name = cleanName(c.residual(), MARK_STOPS);
        if (name.length() < 2) {
            return "Не разбрах кое лекарство да отбележа. Напишете например: „Отбележи Магнезий като взето“.";
        }
        List<Medicine> matches = new ArrayList<>();
        for (Medicine m : Db.get(ctx).getMedicines(false)) {
            if (m.name.toLowerCase(BG).contains(name.toLowerCase(BG))
                    || name.toLowerCase(BG).contains(m.name.toLowerCase(BG))) {
                matches.add(m);
            }
        }
        if (matches.isEmpty()) {
            return "Не намерих лекарство „" + name + "“ в списъка. Напишете „Покажи лекарствата ми“, за да видите имената.";
        }
        if (matches.size() > 1) {
            StringBuilder sb = new StringBuilder("Намерих повече от едно лекарство. Уточнете името:\n");
            for (Medicine m : matches) sb.append("• ").append(m.name).append('\n');
            return sb.toString().trim();
        }
        Medicine m = matches.get(0);
        Db.get(ctx).logIntake(m.id, m.name, skipped ? "skipped" : "taken", System.currentTimeMillis());
        return "Отбелязах: " + m.name + " – " + (skipped ? "Пропуснато" : "Взето") + " (" + ScheduleUtil.formatTime(System.currentTimeMillis()) + ").";
    }

    // ---------------------------------------------------------------- изтриване

    private static String handleDelete(Context ctx, String orig) {
        Cut c = new Cut(orig);
        String low = c.low;
        String name = cleanName(c.residual(), DELETE_STOPS);
        Db db = Db.get(ctx);

        boolean aboutAppt = low.contains("преглед") || low.contains("посещени");
        if (aboutAppt) {
            List<Appointment> all = db.getAppointments();
            List<Appointment> matches = new ArrayList<>();
            for (Appointment a : all) {
                if (name.isEmpty() || a.doctor.toLowerCase(BG).contains(name.toLowerCase(BG))
                        || name.toLowerCase(BG).contains(a.doctor.toLowerCase(BG))) {
                    matches.add(a);
                }
            }
            if (matches.isEmpty()) {
                return name.isEmpty() ? "Нямате записани прегледи за изтриване."
                        : "Не намерих преглед при „" + name + "“. Напишете „Покажи прегледите“, за да видите списъка.";
            }
            if (matches.size() > 1) {
                StringBuilder sb = new StringBuilder("Намерих повече от един преглед. Уточнете лекаря:\n");
                for (Appointment a : matches) {
                    sb.append("• ").append(a.doctor).append(" — ")
                            .append(ScheduleUtil.formatDateTime(a.datetime)).append('\n');
                }
                return sb.toString().trim();
            }
            Appointment a = matches.get(0);
            ReminderScheduler.cancelAppointment(ctx, a.id);
            db.deleteAppointment(a.id);
            return "Изтрих прегледа при „" + a.doctor + "“ (" + ScheduleUtil.formatDateTime(a.datetime) + ").";
        }

        List<Medicine> all = db.getMedicines(false);
        List<Medicine> matches = new ArrayList<>();
        for (Medicine m : all) {
            if (name.isEmpty() || m.name.toLowerCase(BG).contains(name.toLowerCase(BG))
                    || name.toLowerCase(BG).contains(m.name.toLowerCase(BG))) {
                matches.add(m);
            }
        }
        if (matches.isEmpty()) {
            return name.isEmpty() ? "Нямате записани лекарства за изтриване."
                    : "Не намерих лекарство „" + name + "“. Напишете „Покажи лекарствата ми“, за да видите списъка.";
        }
        if (matches.size() > 1) {
            StringBuilder sb = new StringBuilder("Намерих повече от едно лекарство. Уточнете името:\n");
            for (Medicine m : matches) sb.append("• ").append(m.name).append('\n');
            return sb.toString().trim();
        }
        Medicine m = matches.get(0);
        ReminderScheduler.cancelMedicine(ctx, m.id);
        db.deleteMedicine(m.id);
        return "Изтрих лекарството „" + m.name + "“ и неговите напомняния.";
    }
}

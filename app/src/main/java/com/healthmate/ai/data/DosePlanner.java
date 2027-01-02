package com.healthmate.ai.data;

import com.healthmate.ai.util.ScheduleUtil;

import java.util.List;

/**
 * Изчислява състоянието на лентата „прием на лекарство“ на началния екран.
 *
 * Активен прием = предстои или е настъпил и още не е отбелязан (взето/пропуснато).
 * Неактивен прием = отбелязан е; лентата остава неактивна до следващото напомняне,
 * което се връща автоматично, щом настъпи часът на следващия прием.
 */
public final class DosePlanner {

    public static class Entry {
        public Medicine medicine;
        /** Планираният час на приема, за който се отнася лентата. */
        public long occurrence;
        /** Следващ прием (след отбелязания), ако лентата е неактивна. */
        public long nextOccurrence;
        /** true = чака действие (бутон „Взето“), false = отбелязан (неактивна лента). */
        public boolean active;
        /** true = часът на приема вече е настъпил. */
        public boolean due;
        /** "taken" или "skipped" при неактивна лента. */
        public String markedStatus = "";
        /** Кога е направено отбелязването. */
        public long markedAt;
    }

    public static class Snapshot {
        /** Записът, който да се покаже в лентата (null, ако няма активни лекарства). */
        public Entry shown;
        /** Колко приема чакат отбелязване. */
        public int activeCount;
    }

    /** Източник на отбелязванията (в приложението – Db.getIntakeFor). */
    public interface Records {
        Intake find(long medId, long scheduled);
    }

    private DosePlanner() {
    }

    public static Snapshot compute(List<Medicine> meds, Records records, long now) {
        Snapshot snap = new Snapshot();
        Entry bestActive = null;
        Entry bestInactive = null;
        long bestInactiveKey = Long.MAX_VALUE;

        for (Medicine m : meds) {
            Entry e = forMedicine(records, m, now);
            if (e == null) continue;
            if (e.active) {
                snap.activeCount++;
                if (bestActive == null || e.occurrence < bestActive.occurrence) {
                    bestActive = e;
                }
            } else {
                long key = e.nextOccurrence > 0 ? e.nextOccurrence : Long.MAX_VALUE;
                if (bestInactive == null || key < bestInactiveKey) {
                    bestInactive = e;
                    bestInactiveKey = key;
                }
            }
        }
        snap.shown = bestActive != null ? bestActive : bestInactive;
        return snap;
    }

    private static Entry forMedicine(Records records, Medicine m, long now) {
        long prev = ScheduleUtil.prevOccurrence(m.times, m.days, now);
        long next = ScheduleUtil.nextOccurrence(m.times, m.days, now);

        Intake recNext = next > 0 ? records.find(m.id, next) : null;
        Intake recPrev = prev > 0 ? records.find(m.id, prev) : null;

        Entry e = new Entry();
        e.medicine = m;

        if (recNext != null) {
            // Приемът е отбелязан предварително – лентата е неактивна до следващия след него.
            e.active = false;
            e.occurrence = next;
            e.markedStatus = recNext.status;
            e.markedAt = recNext.ts;
            e.nextOccurrence = ScheduleUtil.nextOccurrence(m.times, m.days, next);
            return e;
        }
        if (recPrev != null) {
            // Последният настъпил прием е отбелязан – лентата е неактивна до следващия.
            e.active = false;
            e.occurrence = prev;
            e.markedStatus = recPrev.status;
            e.markedAt = recPrev.ts;
            e.nextOccurrence = next;
            return e;
        }

        // Няма отбелязване – избираме най-близкия по време прием (настъпил или предстоящ).
        e.active = true;
        if (prev > 0 && next > 0) {
            if (now - prev <= next - now) {
                e.occurrence = prev;
                e.due = true;
            } else {
                e.occurrence = next;
                e.due = false;
            }
        } else if (prev > 0) {
            e.occurrence = prev;
            e.due = true;
        } else if (next > 0) {
            e.occurrence = next;
            e.due = false;
        } else {
            return null;
        }
        e.nextOccurrence = next;
        return e;
    }
}

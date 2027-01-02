package com.healthmate.ai.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.healthmate.ai.Crypto;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Локална SQLite база. Чувствителните текстови полета (лекарства, лекари, бележки)
 * се записват шифрирани с AES-GCM (вж. Crypto).
 */
public final class Db extends SQLiteOpenHelper {

    private static final String NAME = "healthmate.db";
    private static final int VERSION = 1;

    private static Db instance;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private Db(Context c) {
        super(c, NAME, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE medicines(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT, dose TEXT, times TEXT, days TEXT, notes TEXT," +
                "active INTEGER DEFAULT 1, created INTEGER)");
        db.execSQL("CREATE TABLE intakes(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "med_id INTEGER, med_name TEXT, status TEXT, scheduled INTEGER, ts INTEGER)");
        db.execSQL("CREATE TABLE appointments(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "doctor TEXT, place TEXT, notes TEXT, dt INTEGER)");
        db.execSQL("CREATE INDEX idx_intakes_ts ON intakes(ts)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Бъдещи миграции.
    }

    // ---------------- Лекарства ----------------

    public long saveMedicine(Medicine m) {
        ContentValues v = new ContentValues();
        v.put("name", Crypto.enc(m.name));
        v.put("dose", Crypto.enc(m.dose));
        v.put("times", m.times);
        v.put("days", m.days);
        v.put("notes", Crypto.enc(m.notes));
        v.put("active", m.active ? 1 : 0);
        v.put("created", m.created);
        SQLiteDatabase db = getWritableDatabase();
        if (m.id > 0) {
            db.update("medicines", v, "id=?", new String[]{String.valueOf(m.id)});
            return m.id;
        }
        return db.insert("medicines", null, v);
    }

    public void deleteMedicine(long id) {
        getWritableDatabase().delete("medicines", "id=?", new String[]{String.valueOf(id)});
    }

    public void setMedicineActive(long id, boolean active) {
        ContentValues v = new ContentValues();
        v.put("active", active ? 1 : 0);
        getWritableDatabase().update("medicines", v, "id=?", new String[]{String.valueOf(id)});
    }

    public Medicine getMedicine(long id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM medicines WHERE id=?", new String[]{String.valueOf(id)})) {
            if (c.moveToFirst()) return readMedicine(c);
        }
        return null;
    }

    public List<Medicine> getMedicines(boolean activeOnly) {
        List<Medicine> out = new ArrayList<>();
        String sql = "SELECT * FROM medicines" + (activeOnly ? " WHERE active=1" : "") + " ORDER BY active DESC, id DESC";
        try (Cursor c = getReadableDatabase().rawQuery(sql, null)) {
            while (c.moveToNext()) out.add(readMedicine(c));
        }
        return out;
    }

    private Medicine readMedicine(Cursor c) {
        Medicine m = new Medicine();
        m.id = c.getLong(c.getColumnIndexOrThrow("id"));
        m.name = Crypto.dec(c.getString(c.getColumnIndexOrThrow("name")));
        m.dose = Crypto.dec(c.getString(c.getColumnIndexOrThrow("dose")));
        m.times = c.getString(c.getColumnIndexOrThrow("times"));
        m.days = c.getString(c.getColumnIndexOrThrow("days"));
        m.notes = Crypto.dec(c.getString(c.getColumnIndexOrThrow("notes")));
        m.active = c.getInt(c.getColumnIndexOrThrow("active")) == 1;
        m.created = c.getLong(c.getColumnIndexOrThrow("created"));
        return m;
    }

    // ---------------- Прегледи ----------------

    public long saveAppointment(Appointment a) {
        ContentValues v = new ContentValues();
        v.put("doctor", Crypto.enc(a.doctor));
        v.put("place", Crypto.enc(a.place));
        v.put("notes", Crypto.enc(a.notes));
        v.put("dt", a.datetime);
        SQLiteDatabase db = getWritableDatabase();
        if (a.id > 0) {
            db.update("appointments", v, "id=?", new String[]{String.valueOf(a.id)});
            return a.id;
        }
        return db.insert("appointments", null, v);
    }

    public void deleteAppointment(long id) {
        getWritableDatabase().delete("appointments", "id=?", new String[]{String.valueOf(id)});
    }

    public Appointment getAppointment(long id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM appointments WHERE id=?", new String[]{String.valueOf(id)})) {
            if (c.moveToFirst()) return readAppointment(c);
        }
        return null;
    }

    public List<Appointment> getAppointments() {
        List<Appointment> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM appointments ORDER BY dt ASC", null)) {
            while (c.moveToNext()) out.add(readAppointment(c));
        }
        return out;
    }

    private Appointment readAppointment(Cursor c) {
        Appointment a = new Appointment();
        a.id = c.getLong(c.getColumnIndexOrThrow("id"));
        a.doctor = Crypto.dec(c.getString(c.getColumnIndexOrThrow("doctor")));
        a.place = Crypto.dec(c.getString(c.getColumnIndexOrThrow("place")));
        a.notes = Crypto.dec(c.getString(c.getColumnIndexOrThrow("notes")));
        a.datetime = c.getLong(c.getColumnIndexOrThrow("dt"));
        return a;
    }

    // ---------------- История на приемите ----------------

    public void logIntake(long medId, String medName, String status, long scheduled) {
        ContentValues v = new ContentValues();
        v.put("med_id", medId);
        v.put("med_name", Crypto.enc(medName));
        v.put("status", status);
        v.put("scheduled", scheduled);
        v.put("ts", System.currentTimeMillis());
        getWritableDatabase().insert("intakes", null, v);
    }

    private static final long OCCURRENCE_TOLERANCE_MS = 90_000L;

    /** Намира отбелязване (взето/пропуснато) за конкретен планиран прием, ако има такова. */
    public Intake getIntakeFor(long medId, long scheduled) {
        if (scheduled <= 0) return null;
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM intakes WHERE med_id=? AND scheduled BETWEEN ? AND ? " +
                        "AND status IN ('taken','skipped') ORDER BY id DESC LIMIT 1",
                new String[]{String.valueOf(medId),
                        String.valueOf(scheduled - OCCURRENCE_TOLERANCE_MS),
                        String.valueOf(scheduled + OCCURRENCE_TOLERANCE_MS)})) {
            if (c.moveToFirst()) {
                Intake i = new Intake();
                i.id = c.getLong(c.getColumnIndexOrThrow("id"));
                i.medId = c.getLong(c.getColumnIndexOrThrow("med_id"));
                i.medName = Crypto.dec(c.getString(c.getColumnIndexOrThrow("med_name")));
                i.status = c.getString(c.getColumnIndexOrThrow("status"));
                i.scheduled = c.getLong(c.getColumnIndexOrThrow("scheduled"));
                i.ts = c.getLong(c.getColumnIndexOrThrow("ts"));
                return i;
            }
        }
        return null;
    }

    /** Изтрива отбелязването за конкретен прием (за бутона „Отмени“). */
    public int deleteIntakeFor(long medId, long scheduled) {
        return getWritableDatabase().delete("intakes", "med_id=? AND scheduled BETWEEN ? AND ?",
                new String[]{String.valueOf(medId),
                        String.valueOf(scheduled - OCCURRENCE_TOLERANCE_MS),
                        String.valueOf(scheduled + OCCURRENCE_TOLERANCE_MS)});
    }

    public List<Intake> getIntakes(int limit) {
        List<Intake> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM intakes ORDER BY ts DESC LIMIT " + limit, null)) {
            while (c.moveToNext()) {
                Intake i = new Intake();
                i.id = c.getLong(c.getColumnIndexOrThrow("id"));
                i.medId = c.getLong(c.getColumnIndexOrThrow("med_id"));
                i.medName = Crypto.dec(c.getString(c.getColumnIndexOrThrow("med_name")));
                i.status = c.getString(c.getColumnIndexOrThrow("status"));
                i.scheduled = c.getLong(c.getColumnIndexOrThrow("scheduled"));
                i.ts = c.getLong(c.getColumnIndexOrThrow("ts"));
                out.add(i);
            }
        }
        return out;
    }

    /** Връща {взети, пропуснати} за днес. */
    public int[] todayCounts() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long start = cal.getTimeInMillis();
        int taken = 0, skipped = 0;
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT status, COUNT(*) AS n FROM intakes WHERE ts>=? GROUP BY status",
                new String[]{String.valueOf(start)})) {
            while (c.moveToNext()) {
                String st = c.getString(0);
                int n = c.getInt(1);
                if ("taken".equals(st)) taken = n;
                else if ("skipped".equals(st)) skipped = n;
            }
        }
        return new int[]{taken, skipped};
    }

    public void deleteAll() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("medicines", null, null);
        db.delete("appointments", null, null);
        db.delete("intakes", null, null);
        db.delete("sqlite_sequence", null, null);
    }
}

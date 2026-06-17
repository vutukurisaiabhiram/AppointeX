package com.example.app1;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "AppointeX.db";
    private static final int DATABASE_VERSION = 2;

    public static final String TABLE_SESSIONS = "sessions";
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_NAME = "name";
    public static final String COLUMN_ID_TYPE = "id_type";
    public static final String COLUMN_ID_VALUE = "id_value";
    public static final String COLUMN_DURATION = "duration";
    public static final String COLUMN_START_TIME = "start_time";
    public static final String COLUMN_PHOTO_PATH = "photo_path";
    public static final String COLUMN_STATUS = "status"; 
    public static final String COLUMN_APPOINTMENT_WITH = "appointment_with";
    public static final String COLUMN_CONTACT_NUMBER = "contact_number";
    public static final String COLUMN_LATITUDE = "latitude";
    public static final String COLUMN_LONGITUDE = "longitude";

    private static DatabaseHelper instance;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createTable = "CREATE TABLE " + TABLE_SESSIONS + " (" +
                COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_NAME + " TEXT, " +
                COLUMN_ID_TYPE + " TEXT, " +
                COLUMN_ID_VALUE + " TEXT, " +
                COLUMN_DURATION + " INTEGER, " +
                COLUMN_START_TIME + " INTEGER, " +
                COLUMN_PHOTO_PATH + " TEXT, " +
                COLUMN_STATUS + " INTEGER DEFAULT 0, " +
                COLUMN_APPOINTMENT_WITH + " TEXT, " +
                COLUMN_CONTACT_NUMBER + " TEXT, " +
                COLUMN_LATITUDE + " REAL, " +
                COLUMN_LONGITUDE + " REAL)";
        db.execSQL(createTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + TABLE_SESSIONS + " ADD COLUMN " + COLUMN_APPOINTMENT_WITH + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_SESSIONS + " ADD COLUMN " + COLUMN_CONTACT_NUMBER + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_SESSIONS + " ADD COLUMN " + COLUMN_LATITUDE + " REAL");
            db.execSQL("ALTER TABLE " + TABLE_SESSIONS + " ADD COLUMN " + COLUMN_LONGITUDE + " REAL");
        }
    }

    public long insertSession(ContentValues values) {
        SQLiteDatabase db = this.getWritableDatabase();
        return db.insert(TABLE_SESSIONS, null, values);
    }

    public void updateSessionStatus(long id, int status) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_STATUS, status);
        db.update(TABLE_SESSIONS, values, COLUMN_ID + "=?", new String[]{String.valueOf(id)});
    }

    public void autoCheckOutExpired() {
        SQLiteDatabase db = this.getWritableDatabase();
        long now = System.currentTimeMillis();
        String query = "UPDATE " + TABLE_SESSIONS + " SET " + COLUMN_STATUS + " = 3 " +
                "WHERE " + COLUMN_STATUS + " = 0 AND (" + COLUMN_START_TIME + " + " + COLUMN_DURATION + " * 60000) < " + now;
        db.execSQL(query);
    }

    public Cursor getActiveSession() {
        autoCheckOutExpired();
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_SESSIONS, null, COLUMN_STATUS + "=0", null, null, null, COLUMN_START_TIME + " DESC", "1");
    }

    public Cursor getAllSessionsGroupedById() {
        autoCheckOutExpired();
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_SESSIONS, null, null, null, null, null, COLUMN_ID_TYPE + " ASC, " + COLUMN_ID_VALUE + " ASC, " + COLUMN_START_TIME + " DESC");
    }

    public Cursor getHistoryForId(String idType, String idValue) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_SESSIONS, null, COLUMN_ID_TYPE + "=? AND " + COLUMN_ID_VALUE + "=?", new String[]{idType, idValue}, null, null, COLUMN_START_TIME + " DESC");
    }
}
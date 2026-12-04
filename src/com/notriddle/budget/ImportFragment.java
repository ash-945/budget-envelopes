/*
 * This file is a part of Budget with Envelopes.
 * Copyright 2013 Michael Howell <michael@notriddle.com>
 *
 * Budget is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Budget is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Budget. If not, see <http://www.gnu.org/licenses/>.
 */

package com.notriddle.budget;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.provider.OpenableColumns;
import com.notriddle.budget.csv.CSVReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;

public class ImportFragment extends FileCreatorFragment {
    public static ImportFragment newInstance() {
        return new ImportFragment();
    }

    @Override protected Intent documentIntent() {
        return new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*");
    }

    @Override protected void perform(Context context, Uri src) throws IOException {
        String name = src.getLastPathSegment();
        try (Cursor metadata = context.getContentResolver().query(src,
                new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (metadata != null && metadata.moveToFirst() && !metadata.isNull(0)) {
                name = metadata.getString(0);
            }
        }
        try (InputStream input = context.getContentResolver().openInputStream(src)) {
            if (input == null) {
                throw new IOException("Could not open the selected document.");
            }
            if (name != null && name.toLowerCase(Locale.ROOT).endsWith(".db")) {
                performOnDB(context, input);
            } else {
                performOnCSV(context, input);
            }
        }
        context.getContentResolver().notifyChange(EnvelopesOpenHelper.URI, null);
    }

    private void performOnDB(Context context, InputStream input) throws IOException {
        File temp = File.createTempFile("budget-import-", ".db", context.getCacheDir());
        try {
            try (FileOutputStream output = new FileOutputStream(temp)) {
                Util.pump(input, output);
            }
            try (SQLiteDatabase source = SQLiteDatabase.openDatabase(
                        temp.getPath(), null, SQLiteDatabase.OPEN_READONLY);
                 Cursor tables = source.rawQuery(
                        "SELECT 1 FROM sqlite_master WHERE type='table' AND name='Accounts'", null)) {
                if (tables.moveToFirst()) {
                    importCheckbook(context, source);
                    return;
                }
                if (source.getVersion() == 0) {
                    throw new IOException("The selected file is not a Budget database.");
                }
            }
            importBudgetDatabase(context, temp);
        } finally {
            SQLiteDatabase.deleteDatabase(temp);
        }
    }

    private void importBudgetDatabase(Context context, File temp) {
        EnvelopesOpenHelper backup = new EnvelopesOpenHelper(context, temp.getPath());
        // Migrate older backups on the temporary copy before reading them.
        backup.getWritableDatabase();
        backup.close();
        try (SQLiteDatabase db = new EnvelopesOpenHelper(context).getWritableDatabase()) {
            db.execSQL("ATTACH DATABASE ? AS backup", new String[] {temp.getPath()});
            db.beginTransaction();
            try {
                db.execSQL("DELETE FROM log");
                db.execSQL("DELETE FROM envelopes");
                db.execSQL("INSERT INTO envelopes (_id, name, cents, projectedCents, "
                    + "lastPaycheckCents, color, displayOrder) SELECT _id, name, cents, projectedCents, "
                    + "lastPaycheckCents, color, displayOrder FROM backup.envelopes");
                db.execSQL("INSERT INTO log (_id, envelope, time, description, cents, repeat) "
                    + "SELECT _id, envelope, time, description, cents, repeat FROM backup.log");
                EnvelopesOpenHelper.playLog(db);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    private void importCheckbook(Context context, SQLiteDatabase importDb) {
        ContentValues envelopeValues = new ContentValues();
        ContentValues logValues = new ContentValues();
        SQLiteDatabase db = (new EnvelopesOpenHelper(context))
                            .getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("DELETE FROM envelopes");
            db.execSQL("DELETE FROM log");

            Cursor accounts = importDb.rawQuery("SELECT _id, _name FROM Accounts", null);
            int l = accounts.getCount();
            accounts.moveToFirst();
            for (int i = 0; i != l; ++i) {
                envelopeValues.put("_id", accounts.getInt(0));
                envelopeValues.put("name", accounts.getString(1));
                db.insertOrThrow("envelopes", null, envelopeValues);
                accounts.moveToNext();
            }
            accounts.close();

            Cursor transactions = importDb.rawQuery("SELECT _account, _value, _transtype, description, year, month, day, hour, minute, _expensetype FROM Transactions", null);
            l = transactions.getCount();
            transactions.moveToFirst();
            for (int i = 0; i != l; ++i) {
                int account = transactions.getInt(0);
                long cents = (long)(transactions.getDouble(1)*100);
                if (transactions.getString(2).equals("W")) {
                    cents = cents*-1;
                }
                String description = transactions.getString(3);
                if (description == null || description.equals("")) {
                    description = transactions.getString(9);
                }
                int year = transactions.getInt(4);
                int month = transactions.getInt(5);
                int day = transactions.getInt(6);
                int hour = transactions.getInt(7);
                int minute = transactions.getInt(8);
                Date d = new Date(year-1900, month-1, day, hour, minute);
                long time = d.getTime();
                logValues.put("envelope", account);
                logValues.put("time", time);
                logValues.put("description", description);
                logValues.put("cents", cents);
                db.insertOrThrow("log", null, logValues);
                transactions.moveToNext();
            }
            transactions.close();

            EnvelopesOpenHelper.playLog(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
            db.close();
        }
    }

    private void performOnCSV(Context context, InputStream input) throws IOException {
        HashMap<String, Integer> map = new HashMap<>();
        ContentValues envelopeValues = new ContentValues();
        ContentValues logValues = new ContentValues();
        try (InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8);
             SQLiteDatabase db = new EnvelopesOpenHelper(context).getWritableDatabase()) {
            CSVReader csv = new CSVReader(reader);
            db.beginTransaction();
            try {
                db.execSQL("DELETE FROM log");
                db.execSQL("DELETE FROM envelopes");
                String[] row;
                while ((row = csv.readNext()) != null) {
                    if (row.length != 4) {
                        throw new IOException("Invalid budget CSV row.");
                    }
                    long time = Long.parseLong(row[0]);
                    String envelopeName = row[1];
                    long cents = Long.parseLong(row[2]);
                    Integer envelopeId = map.get(envelopeName);
                    if (envelopeId == null) {
                        envelopeValues.put("name", envelopeName);
                        envelopeId = (int) db.insertOrThrow("envelopes", null, envelopeValues);
                        map.put(envelopeName, envelopeId);
                    }
                    logValues.put("envelope", envelopeId);
                    logValues.put("time", time);
                    logValues.put("cents", cents);
                    logValues.put("description", row[3]);
                    db.insertOrThrow("log", null, logValues);
                }
                EnvelopesOpenHelper.playLog(db);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    @Override protected int getDialogTitle() {
        return R.string.import_name;
    }
};


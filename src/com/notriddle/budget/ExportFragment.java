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

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import com.notriddle.budget.csv.CSVWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

public class ExportFragment extends FileCreatorFragment {
    public static ExportFragment newInstance() {
        return new ExportFragment();
    }

    @Override protected Intent documentIntent() {
        return new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType("text/csv")
            .putExtra(Intent.EXTRA_TITLE, "budget.csv");
    }

    @Override protected void perform(Context context, Uri dest) throws IOException {
        OutputStream output = context.getContentResolver().openOutputStream(dest, "wt");
        if (output == null) {
            throw new IOException("Could not open the selected document.");
        }
        try (OutputStreamWriter writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
             SQLiteDatabase db = new EnvelopesOpenHelper(context).getReadableDatabase();
             Cursor rows = db.rawQuery("SELECT l.time, e.name, l.cents, l.description "
                 + "FROM log AS l LEFT JOIN envelopes AS e ON (l.envelope = e._id)", null)) {
            CSVWriter csv = new CSVWriter(writer);
            while (rows.moveToNext()) {
                csv.writeNext(new String[] {
                    rows.getString(0), rows.getString(1), rows.getString(2), rows.getString(3)
                });
            }
            // CSVWriter wraps the writer in PrintWriter, which records I/O errors.
            if (csv.checkError()) {
                throw new IOException("Could not write the selected document.");
            }
        }
    }

    @Override protected int getDialogTitle() {
        return R.string.export_name;
    }
}

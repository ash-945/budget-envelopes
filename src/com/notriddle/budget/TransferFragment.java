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

import android.app.AlertDialog;
import android.app.LoaderManager.LoaderCallbacks;
import android.content.Loader;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

public class TransferFragment extends OkFragment
                              implements LoaderCallbacks<Cursor>,
                                         TextWatcher,
                                         AdapterView.OnItemSelectedListener {
    EditText mDescription;
    EditMoney mAmount;
    Spinner mFrom;
    Spinner mTo;
    private static final String SOURCE = "sourceEnvelope";
    private static final String DESTINATION = "destinationEnvelope";
    private long initialSource;
    private long initialDestination;

    public static TransferFragment newInstance(long source, long destination) {
        TransferFragment fragment = new TransferFragment();
        Bundle args = new Bundle();
        args.putLong(SOURCE, source);
        args.putLong(DESTINATION, destination);
        fragment.setArguments(args);
        return fragment;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Bundle selection = state == null ? getArguments() : state;
        initialSource = selection.getLong(SOURCE, AdapterView.INVALID_ROW_ID);
        initialDestination = selection.getLong(DESTINATION, AdapterView.INVALID_ROW_ID);
        getLoaderManager().initLoader(0, null, this);
    }

    @Override public AlertDialog onCreateDialog(Bundle state) {
        AlertDialog dialog = super.onCreateDialog(state);
        Bundle args = getArguments();
        if (args != null && args.getLong(DESTINATION, AdapterView.INVALID_ROW_ID)
                != AdapterView.INVALID_ROW_ID) {
            dialog.getWindow().setWindowAnimations(0);
        }
        return dialog;
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong(SOURCE, selectedId(mFrom, initialSource));
        state.putLong(DESTINATION, selectedId(mTo, initialDestination));
    }

    private static long selectedId(Spinner spinner, long fallback) {
        return spinner != null && spinner.getSelectedItemPosition() != AdapterView.INVALID_POSITION
            ? spinner.getSelectedItemId() : fallback;
    }

    @Override public void onActivityCreated(Bundle state) {
        super.onActivityCreated(state);
        mAmount.setOnEditorActionListener(this);
        mAmount.addTextChangedListener(this);
        mFrom.setOnItemSelectedListener(this);
        mTo.setOnItemSelectedListener(this);
    }

    @Override public View onCreateInternalView(LayoutInflater inflater,
                                               ViewGroup cont, Bundle state) {
        View retVal = inflater.inflate(R.layout.transferfragment, cont, false);
        mAmount = (EditMoney) retVal.findViewById(R.id.amount);
        mDescription = (EditText) retVal.findViewById(R.id.description);
        mFrom = (Spinner) retVal.findViewById(R.id.from);
        mTo = (Spinner) retVal.findViewById(R.id.to);
        return retVal;
    }

    @Override public boolean isOk() {
        return mAmount != null && mAmount.getCents() != 0
            && mFrom.getSelectedItemPosition() != AdapterView.INVALID_POSITION
            && mTo.getSelectedItemPosition() != AdapterView.INVALID_POSITION
            && mFrom.getSelectedItemId() != mTo.getSelectedItemId();
    }

    @Override public void beforeTextChanged(CharSequence s, int start,
                                            int count, int after) {
        // Do nothing.
    }
    @Override public void onTextChanged(CharSequence s, int start,
                                        int before, int count) {
        // Do nothing.
    }
    @Override public void afterTextChanged(Editable s) {
        refreshOkButton();
    }
    @Override public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
        a.post(new Runnable() {
            public void run() {
                refreshOkButton();
            }
        });
    }
    @Override public void onNothingSelected(AdapterView<?> p) {
        refreshOkButton();
    }

    @Override public Loader<Cursor> onCreateLoader(int id, Bundle args) {
        SQLiteLoader retVal = new SQLiteLoader(
            getActivity(), new EnvelopesOpenHelper(getActivity()), "envelopes",
            new String[] {
                "name", "cents", "_id", "color"
            }
        );
        retVal.setNotificationUri(EnvelopesOpenHelper.URI);
        return retVal;
    }

    @Override public void onLoadFinished(Loader<Cursor> ldr, Cursor data) {
        long source = selectedId(mFrom, initialSource);
        long destination = selectedId(mTo, initialDestination);
        int sourcePosition = positionFor(data, source);
        int destinationPosition = positionFor(data, destination);
        if (sourcePosition == AdapterView.INVALID_POSITION
                || destinationPosition == AdapterView.INVALID_POSITION) {
            Toast.makeText(getActivity(), R.string.transfer_envelope_unavailable, Toast.LENGTH_SHORT).show();
            dismiss();
            return;
        }
        SimpleEnvelopesAdapter adapter = new SimpleEnvelopesAdapter(
            getActivity(), data, R.layout.dropdown_nothing);
        mFrom.setAdapter(adapter);
        mTo.setAdapter(adapter);
        mFrom.setSelection(sourcePosition);
        mTo.setSelection(destinationPosition);
        refreshOkButton();
    }

    private static int positionFor(Cursor data, long id) {
        if (id == AdapterView.INVALID_ROW_ID) {
            return 0;
        }
        int idColumn = data.getColumnIndexOrThrow("_id");
        data.moveToPosition(-1);
        while (data.moveToNext()) {
            if (data.getLong(idColumn) == id) {
                return data.getPosition();
            }
        }
        return AdapterView.INVALID_POSITION;
    }

    @Override public void onLoaderReset(Loader<Cursor> loader) {
        if (mFrom != null) {
            mFrom.setAdapter(null);
            mTo.setAdapter(null);
        }
    }

    @Override public String getTitle() {
        return getActivity().getString(R.string.transfer_name);
    }

    @Override public void ok() {
        int fromId = (int) mFrom.getSelectedItemId();
        int toId = (int) mTo.getSelectedItemId();
        long transferCents = mAmount.getCents();
        String description = mDescription.getText().toString();
        try (SQLiteDatabase db = new EnvelopesOpenHelper(getActivity()).getWritableDatabase()) {
            db.beginTransaction();
            try {
                try (Cursor accounts = db.query("envelopes", new String[] {"_id"},
                        "_id IN (?, ?)", new String[] {Integer.toString(fromId), Integer.toString(toId)},
                        null, null, null)) {
                    if (accounts.getCount() != 2) {
                        Toast.makeText(getActivity(), R.string.transfer_envelope_unavailable,
                            Toast.LENGTH_SHORT).show();
                        return;
                    }
                }
                EnvelopesOpenHelper.deposite(db, fromId, -transferCents, description, null);
                EnvelopesOpenHelper.deposite(db, toId, transferCents, description, null);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
        getActivity().getContentResolver().notifyChange(EnvelopesOpenHelper.URI, null);
    }
}

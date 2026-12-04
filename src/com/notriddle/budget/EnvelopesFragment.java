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
import android.app.Dialog;
import android.app.DialogFragment;
import android.app.Fragment;
import android.app.FragmentManager;
import android.app.LoaderManager.LoaderCallbacks;
import android.content.ContentValues;
import android.content.Loader;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.widget.PopupMenu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.GridView;
import android.widget.TextView;

public class EnvelopesFragment extends Fragment
                               implements LoaderCallbacks<Cursor>,
                                          GridView.OnItemClickListener,
                                          MonitorScrollView.OnScrollListener,
                                          AdapterView.OnItemLongClickListener,
                                          TitleFragment {
    GridView mGrid;
    EnvelopesAdapter mEnvelopes;
    TextView mTotal;
    View mTotalContainer;
    View mTotalLabel;
    MonitorScrollView mScroll;
    private TransferDragLayout transferLayout;

    public EnvelopesFragment() {
        setHasOptionsMenu(true);
    }

    @Override public View onCreateView(LayoutInflater inflater, ViewGroup cont,
                                       Bundle state) {
        transferLayout = (TransferDragLayout) inflater.inflate(R.layout.envelopesactivity, cont, false);
        View retVal = transferLayout;
        mGrid = (GridView) retVal.findViewById(R.id.grid);
        mEnvelopes = new EnvelopesAdapter(getActivity(), null, this::showTransfer);
        mGrid.setAdapter(mEnvelopes);
        mGrid.setOnItemClickListener(this);
        mGrid.setOnItemLongClickListener(this);
        mTotalContainer = retVal.findViewById(R.id.totalamount);
        mTotal = (TextView) mTotalContainer.findViewById(R.id.value);
        mTotalLabel = mTotalContainer.findViewById(R.id.name);
        mScroll = (MonitorScrollView) retVal.findViewById(R.id.scroll);
        mScroll.setOnScrollListener(this);
        transferLayout.setup(mScroll, mGrid, this::showTransfer);
        getLoaderManager().initLoader(0, null, this);
        return retVal;
    }

    @Override public void onPause() {
        if (transferLayout != null) {
            transferLayout.cancelTransfer();
        }
        super.onPause();
    }

    @Override public void onDestroyView() {
        transferLayout = null;
        super.onDestroyView();
    }

    private void showTransfer(long source, long destination) {
        if (!isResumed()) {
            return;
        }
        FragmentManager manager = getFragmentManager();
        if ((Build.VERSION.SDK_INT < 26 || !manager.isStateSaved())
                && manager.findFragmentByTag("dialog") == null) {
            TransferFragment.newInstance(source, destination).show(manager, "dialog");
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (getChildFragmentManager().findFragmentById(R.id.graph) != null) {
            return;
        }
        Fragment frag = Fragment.instantiate(
            getActivity(),
            GraphFragment.class.getName()
        );
        getChildFragmentManager().beginTransaction()
         .replace(R.id.graph, frag)
         .commit();
    }

    @Override public String getTitle() {
        return getActivity().getString(R.string.app_name);
    }

    @Override public boolean onItemLongClick(AdapterView<?> parent, View view,
                                              int position, long id) {
        Cursor envelope = (Cursor) parent.getItemAtPosition(position);
        String name = envelope.getString(envelope.getColumnIndexOrThrow("name"));
        PopupMenu menu = new PopupMenu(getActivity(), view);
        menu.getMenu().add(R.string.move_envelope_up)
            .setEnabled(position > 0)
            .setOnMenuItemClickListener(item -> {
                EnvelopesOpenHelper.moveHomeEnvelope(getActivity(), id, -1);
                return true;
            });
        menu.getMenu().add(R.string.move_envelope_down)
            .setEnabled(position < parent.getCount() - 1)
            .setOnMenuItemClickListener(item -> {
                EnvelopesOpenHelper.moveHomeEnvelope(getActivity(), id, 1);
                return true;
            });
        menu.getMenu().add(R.string.delete_envelope).setOnMenuItemClickListener(item -> {
            DeleteEnvelopeDialog.newInstance(id, name)
                .show(getFragmentManager(), "delete-envelope");
            return true;
        });
        menu.show();
        return true;
    }

    public static class DeleteEnvelopeDialog extends DialogFragment {
        static DeleteEnvelopeDialog newInstance(long id, String name) {
            DeleteEnvelopeDialog dialog = new DeleteEnvelopeDialog();
            Bundle args = new Bundle();
            args.putLong("id", id);
            args.putString("name", name);
            dialog.setArguments(args);
            return dialog;
        }

        @Override public Dialog onCreateDialog(Bundle state) {
            String name = getArguments().getString("name");
            String message = name == null || name.isEmpty()
                ? getString(R.string.delete_envelope_message)
                : getString(R.string.delete_named_envelope_message, name);
            return new AlertDialog.Builder(getActivity())
                .setTitle(R.string.delete_envelope)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete_envelope, (dialog, button) ->
                    deleteEnvelope(getArguments().getLong("id")))
                .create();
        }

        private void deleteEnvelope(long id) {
            EnvelopesOpenHelper helper = new EnvelopesOpenHelper(getActivity());
            try (SQLiteDatabase db = helper.getWritableDatabase()) {
                String[] args = {Long.toString(id)};
                db.beginTransaction();
                try {
                    db.delete("log", "envelope = ?", args);
                    db.delete("envelopes", "_id = ?", args);
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
            }
            getActivity().getContentResolver().notifyChange(EnvelopesOpenHelper.URI, null);
        }
    }

    @Override public void onScrollChanged(int pos, int oldPos) {
        mTotal.setTranslationY((pos*2)/3);
        mTotalLabel.setTranslationY((pos*2)/3);
    }

    @Override public Loader<Cursor> onCreateLoader(int id, Bundle args) {
        SQLiteLoader retVal = new SQLiteLoader(
            getActivity(), new EnvelopesOpenHelper(getActivity()), "envelopes",
            new String[] {
                "name", "cents", "color", "_id"
            },
            null,
            null,
            null,
            null,
            EnvelopesOpenHelper.HOME_ORDER
        );
        retVal.setNotificationUri(EnvelopesOpenHelper.URI);
        return retVal;
    }

    @Override public void onLoadFinished(Loader<Cursor> ldr, Cursor data) {
        long total = 0;
        int cents = data.getColumnIndexOrThrow("cents");
        data.moveToPosition(-1);
        while (data.moveToNext()) {
            total += data.getLong(cents);
        }
        mTotal.setText(EditMoney.toColoredMoney(getActivity(), total));
        mEnvelopes.changeCursor(data);
    }

    @Override public void onLoaderReset(Loader<Cursor> ldr) {
        mEnvelopes.changeCursor(null);
    }

    @Override public void onItemClick(AdapterView<?> a, View v, int pos, long id) {
        openEnvelope((int)id);
    }

    private void openEnvelope(int id) {
        Bundle args = new Bundle();
        args.putInt("com.notriddle.budget.envelope", id);
        ((EnvelopesActivity)getActivity()).switchFragment(EnvelopeDetailsFragment.class, "EnvelopeDetailsFragment", args);
    }

    @Override public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.envelopesactivity, menu);
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.newEnvelope_menuItem:
                SQLiteDatabase db = (new EnvelopesOpenHelper(getActivity()))
                                    .getWritableDatabase();
                ContentValues values = new ContentValues();
                values.put("name", "");
                values.put("color", 0);
                long id = db.insert("envelopes", null, values);
                db.close();
                getActivity().getContentResolver().notifyChange(EnvelopesOpenHelper.URI, null);
                openEnvelope((int)id);
                return true;
            case R.id.transfer_menuItem:
                showTransfer(AdapterView.INVALID_ROW_ID, AdapterView.INVALID_ROW_ID);
                return true;
            case R.id.paycheck_menuItem:
                ((EnvelopesActivity)getActivity()).switchFragment(
                    PaycheckFragment.class,
                    "PaycheckFragment",
                    null
                );
                return true;
        }
        return super.onOptionsItemSelected(item);
    }
}

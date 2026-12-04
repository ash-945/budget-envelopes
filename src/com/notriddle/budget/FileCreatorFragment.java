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

import android.app.Activity;
import android.app.DialogFragment;
import android.app.ProgressDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.widget.Toast;

public abstract class FileCreatorFragment extends DialogFragment {
    private static final int PICK_DOCUMENT = 42;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setRetainInstance(true);
    }

    @Override public void onDestroyView() {
        // Keep the retained document operation when its window is recreated.
        if (getDialog() != null) {
            getDialog().setDismissMessage(null);
        }
        super.onDestroyView();
    }

    @Override public void onActivityCreated(Bundle state) {
        super.onActivityCreated(state);
        if (state == null) {
            try {
                startActivityForResult(documentIntent().addCategory(Intent.CATEGORY_OPENABLE),
                    PICK_DOCUMENT);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(getActivity(), R.string.picker_unavailable, Toast.LENGTH_LONG).show();
                dismiss();
            }
        }
    }

    @Override public void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_DOCUMENT) {
            super.onActivityResult(request, result, data);
            return;
        }
        if (result == Activity.RESULT_OK && data != null && data.getData() != null) {
            act(data.getData());
        } else {
            dismiss();
        }
    }

    private void act(Uri uri) {
        Context context = getActivity().getApplicationContext();
        new AsyncTask<Void, Void, Exception>() {
            @Override protected Exception doInBackground(Void... ignored) {
                try {
                    perform(context, uri);
                    return null;
                } catch (Exception e) {
                    return e;
                }
            }

            @Override protected void onPostExecute(Exception error) {
                if (error != null) {
                    Toast.makeText(context, error.toString(), Toast.LENGTH_LONG).show();
                }
                if (isAdded()) {
                    dismissAllowingStateLoss();
                }
            }
        }.execute();
    }

    protected abstract Intent documentIntent();
    protected abstract void perform(Context context, Uri uri) throws Exception;
    protected abstract int getDialogTitle();

    @Override public ProgressDialog onCreateDialog(Bundle state) {
        ProgressDialog progress = new ProgressDialog(getActivity());
        progress.setMessage(getString(getDialogTitle()));
        return progress;
    }
}

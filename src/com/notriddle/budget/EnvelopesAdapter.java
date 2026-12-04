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
import android.database.Cursor;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.CursorAdapter;
import android.widget.TextView;

public class EnvelopesAdapter extends CursorAdapter {
    LayoutInflater mInflater;
    private final TransferDragLayout.Listener transferListener;

    public EnvelopesAdapter(Context cntx, Cursor csr, TransferDragLayout.Listener transferListener) {
        super(cntx, csr, 0);
        mInflater = LayoutInflater.from(cntx);
        this.transferListener = transferListener;
    }

    private static class CardContents {
        final TextView name;
        final TextView value;
        final View colorStripe;
        final View transferHandle;

        CardContents(View view) {
            name = view.findViewById(R.id.name);
            value = view.findViewById(R.id.value);
            colorStripe = view.findViewById(R.id.envelope_color_stripe);
            transferHandle = view.findViewById(R.id.transfer_handle);
        }
    }

    @Override public void bindView(View view, Context context, Cursor cursor) {
        CardContents contents = (CardContents) view.getTag();
        String name = cursor.getString(cursor.getColumnIndexOrThrow("name"));
        contents.name.setText(name);
        long id = cursor.getLong(cursor.getColumnIndexOrThrow("_id"));
        contents.transferHandle.setContentDescription(name == null || name.isEmpty()
            ? context.getString(R.string.transfer_from_envelope)
            : context.getString(R.string.transfer_from_named_envelope, name));
        contents.transferHandle.setOnClickListener(
            handle -> transferListener.onTransfer(id, AdapterView.INVALID_ROW_ID));
        long cents = cursor.getLong(cursor.getColumnIndexOrThrow("cents"));
        contents.value.setText(EditMoney.toColoredMoney(context, cents));
        int color = cursor.getInt(cursor.getColumnIndexOrThrow("color"));
        contents.colorStripe.setBackgroundColor(color);
        contents.colorStripe.setVisibility(color == 0 ? View.INVISIBLE : View.VISIBLE);
    }

    @Override public View newView(Context context, Cursor cursor, ViewGroup parent) {
        View card = mInflater.inflate(R.layout.card, parent, false);
        card.setTag(new CardContents(card));
        return card;
    }

    public static Drawable getColorStateDrawable(int color) {
        StateListDrawable retVal = new StateListDrawable();
        Drawable normal = new ColorDrawable(color);
        Drawable superS = new ColorDrawable(0xFF99CC00);
        Drawable select = new ColorDrawable(0x8899CC00);
        retVal.addState(new int[] {android.R.attr.state_pressed}, select);
        retVal.addState(new int[] {android.R.attr.state_focused}, select);
        retVal.addState(new int[] {android.R.attr.state_checked}, superS);
        retVal.addState(new int[] {android.R.attr.state_selected}, select);
        retVal.addState(new int[0], normal);
        return retVal;
    }
}

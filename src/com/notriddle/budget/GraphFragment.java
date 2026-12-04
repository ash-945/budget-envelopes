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

import android.app.Fragment;
import android.app.LoaderManager.LoaderCallbacks;
import android.content.Context;
import android.content.Loader;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.core.graphics.ColorUtils;
import java.text.DateFormat;
import java.util.Date;

public class GraphFragment extends Fragment
                           implements LoaderCallbacks<Cursor>,
                                      TitleFragment {
    public static GraphFragment newInstance() {
        return new GraphFragment();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getLoaderManager().initLoader(0, null, this);
    }

    @Override public View onCreateView(LayoutInflater inflater,
                                       ViewGroup cont, Bundle state) {
        ImageView retVal = new ImageView(getActivity());

        int cardSpacing = getActivity().getResources()
                          .getDimensionPixelSize(R.dimen.cardSpacing);
        int cardPadding = getActivity().getResources()
                          .getDimensionPixelSize(R.dimen.cardPadding);
        int width = getActivity().getWindow().getWindowManager().getDefaultDisplay().getWidth()-2*(cardSpacing)-2*(cardPadding);
        int height = getActivity().getResources()
                     .getDimensionPixelSize(R.dimen.graphHeight);

        ViewGroup.LayoutParams params = new ViewGroup.LayoutParams(width, height);
        retVal.setLayoutParams(params);

        return retVal;
    }

    @Override public Loader<Cursor> onCreateLoader(int id, Bundle args) {
        String time = Long.toString(System.currentTimeMillis()-5184000000l);
        SQLiteLoader retVal = new SQLiteLoader(
            getActivity(),
            new EnvelopesOpenHelper(getActivity()),
            "SELECT (SELECT sum(l2.cents) FROM log as l2 WHERE l2.envelope = l.envelope AND l2.time <= l.time), e._id, e.color, l.time, e.name, l.cents FROM log as l LEFT JOIN envelopes AS e ON (e._id = l.envelope) WHERE e.color <> 0 AND l.time > "+time+" ORDER BY e._id, l.time asc"
        );
        retVal.setNotificationUri(EnvelopesOpenHelper.URI);
        return retVal;
    }

    @Override public void onLoadFinished(Loader<Cursor> ldr, final Cursor data) {

        final int cardSpacing = getActivity().getResources()
                                .getDimensionPixelSize(R.dimen.cardSpacing);
        final int cardPadding = getActivity().getResources()
                                .getDimensionPixelSize(R.dimen.cardPadding);
        final int textSize = cardPadding*2;
        final int width = getActivity().getWindow().getWindowManager().getDefaultDisplay().getWidth()-2*(cardSpacing)-2*(cardPadding);
        final int height = getActivity().getResources()
                           .getDimensionPixelSize(R.dimen.graphHeight);

        // The loader owns its cursor and can replace it while the chart is being rendered.
        MatrixCursor snapshot = new MatrixCursor(data.getColumnNames(), data.getCount());
        data.moveToPosition(-1);
        while (data.moveToNext()) {
            snapshot.addRow(new Object[] {data.getLong(0), data.getInt(1), data.getInt(2),
                data.getLong(3), data.getString(4), data.getLong(5)});
        }
        Context context = getActivity();
        (new AsyncTask<Object, Object, Bitmap>() {
            protected Bitmap doInBackground(Object... o) {
                try (MatrixCursor rows = snapshot) {
                    return generateBitmap(context, rows, cardPadding, textSize, width, height);
                }
            }
            protected void onPostExecute(Bitmap chart) {
                ImageView view = (ImageView)getView();
                if (view != null) {
                  view.setImageBitmap(chart);
                }
            }
        }).execute();

    }

    private Bitmap generateBitmap(Context context, Cursor data, int cardPadding, int textSize,
                                  int width, int height) {

        int l = data.getCount();
        data.moveToFirst();
        long maxCents = 0;
        long minCents = Long.MAX_VALUE;
        long maxTime = 0;
        long minTime = Long.MAX_VALUE;
        for (int i = 0; i != l; ++i) {
            long cents = data.getLong(0);
            if (cents > maxCents) maxCents = cents;
            if (cents < minCents) minCents = cents;
            long time = data.getLong(3);
            if (time > maxTime) maxTime = time;
            if (time < minTime) minTime = time;
            data.moveToNext();
        }

        Bitmap chart = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        );
        Canvas chartCanvas = new Canvas(chart);
        chartCanvas.drawColor(Color.TRANSPARENT);
        int foreground = context.getColor(R.color.foreground);
        int graphBackground = context.getColor(R.color.cardBackground);
        Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setColor(foreground);
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setTextSize(textSize);
        Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        brush.setDither(true);
        brush.setHinting(Paint.HINTING_ON);
        brush.setStyle(Paint.Style.STROKE);
        float stroke = context.getResources().getDimension(R.dimen.graphStroke);
        brush.setStrokeWidth(stroke);
        float plotLeft = textSize + stroke;
        float plotTop = stroke;
        float plotRight = width - stroke;
        float plotBottom = height - textSize - cardPadding - stroke;
        float plotWidth = plotRight - plotLeft;
        float plotHeight = plotBottom - plotTop;
        if (plotWidth > 0 && plotHeight > 0) {
            Paint axis = new Paint(Paint.ANTI_ALIAS_FLAG);
            axis.setColor(context.getColor(R.color.graphAxis));
            axis.setStrokeWidth(context.getResources().getDisplayMetrics().density);
            chartCanvas.drawLine(plotLeft, plotTop, plotLeft, plotBottom, axis);
            chartCanvas.drawLine(plotLeft, plotBottom, plotRight, plotBottom, axis);
        }

        int currentEnvelope = -1;
        Path currentPath = null;
        double balances = Math.max(1d, maxCents - (double) minCents);
        double duration = Math.max(1d, maxTime - (double) minTime);
        chartCanvas.save();
        chartCanvas.clipRect(plotLeft - stroke / 2, plotTop - stroke / 2,
            plotRight + stroke / 2, plotBottom + stroke / 2);
        data.moveToFirst();
        for (int i = 0; i != l; ++i) {
            int envelope = data.getInt(1);
            long cents = data.getLong(0);
            long time = data.getLong(3);
            float pointHeight = plotBottom - (float)((cents - (double) minCents)
                * plotHeight / balances);
            float pointPosition = plotLeft + (float)((time - (double) minTime)
                * plotWidth / duration);
            if (envelope != currentEnvelope) {
                if (currentPath != null) {
                    currentPath.rLineTo(plotWidth, 0);
                    chartCanvas.drawPath(currentPath, brush);
                }
                int color = ColorUtils.compositeColors(data.getInt(2), graphBackground);
                if (ColorUtils.calculateContrast(color, graphBackground) < 3) {
                    color = ColorUtils.blendARGB(color, foreground, 0.55f);
                }
                brush.setColor(color);
                currentEnvelope = envelope;
                currentPath = new Path();
                int transactionCents = data.getInt(5);
                if (transactionCents != cents) {
                    currentPath.moveTo(plotLeft, pointHeight);
                    currentPath.lineTo(pointPosition, pointHeight);
                } else {
                    currentPath.moveTo(pointPosition, pointHeight);
                }
            } else {
                currentPath.lineTo(pointPosition, pointHeight);
            }
            data.moveToNext();
        }
        if (currentPath != null) {
            currentPath.rLineTo(plotWidth, 0);
            chartCanvas.drawPath(currentPath, brush);
        }
        chartCanvas.restore();
        Path side = new Path();
        side.moveTo(textSize, height);
        side.lineTo(textSize, 0);
        chartCanvas.drawTextOnPath(context.getString(R.string.envelopeDetails_balance), side, 0, 0, pen);
        Path bottom = new Path();
        bottom.moveTo(0, height-cardPadding);
        bottom.lineTo(width, height-cardPadding);
        chartCanvas.drawTextOnPath(context.getString(R.string.graph_time), bottom, 0, 0, pen);
        if (maxTime != 0) {
            Date maxTimeD = new Date(maxTime);
            Date minTimeD = new Date(minTime);
            DateFormat timeFormat
             = android.text.format.DateFormat.getDateFormat(context);
            pen.setTextAlign(Paint.Align.LEFT);
            chartCanvas.drawTextOnPath(timeFormat.format(minTimeD), bottom, 0, 0, pen);
            pen.setTextAlign(Paint.Align.RIGHT);
            chartCanvas.drawTextOnPath(timeFormat.format(maxTimeD), bottom, 0, 0, pen);
        }

        return chart;
    }

    @Override public void onLoaderReset(Loader<Cursor> ldr) {
        // Do nothing.
    }

    @Override public String getTitle() {
        return getActivity().getString(R.string.graph_name);
    }
};

